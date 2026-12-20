package flaxbeard.immersivepetroleum.common.projector;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;

public final class ProjectorMessage implements IMessage {
   public static final int BYTES = 155;
   public static final int CONFIGURE = 0;
   public static final int ROTATE = 1;
   public static final int MIRROR = 2;
   public static final int LAYER = 3;
   public static final int MODE = 4;
   public static final int CLEAR = 5;
   public static final int BUILD = 6;
   public long tokenHigh;
   public long tokenLow;
   public int revision;
   public int slot;
   public int action;
   public int rotation;
   public int layer;
   public boolean mirror;
   public String multiblock = "";
   private boolean valid;

   public ProjectorMessage() {
   }

   public ProjectorMessage(ProjectorSettings s, int slot, int action, String name, int rotation, boolean mirror, int layer) {
      this.tokenHigh = s.tokenHigh;
      this.tokenLow = s.tokenLow;
      this.revision = s.revision;
      this.slot = slot;
      this.action = action;
      this.multiblock = name;
      this.rotation = rotation;
      this.mirror = mirror;
      this.layer = layer;
      this.valid = this.validate();
   }

   private boolean validate() {
      return (this.tokenHigh | this.tokenLow) != 0L
         && this.revision >= 0
         && this.slot >= 0
         && this.slot < 9
         && this.action >= 0
         && this.action <= 6
         && this.rotation >= 0
         && this.rotation < 4
         && this.layer >= -1
         && this.layer <= 255
         && ProjectorText.valid(this.multiblock);
   }

   public boolean isValid() {
      return this.valid && this.validate();
   }

   public void fromBytes(ByteBuf b) {
      this.valid = false;
      if (b.readableBytes() != 155) {
         b.skipBytes(b.readableBytes());
      } else {
         this.tokenHigh = b.readLong();
         this.tokenLow = b.readLong();
         this.revision = b.readInt();
         this.slot = b.readUnsignedByte();
         this.action = b.readUnsignedByte();
         this.rotation = b.readUnsignedByte();
         int flag = b.readUnsignedByte();
         this.mirror = flag == 1;
         this.layer = b.readShort();
         int length = b.readUnsignedByte();
         byte[] data = new byte[128];
         b.readBytes(data);
         if (length <= 128 && flag <= 1) {
            for (int i = length; i < data.length; i++) {
               if (data[i] != 0) {
                  return;
               }
            }

            try {
               this.multiblock = ProjectorText.decode(data, length);
               this.valid = this.validate();
            } catch (IllegalArgumentException var6) {
               this.valid = false;
            }
         }
      }
   }

   public void toBytes(ByteBuf b) {
      if (!this.validate()) {
         throw new IllegalArgumentException("projector action");
      } else {
         byte[] name = this.multiblock.getBytes(StandardCharsets.UTF_8);
         b.writeLong(this.tokenHigh);
         b.writeLong(this.tokenLow);
         b.writeInt(this.revision);
         b.writeByte(this.slot);
         b.writeByte(this.action);
         b.writeByte(this.rotation);
         b.writeByte(this.mirror ? 1 : 0);
         b.writeShort(this.layer);
         b.writeByte(name.length);
         b.writeBytes(name);
         b.writeZero(128 - name.length);
      }
   }
}
