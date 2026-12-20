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
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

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
      this.xSize = 176;
      this.ySize = 190;
   }

   public void initGui() {
      super.initGui();
      this.rebuildButtons();
   }

   private void rebuildButtons() {
      this.buttonList.clear();
      if (!this.editing) {
         this.buttonList.add(new GuiButton(10, this.guiLeft + 120, this.guiTop + 5, 48, 16, tr("grid.open")));
      } else {
         this.buttonList.add(new GuiButton(11, this.guiLeft + 8, this.guiTop + 168, 38, 17, tr("grid.save")));
         this.buttonList.add(new GuiButton(12, this.guiLeft + 49, this.guiTop + 168, 38, 17, tr("grid.reset")));
         this.buttonList.add(new GuiButton(14, this.guiLeft + 90, this.guiTop + 168, 38, 17, tr("grid.vertical")));
         this.buttonList.add(new GuiButton(13, this.guiLeft + 131, this.guiTop + 168, 37, 17, tr("grid.back")));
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

         int gx = mouseX - this.guiLeft - 19;
         int gz = mouseY - this.guiTop - 24;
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
      } else {
         this.drawDefaultBackground();
         drawRect(this.guiLeft, this.guiTop, this.guiLeft + this.xSize, this.guiTop + this.ySize, -15260629);
         drawRect(this.guiLeft + 3, this.guiTop + 3, this.guiLeft + this.xSize - 3, this.guiTop + 21, -13942195);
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
         this.fontRendererObj.drawString(this.fontRendererObj.trimStringToWidth(label, 160), this.guiLeft + 8, this.guiTop + 8, 15003888);
         int left = this.guiLeft + 19;
         int top = this.guiTop + 24;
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

   protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
      drawRect(this.guiLeft, this.guiTop, this.guiLeft + this.xSize, this.guiTop + this.ySize, -15260629);
      drawRect(this.guiLeft + 3, this.guiTop + 3, this.guiLeft + this.xSize - 3, this.guiTop + 24, -13942195);
      drawRect(this.guiLeft + 25, this.guiTop + 41, this.guiLeft + 43, this.guiTop + 59, -9206390);
      drawRect(this.guiLeft + 26, this.guiTop + 42, this.guiLeft + 42, this.guiTop + 58, -15984868);

      for (int row = 0; row < 4; row++) {
         int y = row == 3 ? 166 : 108 + row * 18;

         for (int column = 0; column < 9; column++) {
            int x = 8 + column * 18;
            drawRect(this.guiLeft + x - 1, this.guiTop + y - 1, this.guiLeft + x + 17, this.guiTop + y + 17, -11377813);
            drawRect(this.guiLeft + x, this.guiTop + y, this.guiLeft + x + 16, this.guiTop + y + 16, -14338754);
         }
      }

      drawRect(this.guiLeft + 8, this.guiTop + 86, this.guiLeft + 168, this.guiTop + 91, -15984868);
      int width = this.container.target <= 0 ? 0 : (int)Math.min(160L, 160L * this.container.progress / this.container.target);
      drawRect(this.guiLeft + 8, this.guiTop + 86, this.guiLeft + 8 + width, this.guiTop + 91, -2381753);
   }

   protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
      this.fontRendererObj.drawString(this.fontRendererObj.trimStringToWidth(tr("title"), 106), 9, 10, 15003888);
      this.fontRendererObj.drawString(tr("pipes"), 10, 29, 11058629);
      this.fontRendererObj.drawString(this.container.energy + " / 16000 RF", 52, 30, 15003888);
      Fluid fluid = FluidRegistry.getFluid(this.container.fluidId);
      String fluidName = fluid == null ? tr("empty") : fluid.getLocalizedName(new FluidStack(fluid, 1));
      this.fontRendererObj.drawString(this.fontRendererObj.trimStringToWidth(fluidName, 115), 52, 42, 11058629);
      this.fontRendererObj.drawString(this.container.fluidAmount + " / 8000 mB", 52, 54, 15003888);
      this.fontRendererObj.drawString(tr("progress") + " " + this.container.progress + "/" + this.container.target, 8, 73, 15003888);
      String status = this.container.machine.getStatusText();
      String label = StatCollector.canTranslate(status) ? StatCollector.translateToLocal(status) : status;
      this.fontRendererObj.drawString(this.fontRendererObj.trimStringToWidth(label, 160), 8, 96, 14395463);
   }

   private void addTooltip(List<String> lines, String text) {
      int wrapWidth = Math.max(80, Math.min(150, this.width - 24));
      lines.addAll(this.fontRendererObj.listFormattedStringToWidth(text, wrapWidth));
   }

   private static String tr(String suffix) {
      return StatCollector.translateToLocal("gui.immersivepetroleum.derrick." + suffix);
   }
}
