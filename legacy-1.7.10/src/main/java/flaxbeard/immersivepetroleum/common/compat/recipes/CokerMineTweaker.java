package flaxbeard.immersivepetroleum.common.compat.recipes;

import flaxbeard.immersivepetroleum.common.machine.coker.CokerItems;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerRecipeSpec;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerRecipes;
import minetweaker.IUndoableAction;
import minetweaker.MineTweakerAPI;
import minetweaker.api.item.IItemStack;
import minetweaker.api.liquid.ILiquidStack;
import minetweaker.api.minecraft.MineTweakerMC;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import stanhebben.zenscript.annotations.ZenClass;
import stanhebben.zenscript.annotations.ZenMethod;

@ZenClass("mods.immersivepetroleum.Coker")
public final class CokerMineTweaker {
   private CokerMineTweaker() {
   }

   @ZenMethod
   public static void addRecipe(String id, IItemStack input, ILiquidStack wash, IItemStack output, ILiquidStack residue, int energy, int ticks) {
      try {
         ItemStack in = item(input);
         ItemStack out = item(output);
         FluidStack washing = fluid(wash);
         FluidStack residual = fluid(residue);
         CokerRecipeSpec recipe = new CokerRecipeSpec(
            id,
            CokerItems.identity(in),
            in.getItemDamage(),
            in.stackSize,
            CokerItems.identity(out),
            out.getItemDamage(),
            out.stackSize,
            washing.getFluid().getName(),
            washing.amount,
            residual.getFluid().getName(),
            residual.amount,
            flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleEnergy(flaxbeard.immersivepetroleum.common.PetroleumConfig.cokerEnergyModifier, energy, flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.cokerTimeModifier, ticks)),
            flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.cokerTimeModifier, ticks)
         );
         MineTweakerAPI.apply(new CokerMineTweaker.Action(recipe, id, false));
      } catch (RuntimeException var12) {
         MineTweakerAPI.logError("Immersive Petroleum Coker recipe rejected: " + var12.getMessage());
      }
   }

   @ZenMethod
   public static void removeRecipe(String id) {
      MineTweakerAPI.apply(new CokerMineTweaker.Action(null, id, true));
   }

   private static ItemStack item(IItemStack value) {
      ItemStack stack = value == null ? null : MineTweakerMC.getItemStack(value);
      String id = CokerItems.identity(stack);
      if (id == null) {
         throw new IllegalArgumentException("exact untagged item with concrete metadata required");
      } else {
         return CokerItems.stack(id, stack.getItemDamage(), stack.stackSize);
      }
   }

   private static FluidStack fluid(ILiquidStack value) {
      FluidStack fluid = value == null ? null : MineTweakerMC.getLiquidStack(value);
      if (fluid != null
         && fluid.amount >= 1
         && fluid.tag == null
         && fluid.getFluid() != null
         && FluidRegistry.getFluid(fluid.getFluid().getName()) == fluid.getFluid()) {
         return fluid.copy();
      } else {
         throw new IllegalArgumentException("registered untagged fluid required");
      }
   }

   private static final class Action implements IUndoableAction {
      final CokerRecipeSpec recipe;
      final String id;
      final boolean remove;
      boolean changed;
      CokerRecipeSpec previous;
      CokerRecipeSpec applied;

      Action(CokerRecipeSpec recipe, String id, boolean remove) {
         this.recipe = recipe;
         this.id = id;
         this.remove = remove;
      }

      public void apply() {
         CokerRecipes book = PetroleumRecipeCompatibility.coker();
         synchronized (book) {
            this.changed = false;
            this.previous = this.applied = null;

            try {
               if (this.remove) {
                  this.previous = book.get(this.id);
               }

               this.changed = this.remove ? book.deactivate(this.id) : book.activate(this.recipe);
               if (this.changed && !this.remove) {
                  this.applied = book.get(this.id);
               }
            } catch (RuntimeException var5) {
               MineTweakerAPI.logError("Immersive Petroleum Coker action failed: " + var5.getMessage());
            }
         }
      }

      public boolean canUndo() {
         return true;
      }

      public void undo() {
         CokerRecipes book = PetroleumRecipeCompatibility.coker();
         synchronized (book) {
            if (this.changed) {
               if (!this.remove && book.get(this.id) != this.applied) {
                  throw new IllegalStateException("Coker recipe changed outside undo order: " + this.id);
               } else {
                  if (this.remove) {
                     book.activate(this.previous);
                  } else {
                     book.deactivate(this.id);
                  }

                  this.changed = false;
                  this.previous = this.applied = null;
               }
            }
         }
      }

      public String describe() {
         return (this.remove ? "Removing" : "Adding") + " Coker recipe " + this.id;
      }

      public String describeUndo() {
         return "Undo " + this.describe();
      }

      public Object getOverrideKey() {
         return null;
      }
   }
}
