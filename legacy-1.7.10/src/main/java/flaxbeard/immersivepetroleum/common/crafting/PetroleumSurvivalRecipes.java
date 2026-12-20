package flaxbeard.immersivepetroleum.common.crafting;

import blusunrize.immersiveengineering.api.crafting.BottlingMachineRecipe;
import cpw.mods.fml.common.registry.GameRegistry;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.fluids.world.PetroleumWorldFluids;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.RecipeSorter;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.RecipeSorter.Category;

public final class PetroleumSurvivalRecipes {
   private static boolean registered;

   private PetroleumSurvivalRecipes() {
   }

   public static synchronized void registerAll() {
      if (!registered) {
         RecipeSorter.register("immersivepetroleum:concrete_mix", ConcreteMixRecipe.class, Category.SHAPELESS, "after:minecraft:shapeless");
         GameRegistry.addRecipe(new ConcreteMixRecipe());
         BottlingMachineRecipe.addRecipe(
            PetroleumItems.CONCRETE_BUCKET.filledBucket(), new ItemStack(PetroleumItems.CONCRETE_DRY_BUCKET), new FluidStack(FluidRegistry.WATER, 1000)
         );
         GameRegistry.addRecipe(
            new ShapedOreRecipe(
               new ItemStack(PetroleumItems.NAPALM_DRY_BUCKET), new Object[]{"AAA", "AAA", " B ", 'A', "dustAluminum", 'B', Items.bucket}
            )
         );
         BottlingMachineRecipe.addRecipe(
            new ItemStack(PetroleumWorldFluids.bucket("napalm")),
            new ItemStack(PetroleumItems.NAPALM_DRY_BUCKET),
            new FluidStack(FluidRegistry.getFluid("gasoline"), 1000)
         );
         registered = true;
      }
   }
}
