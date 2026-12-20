package flaxbeard.immersivepetroleum.common.gasgenerator;

import net.minecraft.nbt.NBTTagCompound;

public final class GasGeneratorState {
   public static final int TANK_CAPACITY = 8000;
   private final int capacity;
   private String fluid;
   private NBTTagCompound fluidTag;
   private int amount;
   private int energy;
   private int remainingTicks;
   private int flux;
   private int pending;
   private boolean active;
   private boolean quarantined;
   private boolean dispatching;
   private String reason = "";

   public GasGeneratorState(int capacity) {
      if (capacity < 1) {
         throw new IllegalArgumentException("capacity");
      } else {
         this.capacity = capacity;
      }
   }

   public int getCapacity() {
      return this.capacity;
   }

   public int getEnergy() {
      return this.energy;
   }

   public int getAmount() {
      return this.amount;
   }

   public String getFluid() {
      return this.fluid;
   }

   public NBTTagCompound getFluidTag() {
      return copy(this.fluidTag);
   }

   public int getRemainingTicks() {
      return this.remainingTicks;
   }

   public int getFlux() {
      return this.flux;
   }

   public int getPending() {
      return this.pending;
   }

   public boolean isActive() {
      return this.active;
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

   public void quarantine(String reason) {
      this.quarantined = true;
      this.active = false;
      this.reason = reason == null ? "unspecified" : reason.substring(0, Math.min(256, reason.length()));
   }

   public boolean matches(String name, NBTTagCompound tag) {
      return this.amount == 0 || this.fluid.equals(name) && equal(this.fluidTag, tag);
   }

   public int fill(String name, NBTTagCompound tag, int offered, boolean simulate) {
      if (!this.quarantined && !this.dispatching && offered > 0 && name != null && name.length() <= 128 && !name.isEmpty() && this.matches(name, tag)) {
         int accepted = Math.min(offered, 8000 - this.amount);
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
         int taken = Math.min(this.amount, requested);
         if (!simulate) {
            this.amount -= taken;
            if (this.amount == 0) {
               this.fluid = null;
               this.fluidTag = null;
            }
         }

         return taken;
      } else {
         return 0;
      }
   }

   public boolean tick(boolean enabled, boolean redstone, int fuelUse, int generatedFlux) {
      int beforeEnergy = this.energy;
      int beforeAmount = this.amount;
      int beforeTicks = this.remainingTicks;
      boolean beforeActive = this.active;
      this.active = false;
      if (enabled && !redstone && !this.quarantined && !this.dispatching) {
         if (this.remainingTicks == 0 && fuelUse > 0 && this.amount >= fuelUse && generatedFlux > 0 && generatedFlux <= this.capacity) {
            this.drain(fuelUse, false);
            this.remainingTicks = 20;
            this.flux = generatedFlux;
         }

         if (this.remainingTicks > 0 && this.capacity - this.energy >= this.flux) {
            this.energy = this.energy + this.flux;
            this.remainingTicks--;
            this.active = true;
            if (this.remainingTicks == 0) {
               this.flux = 0;
            }
         }

         return beforeEnergy != this.energy || beforeAmount != this.amount || beforeTicks != this.remainingTicks || beforeActive != this.active;
      } else {
         return beforeActive;
      }
   }

   public int receive(int offered, boolean simulate) {
      if (!this.quarantined && !this.dispatching && offered > 0) {
         int accepted = Math.min(offered, this.capacity - this.energy);
         if (!simulate) {
            this.energy += accepted;
         }

         return accepted;
      } else {
         return 0;
      }
   }

   public int extract(int requested, boolean simulate) {
      if (!this.quarantined && !this.dispatching && requested > 0) {
         int taken = Math.min(this.energy, requested);
         if (!simulate) {
            this.energy -= taken;
         }

         return taken;
      } else {
         return 0;
      }
   }

   public int push(int limit, GasGeneratorState.Output output, Runnable checkpoint) {
      if (!this.quarantined && !this.dispatching && limit > 0 && this.energy > 0) {
         this.dispatching = true;

         byte var7;
         try {
            int offered = Math.min(limit, this.energy);
            int admission = output.accept(offered, true);
            if (this.quarantined) {
               return 0;
            }

            if (admission < 0 || admission > offered) {
               this.quarantine("energy simulation acknowledgement");
               return 0;
            }

            if (admission == 0) {
               return 0;
            }

            this.energy -= admission;
            this.pending = admission;
            checkpoint.run();
            int accepted = output.accept(admission, false);
            if (this.quarantined) {
               return 0;
            }

            if (accepted >= 0 && accepted <= admission) {
               this.energy += admission - accepted;
               this.pending = 0;
               checkpoint.run();
               return accepted;
            }

            this.quarantine("energy execute acknowledgement uncertain");
            var7 = 0;
         } catch (RuntimeException var11) {
            this.quarantine(this.pending > 0 ? "energy publication uncertain" : "energy simulation failed");
            checkpoint.run();
            return 0;
         } finally {
            this.dispatching = false;
         }

         return var7;
      } else {
         return 0;
      }
   }

   public NBTTagCompound write() {
      NBTTagCompound tag = new NBTTagCompound();
      tag.setInteger("schema", 1);
      tag.setInteger("amount", this.amount);
      tag.setInteger("energy", this.energy);
      tag.setInteger("ticks", this.remainingTicks);
      tag.setInteger("flux", this.flux);
      tag.setInteger("pending", this.pending);
      tag.setBoolean("quarantined", this.quarantined);
      tag.setString("reason", this.reason);
      if (this.fluid != null) {
         tag.setString("fluid", this.fluid);
      }

      if (this.fluidTag != null) {
         tag.setTag("fluidTag", this.fluidTag.copy());
      }

      return tag;
   }

   public static GasGeneratorState read(NBTTagCompound tag, int capacity) {
      strictKeys(tag, "schema", "amount", "energy", "ticks", "flux", "pending", "quarantined", "reason", "fluid", "fluidTag");

      for (String key : new String[]{"schema", "amount", "energy", "ticks", "flux", "pending"}) {
         require(tag.hasKey(key, 3), key);
      }

      require(tag.getInteger("schema") == 1, "schema");
      strictBoolean(tag, "quarantined");
      require(tag.hasKey("reason", 8) && tag.getString("reason").length() <= 256, "reason");
      GasGeneratorState result = new GasGeneratorState(capacity);
      result.amount = tag.getInteger("amount");
      result.energy = tag.getInteger("energy");
      result.remainingTicks = tag.getInteger("ticks");
      result.flux = tag.getInteger("flux");
      result.pending = tag.getInteger("pending");
      require(result.amount >= 0 && result.amount <= 8000 && result.energy >= 0 && result.energy <= capacity, "storage range");
      require(result.remainingTicks >= 0 && result.remainingTicks <= 20 && result.flux >= 0 && result.flux <= capacity, "batch range");
      require(result.remainingTicks == 0 == (result.flux == 0), "batch identity");
      require(result.pending >= 0 && (long)result.energy + result.pending <= capacity, "reservation range");
      if (result.amount > 0) {
         require(tag.hasKey("fluid", 8) && !tag.getString("fluid").isEmpty() && tag.getString("fluid").length() <= 128, "fluid");
         result.fluid = tag.getString("fluid");
         if (tag.hasKey("fluidTag")) {
            require(tag.hasKey("fluidTag", 10), "fluidTag");
            result.fluidTag = copy(tag.getCompoundTag("fluidTag"));
         }
      } else {
         require(!tag.hasKey("fluid") && !tag.hasKey("fluidTag"), "empty fluid");
      }

      result.quarantined = tag.getBoolean("quarantined");
      result.reason = tag.getString("reason");
      if (result.pending > 0) {
         result.quarantine("unresolved saved energy reservation");
      }

      return result;
   }

   public static void strictBoolean(NBTTagCompound tag, String key) {
      require(tag.hasKey(key, 1) && (tag.getByte(key) == 0 || tag.getByte(key) == 1), key);
   }

   public static void strictKeys(NBTTagCompound tag, String... allowed) {
      require(tag != null, "state");

      for (Object raw : tag.func_150296_c()) {
         String key = (String)raw;
         boolean known = false;

         for (String expected : allowed) {
            if (expected.equals(key)) {
               known = true;
               break;
            }
         }

         require(known, "unknown field " + key);
      }
   }

   private static void require(boolean valid, String why) {
      if (!valid) {
         throw new IllegalArgumentException("Gas Generator " + why);
      }
   }

   private static NBTTagCompound copy(NBTTagCompound tag) {
      return tag == null ? null : (NBTTagCompound)tag.copy();
   }

   private static boolean equal(Object a, Object b) {
      return a == null ? b == null : a.equals(b);
   }

   public interface Output {
      int accept(int var1, boolean var2);
   }
}
