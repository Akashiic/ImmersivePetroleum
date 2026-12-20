package flaxbeard.immersivepetroleum.common.flarestack;

import blusunrize.immersiveengineering.common.IEContent;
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
                     new ItemStack(IEContent.itemMaterial, 1, 12),
                     'A',
                     new ItemStack(IEContent.blockMetalDevice2, 1, 6),
                     'P',
                     new ItemStack(IEContent.blockMetalDevice2, 1, 5)
                  }
               )
            );
            recipes = true;
         }
      }
   }
}
