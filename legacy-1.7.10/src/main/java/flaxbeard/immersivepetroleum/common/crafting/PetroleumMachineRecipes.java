package flaxbeard.immersivepetroleum.common.crafting;

import blusunrize.immersiveengineering.api.crafting.MixerRecipe;
import blusunrize.immersiveengineering.api.energy.DieselHandler;
import cpw.mods.fml.common.registry.GameRegistry;
import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import flaxbeard.immersivepetroleum.common.fluids.world.PetroleumWorldFluids;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.ShapedOreRecipe;

/** Recipes for the machines of Immersive Engineering, and for its items */
public final class PetroleumMachineRecipes {
   private static boolean registered;

   private PetroleumMachineRecipes() {
   }

   public static synchronized void registerAll() {
      if (!registered) {
         DieselHandler.addRefineryRecipe(fluid("naphtha", 15), fluid("benzol", 10), fluid("gasoline", 25), null, 80);
         DieselHandler.addRefineryRecipe(fluid("benzol", 5), fluid("petroleum_gas", 5), fluid("creosote", 10), "dustRedstone", 240);
         DieselHandler.addRefineryRecipe(fluid("petroleum_gas", 15), null, fluid("acetaldehyde", 15), "plateConstantan", 120);
         MixerRecipe.addRecipe(fluid("napalm", 500), fluid("gasoline", 500), new Object[]{"dustAluminum", "dustAluminum", "dustAluminum"}, 3200);
         GameRegistry.addRecipe(
            new ShapedOreRecipe(
               IEParts.stack("ersatz_leather", 8), new Object[]{"FFF", "FWF", "FFF", 'F', "fabricHemp", 'W', "waxParaffin"}
            )
         );
         GameRegistry.addRecipe(
            new ShapedOreRecipe(
               IEParts.stack("toolupgrade_drill_lube"),
               new Object[]{
                  " I ",
                  "IOI",
                  " IP",
                  'I',
                  "plateIron",
                  'O',
                  new ItemStack(PetroleumWorldFluids.bucket("lubricant")),
                  'P',
                  IEParts.stack("fluid_pipe")
               }
            )
         );
         registered = true;
      }
   }

   private static FluidStack fluid(String name, int amount) {
      Fluid fluid = FluidRegistry.getFluid(name);
      if (fluid == null) {
         throw new IllegalStateException("Required fluid is missing: " + name);
      } else {
         return new FluidStack(fluid, amount);
      }
   }
}
