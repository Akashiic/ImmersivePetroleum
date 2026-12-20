package flaxbeard.immersivepetroleum.client.gui;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.gui.ContainerDerrick;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickGrid;
import flaxbeard.immersivepetroleum.common.network.DerrickGridMessage;
import flaxbeard.immersivepetroleum.common.network.DerrickNetwork;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;

@SideOnly(Side.CLIENT)
public final class GuiDerrick extends GuiContainer {
   private static final int GRID_X = 19;
   private static final int GRID_Y = 24;
   private static final int CELL_SCALE = 2;
   private final ContainerDerrick container;
   private boolean editing;
   private boolean dirty;
   private boolean pending;
   private boolean timedOut;
   private long pendingSince;
   private int observedSnapshot = -1;
   private int baseRevision;
   private DerrickGrid draft;
   private final List<Integer> visiblePipes = new ArrayList<>(35);

   public GuiDerrick(ContainerDerrick container) {
      super(container);
      this.container = container;
      this.xSize = 200;
      this.ySize = 164;
   }

   // The pipe grid editor is its own 176x190 panel, centred on the screen.
   private int editLeft() {
      return (this.width - 176) / 2;
   }

   private int editTop() {
      return (this.height - 190) / 2;
   }

   public void initGui() {
      super.initGui();
      this.rebuildButtons();
   }

   private void rebuildButtons() {
      this.buttonList.clear();
      if (!this.editing) {
         this.buttonList.add(new GuiButton(10, this.guiLeft + 125, this.guiTop + 52, 50, 20, tr("grid.open")));
      } else {
         int l = this.editLeft();
         int t = this.editTop();
         this.buttonList.add(new GuiButton(11, l + 8, t + 168, 38, 17, tr("grid.save")));
         this.buttonList.add(new GuiButton(12, l + 49, t + 168, 38, 17, tr("grid.reset")));
         this.buttonList.add(new GuiButton(14, l + 90, t + 168, 38, 17, tr("grid.vertical")));
         this.buttonList.add(new GuiButton(13, l + 131, t + 168, 37, 17, tr("grid.back")));
      }
   }

   public void updateScreen() {
      super.updateScreen();
      if (this.editing && this.container.gridSnapshotReady && this.observedSnapshot != this.container.gridSnapshotSequence) {
         this.observedSnapshot = this.container.gridSnapshotSequence;
         if (this.pending || !this.dirty) {
            if (!this.dirty || this.container.gridResult == 1) {
               this.resetDraft();
            }

            this.pending = false;
            this.timedOut = false;
         }
      }

      if (this.pending && System.nanoTime() - this.pendingSince > 5000000000L) {
         this.pending = false;
         this.timedOut = true;
      }

      for (Object raw : this.buttonList) {
         GuiButton button = (GuiButton)raw;
         if (button.id == 10) {
            button.enabled = this.container.gridSnapshotReady;
         } else if (button.id == 11) {
            button.enabled = this.canEdit() && this.dirty && this.baseRevision == this.container.gridRevision;
         } else if (button.id == 14) {
            button.enabled = this.canEdit();
         } else if (button.id == 12) {
            button.enabled = this.container.gridSnapshotReady && !this.pending;
         }
      }
   }

   private boolean canEdit() {
      return this.container.gridSnapshotReady && this.container.gridEditable && !this.pending;
   }

   private void resetDraft() {
      this.draft = this.container.getGridSnapshot();
      this.baseRevision = this.container.gridRevision;
      this.dirty = false;
      this.timedOut = false;
      this.cacheVisiblePipes();
   }

   private void cacheVisiblePipes() {
      this.visiblePipes.clear();
      if (this.draft != null && !this.draft.isEmpty()) {
         for (int z = 0; z < 69; z++) {
            for (int x = 0; x < 69; x++) {
               if (this.draft.get(x, z) != 0) {
                  this.visiblePipes.add(z * 69 + x);
               }
            }
         }
      } else {
         this.visiblePipes.add(2380);
      }
   }

   protected void actionPerformed(GuiButton button) {
      if (button.enabled) {
         if (button.id == 10) {
            this.editing = true;
            this.resetDraft();
            this.observedSnapshot = this.container.gridSnapshotSequence;
            this.rebuildButtons();
         } else if (button.id == 13) {
            this.editing = false;
            this.rebuildButtons();
         } else if (button.id == 12) {
            this.resetDraft();
         } else if (button.id == 14 && this.canEdit()) {
            this.draft = null;
            this.dirty = true;
            this.cacheVisiblePipes();
         } else if (button.id == 11 && this.canEdit() && this.baseRevision == this.container.gridRevision) {
            DerrickNetwork.send(new DerrickGridMessage(this.container.windowId, this.container.gridSessionToken, this.baseRevision, this.draft));
            this.pending = true;
            this.timedOut = false;
            this.pendingSince = System.nanoTime();
         }
      }
   }

