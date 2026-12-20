package flaxbeard.immersivepetroleum.client.gui;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.gui.ContainerHydrotreater;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

@SideOnly(Side.CLIENT)
public final class GuiHydrotreater extends GuiContainer {
   private final ContainerHydrotreater container;

   public GuiHydrotreater(ContainerHydrotreater container) {
      super(container);
      this.container = container;
      this.xSize = 218;
      this.ySize = 138;
   }

   protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
      int x = this.guiLeft;
      int y = this.guiTop;
      drawRect(x, y, x + this.xSize, y + this.ySize, -15194835);
      drawRect(x + 2, y + 2, x + this.xSize - 2, y + this.ySize - 2, -4405816);
      drawRect(x + 2, y + 2, x + this.xSize - 2, y + 22, -14271157);

      for (int i = 0; i < 3; i++) {
         int left = x + 14 + i * 54;
         int top = y + 39;
         drawRect(left - 1, top - 1, left + 35, top + 55, -13482676);
         drawRect(left, top, left + 34, top + 54, -15655646);
         int height = (int)(54L * Math.max(0, Math.min(12000, this.container.amounts[i])) / 12000L);
         int color = i == 0 ? -4752584 : (i == 1 ? -13008981 : -8937122);
         drawRect(left, top + 54 - height, left + 34, top + 54, color);

         for (int line = 1; line < 4; line++) {
            drawRect(left, top + line * 13, left + 5, top + line * 13 + 1, -3286309);
         }
      }

      drawRect(x + 181, y + 38, x + 201, y + 95, -13482676);
      drawRect(x + 183, y + 40, x + 199, y + 93, -15655646);
      int energy = (int)(53L * Math.max(0, Math.min(8000, this.container.energy)) / 8000L);
      drawRect(x + 183, y + 93 - energy, x + 199, y + 93, -2455210);
      drawRect(x + 14, y + 114, x + 204, y + 122, -12430501);
      int progress = this.container.target <= 0 ? 0 : (int)Math.min(190L, 190L * Math.max(0, this.container.progress) / this.container.target);
      drawRect(x + 14, y + 114, x + 14 + progress, y + 122, -11623526);
   }

   protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
      this.fontRendererObj.drawString(tr("title"), 9, 8, 16777215);
      String[] labels = new String[]{tr("primary"), tr("secondary"), tr("output")};

      for (int i = 0; i < 3; i++) {
         this.fontRendererObj.drawString(this.fontRendererObj.trimStringToWidth(labels[i], 48), 10 + i * 54, 27, 2044732);
         this.fontRendererObj.drawString(Integer.toString(this.container.amounts[i]), 12 + i * 54, 99, 2044732);
      }

      this.fontRendererObj.drawString("RF", 182, 27, 2044732);
      this.fontRendererObj.drawString(Integer.toString(this.container.energy), 180, 99, 2044732);
      String status = this.container.machine.isTransactionQuarantined()
         ? tr("status.quarantined")
         : (this.container.active == 1 ? tr("status.active") : tr("status.standby"));
      this.fontRendererObj.drawString(this.fontRendererObj.trimStringToWidth(status, 190), 14, 126, 3163727);
   }

   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      super.drawScreen(mouseX, mouseY, partialTicks);
      int localX = mouseX - this.guiLeft;
      int localY = mouseY - this.guiTop;
      if (localY >= 38 && localY <= 95) {
         List<String> tooltip = new ArrayList<>();

         for (int i = 0; i < 3; i++) {
            if (localX >= 13 + i * 54 && localX <= 49 + i * 54) {
               Fluid fluid = FluidRegistry.getFluid(this.container.fluidIds[i]);
               tooltip.add(fluid == null ? tr("empty") : new FluidStack(fluid, this.container.amounts[i]).getLocalizedName());
               tooltip.add(this.container.amounts[i] + " / 12000 mB");
            }
         }

         if (localX >= 181 && localX <= 201) {
            tooltip.add(this.container.energy + " / 8000 RF");
         }

         if (!tooltip.isEmpty()) {
            this.drawHoveringText(tooltip, mouseX, mouseY, this.fontRendererObj);
         }
      }
   }

   private static String tr(String key) {
      return StatCollector.translateToLocal("gui.immersivepetroleum.hydrotreater." + key);
   }
}
