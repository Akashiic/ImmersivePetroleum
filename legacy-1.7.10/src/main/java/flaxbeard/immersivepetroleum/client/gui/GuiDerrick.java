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
   // Upstream DerrickSettingsScreen: 158x176 derrick_settings.png panel, 69x69 grid at (10,10), scale 2.
   public static final int EDIT_W = 158;
   public static final int EDIT_H = 176;
   public static final int GRID_X = 10;
   public static final int GRID_Y = 10;
   private static final ResourceLocation SETTINGS = new ResourceLocation("immersivepetroleum", "textures/gui/derrick_settings.png");
   private net.minecraft.client.renderer.texture.DynamicTexture gridPixels;
   private ResourceLocation gridTexture;
   private boolean gridChanged = true;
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

   // The pipe grid editor is its own panel, centred on the screen like upstream.
   private int editLeft() {
      return (this.width - EDIT_W) / 2;
   }

   private int editTop() {
      return (this.height - EDIT_H) / 2;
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
         int c = l + EDIT_W / 2;
         this.buttonList.add(new GuiButton(11, c - 65, t + EDIT_H - 25, 40, 20, tr("grid.save")));
         this.buttonList.add(new GuiButton(12, c - 20, t + EDIT_H - 25, 40, 20, tr("grid.reset")));
         this.buttonList.add(new GuiButton(13, c + 25, t + EDIT_H - 25, 40, 20, tr("grid.back")));
         // 1.7.10 extra: clear the route back to a straight vertical well.
         this.buttonList.add(new GuiButton(14, c - 30, t + EDIT_H + 2, 60, 20, tr("grid.vertical")));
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
      this.gridChanged = true;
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

         int gx = mouseX - this.editLeft() - GRID_X;
         int gz = mouseY - this.editTop() - GRID_Y;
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
         org.lwjgl.opengl.GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
         this.mc.getTextureManager().bindTexture(SETTINGS);
         this.drawTexturedModalRect(this.editLeft(), this.editTop(), 0, 0, EDIT_W, EDIT_H);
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
         String shown = this.fontRendererObj.trimStringToWidth(label, 240);
         this.fontRendererObj.drawStringWithShadow(shown, this.editLeft() + (EDIT_W - this.fontRendererObj.getStringWidth(shown)) / 2, this.editTop() - 11, 0xE0E0E0);
         int left = this.editLeft() + GRID_X;
         int top = this.editTop() + GRID_Y;
         this.drawGrid(left, top);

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
            int type = this.draft != null && !this.draft.isEmpty() ? this.draft.get(x, z) : (x == 34 && z == 34 ? 3 : 0);
            if (Math.abs(x - 34) <= 2 && Math.abs(z - 34) <= 2 && type == 0) {
               this.addTooltip(tooltip, tr("grid.center"));
            } else if (type == 1) {
               this.addTooltip(tooltip, tr("grid.pipe.normal"));
            } else if (type == 2) {
               this.addTooltip(tooltip, tr("grid.pipe.perforated"));
            } else if (type == 3) {
               this.addTooltip(tooltip, tr("grid.pipe.perforated_fixed"));
            }
            this.addTooltip(tooltip, "X: " + (this.container.machine.xCoord + x - 34) + "  Z: " + (this.container.machine.zCoord + z - 34));
            int additional = this.draft != null && !this.draft.isEmpty() ? this.visiblePipes.size() : 0;
            this.addTooltip(tooltip, tr("grid.length") + " " + (384 + additional));
            this.addTooltip(tooltip, tr("grid.help"));
            this.addTooltip(tooltip, tr("grid.perforations"));
            this.drawHoveringText(tooltip, mouseX, mouseY, this.fontRendererObj);
         }
      }
   }

   /** Upstream PipeConfig: surface map colours (checkered, darker every 17 cells), pipes on top. */
   private void drawGrid(int left, int top) {
      if (this.gridPixels == null) {
         this.gridPixels = new net.minecraft.client.renderer.texture.DynamicTexture(69, 69);
         this.gridTexture = this.mc.getTextureManager().getDynamicTextureLocation("petroleum_derrick_grid", this.gridPixels);
         this.gridChanged = true;
      }
      if (this.gridChanged || this.mc.theWorld.getTotalWorldTime() % 20L == 0L) {
         this.gridChanged = false;
         int[] data = this.gridPixels.getTextureData();
         net.minecraft.world.World world = this.mc.theWorld;
         int ox = this.container.machine.xCoord - 34;
         int oz = this.container.machine.zCoord - 34;
         for (int z = 0, a = 0; z < 69; z++) {
            for (int x = 0; x < 69; x++, a++) {
               int type = this.draft != null && !this.draft.isEmpty() ? this.draft.get(x, z) : (x == 34 && z == 34 ? 3 : 0);
               int color;
               if (type == 1) {
                  color = 0xFF000000 | flaxbeard.immersivepetroleum.common.PetroleumConfig.pipeColorNormal;
               } else if (type == 2) {
                  color = 0xFF000000 | flaxbeard.immersivepetroleum.common.PetroleumConfig.pipeColorPerforated;
               } else if (type == 3) {
                  color = 0xFF000000 | flaxbeard.immersivepetroleum.common.PetroleumConfig.pipeColorPerforatedFixed;
               } else if (Math.abs(x - 34) <= 2 && Math.abs(z - 34) <= 2) {
                  color = 0xFF000000;
               } else {
                  int wx = ox + x;
                  int wz = oz + z;
                  int y = Math.max(0, world.getHeightValue(wx, wz) - 1);
                  net.minecraft.block.Block block = world.getBlock(wx, y, wz);
                  int map = block.getMapColor(world.getBlockMetadata(wx, y, wz)).colorValue;
                  float f = a % 2 == 0 ? 0.55F : 0.60F;
                  if (x % 17 == 0 || z % 17 == 0) {
                     f -= 0.15F;
                  }
                  color = 0xFF000000 | (int)((map >> 16 & 0xFF) * f) << 16 | (int)((map >> 8 & 0xFF) * f) << 8 | (int)((map & 0xFF) * f);
               }
               data[a] = color;
            }
         }
         this.gridPixels.updateDynamicTexture();
      }
      org.lwjgl.opengl.GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      this.mc.getTextureManager().bindTexture(this.gridTexture);
      func_146110_a(left, top, 0.0F, 0.0F, 138, 138, 138.0F, 138.0F);
   }

   public void onGuiClosed() {
      super.onGuiClosed();
      if (this.gridTexture != null) {
         this.mc.getTextureManager().deleteTexture(this.gridTexture);
         this.gridTexture = null;
         this.gridPixels = null;
      }
   }

   private static final ResourceLocation TEXTURE = new ResourceLocation("immersivepetroleum", "textures/gui/derrick.png");
   private static final ResourceLocation SLOT_FRAME = new ResourceLocation("immersivepetroleum", "textures/gui/distillation.png");
   private static final int TANK_X = 9;
   private static final int TANK_Y = 14;
   private static final int ENERGY_X = 183;
   private static final int ENERGY_Y = 17;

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
         this.centred(lines.get(i), line++, problem ? flaxbeard.immersivepetroleum.common.PetroleumConfig.derrickTextColorError : flaxbeard.immersivepetroleum.common.PetroleumConfig.derrickTextColorNormal);
      }
      if (this.container.target > 0) {
         long pct = 100L * Math.max(0, this.container.progress) / this.container.target;
         this.centred(tr("progress") + " " + pct + "%", Math.max(line, 3), flaxbeard.immersivepetroleum.common.PetroleumConfig.derrickTextColorNormal);
      }
   }

   private void centred(String text, int line, int color) {
      int x = (int)(118.5F - this.fontRendererObj.getStringWidth(text) / 2F);
      int y = 10 + 9 * line;
      if (flaxbeard.immersivepetroleum.common.PetroleumConfig.derrickConsoleOldSchool) {
         this.fontRendererObj.drawStringWithShadow(text, x, y, color);
      } else {
         // Upstream console style: a one-pixel black outline around the text.
         for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
               if (dx != 0 || dy != 0) {
                  this.fontRendererObj.drawString(text, x + dx, y + dy, 0);
               }
            }
         }
         this.fontRendererObj.drawString(text, x, y, color);
      }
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
