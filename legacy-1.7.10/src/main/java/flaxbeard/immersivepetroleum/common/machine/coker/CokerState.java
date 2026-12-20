package flaxbeard.immersivepetroleum.common.machine.coker;

import net.minecraft.nbt.NBTTagCompound;

public final class CokerState {
   public static final int ENERGY_CAPACITY = 24000;
   public static final int BUFFER_CAPACITY = 16000;
   public static final int CHAMBER_CAPACITY = 64;
   public static final int CHAMBER_FLUID_CAPACITY = 8000;
   private static final CokerRecipeSpec LEGACY = CokerRecipeSpec.modernDefault();
   public final CokerState.Chamber[] chambers = new CokerState.Chamber[]{new CokerState.Chamber(), new CokerState.Chamber()};
   public int energy;
   public int water;
   public int residue;
   String inputFluid = "water";
   String outputFluid = "diesel_sulfur";
   public int pendingItemChamber = -1;
   public int pendingItems;
   public int pendingFluid;
   public boolean quarantined;
   public String reason = "";
   private boolean ticking;
   private long revision;

   public long getRevision() {
      return this.revision;
   }

   public void changed() {
      this.revision++;
   }

   public void quarantine(String detail) {
      this.quarantined = true;
      this.reason = detail == null ? "unknown" : detail;
      this.changed();
   }

   public int feed(int availableItems) {
      return this.feed(LEGACY, availableItems);
   }

   public int feed(CokerRecipeSpec recipe, int availableItems) {
      if (!this.quarantined
         && !this.ticking
         && recipe != null
         && availableItems >= recipe.inputCount
         && this.water >= recipe.washAmount
         && this.inputFluid.equals(recipe.washFluid)) {
         for (CokerState.Chamber chamber : this.chambers) {
            if (chamber.phase == CokerState.Phase.STANDBY) {
               chamber.recipe = recipe;
               this.changed();
               return 0;
            }

            if (chamber.phase == CokerState.Phase.PROCESSING && recipe.equals(chamber.recipe) && chamber.total() < recipe.capacityUnits) {
               chamber.input++;
               this.changed();
               return recipe.inputCount;
            }
         }

         return 0;
      } else {
         return 0;
      }
   }

   public String inputFluidName() {
      return this.inputFluid;
   }

   public String outputFluidName() {
      return this.outputFluid;
   }

   public boolean canFillInput(String fluid, CokerRecipes recipes) {
      if (!this.quarantined && !this.ticking && fluid != null && recipes != null && (this.water <= 0 || this.inputFluid.equals(fluid))) {
         if (recipes.acceptsWash(fluid)) {
            return true;
         } else {
            for (CokerState.Chamber chamber : this.chambers) {
               if (chamber.recipe != null && chamber.recipe.washFluid.equals(fluid)) {
                  return true;
               }
            }

            return false;
         }
      } else {
         return false;
      }
   }

   public int fillInput(String fluid, int amount, boolean simulate, CokerRecipes recipes) {
      if (amount > 0 && this.canFillInput(fluid, recipes)) {
         int accepted = Math.min(amount, 16000 - this.water);
         if (!simulate && accepted > 0) {
            this.inputFluid = fluid;
            this.water += accepted;
            this.changed();
         }

         return accepted;
      } else {
         return 0;
      }
   }

   public void tick(boolean enabled, CokerState.ItemOutput output) {
      if (enabled && !this.quarantined && !this.ticking) {
         this.ticking = true;

         try {
            for (int i = 0; i < this.chambers.length && !this.quarantined; i++) {
               this.tickChamber(i, output);
            }
         } finally {
            this.ticking = false;
         }
      }
   }

   private void tickChamber(int id, CokerState.ItemOutput outputPort) {
      CokerState.Chamber c = this.chambers[id];
      if (c.recipe != null) {
         CokerRecipeSpec recipe = c.recipe;
         switch (c.phase) {
            case STANDBY:
               c.phase = CokerState.Phase.PROCESSING;
               this.changed();
               break;
            case PROCESSING:
               if (c.input <= 0 || c.fluid > 8000 - recipe.residueAmount || this.energy < recipe.energyPerTick) {
                  return;
               }

               this.energy = this.energy - recipe.energyPerTick;
               if (++c.timer >= recipe.processTicks) {
                  c.timer = 0;
                  c.fluid = c.fluid + recipe.residueAmount;
                  c.input--;
                  c.output++;
                  if (c.input == 0) {
                     c.phase = CokerState.Phase.DRAIN_RESIDUE;
                  }
               }

               this.changed();
               break;
            case DRAIN_RESIDUE:
               if (c.fluid == 0) {
                  c.batchUnits = c.output;
                  c.phase = CokerState.Phase.FLOODING;
                  this.changed();
               } else {
                  if (this.residue > 0 && !this.outputFluid.equals(recipe.residueFluid)) {
                     return;
                  }

                  int moved = Math.min(25, Math.min(c.fluid, 16000 - this.residue));
                  if (moved > 0) {
                     this.outputFluid = recipe.residueFluid;
                     c.fluid -= moved;
                     this.residue += moved;
                     this.changed();
                  }
               }
               break;
            case FLOODING:
               if (++c.timer >= 2) {
                  c.timer = 0;
                  int required = c.batchUnits * recipe.washAmount;
                  if (c.fluid >= required) {
                     c.phase = CokerState.Phase.DUMPING;
                  } else if (this.water >= recipe.washAmount && this.inputFluid.equals(recipe.washFluid)) {
                     this.water = this.water - recipe.washAmount;
                     c.fluid = c.fluid + recipe.washAmount;
                  }
               }

               this.changed();
               break;
            case DUMPING:
               if (++c.timer >= 5) {
                  c.timer = 0;
                  if (c.output > 0 && outputPort != null) {
                     this.pendingItemChamber = id;
                     this.pendingItems = recipe.outputCount;
                     c.output--;
                     this.changed();

                     boolean accepted;
                     try {
                        accepted = outputPort.publish(id, this.pendingItems);
                     } catch (RuntimeException var7) {
                        this.quarantine("item publication uncertain: " + var7.toString());
                        return;
                     }

                     if (this.quarantined) {
                        return;
                     }

                     if (!accepted) {
                        c.output++;
                     }

                     this.pendingItems = 0;
                     this.pendingItemChamber = -1;
                  }
               }

               c.fluid = c.fluid - Math.min(25, c.fluid);
               if (c.output == 0 && c.fluid == 0) {
                  c.recipe = null;
                  c.batchUnits = 0;
                  c.phase = CokerState.Phase.STANDBY;
                  c.timer = 0;
               }

               this.changed();
         }
      }
   }

   public NBTTagCompound write() {
      return CokerStateCodec.write(this);
   }

   public static CokerState read(NBTTagCompound tag) {
      return CokerStateCodec.read(tag);
   }

   public static final class Chamber {
      public CokerState.Phase phase = CokerState.Phase.STANDBY;
      public CokerRecipeSpec recipe;
      public int batchUnits;
      public int input;
      public int output;
      public int timer;
      public int fluid;

      public int total() {
         return this.input + this.output;
      }
   }

   public interface ItemOutput {
      boolean publish(int var1, int var2);
   }

   public static enum Phase {
      STANDBY,
      PROCESSING,
      DRAIN_RESIDUE,
      FLOODING,
      DUMPING;
   }
}
