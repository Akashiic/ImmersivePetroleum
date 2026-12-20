package flaxbeard.immersivepetroleum.client.gui;

import flaxbeard.immersivepetroleum.common.gui.CokerGuiFields;
import flaxbeard.immersivepetroleum.common.gui.ContainerCokerUnit;
import flaxbeard.immersivepetroleum.common.tile.TileEntityCokerUnit;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.util.StatCollector;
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
      this.ySize = 190;
   }

   private String tr(String key) {
      return StatCollector.translateToLocal("gui.immersivepetroleum.coker." + key);
   }

   protected void drawGuiContainerBackgroundLayer(float partial, int mouseX, int mouseY) {
      int x = this.guiLeft;
      int y = this.guiTop;
      drawRect(x, y, x + this.xSize, y + this.ySize, -15196380);
      drawRect(x + 2, y + 2, x + this.xSize - 2, y + this.ySize - 2, -2632760);

      for (Object raw : this.inventorySlots.inventorySlots) {
         Slot s = (Slot)raw;
         drawRect(x + s.xDisplayPosition - 1, y + s.yDisplayPosition - 1, x + s.xDisplayPosition + 17, y + s.yDisplayPosition + 17, -11971749);
         drawRect(x + s.xDisplayPosition, y + s.yDisplayPosition, x + s.xDisplayPosition + 16, y + s.yDisplayPosition + 16, -7171188);
      }

      this.bar(33, 14, 10, 49, this.menu.values[1], 16000, -13075526);
      this.bar(156, 14, 10, 49, this.menu.values[2], 16000, -7307208);

      for (int i = 0; i < 2; i++) {
         int left = 57 + i * 48;
         int base = 3 + i * 5;
         drawRect(x + left, y + 22, x + left + 31, y + 68, -13616832);
         this.bar(left + 3, 25, 8, 40, this.menu.values[base + 1] + this.menu.values[base + 2], Math.max(1, this.menu.values[20 + i]), -10135483);
         this.bar(left + 3, 25, 8, 40, this.menu.values[base + 2], Math.max(1, this.menu.values[20 + i]), -14080216);
         this.bar(left + 19, 25, 8, 40, this.menu.values[base + 4], 8000, -11167303);
         drawRect(x + left, y + 72, x + left + 31, y + 76, -9275529);
         drawRect(
            x + left,
            y + 72,
            x + left + CokerGuiFields.width(CokerGuiFields.timer(this.menu.values, i), CokerGuiFields.duration(this.menu.values, i), 31),
            y + 76,
            -5080016
         );
      }

      drawRect(x + 47, y + 89, x + 168, y + 95, -13353404);
      drawRect(x + 48, y + 90, x + 48 + 119 * this.menu.values[0] / 24000, y + 94, -4035785);
   }

   private String fluidName(int low, int high, String fallback) {
      Fluid fluid = FluidRegistry.getFluid(CokerGuiFields.join(this.menu.values, low, high));
      return fluid == null ? fallback : fluid.getLocalizedName(new FluidStack(fluid, 1));
   }

   private void bar(int x, int y, int w, int h, int amount, int capacity, int color) {
      drawRect(this.guiLeft + x, this.guiTop + y, this.guiLeft + x + w, this.guiTop + y + h, -14275020);
      int height = h * Math.min(capacity, Math.max(0, amount)) / capacity;
      drawRect(this.guiLeft + x, this.guiTop + y + h - height, this.guiLeft + x + w, this.guiTop + y + h, color);
   }

   protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
      this.fontRendererObj.drawString(StatCollector.translateToLocal("container.immersivepetroleum.cokerUnit"), 45, 5, 2635324);
      this.fontRendererObj.drawString("A", 69, 13, 2635324);
      this.fontRendererObj.drawString("B", 117, 13, 2635324);
      this.fontRendererObj.drawString(this.tr("feed"), 7, 91, 2635324);
      if (this.menu.values[13] != 0) {
         this.fontRendererObj.drawString(this.tr("quarantined"), 50, 79, 11546408);
      }
   }

   public void drawScreen(int mouseX, int mouseY, float partial) {
      super.drawScreen(mouseX, mouseY, partial);
      int x = mouseX - this.guiLeft;
      int y = mouseY - this.guiTop;
      List<String> lines = new ArrayList<>();
      if (x >= 47 && x < 169 && y >= 88 && y < 97) {
         lines.add(this.menu.values[0] + " / 24000 RF");
      }

      if (x >= 30 && x < 46 && y >= 12 && y < 65) {
         lines.add(this.fluidName(22, 23, this.tr("water")) + ": " + this.menu.values[1] + " / 16000 mB");
      }

      if (x >= 153 && x < 169 && y >= 12 && y < 65) {
         lines.add(this.fluidName(24, 25, this.tr("residue")) + ": " + this.menu.values[2] + " / 16000 mB");
      }

      for (int i = 0; i < 2; i++) {
         if (x >= 57 + i * 48 && x < 88 + i * 48 && y >= 13 && y < 77) {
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
