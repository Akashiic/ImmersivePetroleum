package flaxbeard.immersivepetroleum.common.projector;

import blusunrize.immersiveengineering.common.IEContent;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.ShapedOreRecipe;

public final class PetroleumProjectorContent {
   public static final ItemProjector ITEM_PROJECTOR = new ItemProjector();
   private static boolean registered;
   private static boolean recipes;

   private PetroleumProjectorContent() {
   }

   public static synchronized void registerAll() {
      if (!registered) {
         GameRegistry.registerItem(ITEM_PROJECTOR, "projector");
         ProjectorNetwork.register();
         registered = true;
      }
   }

   public static synchronized void registerRecipes() {
      if (!recipes) {
         if (!registered) {
            throw new IllegalStateException("register projector first");
         } else {
            GameRegistry.addRecipe(
               new ShapedOreRecipe(
                  new ItemStack(ITEM_PROJECTOR),
                  new Object[]{
                     "S  ",
                     "IL ",
                     " IW",
                     'S',
                     "blockGlass",
                     'I',
                     "ingotIron",
                     'L',
                     new ItemStack(IEContent.blockMetalDevice2, 1, 3),
                     'W',
                     new ItemStack(IEContent.blockWoodenDecoration, 1, 0)
                  }
               )
            );
            recipes = true;
         }
      }
   }
}
