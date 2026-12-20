package flaxbeard.immersivepetroleum.common.machine.oiltank;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;

public final class OilTankState {
   public static final int CAPACITY = 1024000;
   public static final int OUTPUT_PER_PORT = 432;
   public static final int MAX_EQUALIZE = 10000;
   private String fluid;
   private NBTTagCompound fluidTag;
   private int amount;
   private int outputMask = 1 << OilTankState.Port.BOTTOM.ordinal() | 1 << OilTankState.Port.B.ordinal() | 1 << OilTankState.Port.C.ordinal();
   private boolean redstoneEnables = true;
   private boolean quarantined;
   private String reason = "";
   private int pendingOutput;
   private String pendingFluid;
   private NBTTagCompound pendingTag;
   private transient boolean dispatching;

   public String getFluid() {
      return this.fluid;
   }

   public NBTTagCompound getFluidTag() {
      return copy(this.fluidTag);
   }

   public int getAmount() {
      return this.amount;
   }

   public int getPendingOutput() {
      return this.pendingOutput;
   }

   public boolean isQuarantined() {
      return this.quarantined;
   }

   public boolean isDispatching() {
      return this.dispatching;
   }

   public String getReason() {
      return this.reason;
   }

   public boolean isOutput(OilTankState.Port port) {
      return port != null && (this.outputMask & 1 << port.ordinal()) != 0;
   }

   public boolean isRedstoneEnabled(boolean signal) {
      return this.redstoneEnables == signal;
   }

   public boolean isRedstoneInverted() {
      return !this.redstoneEnables;
   }

   public void invertRedstone() {
      if (!this.quarantined && !this.dispatching) {
         this.redstoneEnables = !this.redstoneEnables;
      }
   }

   public boolean toggle(OilTankState.Port port) {
      if (port != null && port.isDynamic() && !this.quarantined && !this.dispatching) {
         this.outputMask = this.outputMask ^ 1 << port.ordinal();
         return true;
      } else {
         return false;
      }
   }

   public void quarantine(String detail) {
      this.quarantined = true;
      this.reason = detail == null ? "unspecified" : detail;
   }

   public boolean matches(String name, NBTTagCompound tag) {
      return this.amount == 0 || this.fluid.equals(name) && equal(this.fluidTag, tag);
   }

   public int fill(String name, NBTTagCompound tag, int offered, boolean simulate) {
      if (!this.quarantined && !this.dispatching && offered > 0 && validName(name) && this.matches(name, tag)) {
         int accepted = Math.min(offered, 1024000 - this.amount);
         if (!simulate && accepted > 0) {
            this.fluid = name;
            this.fluidTag = copy(tag);
            this.amount += accepted;
         }

         return accepted;
      } else {
         return 0;
      }
   }

   public int drain(int requested, boolean simulate) {
      if (!this.quarantined && !this.dispatching && requested > 0) {
         int removed = Math.min(this.amount, requested);
         if (!simulate) {
            this.remove(removed);
         }

         return removed;
      } else {
         return 0;
      }
   }

   private void remove(int removed) {
      this.amount -= removed;
      if (this.amount == 0) {
         this.fluid = null;
         this.fluidTag = null;
      }
   }

   public static int equalize(OilTankState first, OilTankState second) {
      if (first != null && second != null && first != second && !first.quarantined && !second.quarantined && !first.dispatching && !second.dispatching) {
         OilTankState src = first.amount >= second.amount ? first : second;
         OilTankState dst = src == first ? second : first;
         int offered = Math.min(10000, (src.amount - dst.amount) / 2);
         if (offered > 0 && dst.matches(src.fluid, src.fluidTag)) {
            int accepted = dst.fill(src.fluid, src.fluidTag, offered, false);
            src.remove(accepted);
            return accepted;
         } else {
            return 0;
         }
      } else {
         return 0;
      }
   }

