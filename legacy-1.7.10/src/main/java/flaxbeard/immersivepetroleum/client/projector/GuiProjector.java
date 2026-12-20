package flaxbeard.immersivepetroleum.client.projector;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.projector.ItemProjector;
import flaxbeard.immersivepetroleum.common.projector.ProjectorCatalog;
import flaxbeard.immersivepetroleum.common.projector.ProjectorSettings;
import flaxbeard.immersivepetroleum.common.projector.ProjectorTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class GuiProjector extends GuiScreen {
   private int left;
   private int top;
   private int panelW;
   private int panelH;
   private int scroll;
   private int materialScroll;
   private int rotation;
   private int layer = -1;
   private boolean mirror;
   private boolean materials;
   private boolean initialized;
   private ProjectorSettings sessionSettings;
   private World sessionWorld;
   private int sessionSlot;
   private GuiTextField search;
   private String filter = "";
   private List<ProjectorTemplate> all = new ArrayList<>();
   private List<ProjectorTemplate> visible = new ArrayList<>();
   private ProjectorTemplate selected;
   private final List<ItemStack> totals = new ArrayList<>();
   private int[] inventory = new int[0];
   private int age;

   public void initGui() {
      this.panelW = W;
      this.panelH = H;
      this.left = (this.width - W) / 2;
      this.top = (this.height - H) / 2;
      ProjectorSettings settings = ItemProjector.settings(this.mc.thePlayer == null ? null : this.mc.thePlayer.getCurrentEquippedItem());
      if (settings == null) {
         this.mc.displayGuiScreen(null);
      } else {
         if (!this.initialized) {
            this.sessionWorld = this.mc.theWorld;
            this.sessionSlot = this.mc.thePlayer.inventory.currentItem;
            this.sessionSettings = settings;
            this.rotation = settings.rotation;
            this.mirror = settings.mirrored;
            this.layer = settings.layer;
            this.selected = ProjectorCatalog.get(settings.multiblock);
            this.initialized = true;
         }

         this.all = ProjectorCatalog.all();
         this.all.sort((a, b) -> displayName(a).compareToIgnoreCase(displayName(b)));
         // Upstream layout: search in the notebook header, icon buttons in the middle column.
         this.search = new GuiTextField(this.fontRendererObj, this.left + 25, this.top + 16, 60, 9);
         this.search.setEnableBackgroundDrawing(false);
         this.search.setTextColor(0xFFFFFF);
         this.search.setMaxStringLength(50);
         this.search.setText(this.filter);
         this.buttonList.clear();
         this.buttonList.add(new IconButton(2, this.left + 115, this.top + 10, 0, tr("confirm")));
         this.buttonList.add(new IconButton(1, this.left + 115, this.top + 34, 10, tr("cancel")));
         this.buttonList.add(new IconButton(5, this.left + 115, this.top + 58, 20, tr("mirror")));
         this.buttonList.add(new IconButton(3, this.left + 115, this.top + 106, 30, tr("rotate_ccw")));
         this.buttonList.add(new IconButton(4, this.left + 115, this.top + 130, 40, tr("rotate_cw")));
         this.rebuild();
         this.updateMaterials();
      }
   }

   private static final ResourceLocation TEXTURE = new ResourceLocation("immersivepetroleum", "textures/gui/projector.png");
   private static final int W = 256;
   private static final int H = 166;
   private static final int LIST_X = 15;
   private static final int LIST_Y = 29;
   private static final int LIST_H = 127;
   private static final int ROW = 10;
   private static final int VIEW_X = 134;
   private static final int VIEW_Y = 18;
   private static final int VIEW_W = 115;
   private static final int VIEW_H = 139;

   /** A 10x10 icon from the projector texture (row v=179), lit blue when hovered. */
   private final class IconButton extends GuiButton {
      private final int u;
      private final String tip;

      IconButton(int id, int x, int y, int u, String tip) {
         super(id, x, y, 10, 10, "");
         this.u = u;
         this.tip = tip;
      }

      boolean hovered() {
         return this.field_146123_n;
      }

      @Override
      public void drawButton(net.minecraft.client.Minecraft mc, int mx, int my) {
         if (!this.visible) {
            return;
         }
         this.field_146123_n = mx >= this.xPosition && my >= this.yPosition && mx < this.xPosition + 10 && my < this.yPosition + 10;
         if (this.field_146123_n && this.enabled) {
            drawRect(this.xPosition, this.yPosition + 1, this.xPosition + 10, this.yPosition + 9, 0xAF7F7FFF);
         }
         GL11.glEnable(GL11.GL_BLEND);
         GL11.glColor4f(1F, 1F, 1F, this.enabled ? 1F : 0.35F);
         mc.getTextureManager().bindTexture(TEXTURE);
         int v = this.id == 5 && GuiProjector.this.mirror ? 189 : 179;
         GuiProjector.this.drawTexturedModalRect(this.xPosition, this.yPosition, this.u, v, 10, 10);
         GL11.glColor4f(1F, 1F, 1F, 1F);
      }
   }

   /** "IP:DistillationTower" -> "Distillation Tower", the readable name shown in the list. */
   static String displayName(ProjectorTemplate template) {
      String id = template.id;
      String base = id.substring(id.indexOf(':') + 1);
      return base.replaceAll("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])", " ").replace('_', ' ');
   }

   private static String tr(String key) {
      return StatCollector.translateToLocal("projector.immersivepetroleum." + key);
   }

   private void rebuild() {
      this.filter = this.search.getText();
      this.visible = new ArrayList<>();
      String lower = this.filter.toLowerCase(Locale.ROOT);

      for (ProjectorTemplate template : this.all) {
         if (template.id.toLowerCase(Locale.ROOT).contains(lower) || displayName(template).toLowerCase(Locale.ROOT).contains(lower)) {
            this.visible.add(template);
         }
      }

      this.scroll = Math.min(this.scroll, Math.max(0, this.visible.size() - this.rows()));
   }

   private int rows() {
      return LIST_H / ROW;
   }

   private void updateMaterials() {
      this.totals.clear();
      if (this.selected == null) {
         this.inventory = new int[0];
      } else {
         for (ProjectorTemplate.Cell cell : this.selected.cells) {
            ItemStack item = cell.material();
            ItemStack found = null;

            for (ItemStack total : this.totals) {
               if (total.isItemEqual(item) && ItemStack.areItemStackTagsEqual(total, item)) {
                  found = total;
                  break;
               }
            }

            if (found == null) {
               this.totals.add(item);
            } else {
               found.stackSize++;
            }
         }

         this.inventory = new int[this.totals.size()];

         for (int i = 0; i < this.totals.size(); i++) {
            for (int slot = 0; slot < 36; slot++) {
               ItemStack held = this.mc.thePlayer.inventory.getStackInSlot(slot);
               ItemStack wanted = this.totals.get(i);
               if (held != null && held.isItemEqual(wanted) && ItemStack.areItemStackTagsEqual(held, wanted)) {
                  this.inventory[i] = this.inventory[i] + held.stackSize;
               }
            }
         }
      }
   }

   public void updateScreen() {
      ProjectorSettings current = ItemProjector.settings(this.mc.thePlayer == null ? null : this.mc.thePlayer.getCurrentEquippedItem());
      if (current != null
         && this.mc.theWorld == this.sessionWorld
         && this.mc.thePlayer.inventory.currentItem == this.sessionSlot
         && this.sessionSettings.sameAs(current)) {
         this.search.updateCursorCounter();
         if (++this.age % 10 == 0) {
            this.updateMaterials();
         }

         for (Object raw : this.buttonList) {
            GuiButton button = (GuiButton)raw;
            if (button.id != 1) {
               button.enabled = this.selected != null;
            }
         }
      } else {
         this.mc.displayGuiScreen(null);
      }
   }

   public void drawScreen(int mx, int my, float partial) {
      this.drawDefaultBackground();
      GL11.glColor4f(1F, 1F, 1F, 1F);
      this.mc.getTextureManager().bindTexture(TEXTURE);
      if (this.selected != null) {
         // Name tab above the screen, as upstream.
         this.drawTexturedModalRect(this.left + 28, this.top - 15, 0, 166, 200, 13);
         String name = this.fontRendererObj.trimStringToWidth(displayName(this.selected), 190);
         this.fontRendererObj.drawString(name, this.left + 128 - this.fontRendererObj.getStringWidth(name) / 2, this.top - 12, 0x3F3F3F);
         GL11.glColor4f(1F, 1F, 1F, 1F);
         this.mc.getTextureManager().bindTexture(TEXTURE);
      }
      this.drawTexturedModalRect(this.left, this.top, 0, 0, W, H);
      this.search.drawTextBox();
      if (this.search.getText().isEmpty() && !this.search.isFocused()) {
         this.fontRendererObj.drawString(tr("search"), this.left + 25, this.top + 16, 0x8080A0);
      }

      List<String> tooltip = new ArrayList<>();
      for (int row = 0; row < this.rows() && this.scroll + row < this.visible.size(); row++) {
         ProjectorTemplate template = this.visible.get(this.scroll + row);
         int y = this.top + LIST_Y + row * ROW;
         boolean hover = mx >= this.left + LIST_X && mx < this.left + LIST_X + 89 && my >= y && my < y + ROW;
         if (template == this.selected) {
            drawRect(this.left + LIST_X, y, this.left + LIST_X + 89, y + ROW, 0x407F7FFF);
         }
         this.fontRendererObj.drawString(
            this.fontRendererObj.trimStringToWidth(displayName(template), 87), this.left + LIST_X + 1, y + 1, hover ? 0x7F7FFF : (template == this.selected ? 0x3F3FBF : 0)
         );
      }

      // Facing letter between the mirror and rotate buttons.
      String dir = "SWNE".substring(this.rotation & 3, (this.rotation & 3) + 1);
      this.drawCenteredString(this.fontRendererObj, dir, this.left + 120, this.top + 83, 0xFFFFFF);
      if (mx >= this.left + 115 && mx < this.left + 125 && my >= this.top + 82 && my < this.top + 92) {
         tooltip.add(tr("rotation") + " " + this.rotation * 90 + "\u00b0" + (this.mirror ? " | " + tr("mirror") : ""));
      }

      int right = this.left + VIEW_X;
      boolean header = mx >= right && mx < right + VIEW_W && my >= this.top + 6 && my < this.top + VIEW_Y;
      this.drawCenteredString(this.fontRendererObj, tr(this.materials ? "materials" : "model"), right + VIEW_W / 2, this.top + 7, header ? 0xFFFF80 : 0xFFFFFF);
      if (header) {
         tooltip.add(tr(this.materials ? "show_model" : "show_materials"));
      }
      if (this.selected != null) {
         if (this.materials) {
            this.drawMaterials(right, VIEW_W);
         } else {
            this.drawPreview(right, VIEW_W, partial);
         }
         String layerName = this.layer < 0 ? tr("auto") : tr("layer") + " " + (this.layer + 1) + "/" + this.selected.sizeY;
         this.drawCenteredString(this.fontRendererObj, layerName, right + VIEW_W / 2, this.top + VIEW_Y + VIEW_H - 11, 0xC0D8FF);
         if (!this.materials && mx >= right && mx < right + VIEW_W && my >= this.top + VIEW_Y && my < this.top + VIEW_Y + VIEW_H) {
            tooltip.add(tr("layer_hint"));
         }
      } else {
         this.fontRendererObj.drawSplitString(tr("select"), right + 6, this.top + 70, VIEW_W - 12, 0xFFFFFF);
      }

      super.drawScreen(mx, my, partial);
      for (Object raw : this.buttonList) {
         if (raw instanceof IconButton && ((IconButton)raw).hovered()) {
            tooltip.add(((IconButton)raw).tip);
         }
      }
      if (!tooltip.isEmpty()) {
         this.func_146283_a(tooltip, mx, my);
      }
   }

   private void drawMaterials(int right, int rw) {
      int max = (VIEW_H - 16) / 11;
      this.materialScroll = Math.min(this.materialScroll, Math.max(0, this.totals.size() - max));

      for (int row = 0; row < max && this.materialScroll + row < this.totals.size(); row++) {
         int i = this.materialScroll + row;
         ItemStack item = this.totals.get(i);
         int y = this.top + VIEW_Y + 3 + row * 11;
         String quantity = this.inventory[i] + "/" + item.stackSize;
         int qw = this.fontRendererObj.getStringWidth(quantity);
         this.fontRendererObj.drawString(this.fontRendererObj.trimStringToWidth(item.getDisplayName(), Math.max(16, rw - qw - 10)), right + 3, y, 0xFFFFFF);
         this.fontRendererObj.drawString(quantity, right + rw - qw - 3, y, this.inventory[i] >= item.stackSize ? 0x7FFF7F : 0xFFB070);
      }
   }

   private void drawPreview(int right, int rw, float partial) {
      int py = this.top + VIEW_Y;
      int ph = VIEW_H - 12;
      GL11.glPushAttrib(549185);
      GL11.glPushMatrix();

      try {
         ScaledResolution resolution = new ScaledResolution(this.mc, this.mc.displayWidth, this.mc.displayHeight);
         int scale = resolution.getScaleFactor();
         GL11.glEnable(3089);
         GL11.glScissor(right * scale, this.mc.displayHeight - (py + ph) * scale, rw * scale, ph * scale);
         GL11.glClear(256);
         GL11.glEnable(2929);
         GL11.glDepthMask(true);
         RenderHelper.enableGUIStandardItemLighting();
         double unit = Math.min((double)rw / (Math.max(this.selected.sizeX, this.selected.sizeZ) + 2), (double)ph / (this.selected.sizeY + 3));
         GL11.glTranslated(right + rw / 2.0, py + ph / 2.0, 120.0);
         GL11.glScaled(unit, -unit, unit);
         GL11.glRotatef(25.0F, 1.0F, 0.0F, 0.0F);
         GL11.glRotatef(45.0F - (this.age + partial) * 1.5F, 0.0F, 1.0F, 0.0F);
         ProjectorRenderer.preview(this.selected, this.rotation, this.mirror, this.layer);
      } finally {
         GL11.glPopMatrix();
         GL11.glPopAttrib();
      }

      this.fontRendererObj.drawString(this.selected.sizeX + " x " + this.selected.sizeY + " x " + this.selected.sizeZ, right + 3, py + 3, 0xC0D8FF);
   }

   protected void keyTyped(char letter, int code) {
      if (this.search.textboxKeyTyped(letter, code)) {
         this.rebuild();
      } else {
         super.keyTyped(letter, code);
      }
   }

   protected void mouseClicked(int mx, int my, int button) {
      this.search.mouseClicked(mx, my, button);
      if (button == 0 && mx >= this.left + VIEW_X && mx < this.left + VIEW_X + VIEW_W && my >= this.top + 6 && my < this.top + VIEW_Y) {
         this.materials = !this.materials;
         this.mc.getSoundHandler().playSound(net.minecraft.client.audio.PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1.0F));
      }
      if (button == 0 && mx >= this.left + LIST_X && mx < this.left + LIST_X + 89 && my >= this.top + LIST_Y && my < this.top + LIST_Y + this.rows() * ROW) {
         int index = this.scroll + (my - this.top - LIST_Y) / ROW;
         if (index >= 0 && index < this.visible.size()) {
            this.selected = this.visible.get(index);
            this.layer = -1;
            this.updateMaterials();
         }
      }

      super.mouseClicked(mx, my, button);
   }

   public void handleMouseInput() {
      super.handleMouseInput();
      int wheel = Mouse.getEventDWheel();
      if (wheel != 0) {
         int mx = Mouse.getEventX() * this.width / this.mc.displayWidth;
         if (mx >= this.left + VIEW_X) {
            if (this.materials) {
               this.materialScroll = Math.max(0, Math.min(Math.max(0, this.totals.size() - (VIEW_H - 16) / 11), this.materialScroll + (wheel > 0 ? -1 : 1)));
            } else if (this.selected != null) {
               // Wheel over the blueprint walks the layers: auto, 1..N.
               this.layer = wheel > 0 ? (this.layer + 1 >= this.selected.sizeY ? -1 : this.layer + 1) : Math.max(-1, this.layer - 1);
            }
         } else {
            this.scroll = Math.max(0, Math.min(Math.max(0, this.visible.size() - this.rows()), this.scroll + (wheel > 0 ? -1 : 1)));
         }
      }
   }

   protected void actionPerformed(GuiButton button) {
      ProjectorSettings current = ItemProjector.settings(this.mc.thePlayer == null ? null : this.mc.thePlayer.getCurrentEquippedItem());
      if (current == null
         || this.mc.theWorld != this.sessionWorld
         || this.mc.thePlayer.inventory.currentItem != this.sessionSlot
         || this.sessionSettings == null
         || !this.sessionSettings.sameAs(current)) {
         this.mc.displayGuiScreen(null);
      } else if (button.id == 1) {
         this.mc.displayGuiScreen(null);
      } else if (button.id == 8) {
         this.materials = false;
      } else if (button.id == 9) {
         this.materials = true;
      } else if (this.selected != null) {
         if (button.id == 2) {
            ProjectorClient.send(0, this.selected.id, this.rotation, this.mirror, this.layer);
            this.mc.displayGuiScreen(null);
         } else if (button.id == 3) {
            this.rotation = this.rotation + 3 & 3;
         } else if (button.id == 4) {
            this.rotation = this.rotation + 1 & 3;
         } else if (button.id == 5) {
            this.mirror = !this.mirror;
         } else if (button.id == 6) {
            this.layer = Math.max(-1, this.layer - 1);
         } else if (button.id == 7) {
            this.layer = this.layer + 1 >= this.selected.sizeY ? -1 : this.layer + 1;
         }
      }
   }

   public boolean doesGuiPauseGame() {
      return false;
   }
}
