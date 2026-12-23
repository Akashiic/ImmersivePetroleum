package flaxbeard.immersivepetroleum.common.flarestack;

import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.ShapedOreRecipe;

public final class PetroleumFlarestackContent {
   public static final BlockFlarestack BLOCK_FLARESTACK = new BlockFlarestack();
   private static boolean registered;
   private static boolean recipes;

   private PetroleumFlarestackContent() {
   }

   public static synchronized void registerAll() {
      if (!registered) {
         GameRegistry.registerBlock(BLOCK_FLARESTACK, ItemBlockFlarestack.class, "flarestack");
         GameRegistry.registerTileEntity(TileEntityFlarestack.class, "immersivepetroleum:flarestack");
         registered = true;
      }
   }

   public static synchronized void registerRecipes() {
      if (!recipes) {
         if (!registered) {
            throw new IllegalStateException("register flarestack first");
         } else {
            GameRegistry.addRecipe(
               new ShapedOreRecipe(
                  new ItemStack(BLOCK_FLARESTACK),
                  new Object[]{
                     "IFI",
                     "CAC",
                     "IPI",
                     'I',
                     "plateIron",
                     'F',
                     Items.flint_and_steel,
                     'C',
                     IEParts.stack("component_steel"),
                     'A',
                     IEParts.stack("fluid_placer"),
                     'P',
                     IEParts.stack("fluid_pipe")
                  }
               )
            );
            recipes = true;
         }
      }
   }
}
