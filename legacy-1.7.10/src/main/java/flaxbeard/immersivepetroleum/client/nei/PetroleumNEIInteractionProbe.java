package flaxbeard.immersivepetroleum.client.nei;

import codechicken.nei.KeyManager;
import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.IRecipeHandler;
import cpw.mods.fml.relauncher.ReflectionHelper;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import java.awt.Point;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.StatCollector;
import org.lwjgl.input.Mouse;

@SideOnly(Side.CLIENT)
public final class PetroleumNEIInteractionProbe {
   private PetroleumNEIInteractionProbe() {
   }

   public static void run() {
      int oldX = Mouse.getX();
      int oldY = Mouse.getY();
      KeyBinding binding = KeyManager.getKeyBinding("recipe.recipe");
      require(binding != null, "recipe binding missing");
      int oldKey = binding.getKeyCode();
      int passed = 0;

      try {
         for (int action = 0; action < 5; action++) {
            require(GuiCraftingRecipe.openRecipeGui("immersivepetroleum.distillation", new Object[0]), "category unavailable");
            GuiRecipe<?> gui = (GuiRecipe<?>)Minecraft.getMinecraft().currentScreen;
            PetroleumRecipeHandler handler = (PetroleumRecipeHandler)find(gui, "distillation");
            require(handler != null && gui.getRecipeIndices().contains(0), "first recipe not displayed");
            aim(gui, handler);
            if (action == 4) {
               binding.setKeyCode(34);
               KeyBinding.resetKeyBindingArrayAndHash();
            }

            List<String> tooltip = handler.handleTooltip(gui, new ArrayList<>(), 0);
            require(tooltip.contains("naphtha") && tooltip.contains("15 mB"), "fluid tooltip lost exact identity or amount");
            require(tooltip.get(tooltip.size() - 1).contains("/" + KeyManager.getKeyName("recipe.recipe") + ":"), "tooltip ignored remapped key");
            if (action == 4 && oldKey > 0 && oldKey != 34) {
               require(!handler.keyTyped(gui, '\u0000', oldKey, 0), "old key still active after remapping");
            }

            require(!handler.keyTyped(gui, '\u0000', 0, 0), "unbound key handled");
            boolean accepted;
            if (action < 2) {
               accepted = handler.mouseClicked(gui, action, 0);
            } else {
               accepted = handler.keyTyped(gui, '\u0000', KeyManager.getKeyCode(action == 3 ? "recipe.usage" : "recipe.recipe"), 0);
            }

            require(accepted, "fluid navigation callback refused action=" + action);
            String family = action != 1 && action != 3 ? "distillation" : "hydrotreater";
            GuiRecipe<?> opened = (GuiRecipe<?>)Minecraft.getMinecraft().currentScreen;
            IRecipeHandler result = find(opened, family);
            require(result != null && result.numRecipes() == 1, "fluid navigation target mismatch");
            passed++;
         }

         require(GuiCraftingRecipe.openRecipeGui("immersivepetroleum.distillation", new Object[0]), "unbound fixture category");
         GuiRecipe<?> guix = (GuiRecipe<?>)Minecraft.getMinecraft().currentScreen;
         PetroleumRecipeHandler handlerx = (PetroleumRecipeHandler)find(guix, "distillation");
         aim(guix, handlerx);
         binding.setKeyCode(0);
         KeyBinding.resetKeyBindingArrayAndHash();
         List<String> tooltipx = handlerx.handleTooltip(guix, new ArrayList<>(), 0);
         String missingKey = StatCollector.translateToLocal("nei.immersivepetroleum.key_unbound");
         require(tooltipx.get(tooltipx.size() - 1).contains(missingKey), "unbound key label");
         require(!handlerx.keyTyped(guix, '\u0000', 0, 0), "unbound key triggered navigation");
      } finally {
         binding.setKeyCode(oldKey);
         KeyBinding.resetKeyBindingArrayAndHash();
         Mouse.setCursorPosition(oldX, oldY);
      }

      require(passed == 5, "incomplete interaction matrix");
      ImmersivePetroleum.logger.info("PETROLEUM_NEI_INPUT_PASS tooltip=true mouse=2 keyCallbacks=3 remap=true restored=true");
      ImmersivePetroleum.logger.info("PETROLEUM_NEI_UNBOUND_PASS noAction=true localizedHelp=true");
   }

   private static void aim(GuiRecipe<?> gui, PetroleumRecipeHandler handler) {
      Minecraft mc = Minecraft.getMinecraft();

      try {
         Object card = handler.arecipes.get(0);
         Field field = card.getClass().getDeclaredField("layout");
         field.setAccessible(true);
         PetroleumRecipeLayout.Cell cell = ((PetroleumRecipeLayout)field.get(card)).outputs.fluid(0);
         Point origin = gui.getRecipePosition(0);
         int x = ReflectionHelper.findField(GuiContainer.class, new String[]{"guiLeft", "field_147003_i"}).getInt(gui) + origin.x + cell.x + 17;
         int y = ReflectionHelper.findField(GuiContainer.class, new String[]{"guiTop", "field_147009_r"}).getInt(gui) + origin.y + cell.y + 10;
         Mouse.setCursorPosition(x * mc.displayWidth / gui.width, (gui.height - 1 - y) * mc.displayHeight / gui.height);
      } catch (ReflectiveOperationException var9) {
         throw new IllegalStateException("NEI interaction fixture coordinates inaccessible", var9);
      }
   }

   private static IRecipeHandler find(GuiRecipe<?> gui, String family) {
      for (IRecipeHandler handler : gui.getCurrentRecipeHandlers()) {
         if (("immersivepetroleum." + family).equals(handler.getHandlerId())) {
            return handler;
         }
      }

      return null;
   }

   private static void require(boolean condition, String message) {
      if (!condition) {
         throw new IllegalStateException("Petroleum NEI interaction probe: " + message);
      }
   }
}
