package flaxbeard.immersivepetroleum.common.storage;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirState;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRecord;
import net.minecraft.nbt.NBTTagCompound;

public final class ReservoirRecordCodec {
   public static final int CURRENT_VERSION = 1;

   private ReservoirRecordCodec() {
   }

   public static NBTTagCompound write(ReservoirRecord record) {
      if (record == null) {
         throw new IllegalArgumentException("record");
      } else {
         NBTTagCompound tag = new NBTTagCompound();
         tag.setInteger("schema", 1);
         tag.setInteger("algorithm", record.getAlgorithmVersion());
         tag.setInteger("anchorX", record.getAnchorX());
         tag.setInteger("anchorZ", record.getAnchorZ());
         tag.setString("type", record.getTypeId());
         tag.setTag("state", ReservoirStateCodec.write(record.copyState()));
         return tag;
      }
   }

   public static ReservoirRecord read(NBTTagCompound tag) {
      if (tag == null) {
         throw new IllegalArgumentException("tag");
      } else {
         int schema = tag.getInteger("schema");
         if (schema != 1) {
            throw new IllegalArgumentException("Unsupported reservoir record schema " + schema);
         } else {
            int algorithmVersion = tag.getInteger("algorithm");
            int anchorX = tag.getInteger("anchorX");
            int anchorZ = tag.getInteger("anchorZ");
            String typeId = tag.getString("type");
            ReservoirState state = ReservoirStateCodec.read(tag.getCompoundTag("state"));
            return new ReservoirRecord(algorithmVersion, anchorX, anchorZ, typeId, state);
         }
      }
   }
}
