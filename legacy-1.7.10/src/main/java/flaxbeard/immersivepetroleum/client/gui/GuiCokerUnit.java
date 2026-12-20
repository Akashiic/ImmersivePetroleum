package flaxbeard.immersivepetroleum.client.gui;

import flaxbeard.immersivepetroleum.common.gui.CokerGuiFields;
import flaxbeard.immersivepetroleum.common.gui.ContainerCokerUnit;
import flaxbeard.immersivepetroleum.common.tile.TileEntityCokerUnit;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import org.lwjgl.opengl.GL11;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class GuiCokerUnit extends GuiContainer {
   private final ContainerCokerUnit menu;

   public GuiCokerUnit(InventoryPlayer player, TileEntityCokerUnit machine) {
      this(new ContainerCokerUnit(player, machine));
   }

   public GuiCokerUnit(ContainerCokerUnit menu) {
      super(menu);
      this.menu = menu;
      this.xSize = 200;
      this.ySize = 187;
   }

   private String tr(String key) {
      return StatCollector.translateToLocal("gui.immersivepetroleum.coker." + key);
   }

   private static final ResourceLocation TEXTURE = new ResourceLocation("immersivepetroleum", "textures/gui/coker.png");

   protected void drawGuiContainerBackgroundLayer(float partial, int mouseX, int mouseY) {
      int x = this.guiLeft;
      int y = this.guiTop;
      GuiParts.background(TEXTURE, x, y, this.xSize, this.ySize);
      GuiParts.tank(x + 30, y + 12, CokerGuiFields.join(this.menu.values, 22, 23), this.menu.values[1], 16000);
      GuiParts.tank(x + 150, y + 12, CokerGuiFields.join(this.menu.values, 24, 25), this.menu.values[2], 16000);
      // Small energy gauge in the right panel, like upstream.
      GL11.glColor4f(1F, 1F, 1F, 1F);
      GuiParts.bind(GuiParts.PARTS);
      int eh = 21 * Math.max(0, Math.min(24000, this.menu.values[0])) / 24000;
      if (eh > 0) {
         GuiParts.blit(x + 168, y + 67 + 21 - eh, 89, 3 + 46 - eh, 7, eh, 128, 128);
      }
      // Chamber windows: coke (dark) under the raw feed (brown), coloured by the chamber phase.
      for (int i = 0; i < 2; i++) {
         int left = i == 0 ? 74 : 120;
         int base = 3 + i * 5;
         int cap = Math.max(1, this.menu.values[20 + i]);
         this.bar(left, 24, 6, 38, this.menu.values[base + 1] + this.menu.values[base + 2], cap, 0xFF654321);
         this.bar(left, 24, 6, 38, this.menu.values[base + 2], cap, 0xFF2A2A2A);
         int fluid = this.menu.values[base + 4];
         if (fluid > 0) {
            int h = Math.max(1, 38 * Math.min(8000, fluid) / 8000);
            drawRect(x + left, y + 62 - h, x + left + 6, y + 62, 0x804A90D9);
         }
      }
   }

   private String fluidName(int low, int high, String fallback) {
      Fluid fluid = FluidRegistry.getFluid(CokerGuiFields.join(this.menu.values, low, high));
      return fluid == null ? fallback : fluid.getLocalizedName(new FluidStack(fluid, 1));
   }

   private void bar(int x, int y, int w, int h, int amount, int capacity, int color) {
      int height = h * Math.min(capacity, Math.max(0, amount)) / capacity;
      drawRect(this.guiLeft + x, this.guiTop + y + h - height, this.guiLeft + x + w, this.guiTop + y + h, color);
   }

   protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
      if (this.menu.values[13] != 0) {
         this.fontRendererObj.drawString(this.tr("quarantined"), 60, 80, 11546408);
      }
   }

   public void drawScreen(int mouseX, int mouseY, float partial) {
      super.drawScreen(mouseX, mouseY, partial);
      int x = mouseX - this.guiLeft;
      int y = mouseY - this.guiTop;
      List<String> lines = new ArrayList<>();
      if (x >= 166 && x < 177 && y >= 65 && y < 90) {
         lines.add(this.menu.values[0] + " / 24000 RF");
      }

      if (x >= 30 && x < 50 && y >= 12 && y < 63) {
         lines.add(this.fluidName(22, 23, this.tr("water")) + ": " + this.menu.values[1] + " / 16000 mB");
      }

      if (x >= 150 && x < 170 && y >= 12 && y < 63) {
         lines.add(this.fluidName(24, 25, this.tr("residue")) + ": " + this.menu.values[2] + " / 16000 mB");
      }

      for (int i = 0; i < 2; i++) {
         if (x >= 60 + i * 46 && x < 94 + i * 46 && y >= 18 && y < 80) {
            int b = 3 + i * 5;
            lines.add(this.tr("phase." + this.menu.values[b]));
            lines.add(this.tr("raw") + ": " + this.menu.values[b + 1] + " / " + this.menu.values[20 + i]);
            lines.add(this.tr("processed") + ": " + this.menu.values[b + 2] + " / " + this.menu.values[20 + i]);
            lines.add(this.tr("fluid") + ": " + this.menu.values[b + 4] + " / 8000 mB");
            if (this.menu.values[b] == 1) {
               lines.add(CokerGuiFields.timer(this.menu.values, i) + " / " + CokerGuiFields.duration(this.menu.values, i) + " ticks");
            }
         }
      }

      if (!lines.isEmpty()) {
         this.drawHoveringText(lines, mouseX, mouseY, this.fontRendererObj);
      }
   }
}
