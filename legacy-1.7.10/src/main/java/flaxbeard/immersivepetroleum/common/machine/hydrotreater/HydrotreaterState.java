package flaxbeard.immersivepetroleum.common.machine.hydrotreater;

import net.minecraft.nbt.NBTTagCompound;

public final class HydrotreaterState {
   public static final int TANK_CAPACITY = 12000;
   public static final int ENERGY_CAPACITY = 8000;
   public static final int SCHEMA = 2;
   private final String[] fluids = new String[3];
   private final int[] amounts = new int[3];
   private int energy;
   private int progress;
   private int pendingCount;
   private String recipeId;
   private String pendingItem;
   private HydrotreaterRecipe definition;
   private HydrotreaterRecipe pendingDefinition;

   public String fluid(int tank) {
      requireTank(tank);
      return this.fluids[tank];
   }

   public int amount(int tank) {
      requireTank(tank);
      return this.amounts[tank];
   }

   public int energy() {
      return this.energy;
   }

   public int progress() {
      return this.progress;
   }

   public String recipeId() {
      return this.recipeId;
   }

   public String pendingItem() {
      return this.pendingItem;
   }

   public HydrotreaterRecipe currentRecipe(HydrotreaterRecipes book) {
      return this.definition != null ? this.definition : book.get(this.recipeId);
   }

   public int pendingCount() {
      return this.pendingCount;
   }

   public int receiveEnergy(int offered, boolean simulate) {
      if (offered <= 0) {
         return 0;
      } else {
         int accepted = Math.min(offered, 8000 - this.energy);
         if (!simulate) {
            this.energy += accepted;
         }

         return accepted;
      }
   }

   public int fillInput(int tank, String fluid, int offered, boolean simulate, HydrotreaterRecipes book) {
      if (tank >= 0 && tank <= 1 && offered > 0 && fluid != null && book.accepts(tank, fluid) && (this.amounts[tank] <= 0 || fluid.equals(this.fluids[tank]))) {
         int accepted = Math.min(offered, 12000 - this.amounts[tank]);
         if (!simulate && accepted > 0) {
            this.fluids[tank] = fluid;
            this.amounts[tank] = this.amounts[tank] + accepted;
         }

         return accepted;
      } else {
         return 0;
      }
   }

   public int drainOutput(int requested, boolean simulate) {
      int drained = Math.min(Math.max(0, requested), this.amounts[2]);
      if (!simulate) {
         this.subtract(2, drained);
      }

      return drained;
   }

   public void restoreOutput(String fluid, int reserved) {
      HydrotreaterRecipe.requireFluid(fluid);
      if (reserved >= 0 && reserved <= 12000 - this.amounts[2] && (this.amounts[2] <= 0 || fluid.equals(this.fluids[2]))) {
         if (reserved > 0) {
            this.fluids[2] = fluid;
            this.amounts[2] = this.amounts[2] + reserved;
         }
      } else {
         throw new IllegalArgumentException("output rollback");
      }
   }

   public void consumePending(int delivered) {
      if (delivered >= 0 && delivered <= this.pendingCount) {
         this.pendingCount -= delivered;
         if (this.pendingCount == 0) {
            this.pendingItem = null;
         }
      } else {
         throw new IllegalArgumentException("pending delivery");
      }
   }

   public void restorePending(String item, int reserved) {
      if (item != null && reserved >= 0 && reserved <= 64 - this.pendingCount && (this.pendingCount <= 0 || item.equals(this.pendingItem))) {
         if (reserved != 0) {
            if (this.pendingDefinition != null && item.equals(this.pendingDefinition.item)) {
               this.pendingItem = item;
               this.pendingCount += reserved;
            } else {
               throw new IllegalArgumentException("pending rollback requires a matching paid recipe contract");
            }
         }
      } else {
         throw new IllegalArgumentException("pending rollback");
      }
   }

