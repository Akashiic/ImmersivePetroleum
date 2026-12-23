package flaxbeard.immersivepetroleum.common.projector;

import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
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
                     IEParts.stack("lantern"),
                     'W',
                     "plankTreatedWood"
                  }
               )
            );
            recipes = true;
         }
      }
   }
}