   protected void mouseClicked(int mouseX, int mouseY, int button) {
      if (!this.editing) {
         super.mouseClicked(mouseX, mouseY, button);
      } else if (button == 0) {
         for (Object raw : this.buttonList) {
            GuiButton control = (GuiButton)raw;
            if (control.mousePressed(this.mc, mouseX, mouseY)) {
               this.actionPerformed(control);
               return;
            }
         }

         int gx = mouseX - this.editLeft() - 19;
         int gz = mouseY - this.editTop() - 24;
         if (this.canEdit() && gx >= 0 && gz >= 0 && gx < 138 && gz < 138) {
            DerrickGrid current = this.draft == null ? DerrickGrid.empty() : this.draft;
            this.draft = current.clicked(gx / 2, gz / 2);
            this.dirty = true;
            this.timedOut = false;
            this.cacheVisiblePipes();
         }
      }
   }

   protected void mouseMovedOrUp(int x, int y, int button) {
      if (!this.editing) {
         super.mouseMovedOrUp(x, y, button);
      }
   }

   protected void mouseClickMove(int x, int y, int button, long duration) {
      if (!this.editing) {
         super.mouseClickMove(x, y, button, duration);
      }
   }

   protected void keyTyped(char character, int keyCode) {
      if (!this.editing) {
         super.keyTyped(character, keyCode);
      } else {
         if (keyCode == 1 || keyCode == this.mc.gameSettings.keyBindInventory.getKeyCode()) {
            this.editing = false;
            this.rebuildButtons();
         }
      }
   }

   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      if (!this.editing) {
         super.drawScreen(mouseX, mouseY, partialTicks);
         this.drawTooltips(mouseX, mouseY);
      } else {
         this.drawDefaultBackground();
         drawRect(this.editLeft(), this.editTop(), this.editLeft() + 176, this.editTop() + 190, -15260629);
         drawRect(this.editLeft() + 3, this.editTop() + 3, this.editLeft() + 176 - 3, this.editTop() + 21, -13942195);
         String label = !this.container.gridEditable
            ? tr("grid.locked")
            : (
               this.pending
                  ? tr("grid.pending")
                  : (
                     this.timedOut
                        ? tr("grid.timeout")
                        : (
                           this.dirty && this.baseRevision != this.container.gridRevision
                              ? tr("grid.conflict")
                              : (this.dirty ? tr("grid.unsaved") : tr("grid.title"))
                        )
                  )
            );
         this.fontRendererObj.drawString(this.fontRendererObj.trimStringToWidth(label, 160), this.editLeft() + 8, this.editTop() + 8, 15003888);
         int left = this.editLeft() + 19;
         int top = this.editTop() + 24;
         drawRect(left - 1, top - 1, left + 139, top + 139, -9206390);
         drawRect(left, top, left + 138, top + 138, -15984868);

         for (int step = 0; step < 69; step += 17) {
            drawRect(left + step * 2, top, left + step * 2 + 1, top + 138, -14665663);
            drawRect(left, top + step * 2, left + 138, top + step * 2 + 1, -14665663);
         }

         for (Integer cell : this.visiblePipes) {
            int x = cell % 69;
            int z = cell / 69;
            int type = this.draft != null && !this.draft.isEmpty() ? this.draft.get(x, z) : 3;
            int color = type == 3 ? -805043 : (type == 2 ? -11151408 : -4337449);
            drawRect(left + x * 2, top + z * 2, left + x * 2 + 2, top + z * 2 + 2, color);
         }

         this.fontRendererObj.drawString("N", left + 64, top + 2, 7441816);
         this.fontRendererObj.drawString("S", left + 64, top + 128, 7441816);
         this.fontRendererObj.drawString("W", left + 2, top + 64, 7441816);
         this.fontRendererObj.drawString("E", left + 128, top + 64, 7441816);

         for (Object raw : this.buttonList) {
            ((GuiButton)raw).drawButton(this.mc, mouseX, mouseY);
         }

         int gx = mouseX - left;
         int gz = mouseY - top;
         if (gx >= 0 && gz >= 0 && gx < 138 && gz < 138) {
            int x = gx / 2;
            int z = gz / 2;
            drawRect(left + x * 2, top + z * 2, left + x * 2 + 2, top + z * 2 + 2, -1426063361);
            List<String> tooltip = new ArrayList<>();
            this.addTooltip(tooltip, "X: " + (this.container.machine.xCoord + x - 34) + "  Z: " + (this.container.machine.zCoord + z - 34));
            int additional = this.draft != null && !this.draft.isEmpty() ? this.visiblePipes.size() : 0;
            this.addTooltip(tooltip, tr("grid.length") + " " + (384 + additional));
            this.addTooltip(tooltip, tr("grid.help"));
            this.addTooltip(tooltip, tr("grid.perforations"));
            this.drawHoveringText(tooltip, mouseX, mouseY, this.fontRendererObj);
         }
      }
   }

   private static final ResourceLocation TEXTURE = new ResourceLocation("immersivepetroleum", "textures/gui/derrick.png");
   private static final ResourceLocation SLOT_FRAME = new ResourceLocation("immersivepetroleum", "textures/gui/distillation.png");
   private static final int TANK_X = 9;
   private static final int TANK_Y = 14;
   private static final int ENERGY_X = 183;
   private static final int ENERGY_Y = 17;
   private static final int NIXIE = 0xFF9900;
   private static final int ERROR = 0xE14A4A;

   protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
      GuiParts.background(TEXTURE, this.guiLeft, this.guiTop, this.xSize, this.ySize);
      // Pipe slot frame, borrowed from the bucket frame of the distillation texture.
      GuiParts.bind(SLOT_FRAME);
      GuiParts.blit(this.guiLeft + 90, this.guiTop + 53, 10, 15, 20, 20, 256, 256);
      GuiParts.tank(this.guiLeft + TANK_X, this.guiTop + TANK_Y, this.container.fluidId, this.container.fluidAmount, 8000);
      GuiParts.energy(this.guiLeft + ENERGY_X, this.guiTop + ENERGY_Y, this.container.energy, 16000);
   }

   protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
      // Info screen in the upstream nixie-tube colour, centred on x 118.
      String status = this.container.machine.getStatusText();
      String label = StatCollector.canTranslate(status) ? StatCollector.translateToLocal(status) : status;
      String key = status.substring(status.lastIndexOf('.') + 1);
      boolean problem = key.startsWith("need_") || key.startsWith("no_") || key.equals("disabled") || key.equals("flooded")
         || key.equals("quarantined") || key.equals("concrete_purged") || key.equals("physical_blocked") || key.equals("spilling");
      List<String> lines = this.fontRendererObj.listFormattedStringToWidth(label, 110);
      int line = 0;
      for (int i = 0; i < lines.size() && i < 3; i++) {
         this.centred(lines.get(i), line++, problem ? ERROR : NIXIE);
      }
      if (this.container.target > 0) {
         long pct = 100L * Math.max(0, this.container.progress) / this.container.target;
         this.centred(tr("progress") + " " + pct + "%", Math.max(line, 3), NIXIE);
      }
   }

   private void centred(String text, int line, int color) {
      this.fontRendererObj.drawString(text, (int)(118.5F - this.fontRendererObj.getStringWidth(text) / 2F), 10 + 9 * line, color);
   }

   private void drawTooltips(int mouseX, int mouseY) {
      List<String> tooltip = new ArrayList<>();
      if (GuiParts.inside(mouseX, mouseY, this.guiLeft + TANK_X, this.guiTop + TANK_Y, GuiParts.TANK_W, GuiParts.TANK_H)) {
         GuiParts.fluidTooltip(tooltip, null, this.container.fluidId, this.container.fluidAmount, 8000);
      } else if (GuiParts.inside(mouseX, mouseY, this.guiLeft + ENERGY_X, this.guiTop + ENERGY_Y, GuiParts.ENERGY_W, GuiParts.ENERGY_H)) {
         tooltip.add(this.container.energy + "/16000 RF");
      } else if (GuiParts.inside(mouseX, mouseY, this.guiLeft + 92, this.guiTop + 55, 16, 16) && !this.container.getSlot(0).getHasStack()) {
         tooltip.add(tr("pipes"));
      }
      if (!tooltip.isEmpty()) {
         this.drawHoveringText(tooltip, mouseX, mouseY, this.fontRendererObj);
      }
   }

   private void addTooltip(List<String> lines, String text) {
      int wrapWidth = Math.max(80, Math.min(150, this.width - 24));
      lines.addAll(this.fontRendererObj.listFormattedStringToWidth(text, wrapWidth));
   }

   private static String tr(String suffix) {
      return StatCollector.translateToLocal("gui.immersivepetroleum.derrick." + suffix);
   }
}
