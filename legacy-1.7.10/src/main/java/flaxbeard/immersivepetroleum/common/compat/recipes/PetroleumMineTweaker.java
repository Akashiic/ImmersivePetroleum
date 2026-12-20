package flaxbeard.immersivepetroleum.common.compat.recipes;

import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecipeSpec;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterRecipe;
import java.util.ArrayList;
import java.util.List;
import minetweaker.IUndoableAction;
import minetweaker.MineTweakerAPI;
import minetweaker.api.item.IItemStack;
import minetweaker.api.liquid.ILiquidStack;
import minetweaker.api.minecraft.MineTweakerMC;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

public final class PetroleumMineTweaker {
   private PetroleumMineTweaker() {
   }

   public static void register() {
      MineTweakerAPI.registerClass(PetroleumMineTweaker.Distillation.class);
      MineTweakerAPI.registerClass(PetroleumMineTweaker.Hydrotreater.class);
      MineTweakerAPI.registerClass(CokerMineTweaker.class);
   }

   private static FluidStack fluid(ILiquidStack value) {
      FluidStack fluid = value == null ? null : MineTweakerMC.getLiquidStack(value);
      if (fluid != null
         && fluid.getFluid() != null
         && fluid.amount > 0
         && fluid.tag == null
         && FluidRegistry.getFluid(fluid.getFluid().getName()) == fluid.getFluid()) {
         return fluid.copy();
      } else {
         throw new IllegalArgumentException("missing, tagged or invalid fluid");
      }
   }

   private static ItemStack item(IItemStack value) {
      ItemStack stack = value == null ? null : MineTweakerMC.getItemStack(value);
      if (stack != null
         && stack.getItem() != null
         && stack.stackSize >= 1
         && stack.stackSize <= stack.getMaxStackSize()
         && stack.getItemDamage() == 0
         && !stack.hasTagCompound()) {
         return stack.copy();
      } else {
         throw new IllegalArgumentException("this machine contract requires a plain metadata-zero output item within stack size");
      }
   }

   private static String itemId(ItemStack item) {
      Object name = Item.itemRegistry.getNameForObject(item.getItem());
      if (name != null && name.toString().matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
         return name.toString();
      } else {
         throw new IllegalArgumentException("item registry id not representable by this machine contract");
      }
   }

   private static final class Action implements IUndoableAction {
      final Object recipe;
      final String id;
      final boolean hydro;
      final boolean remove;
      boolean changed;
      Object removedDefinition;
      Object appliedDefinition;

      Action(Object recipe, boolean hydro) {
         this.recipe = recipe;
         this.hydro = hydro;
         this.remove = false;
         this.id = hydro ? ((HydrotreaterRecipe)recipe).id : ((DistillationRecipeSpec)recipe).getRecipeId();
      }

      Action(String id, boolean hydro) {
         this.recipe = null;
         this.id = id;
         this.hydro = hydro;
         this.remove = true;
      }

      public void apply() {
         Object lock = this.hydro ? PetroleumRecipeCompatibility.hydrotreater() : PetroleumRecipeCompatibility.distillation();
         synchronized (lock) {
            this.changed = false;
            this.removedDefinition = null;
            this.appliedDefinition = null;

            try {
               if (this.remove) {
                  this.removedDefinition = this.hydro
                     ? PetroleumRecipeCompatibility.hydrotreater().get(this.id)
                     : PetroleumRecipeCompatibility.distillation().getById(this.id);
               }

               if (this.hydro) {
                  this.changed = this.remove
                     ? PetroleumRecipeCompatibility.hydrotreater().deactivate(this.id)
                     : PetroleumRecipeCompatibility.hydrotreater().activate((HydrotreaterRecipe)this.recipe);
               } else {
                  this.changed = this.remove
                     ? PetroleumRecipeCompatibility.distillation().deactivate(this.id)
                     : PetroleumRecipeCompatibility.distillation().activate((DistillationRecipeSpec)this.recipe);
               }

               if (this.changed && !this.remove) {
                  this.appliedDefinition = this.hydro
                     ? PetroleumRecipeCompatibility.hydrotreater().get(this.id)
                     : PetroleumRecipeCompatibility.distillation().getById(this.id);
               }
            } catch (RuntimeException var5) {
               MineTweakerAPI.logError("Immersive Petroleum recipe action failed: " + var5.getMessage());
            }
         }
      }

      public boolean canUndo() {
         return true;
      }

      public void undo() {
         Object lock = this.hydro ? PetroleumRecipeCompatibility.hydrotreater() : PetroleumRecipeCompatibility.distillation();
         synchronized (lock) {
            if (this.changed) {
               Object current = this.hydro
                  ? PetroleumRecipeCompatibility.hydrotreater().get(this.id)
                  : PetroleumRecipeCompatibility.distillation().getById(this.id);
               if (!this.remove && current != this.appliedDefinition) {
                  throw new IllegalStateException("recipe changed outside undo order: " + this.id);
               } else {
                  if (this.hydro) {
                     if (this.remove) {
                        PetroleumRecipeCompatibility.hydrotreater().activate((HydrotreaterRecipe)this.removedDefinition);
                     } else {
                        PetroleumRecipeCompatibility.hydrotreater().deactivate(this.id);
                     }
                  } else if (this.remove) {
                     PetroleumRecipeCompatibility.distillation().activate((DistillationRecipeSpec)this.removedDefinition);
                  } else {
                     PetroleumRecipeCompatibility.distillation().deactivate(this.id);
                  }

                  this.changed = false;
                  this.removedDefinition = null;
                  this.appliedDefinition = null;
               }
            }
         }
      }

