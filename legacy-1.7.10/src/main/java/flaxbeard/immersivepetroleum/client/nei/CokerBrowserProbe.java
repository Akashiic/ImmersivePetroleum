package flaxbeard.immersivepetroleum.client.nei;

import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.GuiUsageRecipe;
import codechicken.nei.recipe.IRecipeHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.compat.recipes.PetroleumRecipeCompatibility;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerRecipeSpec;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerRecipes;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

@SideOnly(Side.CLIENT)
public final class CokerBrowserProbe {
   private static final String ID = "immersivepetroleum:probe/coker_browser";

   private CokerBrowserProbe() {
   }

   public static boolean enabled() {
      return Boolean.getBoolean("immersivepetroleum.neiCustomCoker");
   }

   public static void install() {
      PetroleumRecipeCompatibility.coker().activate(recipe(1, 4));
   }

   private static CokerRecipeSpec recipe(int metadata, int count) {
      return new CokerRecipeSpec(
         "immersivepetroleum:probe/coker_browser", "minecraft:dye", 4, 3, "minecraft:dye", metadata, count, "lubricant", 500, "kerosene", 13, 50, 5
      );
   }

   public static void verify() {
      CokerRecipes book = PetroleumRecipeCompatibility.coker();

      try {
         require(GuiCraftingRecipe.openRecipeGui("immersivepetroleum.coker", new Object[0]), "Coker category unavailable");
         GuiRecipe<?> gui = (GuiRecipe<?>)Minecraft.getMinecraft().currentScreen;
         PetroleumRecipeHandler handler = (PetroleumRecipeHandler)find(gui.getCurrentRecipeHandlers());
         require(handler != null && handler.numRecipes() == 2, "custom recipe missing from open page");
         ItemStack input = handler.getIngredientStacks(1).get(0).item;
         ItemStack output = handler.getResultStack(1).item;
         require(input.getItem() == Items.dye && input.getItemDamage() == 4 && input.stackSize == 3, "input metadata/count changed");
         require(output.getItem() == Items.dye && output.getItemDamage() == 1 && output.stackSize == 4, "output metadata/count changed");
         expect(GuiCraftingRecipe.getCraftingHandlers("item", new Object[]{new ItemStack(Items.dye, 1, 1)}), 1);
         expect(GuiCraftingRecipe.getCraftingHandlers("item", new Object[]{new ItemStack(Items.dye, 1, 0)}), 0);
         expect(GuiUsageRecipe.getUsageHandlers("item", new Object[]{new ItemStack(Items.dye, 1, 4)}), 1);
         expect(GuiUsageRecipe.getUsageHandlers("item", new Object[]{new ItemStack(Items.dye, 1, 1)}), 0);
         book.deactivate("immersivepetroleum:probe/coker_browser");
         handler.onUpdate();
         require(handler.numRecipes() == 1, "removed recipe still displayed");
         book.activate(recipe(2, 7));
         handler.onUpdate();
         require(handler.numRecipes() == 2, "replacement did not refresh page");
         output = handler.getResultStack(1).item;
         require(output.getItemDamage() == 2 && output.stackSize == 7, "replaced card retained old metadata/count");
         expect(GuiCraftingRecipe.getCraftingHandlers("item", new Object[]{new ItemStack(Items.dye, 1, 1)}), 0);
         expect(GuiCraftingRecipe.getCraftingHandlers("item", new Object[]{new ItemStack(Items.dye, 1, 2)}), 1);
      } finally {
         book.deactivate("immersivepetroleum:probe/coker_browser");
      }

      require(book.active().size() == 1, "custom catalog cleanup");
      ImmersivePetroleum.logger.info("COKER_NEI_CUSTOM_PASS metadata=true recipeSearch=true usageSearch=true liveReplacement=true restored=true");
   }

   private static IRecipeHandler find(List<?> handlers) {
      for (Object raw : handlers) {
         IRecipeHandler handler = (IRecipeHandler)raw;
         if ("immersivepetroleum.coker".equals(handler.getHandlerId())) {
            return handler;
         }
      }

      return null;
   }

   private static void expect(List<?> handlers, int count) {
      IRecipeHandler handler = find(handlers);
      require(count == 0 ? handler == null : handler != null && handler.numRecipes() == count, "metadata query mismatch");
   }

   private static void require(boolean condition, String message) {
      if (!condition) {
         throw new IllegalStateException("Custom Coker NEI probe: " + message);
      }
   }
}
