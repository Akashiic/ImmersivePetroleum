package flaxbeard.immersivepetroleum.common.compat.drilloil;

import blusunrize.immersiveengineering.common.IEContent;
import cpw.mods.fml.common.registry.GameRegistry;
import flaxbeard.immersivepetroleum.common.fluids.world.PetroleumWorldFluids;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.ShapedOreRecipe;

public final class PetroleumDrillOilContent {
   public static final ItemDrillOilUpgrade UPGRADE = new ItemDrillOilUpgrade();
   private static boolean registered;
   private static boolean recipes;

   private PetroleumDrillOilContent() {
   }

   public static synchronized void register() {
      if (!registered) {
         GameRegistry.registerItem(UPGRADE, "toolupgrade_drill_lube");
         registered = true;
      }
   }

   public static synchronized void registerRecipes() {
      if (!recipes) {
         GameRegistry.addRecipe(
            new ShapedOreRecipe(
               new ItemStack(UPGRADE),
               new Object[]{
                  " I ",
                  "IOI",
                  " IP",
                  'I',
                  "plateIron",
                  'O',
                  new ItemStack(PetroleumWorldFluids.bucket("lubricant")),
                  'P',
                  new ItemStack(IEContent.blockMetalDevice2, 1, 5)
               }
            )
         );
         recipes = true;
      }
   }
}
