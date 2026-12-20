package flaxbeard.immersivepetroleum.common.motorboat;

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
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map.Entry;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

public final class MotorboatNetwork {
   private static final LinkedHashMap<EntityPlayerMP, MotorboatInputMessage> PENDING = new LinkedHashMap<>();
   private static SimpleNetworkWrapper channel;

   private MotorboatNetwork() {
   }

   public static void register() {
      if (channel == null) {
         channel = NetworkRegistry.INSTANCE.newSimpleChannel("IPMotorboat");
         channel.registerMessage(MotorboatNetwork.Handler.class, MotorboatInputMessage.class, 0, Side.SERVER);
         FMLCommonHandler.instance().bus().register(new MotorboatNetwork());
      }
   }

   public static void send(MotorboatInputMessage message) {
      if (channel != null) {
         channel.sendToServer(message);
      }
   }

   public static void clearServer() {
      synchronized (PENDING) {
         PENDING.clear();
      }

      MotorboatTransactions.clear();
   }

   @SubscribeEvent
   public void tick(ServerTickEvent event) {
      if (event.phase == Phase.END) {
         for (int i = 0; i < 32; i++) {
            EntityPlayerMP player;
            MotorboatInputMessage message;
            synchronized (PENDING) {
               Iterator<Entry<EntityPlayerMP, MotorboatInputMessage>> iterator = PENDING.entrySet().iterator();
               if (!iterator.hasNext()) {
                  break;
               }

               Entry<EntityPlayerMP, MotorboatInputMessage> entry = iterator.next();
               player = entry.getKey();
               message = entry.getValue();
               iterator.remove();
            }

            MinecraftServer server = MinecraftServer.getServer();
            if (server != null
               && !player.isDead
               && player.worldObj == server.worldServerForDimension(player.dimension)
               && player.ridingEntity instanceof EntityMotorboat) {
               ((EntityMotorboat)player.ridingEntity).acceptInput(player, message.entityId, message.sequence, message.flags);
            }
         }
      }
   }

   public static final class Handler implements IMessageHandler<MotorboatInputMessage, IMessage> {
      public IMessage onMessage(MotorboatInputMessage message, MessageContext context) {
         if (context.side == Side.SERVER && message.isValid()) {
            EntityPlayerMP player = context.getServerHandler().playerEntity;
            synchronized (MotorboatNetwork.PENDING) {
               if (MotorboatNetwork.PENDING.size() < 128 || MotorboatNetwork.PENDING.containsKey(player)) {
                  MotorboatNetwork.PENDING.put(player, message);
               }

               return null;
            }
         } else {
            return null;
         }
      }
   }
}
