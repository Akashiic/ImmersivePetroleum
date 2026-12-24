package flaxbeard.immersivepetroleum.common.lubrication;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.NetworkRegistry.TargetPoint;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.WorldHeight;
import io.netty.buffer.ByteBuf;
import java.util.Iterator;
import java.util.LinkedHashMap;
import net.minecraft.tileentity.TileEntity;

public final class LubricationNetwork {
   private static SimpleNetworkWrapper channel;
   static final int MAX_PENDING = 4096;
   private static final LinkedHashMap<String, LubricationNetwork.Snapshot> CLIENT_PENDING = new LinkedHashMap<>();

   private LubricationNetwork() {
   }

   public static void register() {
      if (channel == null) {
         channel = NetworkRegistry.INSTANCE.newSimpleChannel("ip_lubrication");
         channel.registerMessage(LubricationNetwork.Handler.class, LubricationNetwork.Snapshot.class, 0, Side.CLIENT);
      }
   }

   public static synchronized LubricationNetwork.Snapshot poll() {
      Iterator<LubricationNetwork.Snapshot> values = CLIENT_PENDING.values().iterator();
      if (!values.hasNext()) {
         return null;
      } else {
         LubricationNetwork.Snapshot first = values.next();
         values.remove();
         return first;
      }
   }

   public static synchronized void clear() {
      CLIENT_PENDING.clear();
   }

   static synchronized int pendingCount() {
      return CLIENT_PENDING.size();
   }

   static synchronized void offer(LubricationNetwork.Snapshot snapshot) {
      if (snapshot.valid) {
         String key = snapshot.dimension + ":" + snapshot.x + ":" + snapshot.y + ":" + snapshot.z;
         CLIENT_PENDING.remove(key);
         if (CLIENT_PENDING.size() >= 4096) {
            Iterator<String> keys = CLIENT_PENDING.keySet().iterator();
            keys.next();
            keys.remove();
         }

         CLIENT_PENDING.put(key, snapshot);
      }
   }

   public static void send(TileEntity tile, int remaining) {
      if (channel != null && tile.getWorldObj() != null && !tile.getWorldObj().isRemote) {
         try {
            SimpleNetworkWrapper var10000 = channel;
            LubricationNetwork.Snapshot var10001 = new LubricationNetwork.Snapshot(
               tile.getWorldObj().provider.dimensionId, tile.xCoord, tile.yCoord, tile.zCoord, remaining
            );
            double var10005 = tile.xCoord + 0.5;
            double var10006 = tile.yCoord + 0.5;
            var10000.sendToAllAround(
               var10001, new TargetPoint(tile.getWorldObj().provider.dimensionId, var10005, var10006, tile.zCoord + 0.5, 64.0)
            );
         } catch (RuntimeException var3) {
            ImmersivePetroleum.logger.warn("Lubrication animation snapshot not delivered: {}", new Object[]{var3.toString()});
         }
      }
   }

   public static final class Handler implements IMessageHandler<LubricationNetwork.Snapshot, IMessage> {
      public IMessage onMessage(LubricationNetwork.Snapshot snapshot, MessageContext context) {
         if (context.side == Side.CLIENT) {
            LubricationNetwork.offer(snapshot);
         }

         return null;
      }
   }

   public static final class Snapshot implements IMessage {
      public int dimension;
      public int x;
      public int y;
      public int z;
      public int remaining;
      private boolean valid;

      public Snapshot() {
      }

      public boolean isValid() {
         return this.valid;
      }

      Snapshot(int dimension, int x, int y, int z, int remaining) {
         this.dimension = dimension;
         this.x = x;
         this.y = y;
         this.z = z;
         this.remaining = remaining;
         this.valid = this.withinBounds();
      }

      public void fromBytes(ByteBuf bytes) {
         this.valid = false;
         if (bytes.readableBytes() != 20) {
            bytes.skipBytes(bytes.readableBytes());
         } else {
            this.dimension = bytes.readInt();
            this.x = bytes.readInt();
            this.y = bytes.readInt();
            this.z = bytes.readInt();
            this.remaining = bytes.readInt();
            this.valid = this.withinBounds();
         }
      }

      private boolean withinBounds() {
         return this.remaining >= -1 && WorldHeight.isValid(this.y) && this.x >= -30000000 && this.x < 30000000 && this.z >= -30000000 && this.z < 30000000;
      }

      public void toBytes(ByteBuf bytes) {
         bytes.writeInt(this.dimension);
         bytes.writeInt(this.x);
         bytes.writeInt(this.y);
         bytes.writeInt(this.z);
         bytes.writeInt(this.remaining);
      }
   }
}