      public String describe() {
         return (this.remove ? "Removing " : "Adding ") + "Immersive Petroleum " + (this.hydro ? "Hydrotreater " : "Distillation ") + this.id;
      }

      public String describeUndo() {
         return "Undo " + this.describe();
      }

      public Object getOverrideKey() {
         return null;
      }
   }

   @ZenClass("mods.immersivepetroleum.Distillation")
   public static final class Distillation {
      @ZenMethod
      public static void addRecipe(String id, ILiquidStack[] inputs, ILiquidStack[] outputs, IItemStack[] items, double[] chances, int energy, int ticks) {
         try {
            if (inputs == null
               || inputs.length == 0
               || outputs == null
               || outputs.length == 0
               || items == null
               || chances == null
               || items.length != chances.length) {
               throw new IllegalArgumentException("recipe arrays");
            }

            List<String> accepted = new ArrayList<>();
            List<DistillationRecipeSpec.FluidOutput> fluidOut = new ArrayList<>();
            List<DistillationRecipeSpec.Byproduct> itemOut = new ArrayList<>();
            int amount = 0;

            for (ILiquidStack input : inputs) {
               FluidStack f = PetroleumMineTweaker.fluid(input);
               if (amount != 0 && amount != f.amount) {
                  throw new IllegalArgumentException("alternative inputs must have the same amount");
               }

               amount = f.amount;
               accepted.add(f.getFluid().getName());
            }

            long sum = 0L;

            for (ILiquidStack output : outputs) {
               FluidStack f = PetroleumMineTweaker.fluid(output);
               sum += f.amount;
               fluidOut.add(new DistillationRecipeSpec.FluidOutput(f.getFluid().getName(), f.amount));
            }

            if (amount > 24000 || sum > 24000L || ticks <= 0 || energy < ticks || energy / ticks > 16000) {
               throw new IllegalArgumentException("recipe exceeds machine tank/energy bounds");
            }

            for (int i = 0; i < items.length; i++) {
               ItemStack stack = PetroleumMineTweaker.item(items[i]);
               itemOut.add(new DistillationRecipeSpec.Byproduct(PetroleumMineTweaker.itemId(stack), stack.stackSize, chances[i]));
            }

            MineTweakerAPI.apply(new PetroleumMineTweaker.Action(new DistillationRecipeSpec(id, accepted, amount, fluidOut, itemOut, flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleEnergy(flaxbeard.immersivepetroleum.common.PetroleumConfig.distillationEnergyModifier, energy, flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.distillationTimeModifier, ticks)), flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.distillationTimeModifier, ticks)), false));
         } catch (RuntimeException var18) {
            MineTweakerAPI.logError("Immersive Petroleum distillation recipe rejected: " + var18.getMessage());
         }
      }

      @ZenMethod
      public static void removeRecipe(String id) {
         MineTweakerAPI.apply(new PetroleumMineTweaker.Action(id, false));
      }
   }

   @ZenClass("mods.immersivepetroleum.Hydrotreater")
   public static final class Hydrotreater {
      @ZenMethod
      public static void addRecipe(String id, ILiquidStack primary, ILiquidStack secondary, ILiquidStack output, IItemStack item, int energy, int ticks) {
         try {
            FluidStack a = PetroleumMineTweaker.fluid(primary);
            FluidStack b = secondary == null ? null : PetroleumMineTweaker.fluid(secondary);
            FluidStack o = PetroleumMineTweaker.fluid(output);
            ItemStack product = item == null ? null : PetroleumMineTweaker.item(item);
            HydrotreaterRecipe recipe = new HydrotreaterRecipe(
               id,
               a.getFluid().getName(),
               a.amount,
               b == null ? null : b.getFluid().getName(),
               b == null ? 0 : b.amount,
               o.getFluid().getName(),
               o.amount,
               product == null ? null : PetroleumMineTweaker.itemId(product),
               product == null ? 0 : product.stackSize,
               flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleEnergy(flaxbeard.immersivepetroleum.common.PetroleumConfig.hydrotreaterEnergyModifier, energy, flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.hydrotreaterTimeModifier, ticks)),
               flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.hydrotreaterTimeModifier, ticks)
            );
            MineTweakerAPI.apply(new PetroleumMineTweaker.Action(recipe, true));
         } catch (RuntimeException var12) {
            MineTweakerAPI.logError("Immersive Petroleum hydrotreater recipe rejected: " + var12.getMessage());
         }
      }

      @ZenMethod
      public static void removeRecipe(String id) {
         MineTweakerAPI.apply(new PetroleumMineTweaker.Action(id, true));
      }
   }
}
