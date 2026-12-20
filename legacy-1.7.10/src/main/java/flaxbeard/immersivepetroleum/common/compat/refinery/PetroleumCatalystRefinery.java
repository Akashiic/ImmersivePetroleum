package flaxbeard.immersivepetroleum.common.compat.refinery;

import blusunrize.immersiveengineering.api.energy.DieselHandler;
import blusunrize.immersiveengineering.api.energy.DieselHandler.RefineryRecipe;
import blusunrize.immersiveengineering.common.Config;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityRefinery;
import net.minecraft.init.Items;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

public final class PetroleumCatalystRefinery {
   private static final String REDSTONE_ORE = "dustRedstone";
   private static final String CONSTANTAN_PLATE_ORE = "plateConstantan";
   private static RefineryRecipe gasoline;
   private static RefineryRecipe phenol;
   private static RefineryRecipe acetaldehyde;
   private static boolean registered;

   private PetroleumCatalystRefinery() {
   }

   public static synchronized void registerRecipes() {
      if (!registered) {
         Fluid naphtha = requiredFluid("naphtha");
         Fluid benzol = requiredFluid("benzol");
         Fluid gasolineFluid = requiredFluid("gasoline");
         Fluid petroleumGas = requiredFluid("petroleum_gas");
         Fluid creosote = requiredFluid("creosote");
         Fluid acetaldehydeFluid = requiredFluid("acetaldehyde");
         gasoline = registerOrReuse(new FluidStack(naphtha, 15), new FluidStack(benzol, 10), new FluidStack(gasolineFluid, 25));
         phenol = registerOrReuse(new FluidStack(benzol, 5), new FluidStack(petroleumGas, 5), new FluidStack(creosote, 10));
         acetaldehyde = registerOrReuse(new FluidStack(petroleumGas, 15), new FluidStack(petroleumGas, 0), new FluidStack(acetaldehydeFluid, 15));
         registered = true;
      }
   }

   public static RefineryRecipe findRecipe(FluidStack left, FluidStack right, TileEntityRefinery tile) {
      RefineryRecipe[] modern = new RefineryRecipe[]{gasoline, phenol, acetaldehyde};

      for (RefineryRecipe recipe : modern) {
         if (recipe != null && matches(recipe, left, right) && catalystMatches(recipe, tile)) {
            return recipe;
         }
      }

      for (RefineryRecipe recipex : DieselHandler.refineryList) {
         if (!isModernRecipe(recipex) && matchesTwoInputs(recipex, left, right)) {
            return recipex;
         }
      }

      return null;
   }

   public static int energyCost(String configKey, RefineryRecipe recipe) {
      if (recipe == gasoline) {
         return 80;
      } else if (recipe == phenol) {
         return 240;
      } else {
         return recipe == acetaldehyde ? 120 : Config.getInt(configKey);
      }
   }

   public static boolean fluidEqual(FluidStack left, FluidStack right) {
      return left != null && right != null && left.isFluidEqual(right);
   }

   public static Slot createCatalystSlot(TileEntityRefinery tile) {
      if (tile != null && tile.inventory != null && tile.inventory.length >= 7) {
         return new Slot(tile, 6, 73, 26) {
            public boolean isItemValid(ItemStack stack) {
               return stack != null && stack.stackSize > 0;
            }
         };
      } else {
         throw new IllegalStateException("Refinery catalyst inventory was not transformed");
      }
   }

   public static boolean isCatalyst(ItemStack stack) {
      return isRedstoneCatalyst(stack) || hasOre(stack, "plateConstantan");
   }

   public static boolean isCatalystRecipe(RefineryRecipe recipe) {
      return recipe != null && (recipe == phenol || recipe == acetaldehyde);
   }

   static RefineryRecipe gasolineRecipe() {
      return gasoline;
   }

   static RefineryRecipe phenolRecipe() {
      return phenol;
   }

   static RefineryRecipe acetaldehydeRecipe() {
      return acetaldehyde;
   }

   private static boolean catalystMatches(RefineryRecipe recipe, TileEntityRefinery tile) {
      if (recipe == gasoline) {
         return true;
      } else {
         ItemStack stack = catalyst(tile);
         if (recipe == phenol) {
            return isRedstoneCatalyst(stack);
         } else {
            return recipe == acetaldehyde ? hasOre(stack, "plateConstantan") : true;
         }
      }
   }

   private static ItemStack catalyst(TileEntityRefinery tile) {
      if (tile != null && tile.inventory != null && tile.inventory.length > 6) {
         ItemStack stack = tile.inventory[6];
         return stack != null && stack.stackSize > 0 ? stack : null;
      } else {
         return null;
      }
   }

   private static boolean isRedstoneCatalyst(ItemStack stack) {
      return stack != null && stack.stackSize > 0 && (stack.getItem() == Items.redstone || hasOre(stack, "dustRedstone"));
   }

   private static boolean hasOre(ItemStack stack, String wanted) {
      if (stack != null && stack.stackSize > 0) {
         for (int id : OreDictionary.getOreIDs(stack)) {
            if (wanted.equals(OreDictionary.getOreName(id))) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static boolean matches(RefineryRecipe recipe, FluidStack left, FluidStack right) {
      if (recipe == acetaldehyde) {
         int side = singleInputSide(present(left), present(right));
         return side < 0 ? false : fluidEqual(side == 0 ? left : right, recipe.input0);
      } else {
         return matchesTwoInputs(recipe, left, right);
      }
   }

   private static boolean matchesTwoInputs(RefineryRecipe recipe, FluidStack left, FluidStack right) {
      return recipe != null && recipe.input0 != null && recipe.input1 != null && present(left) && present(right)
         ? fluidEqual(left, recipe.input0) && fluidEqual(right, recipe.input1) || fluidEqual(left, recipe.input1) && fluidEqual(right, recipe.input0)
         : false;
   }

   static int singleInputSide(boolean leftPresent, boolean rightPresent) {
      if (leftPresent == rightPresent) {
         return -1;
      } else {
         return leftPresent ? 0 : 1;
      }
   }

   private static boolean present(FluidStack stack) {
      return stack != null && stack.getFluid() != null && stack.amount > 0;
   }

   private static boolean isModernRecipe(RefineryRecipe recipe) {
      return recipe == gasoline || recipe == phenol || recipe == acetaldehyde;
   }

   private static RefineryRecipe registerOrReuse(FluidStack input0, FluidStack input1, FluidStack output) {
      for (RefineryRecipe recipe : DieselHandler.refineryList) {
         if (sameRecipe(recipe, input0, input1, output)) {
            return recipe;
         }
      }

      RefineryRecipe recipex = new RefineryRecipe(input0, input1, output);
      DieselHandler.refineryList.add(recipex);
      return recipex;
   }

   private static boolean sameRecipe(RefineryRecipe recipe, FluidStack input0, FluidStack input1, FluidStack output) {
      return recipe != null && sameStack(recipe.output, output)
         ? sameStack(recipe.input0, input0) && sameStack(recipe.input1, input1) || sameStack(recipe.input0, input1) && sameStack(recipe.input1, input0)
         : false;
   }

   private static boolean sameStack(FluidStack left, FluidStack right) {
      return left != null && right != null ? left.amount == right.amount && left.isFluidEqual(right) : left == right;
   }

   private static Fluid requiredFluid(String name) {
      Fluid fluid = FluidRegistry.getFluid(name);
      if (fluid == null) {
         throw new IllegalStateException("Required Refinery fluid is missing: " + name);
      } else {
         return fluid;
      }
   }
}