   public HydrotreaterState.Status tick(boolean enabled, HydrotreaterRecipes book) {
      if (!enabled && this.recipeId == null) {
         return HydrotreaterState.Status.DISABLED;
      } else {
         HydrotreaterRecipe recipe = this.recipeId == null ? book.find(this.fluids[0]) : this.currentRecipe(book);
         if (recipe == null) {
            if (this.recipeId != null) {
               throw new IllegalStateException("persisted recipe removed: " + this.recipeId);
            } else {
               return HydrotreaterState.Status.NO_RECIPE;
            }
         } else if (recipe.primary.equals(this.fluids[0])
            && this.amounts[0] >= recipe.primaryAmount
            && (recipe.secondary == null || recipe.secondary.equals(this.fluids[1]) && this.amounts[1] >= recipe.secondaryAmount)) {
            if (this.energy < recipe.energyPerTick()) {
               return HydrotreaterState.Status.NO_ENERGY;
            } else {
               this.recipeId = recipe.id;
               this.definition = recipe;
               if ((this.amounts[2] <= 0 || recipe.output.equals(this.fluids[2]))
                  && recipe.outputAmount <= 12000 - this.amounts[2]
                  && (recipe.itemCount <= 0 || (this.pendingCount <= 0 || recipe.item.equals(this.pendingItem)) && recipe.itemCount <= 64 - this.pendingCount)) {
                  this.energy = this.energy - recipe.energyPerTick();
                  this.progress++;
                  if (this.progress < recipe.ticks) {
                     return HydrotreaterState.Status.ACTIVE;
                  } else {
                     this.subtract(0, recipe.primaryAmount);
                     this.subtract(1, recipe.secondaryAmount);
                     this.fluids[2] = recipe.output;
                     this.amounts[2] = this.amounts[2] + recipe.outputAmount;
                     if (recipe.itemCount > 0) {
                        this.pendingItem = recipe.item;
                        this.pendingCount = this.pendingCount + recipe.itemCount;
                        this.pendingDefinition = recipe;
                     }

                     this.recipeId = null;
                     this.definition = null;
                     this.progress = 0;
                     return HydrotreaterState.Status.COMPLETED;
                  }
               } else {
                  return HydrotreaterState.Status.OUTPUT_BLOCKED;
               }
            }
         } else {
            return HydrotreaterState.Status.NO_INPUT;
         }
      }
   }

   private void subtract(int tank, int amount) {
      this.amounts[tank] = this.amounts[tank] - amount;
      if (this.amounts[tank] == 0) {
         this.fluids[tank] = null;
      }
   }

   private static void requireTank(int tank) {
      if (tank < 0 || tank >= 3) {
         throw new IllegalArgumentException("tank");
      }
   }

   public NBTTagCompound write() {
      NBTTagCompound out = new NBTTagCompound();
      out.setInteger("schema", 2);
      out.setInteger("energy", this.energy);

      for (int i = 0; i < 3; i++) {
         NBTTagCompound tank = new NBTTagCompound();
         tank.setInteger("amount", this.amounts[i]);
         if (this.fluids[i] != null) {
            tank.setString("fluid", this.fluids[i]);
         }

         out.setTag("tank" + i, tank);
      }

      out.setInteger("progress", this.progress);
      if (this.recipeId != null) {
         out.setString("recipe", this.recipeId);
      }

      if (this.definition != null) {
         out.setTag("recipeContract", HydrotreaterRecipeCodec.write(this.definition));
      }

      out.setInteger("pendingCount", this.pendingCount);
      if (this.pendingItem != null) {
         out.setString("pendingItem", this.pendingItem);
      }

      if (this.pendingCount > 0 && this.pendingDefinition != null) {
         out.setTag("pendingContract", HydrotreaterRecipeCodec.write(this.pendingDefinition));
      }

      return out;
   }

