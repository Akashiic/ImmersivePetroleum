package flaxbeard.immersivepetroleum.common.gasgenerator;

import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.ShapedOreRecipe;

public final class PetroleumGasGeneratorContent {
   public static final BlockGasGenerator BLOCK_GAS_GENERATOR = new BlockGasGenerator();
   private static boolean registered;
   private static boolean recipes;

   private PetroleumGasGeneratorContent() {
   }

   public static synchronized void registerAll() {
      if (!registered) {
         GameRegistry.registerBlock(BLOCK_GAS_GENERATOR, ItemBlockGasGenerator.class, "gas_generator");
         GameRegistry.registerTileEntity(TileEntityGasGenerator.class, "immersivepetroleum:gas_generator");
         registered = true;
      }
   }

   public static synchronized void registerRecipes() {
      if (!recipes) {
         if (!registered) {
            throw new IllegalStateException("register generator first");
         } else {
            GameRegistry.addRecipe(
               new ShapedOreRecipe(
                  new ItemStack(BLOCK_GAS_GENERATOR),
                  new Object[]{
                     "PPP",
                     "PGC",
                     "PPP",
                     'P',
                     "plateIron",
                     'G',
                     IEParts.stack("generator"),
                     'C',
                     IEParts.stack("capacitor_lv")
                  }
               )
            );
            recipes = true;
         }
      }
   }
}