   public int push(OilTankState.Output output) {
      if (output != null && this.amount != 0 && !this.quarantined && !this.dispatching) {
         this.dispatching = true;

         int var20;
         try {
            int offered = Math.min(this.amount, 432);

            int accepted;
            try {
               accepted = output.fill(this.fluid, copy(this.fluidTag), offered, true);
            } catch (RuntimeException var11) {
               this.quarantine("output simulation threw: " + var11.getClass().getSimpleName());
               return 0;
            }

            if (this.quarantined) {
               return 0;
            }

            if (accepted < 0 || accepted > offered) {
               this.quarantine("invalid output simulation acknowledgement");
               return 0;
            }

            if (accepted == 0) {
               return 0;
            }

            this.pendingFluid = this.fluid;
            this.pendingTag = copy(this.fluidTag);
            this.pendingOutput = accepted;
            this.remove(accepted);

            int delivered;
            try {
               delivered = output.fill(this.pendingFluid, copy(this.pendingTag), accepted, false);
            } catch (RuntimeException var12) {
               this.quarantine("output execute uncertain: " + var12.getClass().getSimpleName());
               return 0;
            }

            if (this.quarantined) {
               return 0;
            }

            if (delivered < 0 || delivered > accepted) {
               this.quarantine("output execute acknowledgement uncertain");
               return 0;
            }

            int rejected = accepted - delivered;
            if (rejected > 0) {
               this.fluid = this.pendingFluid;
               this.fluidTag = copy(this.pendingTag);
               this.amount += rejected;
            }

            this.pendingFluid = null;
            this.pendingTag = null;
            this.pendingOutput = 0;
            var20 = delivered;
         } finally {
            this.dispatching = false;
         }

         return var20;
      } else {
         return 0;
      }
   }

   public int comparator(int layer) {
      if (layer < 0) {
         return (int)(15L * this.amount / 1024000L);
      } else {
         return layer >= 3 ? 0 : (int)Math.max(0L, Math.min(15L, (45L * this.amount - 15L * layer * 1024000L) / 1024000L));
      }
   }

   public NBTTagCompound write() {
      NBTTagCompound tag = new NBTTagCompound();
      tag.setInteger("schema", 1);
      tag.setInteger("amount", this.amount);
      tag.setInteger("outputs", this.outputMask);
      tag.setBoolean("redstoneEnables", this.redstoneEnables);
      tag.setBoolean("quarantined", this.quarantined);
      tag.setString("reason", this.reason);
      tag.setInteger("pending", this.pendingOutput);
      if (this.fluid != null) {
         tag.setString("fluid", this.fluid);
      }

      if (this.fluidTag != null) {
         tag.setTag("fluidTag", this.fluidTag.copy());
      }

      if (this.pendingFluid != null) {
         tag.setString("pendingFluid", this.pendingFluid);
      }

      if (this.pendingTag != null) {
         tag.setTag("pendingTag", this.pendingTag.copy());
      }

      return tag;
   }

   public static OilTankState read(NBTTagCompound tag) {
      require(tag != null && tag.hasKey("schema", 3) && tag.getInteger("schema") == 1, "schema");
      rejectUnexpectedFields(tag);
      require(tag.hasKey("amount", 3) && tag.hasKey("outputs", 3) && tag.hasKey("pending", 3), "integer fields");
      requireBoolean(tag, "redstoneEnables");
      requireBoolean(tag, "quarantined");
      require(tag.hasKey("reason", 8), "reason");
      OilTankState state = new OilTankState();
      state.amount = tag.getInteger("amount");
      state.pendingOutput = tag.getInteger("pending");
      require(state.amount >= 0 && state.amount <= 1024000, "amount range");
      require(state.pendingOutput >= 0 && state.pendingOutput <= 432, "pending range");
      require((long)state.amount + state.pendingOutput <= 1024000L, "reserved capacity");
      state.fluid = readName(tag, "fluid", state.amount > 0);
      state.fluidTag = readTag(tag, "fluidTag", state.amount > 0);
      state.pendingFluid = readName(tag, "pendingFluid", state.pendingOutput > 0);
      state.pendingTag = readTag(tag, "pendingTag", state.pendingOutput > 0);
      require(
         state.amount == 0 || state.pendingOutput == 0 || state.fluid.equals(state.pendingFluid) && equal(state.fluidTag, state.pendingTag),
         "reservation identity"
      );
      state.outputMask = tag.getInteger("outputs");
      require((state.outputMask & -64) == 0 && (state.outputMask & 3) == 2, "fixed ports");
      state.redstoneEnables = tag.getBoolean("redstoneEnables");
      state.quarantined = tag.getBoolean("quarantined");
      state.reason = tag.getString("reason");
      if (state.pendingOutput > 0) {
         state.quarantine("unresolved persisted output reservation");
      }

      return state;
   }

