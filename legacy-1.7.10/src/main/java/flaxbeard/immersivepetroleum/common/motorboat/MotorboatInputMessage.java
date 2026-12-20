package flaxbeard.immersivepetroleum.common.motorboat;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import io.netty.buffer.ByteBuf;

public final class MotorboatInputMessage implements IMessage {
   int entityId;
   int sequence;
   int flags;
   private boolean valid;

   public MotorboatInputMessage() {
   }

   public MotorboatInputMessage(int entityId, int sequence, int flags) {
      this.entityId = entityId;
      this.sequence = sequence;
      this.flags = flags;
      this.valid = entityId >= 0 && sequence >= 0 && sequence <= 65535 && (flags & -32) == 0;
   }

   public boolean isValid() {
      return this.valid;
   }

   public void fromBytes(ByteBuf buffer) {
      this.valid = false;
      if (buffer.readableBytes() == 7) {
         this.entityId = buffer.readInt();
         this.sequence = buffer.readUnsignedShort();
         this.flags = buffer.readUnsignedByte();
         this.valid = this.entityId >= 0 && (this.flags & -32) == 0;
      }
   }

   public void toBytes(ByteBuf buffer) {
      if (!this.valid) {
         throw new IllegalArgumentException("Invalid motorboat input");
      } else {
         buffer.writeInt(this.entityId);
         buffer.writeShort(this.sequence);
         buffer.writeByte(this.flags);
      }
   }
}
