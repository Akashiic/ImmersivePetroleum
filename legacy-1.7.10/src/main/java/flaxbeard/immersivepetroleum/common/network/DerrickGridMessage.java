package flaxbeard.immersivepetroleum.common.network;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickGrid;
import io.netty.buffer.ByteBuf;

public final class DerrickGridMessage implements IMessage {
   public static final int WIRE_BYTES = 20;
   public static final int VERSION = 1;
   public int windowId;
   public long token;
   public int revision;
   public int endpoint = -1;
   public int perforationA = -1;
   public int perforationB = -1;
   private boolean valid;

   public DerrickGridMessage() {
   }

   public DerrickGridMessage(int windowId, long token, int revision, DerrickGrid grid) {
      this.windowId = windowId;
      this.token = token;
      this.revision = revision;
      int[] descriptor = grid == null ? new int[]{-1, -1, -1} : grid.toDirectionalDescriptor();
      this.endpoint = descriptor[0];
      this.perforationA = descriptor[1];
      this.perforationB = descriptor[2];
      this.valid = this.validEnvelope();
      if (!this.valid) {
         throw new IllegalArgumentException("grid message envelope");
      }
   }

   public boolean isValid() {
      return this.valid && this.validEnvelope();
   }

   public DerrickGrid reconstruct() {
      if (!this.isValid()) {
         throw new IllegalArgumentException("invalid grid message");
      } else {
         return this.endpoint == -1 ? null : DerrickGrid.directional(this.endpoint, this.perforationA, this.perforationB);
      }
   }

   private boolean validEnvelope() {
      return this.windowId >= 0
         && this.windowId <= 255
         && this.token != 0L
         && this.revision >= 0
         && this.endpoint >= -1
         && this.endpoint < 4761
         && this.perforationA >= -1
         && this.perforationA < 4761
         && this.perforationB >= -1
         && this.perforationB < 4761
         && (this.endpoint >= 0 || this.perforationA == -1 && this.perforationB == -1);
   }

   public void fromBytes(ByteBuf buffer) {
      this.valid = false;
      if (buffer.readableBytes() != 20) {
         buffer.skipBytes(buffer.readableBytes());
      } else {
         int version = buffer.readUnsignedByte();
         this.windowId = buffer.readUnsignedByte();
         this.token = buffer.readLong();
         this.revision = buffer.readInt();
         this.endpoint = buffer.readShort();
         this.perforationA = buffer.readShort();
         this.perforationB = buffer.readShort();
         this.valid = version == 1 && this.validEnvelope();
      }
   }

   public void toBytes(ByteBuf buffer) {
      if (!this.isValid()) {
         throw new IllegalStateException("invalid grid message");
      } else {
         buffer.writeByte(1);
         buffer.writeByte(this.windowId);
         buffer.writeLong(this.token);
         buffer.writeInt(this.revision);
         buffer.writeShort(this.endpoint);
         buffer.writeShort(this.perforationA);
         buffer.writeShort(this.perforationB);
      }
   }
}
