package flaxbeard.immersivepetroleum.common.machine.derrick;

import java.util.Locale;
import net.minecraft.nbt.NBTTagCompound;

public final class DerrickStateCodec {
   public static final int CURRENT_VERSION = 1;

   private DerrickStateCodec() {
   }

   public static NBTTagCompound write(DerrickStateCodec.Snapshot state) {
      if (state == null) {
         throw new IllegalArgumentException("state");
      } else {
         NBTTagCompound tag = new NBTTagCompound();
         tag.setInteger("schema", 1);
         if (state.grid != null) {
            tag.setByteArray("grid", state.grid.toByteArray());
         }

         NBTTagCompound tank = new NBTTagCompound();
         if (state.fluid.getAmount() > 0) {
            tank.setString("fluid", state.fluid.getFluidName());
            tank.setInteger("amount", state.fluid.getAmount());
         }

         tag.setTag("tank", tank);
         tag.setBoolean("drilling", state.drilling);
         tag.setBoolean("spilling", state.spilling);
         tag.setBoolean("redstoned", state.redstoned);
         if (state.spilledFluid != null) {
            tag.setString("spilledFluid", state.spilledFluid);
         }

         return tag;
      }
   }

   public static DerrickStateCodec.Snapshot read(NBTTagCompound tag) {
      if (tag == null) {
         throw new IllegalArgumentException("tag");
      } else {
         requireType(tag, "schema", 3);
         int schema = tag.getInteger("schema");
         if (schema != 1) {
            throw new DerrickStateCodec.UnsupportedVersionException(schema, 1);
         } else {
            requireType(tag, "tank", 10);
            requireBoolean(tag, "drilling");
            requireBoolean(tag, "spilling");
            requireBoolean(tag, "redstoned");
            requireOptionalType(tag, "grid", 7);
            requireOptionalType(tag, "spilledFluid", 8);
            DerrickGrid grid = null;
            if (tag.hasKey("grid", 7)) {
               try {
                  grid = DerrickGrid.fromBytes(tag.getByteArray("grid"));
               } catch (RuntimeException var9) {
                  throw new DerrickStateCodec.InvalidStateException("invalid Derrick grid: " + var9.getMessage());
               }
            }

            DerrickFluidState fluid = new DerrickFluidState();
            NBTTagCompound tank = tag.getCompoundTag("tank");
            requireOptionalType(tank, "amount", 3);
            requireOptionalType(tank, "fluid", 8);
            int amount = tank.getInteger("amount");
            if (tank.hasKey("fluid") != amount > 0) {
               throw new DerrickStateCodec.InvalidStateException("Derrick tank fluid and amount are inconsistent");
            } else {
               String fluidName = tank.hasKey("fluid") ? tank.getString("fluid") : null;

               try {
                  fluid.restorePersisted(fluidName, amount);
               } catch (RuntimeException var8) {
                  throw new DerrickStateCodec.InvalidStateException("invalid Derrick tank: " + var8.getMessage());
               }

               String spilledFluid = tag.hasKey("spilledFluid", 8) ? normalizeFluid(tag.getString("spilledFluid")) : null;
               return new DerrickStateCodec.Snapshot(
                  grid, fluid, tag.getBoolean("drilling"), tag.getBoolean("spilling"), tag.getBoolean("redstoned"), spilledFluid
               );
            }
         }
      }
   }

   private static void requireType(NBTTagCompound tag, String key, int type) {
      if (!tag.hasKey(key, type)) {
         throw new DerrickStateCodec.InvalidStateException("missing or invalid Derrick field " + key);
      }
   }

   private static void requireOptionalType(NBTTagCompound tag, String key, int type) {
      if (tag.hasKey(key)) {
         requireType(tag, key, type);
      }
   }

   private static void requireBoolean(NBTTagCompound tag, String key) {
      requireType(tag, key, 1);
      byte value = tag.getByte(key);
      if (value != 0 && value != 1) {
         throw new DerrickStateCodec.InvalidStateException("invalid Derrick boolean " + key);
      }
   }

   private static String normalizeFluid(String fluid) {
      if (fluid == null) {
         throw new DerrickStateCodec.InvalidStateException("null spill fluid");
      } else {
         String normalized = fluid.trim().toLowerCase(Locale.ENGLISH);
         if (!normalized.matches("[a-z0-9_.-]+")) {
            throw new DerrickStateCodec.InvalidStateException("invalid spill fluid " + fluid);
         } else {
            return normalized;
         }
      }
   }

   public static final class InvalidStateException extends IllegalArgumentException {
      InvalidStateException(String message) {
         super(message);
      }
   }

   public static final class Snapshot {
      private final DerrickGrid grid;
      private final DerrickFluidState fluid;
      private final boolean drilling;
      private final boolean spilling;
      private final boolean redstoned;
      private final String spilledFluid;

      public Snapshot(DerrickGrid grid, DerrickFluidState fluid, boolean drilling, boolean spilling, boolean redstoned, String spilledFluid) {
         if (fluid == null) {
            throw new IllegalArgumentException("fluid");
         } else {
            this.grid = grid;
            this.fluid = fluid;
            this.drilling = drilling;
            this.spilling = spilling;
            this.redstoned = redstoned;
            this.spilledFluid = spilledFluid == null ? null : DerrickStateCodec.normalizeFluid(spilledFluid);
         }
      }

      public DerrickGrid getGrid() {
         return this.grid;
      }

      public DerrickFluidState getFluid() {
         return this.fluid;
      }

      public boolean isDrilling() {
         return this.drilling;
      }

      public boolean isSpilling() {
         return this.spilling;
      }

      public boolean isRedstoned() {
         return this.redstoned;
      }

      public String getSpilledFluid() {
         return this.spilledFluid;
      }
   }

   public static final class UnsupportedVersionException extends IllegalArgumentException {
      private final int found;
      private final int supported;

      UnsupportedVersionException(int found, int supported) {
         super("Unsupported Derrick state schema " + found + "; supported=" + supported);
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
