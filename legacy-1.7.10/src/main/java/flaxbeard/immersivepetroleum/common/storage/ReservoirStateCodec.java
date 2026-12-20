package flaxbeard.immersivepetroleum.common.storage;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirState;
import net.minecraft.nbt.NBTTagCompound;

public final class ReservoirStateCodec {
   public static final int CURRENT_VERSION = 1;

   private ReservoirStateCodec() {
   }

   public static NBTTagCompound write(ReservoirState state) {
      if (state == null) {
         throw new IllegalArgumentException("state");
      } else {
         NBTTagCompound tag = new NBTTagCompound();
         tag.setInteger("schema", 1);
         tag.setLong("capacity", state.getCapacity());
         tag.setLong("amount", state.getAmount());
         tag.setLong("lastEqualizationTick", state.getLastEqualizationTick());
         if (state.isInfinite()) {
            tag.setBoolean("infinite", true);
            tag.setInteger("infiniteFlowRate", state.getInfiniteFlowRate());
         }

         return tag;
      }
   }

   public static ReservoirState read(NBTTagCompound tag) {
      if (tag == null) {
         throw new IllegalArgumentException("tag");
      } else {
         int schema = tag.getInteger("schema");
         if (schema != 1) {
            throw new ReservoirStateCodec.UnsupportedReservoirDataVersionException(schema, 1);
         } else {
            return new ReservoirState(
               tag.getLong("capacity"),
               tag.getLong("amount"),
               tag.getLong("lastEqualizationTick"),
               tag.getBoolean("infinite"),
               tag.hasKey("infiniteFlowRate") ? tag.getInteger("infiniteFlowRate") : 15
            );
         }
      }
   }

   public static final class UnsupportedReservoirDataVersionException extends IllegalArgumentException {
      private final int found;
      private final int supported;

      UnsupportedReservoirDataVersionException(int found, int supported) {
         super("Unsupported reservoir state schema " + found + "; supported=" + supported);
         this.found = found;
         this.supported = supported;
      }

      public int getFound() {
         return this.found;
      }

      public int getSupported() {
         return this.supported;
      }
   }
}