   private static void rejectUnexpectedFields(NBTTagCompound tag) {
      for (Object raw : tag.func_150296_c()) {
         require(raw instanceof String && knownField((String)raw), "unknown field " + raw);
      }
   }

   private static boolean knownField(String key) {
      return "schema".equals(key)
         || "amount".equals(key)
         || "outputs".equals(key)
         || "redstoneEnables".equals(key)
         || "quarantined".equals(key)
         || "reason".equals(key)
         || "pending".equals(key)
         || "fluid".equals(key)
         || "fluidTag".equals(key)
         || "pendingFluid".equals(key)
         || "pendingTag".equals(key);
   }

   private static String readName(NBTTagCompound tag, String key, boolean required) {
      if (!required) {
         require(!tag.hasKey(key), "empty fluid identity");
         return null;
      } else {
         require(tag.hasKey(key, 8) && validName(tag.getString(key)), "fluid identity");
         return tag.getString(key);
      }
   }

   private static NBTTagCompound readTag(NBTTagCompound tag, String key, boolean allowed) {
      if (!tag.hasKey(key)) {
         return null;
      } else {
         require(allowed && tag.hasKey(key, 10), "fluid tag");
         return copy(tag.getCompoundTag(key));
      }
   }

   private static void requireBoolean(NBTTagCompound tag, String key) {
      require(tag.hasKey(key, 1) && (tag.getByte(key) == 0 || tag.getByte(key) == 1), key);
   }

   private static boolean validName(String name) {
      return name != null && name.length() > 0 && name.length() <= 256;
   }

   private static NBTTagCompound copy(NBTTagCompound tag) {
      return tag == null ? null : (NBTTagCompound)tag.copy();
   }

   private static boolean equal(Object first, Object second) {
      return first == null ? second == null : first.equals(second);
   }

   private static void require(boolean condition, String reason) {
      if (!condition) {
         throw new IllegalArgumentException("Oil Tank " + reason);
      }
   }

   public interface Output {
      int fill(String var1, NBTTagCompound var2, int var3, boolean var4);
   }

   public static enum Port {
      TOP(2, 2, 3),
      BOTTOM(2, 0, 3),
      A(0, 1, 2),
      B(4, 1, 2),
      C(0, 1, 4),
      D(4, 1, 4);

      public final OilTankStructure.LocalPos pos;

      private Port(int x, int y, int z) {
         this.pos = new OilTankStructure.LocalPos(x, y, z);
      }

      public boolean isDynamic() {
         return this.ordinal() >= 2;
      }

      public ForgeDirection direction(ForgeDirection front, boolean mirrored) {
         if (this == TOP) {
            return ForgeDirection.UP;
         } else if (this == BOTTOM) {
            return ForgeDirection.DOWN;
         } else {
            ForgeDirection left = OilTankStructure.relativeLeft(front, mirrored);
            return this != B && this != D ? left.getOpposite() : left;
         }
      }

      public static OilTankState.Port at(OilTankStructure.LocalPos at) {
         for (OilTankState.Port p : values()) {
            if (p.pos.equals(at)) {
               return p;
            }
         }

         return null;
      }
   }
}
