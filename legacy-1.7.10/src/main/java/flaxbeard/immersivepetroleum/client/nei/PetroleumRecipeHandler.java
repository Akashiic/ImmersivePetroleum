package flaxbeard.immersivepetroleum.client.nei;

import codechicken.nei.KeyManager;
import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.GuiUsageRecipe;
import codechicken.nei.recipe.StackInfo;
import codechicken.nei.recipe.TemplateRecipeHandler;
import codechicken.nei.recipe.TemplateRecipeHandler.CachedRecipe;
import cpw.mods.fml.relauncher.ReflectionHelper;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.compat.recipes.PetroleumRecipeCompatibility;
import flaxbeard.immersivepetroleum.common.compat.recipes.PetroleumRecipeView;
import java.awt.Point;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class PetroleumRecipeHandler extends TemplateRecipeHandler {
   private static final Gui PAINTER = new Gui();
   private static final Field LEFT = ReflectionHelper.findField(GuiContainer.class, new String[]{"guiLeft", "field_147003_i"});
   private static final Field TOP = ReflectionHelper.findField(GuiContainer.class, new String[]{"guiTop", "field_147009_r"});
   private final PetroleumRecipeView.Family family;
   private long revision = -1L;
   private String queryFluid;
   private ItemStack queryItem;
   private boolean usage;

   public PetroleumRecipeHandler(PetroleumRecipeView.Family family) {
      this.family = family;
   }

   public TemplateRecipeHandler newInstance() {
      return new PetroleumRecipeHandler(this.family);
   }

   public String getHandlerId() {
      return "immersivepetroleum." + this.family.name().toLowerCase(Locale.ROOT);
   }

   public String getOverlayIdentifier() {
      return this.getHandlerId();
   }

   public String getRecipeName() {
      return tr(this.family.name().toLowerCase(Locale.ROOT));
   }

   public String getGuiTexture() {
      return "minecraft:textures/gui/widgets.png";
   }

   private static String tr(String key) {
      return StatCollector.translateToLocal("nei.immersivepetroleum." + key);
   }

   private static String keyName(String id) {
      String name = KeyManager.getKeyName(id);
      return name == null ? tr("key_unbound") : name;
   }

   public void loadCraftingRecipes(String output, Object... results) {
      if (!output.equals(this.getHandlerId()) && !output.equals("all")) {
         if (output.equals("ip_fluid") && results.length == 1 && results[0] instanceof String) {
            this.queryFluid = (String)results[0];
            this.queryItem = null;
            this.usage = false;
            this.refresh();
         } else {
            super.loadCraftingRecipes(output, results);
         }
      } else {
         this.queryItem = null;
         this.queryFluid = null;
         this.usage = false;
         this.refresh();
      }
   }

   public void loadUsageRecipes(String input, Object... values) {
      if (!input.equals(this.getHandlerId()) && !input.equals("all")) {
         if (input.equals("ip_fluid") && values.length == 1 && values[0] instanceof String) {
            this.queryFluid = (String)values[0];
            this.queryItem = null;
            this.usage = true;
            this.refresh();
         } else {
            super.loadUsageRecipes(input, values);
         }
      } else {
         this.queryItem = null;
         this.queryFluid = null;
         this.usage = true;
         this.refresh();
      }
   }

   public void loadCraftingRecipes(ItemStack stack) {
      this.query(stack, false);
   }

   public void loadUsageRecipes(ItemStack stack) {
      this.query(stack, true);
   }

   private void query(ItemStack stack, boolean usage) {
      this.usage = usage;
      this.queryItem = stack == null ? null : stack.copy();
      FluidStack fluid = stack == null ? null : StackInfo.getFluid(stack);
      this.queryFluid = fluid == null ? null : fluid.getFluid().getName();
      this.refresh();
   }

   private void refresh() {
      long observedRevision = PetroleumRecipeCompatibility.revision();
      ArrayList<CachedRecipe> fresh = new ArrayList<>();

      for (PetroleumRecipeView view : PetroleumRecipeView.snapshot(this.family)) {
         if (this.matches(view)) {
            fresh.add(new PetroleumRecipeHandler.Card(view));
         }
      }

      this.arecipes = fresh;
      this.revision = observedRevision;
   }

   private boolean matches(PetroleumRecipeView recipe) {
      if (this.queryFluid != null) {
         for (PetroleumRecipeView.FluidPart fluid : this.usage ? recipe.inputs : recipe.outputs) {
            if (fluid.alternatives.contains(this.queryFluid)) {
               return true;
            }
         }

         return false;
      } else if (this.queryItem != null) {
         for (PetroleumRecipeView.ItemPart part : this.usage ? recipe.ingredients : recipe.products) {
            ItemStack actual = PetroleumRecipeView.item(part);
            if (actual != null && actual.isItemEqual(this.queryItem) && ItemStack.areItemStackTagsEqual(actual, this.queryItem)) {
               return true;
            }
         }

         return false;
      } else {
         return true;
      }
   }

   public void onUpdate() {
      super.onUpdate();
      if (this.revision != PetroleumRecipeCompatibility.revision()) {
         this.refresh();
         GuiScreen screen = Minecraft.getMinecraft().currentScreen;
         if (screen instanceof GuiRecipe && ((GuiRecipe)screen).currenthandlers.contains(this)) {
            ((GuiRecipe)screen).forceRefreshPage();
         }
      }
   }

   public int getRecipeHeight(int index) {
      PetroleumRecipeHandler.Card card = this.card(index);
      return card == null ? 118 : card.height;
   }

   private PetroleumRecipeHandler.Card card(int index) {
      return index >= 0 && index < this.arecipes.size() ? (PetroleumRecipeHandler.Card)this.arecipes.get(index) : null;
   }

   public List<PositionedStack> getIngredientStacks(int recipe) {
      PetroleumRecipeHandler.Card card = this.card(recipe);
      return card == null ? Collections.emptyList() : card.getIngredients();
   }

   public List<PositionedStack> getOtherStacks(int recipe) {
      PetroleumRecipeHandler.Card card = this.card(recipe);
      return card == null ? Collections.emptyList() : card.getOtherStacks();
   }

   public PositionedStack getResultStack(int recipe) {
      PetroleumRecipeHandler.Card card = this.card(recipe);
      return card == null ? null : card.getResult();
   }

   public void drawBackground(int index) {
      PetroleumRecipeHandler.Card card = this.card(index);
      if (card != null) {
         GL11.glPushAttrib(286721);

         try {
            Gui.drawRect(0, 0, 166, card.height, -15195093);
            Gui.drawRect(0, 0, 166, 13, -14137774);

            for (PetroleumRecipeHandler.FluidBox box : card.fluids) {
               Gui.drawRect(box.x, box.y, box.x + 34, box.y + 28, -15721952);
            }

            for (PositionedStack item : card.inputItems) {
               Gui.drawRect(item.relx - 1, item.rely - 1, item.relx + 17, item.rely + 17, -13547439);
            }

            for (PositionedStack item : card.outputItems) {
               Gui.drawRect(item.relx - 1, item.rely - 1, item.relx + 17, item.rely + 17, -13547439);
            }
         } finally {
            GL11.glPopAttrib();
         }
      }
   }

   public void drawForeground(int index) {
      PetroleumRecipeHandler.Card card = this.card(index);
      if (card != null) {
         Minecraft mc = Minecraft.getMinecraft();
         GL11.glPushAttrib(286785);

         try {
            GL11.glDisable(2896);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            mc.fontRenderer.drawString(card.view.energyPerTick + " RF/t  |  " + card.view.ticks + " t", 5, 3, 12839153);
            mc.fontRenderer.drawString(tr("inputs"), 5, 17, 11123650);
            mc.fontRenderer.drawString(tr("outputs"), 5, card.outputY - 11, 11123650);
            String units = tr("fluid_units");
            mc.fontRenderer.drawString(units, 160 - mc.fontRenderer.getStringWidth(units), 17, 8494248);
            mc.fontRenderer.drawString(units, 160 - mc.fontRenderer.getStringWidth(units), card.outputY - 11, 8494248);

            for (PetroleumRecipeHandler.FluidBox box : card.fluids) {
               Fluid fluid = FluidRegistry.getFluid(box.name(this.cycleticks));
               IIcon icon = fluid == null ? null : fluid.getIcon();
               if (icon != null) {
                  mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
                  int color = fluid.getColor();
                  GL11.glColor4f((color >> 16 & 0xFF) / 255.0F, (color >> 8 & 0xFF) / 255.0F, (color & 0xFF) / 255.0F, 1.0F);
                  PAINTER.drawTexturedModelRectFromIcon(box.x + 9, box.y + 2, icon, 16, 16);
                  GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
               } else {
                  mc.fontRenderer.drawString("?", box.x + 13, box.y + 6, 16742263);
               }

               cellText(Integer.toString(box.part.amount), box.x, box.y + 19, 14281456);
            }

            for (int i = 0; i < card.view.products.size(); i++) {
               PetroleumRecipeView.ItemPart part = card.view.products.get(i);
               if (part.chance < 1.0) {
                  PetroleumRecipeLayout.Cell cell = card.layout.outputs.item(i);
                  cellText(String.format(Locale.ROOT, "%.1f%%", part.chance * 100.0), cell.x, cell.y + 19, 15647350);
               }
            }

            if (this.family == PetroleumRecipeView.Family.COKER) {
               mc.fontRenderer.drawString(tr("coker_cycle"), 5, card.layout.footerY, 9415350);
            }
         } finally {
            GL11.glPopAttrib();
         }
      }
   }

   private static void cellText(String text, int x, int y, int color) {
      Minecraft mc = Minecraft.getMinecraft();
      int width = mc.fontRenderer.getStringWidth(text);
      float scale = width == 0 ? 1.0F : Math.min(1.0F, 32.0F / width);
      GL11.glPushMatrix();

      try {
         GL11.glTranslatef(x + 17, y, 0.0F);
         GL11.glScalef(scale, scale, 1.0F);
         mc.fontRenderer.drawString(text, -width / 2, 0, color);
      } finally {
         GL11.glPopMatrix();
      }
   }

   public List<String> handleTooltip(GuiRecipe<?> gui, List<String> tip, int index) {
      PetroleumRecipeHandler.FluidBox box = this.hover(gui, index);
      if (box != null) {
         Fluid fluid = FluidRegistry.getFluid(box.name(this.cycleticks));
         tip.add(fluid == null ? box.name(this.cycleticks) : fluid.getLocalizedName(new FluidStack(fluid, box.part.amount)));
         tip.add(box.part.amount + " mB");
         tip.add(box.name(this.cycleticks));
         if (box.part.alternatives.size() > 1) {
            tip.add(tr("alternatives") + ": " + box.part.alternatives);
         }

         tip.add(StatCollector.translateToLocalFormatted("nei.immersivepetroleum.fluid_help", new Object[]{keyName("recipe.recipe"), keyName("recipe.usage")}));
         return tip;
      } else {
         return super.handleTooltip(gui, tip, index);
      }
   }

   public boolean mouseClicked(GuiRecipe<?> gui, int button, int recipe) {
      PetroleumRecipeHandler.FluidBox box = this.hover(gui, recipe);
      return box != null && (button == 0 || button == 1) ? this.open(box, button == 1) : super.mouseClicked(gui, button, recipe);
   }

   public boolean keyTyped(GuiRecipe<?> gui, char character, int key, int recipe) {
      PetroleumRecipeHandler.FluidBox box = this.hover(gui, recipe);
      if (box != null && key > 0) {
         if (key == KeyManager.getKeyCode("recipe.recipe")) {
            return this.open(box, false);
         }

         if (key == KeyManager.getKeyCode("recipe.usage")) {
            return this.open(box, true);
         }
      }

      return super.keyTyped(gui, character, key, recipe);
   }

   private boolean open(PetroleumRecipeHandler.FluidBox box, boolean usage) {
      return usage
         ? GuiUsageRecipe.openRecipeGui("ip_fluid", new Object[]{box.name(this.cycleticks)})
         : GuiCraftingRecipe.openRecipeGui("ip_fluid", new Object[]{box.name(this.cycleticks)});
   }

   private PetroleumRecipeHandler.FluidBox hover(GuiRecipe<?> gui, int recipe) {
      PetroleumRecipeHandler.Card card = this.card(recipe);
      if (card == null) {
         return null;
      } else {
         Point offset = gui.getRecipePosition(recipe);
         Minecraft mc = Minecraft.getMinecraft();

         try {
            int x = Mouse.getX() * gui.width / mc.displayWidth - LEFT.getInt(gui) - offset.x;
            int y = gui.height - Mouse.getY() * gui.height / mc.displayHeight - 1 - TOP.getInt(gui) - offset.y;

            for (PetroleumRecipeHandler.FluidBox box : card.fluids) {
               if (x >= box.x && x < box.x + 34 && y >= box.y && y < box.y + 28) {
                  return box;
               }
            }

            return null;
         } catch (IllegalAccessException var10) {
            throw new IllegalStateException("NEI native GUI coordinates inaccessible", var10);
         }
      }
   }

   private final class Card extends CachedRecipe {
      final PetroleumRecipeView view;
      final List<PetroleumRecipeHandler.FluidBox> fluids = new ArrayList<>();
      final List<PositionedStack> inputItems = new ArrayList<>();
      final List<PositionedStack> outputItems = new ArrayList<>();
      final PetroleumRecipeLayout layout;
      final int height;
      final int outputY;

      Card(PetroleumRecipeView view) {
         PetroleumRecipeHandler.this.super();
         this.view = view;
         this.layout = new PetroleumRecipeLayout(
            view.inputs.size(),
            view.ingredients.size(),
            view.outputs.size(),
            view.products.size(),
            PetroleumRecipeHandler.this.family == PetroleumRecipeView.Family.COKER
         );
         this.height = this.layout.height;
         this.outputY = this.layout.outputY;

         for (int i = 0; i < view.inputs.size(); i++) {
            this.addFluid(view.inputs.get(i), this.layout.inputs.fluid(i));
         }

         for (int i = 0; i < view.outputs.size(); i++) {
            this.addFluid(view.outputs.get(i), this.layout.outputs.fluid(i));
         }

         for (int i = 0; i < view.ingredients.size(); i++) {
            this.inputItems.add(this.position(view.ingredients.get(i), this.layout.inputs.item(i)));
         }

         for (int i = 0; i < view.products.size(); i++) {
            this.outputItems.add(this.position(view.products.get(i), this.layout.outputs.item(i)));
         }
      }

      private void addFluid(PetroleumRecipeView.FluidPart part, PetroleumRecipeLayout.Cell cell) {
         this.fluids.add(new PetroleumRecipeHandler.FluidBox(part, cell.x, cell.y));
      }

      private PositionedStack position(PetroleumRecipeView.ItemPart part, PetroleumRecipeLayout.Cell cell) {
         ItemStack item = PetroleumRecipeView.item(part);
         PositionedStack result = new PositionedStack(item == null ? new ItemStack(Blocks.bedrock) : item, cell.iconX(), cell.iconY());
         result.setChance((int)Math.round(part.chance * 10000.0));
         if (item == null) {
            result.setTooltip(Collections.singletonList(PetroleumRecipeHandler.tr("missing_item") + ": " + part.id));
         }

         return result;
      }

      public List<PositionedStack> getIngredients() {
         return this.inputItems;
      }

      public PositionedStack getResult() {
         return this.outputItems.isEmpty() ? null : this.outputItems.get(0);
      }

      public List<PositionedStack> getOtherStacks() {
         return this.outputItems.size() < 2 ? Collections.emptyList() : this.outputItems.subList(1, this.outputItems.size());
      }
   }

   private static final class FluidBox {
      final PetroleumRecipeView.FluidPart part;
      final int x;
      final int y;
      final List<String> available;

      FluidBox(PetroleumRecipeView.FluidPart part, int x, int y) {
         this.part = part;
         this.x = x;
         this.y = y;
         this.available = PetroleumFluidAlternatives.visible(part.alternatives, name -> FluidRegistry.getFluid(name) != null);
      }

      String name(int ticks) {
         return this.available.get((ticks / 20 & 2147483647) % this.available.size());
      }
   }
}
