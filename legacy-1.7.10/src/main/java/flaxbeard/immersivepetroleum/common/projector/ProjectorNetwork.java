package flaxbeard.immersivepetroleum.common.projector;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedOutEvent;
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
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

public final class ProjectorNetwork {
   private static final Map<EntityPlayerMP, ProjectorMessage> PENDING = new LinkedHashMap<>();
   private static SimpleNetworkWrapper channel;
   private static MinecraftServer lastServer;
   private static final int MAX_PENDING = 4096;

   private ProjectorNetwork() {
   }

   public static synchronized void register() {
      if (channel == null) {
         channel = NetworkRegistry.INSTANCE.newSimpleChannel("IPProjector");
         channel.registerMessage(ProjectorNetwork.Handler.class, ProjectorMessage.class, 0, Side.SERVER);
         FMLCommonHandler.instance().bus().register(new ProjectorNetwork());
      }
   }

   public static void send(ProjectorMessage message) {
      if (channel != null && message.isValid()) {
         channel.sendToServer(message);
      }
   }

   @SubscribeEvent
   public void logout(PlayerLoggedOutEvent event) {
      synchronized (PENDING) {
         PENDING.remove(event.player);
      }

      ProjectorCreativeBuild.cancel(event.player);
   }

   public static void clearServer() {
      synchronized (PENDING) {
         PENDING.clear();
      }

      ProjectorCreativeBuild.clear();
      lastServer = null;
   }

   @SubscribeEvent
   public void tick(ServerTickEvent event) {
      if (event.phase == Phase.END) {
         MinecraftServer server = MinecraftServer.getServer();
         if (server != lastServer) {
            synchronized (PENDING) {
               PENDING.clear();
            }

            ProjectorCreativeBuild.clear();
            lastServer = server;
         }

         for (int i = 0; i < 32; i++) {
            EntityPlayerMP player;
            ProjectorMessage message;
            synchronized (PENDING) {
               Iterator<Entry<EntityPlayerMP, ProjectorMessage>> it = PENDING.entrySet().iterator();
               if (!it.hasNext()) {
                  break;
               }

               Entry<EntityPlayerMP, ProjectorMessage> entry = it.next();
               player = entry.getKey();
               message = entry.getValue();
               it.remove();
            }

            if (server != null
               && !player.isDead
               && player.worldObj == server.worldServerForDimension(player.dimension)
               && server.getConfigurationManager().playerEntityList.contains(player)) {
               PetroleumProjectorContent.ITEM_PROJECTOR.apply(player, message);
            }
         }

         ProjectorCreativeBuild.tick();
      }
   }

   public static final class Handler implements IMessageHandler<ProjectorMessage, IMessage> {
      public IMessage onMessage(ProjectorMessage message, MessageContext context) {
         if (context.side == Side.SERVER && message.isValid()) {
            EntityPlayerMP sender = context.getServerHandler().playerEntity;
            synchronized (ProjectorNetwork.PENDING) {
               if (ProjectorNetwork.PENDING.containsKey(sender) || ProjectorNetwork.PENDING.size() < 4096) {
                  ProjectorNetwork.PENDING.put(sender, message);
               }
            }
         }

         return null;
      }
   }
}