   public static HydrotreaterState read(NBTTagCompound tag, HydrotreaterRecipes book) {
      if (tag != null && book != null) {
         int schema = exactInt(tag, "schema", 1, 2);
         keys(tag, "schema", "energy", "tank0", "tank1", "tank2", "progress", "recipe", "recipeContract", "pendingCount", "pendingItem", "pendingContract");
         if (schema != 1 || !tag.hasKey("recipeContract") && !tag.hasKey("pendingContract")) {
            HydrotreaterState result = new HydrotreaterState();
            result.energy = exactInt(tag, "energy", 0, 8000);

            for (int i = 0; i < 3; i++) {
               if (!tag.hasKey("tank" + i, 10)) {
                  throw new IllegalArgumentException("missing tank" + i);
               }

               NBTTagCompound tank = tag.getCompoundTag("tank" + i);
               keys(tank, "amount", "fluid");
               result.amounts[i] = exactInt(tank, "amount", 0, 12000);
               if (result.amounts[i] > 0) {
                  if (!tank.hasKey("fluid", 8)) {
                     throw new IllegalArgumentException("missing fluid");
                  }

                  result.fluids[i] = tank.getString("fluid");
                  HydrotreaterRecipe.requireFluid(result.fluids[i]);
               } else if (tank.hasKey("fluid")) {
                  throw new IllegalArgumentException("empty named tank");
               }
            }

            result.progress = exactInt(tag, "progress", 0, 1200000);
            if (tag.hasKey("recipe")) {
               if (!tag.hasKey("recipe", 8)) {
                  throw new IllegalArgumentException("recipe type");
               }

               result.recipeId = tag.getString("recipe");
               HydrotreaterRecipe recipe;
               if (schema >= 2) {
                  if (!tag.hasKey("recipeContract", 10)) {
                     throw new IllegalArgumentException("missing queued recipe contract");
                  }

                  recipe = HydrotreaterRecipeCodec.read(tag.getCompoundTag("recipeContract"));
                  if (!recipe.id.equals(result.recipeId)) {
                     throw new IllegalArgumentException("queued recipe id mismatch");
                  }
               } else {
                  recipe = book.getLegacy(result.recipeId);
               }

               if (recipe == null || result.progress >= recipe.ticks) {
                  throw new IllegalArgumentException("orphaned process");
               }

               result.definition = recipe;
            } else if (result.progress != 0 || tag.hasKey("recipeContract")) {
               throw new IllegalArgumentException("progress without recipe");
            }

            result.pendingCount = exactInt(tag, "pendingCount", 0, 64);
            if (result.pendingCount > 0) {
               if (!tag.hasKey("pendingItem", 8)) {
                  throw new IllegalArgumentException("missing pending item");
               }

               result.pendingItem = tag.getString("pendingItem");
               boolean recognized = false;
               if (schema >= 2) {
                  if (!tag.hasKey("pendingContract", 10)) {
                     throw new IllegalArgumentException("missing pending item contract");
                  }

                  result.pendingDefinition = HydrotreaterRecipeCodec.read(tag.getCompoundTag("pendingContract"));
                  recognized = result.pendingItem.equals(result.pendingDefinition.item);
               } else {
                  for (HydrotreaterRecipe recipex : book.legacyDefinitions()) {
                     if (result.pendingItem.equals(recipex.item)) {
                        recognized = true;
                        result.pendingDefinition = recipex;
                     }
                  }
               }

               if (!recognized) {
                  throw new IllegalArgumentException("unknown pending item");
               }
            } else if (tag.hasKey("pendingItem") || tag.hasKey("pendingContract")) {
               throw new IllegalArgumentException("empty pending item");
            }

            return result;
         } else {
            throw new IllegalArgumentException("legacy envelope contains a snapshot");
         }
      } else {
         throw new IllegalArgumentException("state and recipes required");
      }
   }

   private static void keys(NBTTagCompound tag, String... allowed) {
      for (Object name : tag.func_150296_c()) {
         boolean found = false;

         for (String expected : allowed) {
            if (expected.equals(name)) {
               found = true;
               break;
            }
         }

         if (!found) {
            throw new IllegalArgumentException("unknown state field " + name);
         }
      }
   }

   private static int exactInt(NBTTagCompound tag, String key, int minimum, int maximum) {
      if (!tag.hasKey(key, 3)) {
         throw new IllegalArgumentException("invalid integer " + key);
      } else {
         int value = tag.getInteger(key);
         if (value >= minimum && value <= maximum) {
            return value;
         } else {
            throw new IllegalArgumentException("out of bounds " + key);
         }
      }
   }

   public static enum Status {
      DISABLED,
      NO_RECIPE,
      NO_INPUT,
      NO_ENERGY,
      OUTPUT_BLOCKED,
      ACTIVE,
      COMPLETED;
   }
}
