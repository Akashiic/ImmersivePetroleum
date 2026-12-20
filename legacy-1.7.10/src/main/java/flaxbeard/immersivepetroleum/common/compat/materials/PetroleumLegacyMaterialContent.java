package flaxbeard.immersivepetroleum.common.compat.materials;

import blusunrize.immersiveengineering.common.IEContent;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

public final class PetroleumLegacyMaterialContent {
   public static final BlockPetroleumCandle CANDLE = new BlockPetroleumCandle();
   public static final ItemErsatzLeather ERSATZ_LEATHER = new ItemErsatzLeather();
   private static boolean registered;
   private static boolean recipes;

   private PetroleumLegacyMaterialContent() {
   }

   public static synchronized void registerAll() {
      if (!registered) {
         GameRegistry.registerBlock(CANDLE, ItemBlockPetroleumCandle.class, "candle");
         GameRegistry.registerItem(ERSATZ_LEATHER, "ersatz_leather");
         registerOreIfMissing("leather", new ItemStack(Items.leather));
         registerOreIfMissing("leather", new ItemStack(ERSATZ_LEATHER));
         registered = true;
      }
   }

   public static synchronized void registerRecipes() {
      if (!recipes) {
         if (!registered) {
            throw new IllegalStateException("register legacy materials first");
         } else {
            ItemStack fabric = new ItemStack(IEContent.itemMaterial, 1, 4);
            GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(ERSATZ_LEATHER, 8), new Object[]{"FFF", "FWF", "FFF", 'F', fabric, 'W', "waxParaffin"}));
            GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(CANDLE), new Object[]{"S", "W", 'S', Items.string, 'W', "waxParaffin"}));
            GameRegistry.addRecipe(
               new ShapelessOreRecipe(
                  new ItemStack(Items.book), new Object[]{Items.paper, Items.paper, Items.paper, "leather"}
               )
            );
            GameRegistry.addRecipe(
               new ShapedOreRecipe(new ItemStack(Items.item_frame), new Object[]{"SSS", "SLS", "SSS", 'S', Items.stick, 'L', "leather"})
            );
            armor(new ItemStack(Items.leather_helmet), "LLL", "L L");
            armor(new ItemStack(Items.leather_chestplate), "L L", "LLL", "LLL");
            armor(new ItemStack(Items.leather_leggings), "LLL", "L L", "L L");
            armor(new ItemStack(Items.leather_boots), "L L", "L L");
            GameRegistry.addRecipe(
               new ShapedOreRecipe(
                  new ItemStack(IEContent.blockMetalDevice, 8, 11), new Object[]{"LLL", "IRI", 'L', "leather", 'I', "ingotIron", 'R', Items.redstone}
               )
            );
            recipes = true;
         }
      }
   }

   private static void armor(ItemStack output, String... pattern) {
      Object[] recipe = new Object[pattern.length + 2];
      System.arraycopy(pattern, 0, recipe, 0, pattern.length);
      recipe[pattern.length] = 'L';
      recipe[pattern.length + 1] = "leather";
      GameRegistry.addRecipe(new ShapedOreRecipe(output, recipe));
   }

   private static void registerOreIfMissing(String name, ItemStack candidate) {
      for (ItemStack existing : OreDictionary.getOres(name)) {
         if (OreDictionary.itemMatches(existing, candidate, false)) {
            return;
         }
      }

      OreDictionary.registerOre(name, candidate.copy());
   }

   public static boolean registered() {
      return registered;
   }

   public static boolean recipesRegistered() {
      return recipes;
   }
}
