package flaxbeard.immersivepetroleum.common.network;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.common.gameevent.TickEvent.ServerTickEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import flaxbeard.immersivepetroleum.common.gui.ContainerDerrick;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map.Entry;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

public final class DerrickNetwork {
   private static final int MAX_PENDING_PLAYERS = 128;
   private static final int MAX_ACTIONS_PER_TICK = 32;
   private static final LinkedHashMap<EntityPlayerMP, DerrickGridMessage> PENDING = new LinkedHashMap<>();
   private static SimpleNetworkWrapper channel;
   private static long serverTick;

   private DerrickNetwork() {
   }

   public static synchronized void register() {
      if (channel == null) {
         channel = NetworkRegistry.INSTANCE.newSimpleChannel("IPDerrickGrid");
         channel.registerMessage(DerrickNetwork.Handler.class, DerrickGridMessage.class, 0, Side.SERVER);
         FMLCommonHandler.instance().bus().register(new DerrickNetwork());
      }
   }

   public static void send(DerrickGridMessage message) {
      if (channel == null) {
         throw new IllegalStateException("Derrick network not registered");
      } else {
         channel.sendToServer(message);
      }
   }

   public static void clearServer() {
      synchronized (PENDING) {
         PENDING.clear();
      }

      serverTick = 0L;
   }

   @SubscribeEvent
   public void tick(ServerTickEvent event) {
      if (event.phase == Phase.END) {
         serverTick++;

         for (int i = 0; i < 32; i++) {
            EntityPlayerMP player;
            DerrickGridMessage message;
            synchronized (PENDING) {
               Iterator<Entry<EntityPlayerMP, DerrickGridMessage>> iterator = PENDING.entrySet().iterator();
               if (!iterator.hasNext()) {
                  break;
               }

               Entry<EntityPlayerMP, DerrickGridMessage> entry = iterator.next();
               player = entry.getKey();
               message = entry.getValue();
               iterator.remove();
            }

            MinecraftServer server = MinecraftServer.getServer();
            if (server != null
               && !player.isDead
               && player.worldObj == server.worldServerForDimension(player.dimension)
               && player.openContainer instanceof ContainerDerrick) {
               ((ContainerDerrick)player.openContainer).applyGridRequest(player, message, serverTick);
            }
         }
      }
   }

   public static final class Handler implements IMessageHandler<DerrickGridMessage, IMessage> {
      public IMessage onMessage(DerrickGridMessage message, MessageContext context) {
         if (context.side == Side.SERVER && message.isValid()) {
            EntityPlayerMP sender = context.getServerHandler().playerEntity;
            synchronized (DerrickNetwork.PENDING) {
               if (DerrickNetwork.PENDING.size() < 128 || DerrickNetwork.PENDING.containsKey(sender)) {
                  DerrickNetwork.PENDING.put(sender, message);
               }

               return null;
            }
         } else {
            return null;
         }
      }
   }
}
