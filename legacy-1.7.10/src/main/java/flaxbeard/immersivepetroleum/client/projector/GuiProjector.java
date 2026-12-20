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
      this.panelW = Math.min(420, this.width - 12);
      this.panelH = Math.min(250, this.height - 12);
      this.left = (this.width - this.panelW) / 2;
      this.top = (this.height - this.panelH) / 2;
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
         this.all.sort((a, b) -> a.id.compareToIgnoreCase(b.id));
         this.search = new GuiTextField(this.fontRendererObj, this.left + 10, this.top + 31, 112, 16);
         this.search.setMaxStringLength(64);
         this.search.setText(this.filter);
         this.buttonList.clear();
         int right = this.left + 132;
         int rw = this.panelW - 142;
         this.buttonList.add(new GuiButton(1, this.left + 8, this.top + this.panelH - 25, 55, 18, tr("cancel")));
         this.buttonList.add(new GuiButton(2, this.left + this.panelW - 83, this.top + this.panelH - 25, 75, 18, tr("confirm")));
         this.buttonList.add(new GuiButton(3, right, this.top + this.panelH - 73, 28, 18, "<"));
         this.buttonList.add(new GuiButton(4, right + 30, this.top + this.panelH - 73, 28, 18, ">"));
         this.buttonList.add(new GuiButton(5, right + 62, this.top + this.panelH - 73, Math.max(50, rw - 62), 18, tr("mirror")));
         this.buttonList.add(new GuiButton(6, right, this.top + this.panelH - 51, 25, 18, "-"));
         this.buttonList.add(new GuiButton(7, right + rw - 25, this.top + this.panelH - 51, 25, 18, "+"));
         this.buttonList.add(new GuiButton(8, right, this.top + 27, Math.max(60, rw / 2 - 2), 18, tr("model")));
         this.buttonList.add(new GuiButton(9, right + rw / 2 + 2, this.top + 27, Math.max(60, rw / 2 - 2), 18, tr("materials")));
         this.rebuild();
         this.updateMaterials();
      }
   }

   private static String tr(String key) {
      return StatCollector.translateToLocal("projector.immersivepetroleum." + key);
   }

   private void rebuild() {
      this.filter = this.search.getText();
      this.visible = new ArrayList<>();
      String lower = this.filter.toLowerCase(Locale.ROOT);

      for (ProjectorTemplate template : this.all) {
         if (template.id.toLowerCase(Locale.ROOT).contains(lower)) {
            this.visible.add(template);
         }
      }

      this.scroll = Math.min(this.scroll, Math.max(0, this.visible.size() - this.rows()));
   }

   private int rows() {
      return Math.max(1, (this.panelH - 84) / 17);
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
            if (button.id != 1 && button.id != 8 && button.id != 9) {
               button.enabled = this.selected != null;
            }
         }
      } else {
         this.mc.displayGuiScreen(null);
      }
   }

   public void drawScreen(int mx, int my, float partial) {
      this.drawDefaultBackground();
      drawRect(this.left, this.top, this.left + this.panelW, this.top + this.panelH, -233168343);
      drawRect(this.left, this.top, this.left + this.panelW, this.top + 23, -14468026);
      drawRect(this.left + 127, this.top + 27, this.left + 128, this.top + this.panelH - 31, -12955560);
      this.drawString(this.fontRendererObj, tr("title"), this.left + 10, this.top + 8, 11136247);
      String count = this.all.size() + " " + tr("structures");
      this.drawString(this.fontRendererObj, count, this.left + this.panelW - this.fontRendererObj.getStringWidth(count) - 10, this.top + 8, 10861248);
      this.search.drawTextBox();

      for (int row = 0; row < this.rows() && this.scroll + row < this.visible.size(); row++) {
         ProjectorTemplate template = this.visible.get(this.scroll + row);
         int y = this.top + 52 + row * 17;
         if (template == this.selected) {
            drawRect(this.left + 8, y - 2, this.left + 123, y + 14, -13544349);
         }

         this.drawString(
            this.fontRendererObj, this.fontRendererObj.trimStringToWidth(template.id, 108), this.left + 11, y + 2, template == this.selected ? 15138047 : 11254723
         );
      }

      int right = this.left + 132;
      int rw = this.panelW - 142;
      if (this.selected != null) {
         if (this.materials) {
            this.drawMaterials(right, rw);
         } else {
            this.drawPreview(right, rw, partial);
         }

         String layerName = this.layer < 0 ? tr("auto") : tr("layer") + " " + (this.layer + 1) + "/" + this.selected.sizeY;
         this.drawCenteredString(this.fontRendererObj, layerName, right + rw / 2, this.top + this.panelH - 46, 12245218);
      } else {
         this.drawCenteredString(this.fontRendererObj, tr("select"), right + rw / 2, this.top + 80, 10861248);
      }

      super.drawScreen(mx, my, partial);
   }

   private void drawMaterials(int right, int rw) {
      int max = Math.max(1, (this.panelH - 134) / 13);
      this.materialScroll = Math.min(this.materialScroll, Math.max(0, this.totals.size() - max));

      for (int row = 0; row < max && this.materialScroll + row < this.totals.size(); row++) {
         int i = this.materialScroll + row;
         ItemStack item = this.totals.get(i);
         int y = this.top + 51 + row * 13;
         String quantity = this.inventory[i] + "/" + item.stackSize;
         int qw = this.fontRendererObj.getStringWidth(quantity);
         this.drawString(this.fontRendererObj, this.fontRendererObj.trimStringToWidth(item.getDisplayName(), Math.max(16, rw - qw - 8)), right, y, 13951205);
         this.drawString(this.fontRendererObj, quantity, right + rw - qw, y, this.inventory[i] >= item.stackSize ? 6807200 : 16761722);
      }

      if (this.totals.size() > max) {
         this.drawString(
            this.fontRendererObj,
            this.materialScroll + 1 + "-" + Math.min(this.materialScroll + max, this.totals.size()) + " / " + this.totals.size() + " " + tr("scroll"),
            right,
            this.top + this.panelH - 89,
            10729150
         );
      }
   }

   private void drawPreview(int right, int rw, float partial) {
      int py = this.top + 48;
      int ph = Math.max(1, this.panelH - 125);
      drawRect(right, py, right + rw, py + ph, -15656158);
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
         GL11.glRotatef(22.0F, 1.0F, 0.0F, 0.0F);
         GL11.glRotatef(35.0F + (this.age + partial) * 0.3F, 0.0F, 1.0F, 0.0F);
         ProjectorRenderer.preview(this.selected, this.rotation, this.mirror, this.layer);
      } finally {
         GL11.glPopMatrix();
         GL11.glPopAttrib();
      }

      this.drawString(
         this.fontRendererObj,
         this.selected.sizeX + " x " + this.selected.sizeY + " x " + this.selected.sizeZ + " | " + this.rotation * 90 + "°" + (this.mirror ? " M" : ""),
         right + 4,
         py + 4,
         9750232
      );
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
      if (button == 0 && mx >= this.left + 8 && mx < this.left + 124 && my >= this.top + 52 && my < this.top + 52 + this.rows() * 17) {
         int index = this.scroll + (my - this.top - 52) / 17;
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
         if (this.materials && mx >= this.left + 132) {
            this.materialScroll = Math.max(
               0, Math.min(Math.max(0, this.totals.size() - Math.max(1, (this.panelH - 134) / 13)), this.materialScroll + (wheel > 0 ? -1 : 1))
            );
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
