package flaxbeard.immersivepetroleum.common.compat.materials;

import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.ShapedOreRecipe;

public final class PetroleumLegacyMaterialContent {
   public static final BlockPetroleumCandle CANDLE = new BlockPetroleumCandle();
   private static boolean registered;
   private static boolean recipes;

   private PetroleumLegacyMaterialContent() {
   }

   public static synchronized void registerAll() {
      if (!registered) {
         GameRegistry.registerBlock(CANDLE, ItemBlockPetroleumCandle.class, "candle");
         registered = true;
      }
   }

   public static synchronized void registerRecipes() {
      if (!recipes) {
         if (!registered) {
            throw new IllegalStateException("register legacy materials first");
         } else {
            GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(CANDLE), new Object[]{"S", "W", 'S', Items.string, 'W', "waxParaffin"}));
            recipes = true;
         }
      }
   }

   public static boolean registered() {
      return registered;
   }

   public static boolean recipesRegistered() {
      return recipes;
   }
}
