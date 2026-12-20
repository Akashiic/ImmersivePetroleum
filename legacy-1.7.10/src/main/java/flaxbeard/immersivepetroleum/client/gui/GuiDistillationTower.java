package flaxbeard.immersivepetroleum.client.gui;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.gui.ContainerDistillationTower;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

/** Distillation tower screen: input tank, stacked output tank, energy and status. */
@SideOnly(Side.CLIENT)
public final class GuiDistillationTower extends GuiContainer {
   private static final int MAX_ENERGY = 16000;
   private static final int TANK_TOP = 39;
   private static final int TANK_HEIGHT = 54;
   private static final int IN_LEFT = 14;
   private static final int IN_WIDTH = 34;
   private static final int OUT_LEFT = 68;
   private static final int OUT_WIDTH = 96;
   private static final int ENERGY_LEFT = 181;
   private final ContainerDistillationTower container;

   public GuiDistillationTower(ContainerDistillationTower container) {
      super(container);
      this.container = container;
      this.xSize = 218;
      this.ySize = 138;
   }

   @Override
   protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
      int x = this.guiLeft;
      int y = this.guiTop;
      drawRect(x, y, x + this.xSize, y + this.ySize, 0xFF1A2A2D);
      drawRect(x + 2, y + 2, x + this.xSize - 2, y + this.ySize - 2, 0xFFBCC5C8);
      drawRect(x + 2, y + 2, x + this.xSize - 2, y + 22, 0xFF26393B);

      // Input tank.
      tankFrame(x + IN_LEFT, y + TANK_TOP, IN_WIDTH);
      int inCap = Math.max(1, this.container.inputCapacity);
      int inHeight = (int)((long)TANK_HEIGHT * Math.min(inCap, this.container.inputAmount) / inCap);
      drawRect(x + IN_LEFT, y + TANK_TOP + TANK_HEIGHT - inHeight, x + IN_LEFT + IN_WIDTH, y + TANK_TOP + TANK_HEIGHT, color(this.container.inputFluid));
      ticks(x + IN_LEFT, y + TANK_TOP);

      // Output tank: one band per fluid, largest at the bottom.
      tankFrame(x + OUT_LEFT, y + TANK_TOP, OUT_WIDTH);
      int outCap = Math.max(1, this.container.outputCapacity);
      int bottom = y + TANK_TOP + TANK_HEIGHT;
      for (int i = 0; i < ContainerDistillationTower.OUTPUTS; i++) {
         int amount = this.container.outputAmounts[i];
         if (amount <= 0) {
            continue;
         }
         int h = Math.max(1, (int)((long)TANK_HEIGHT * amount / outCap));
         int top = Math.max(y + TANK_TOP, bottom - h);
         drawRect(x + OUT_LEFT, top, x + OUT_LEFT + OUT_WIDTH, bottom, color(this.container.outputFluids[i]));
         bottom = top;
      }
      ticks(x + OUT_LEFT, y + TANK_TOP);

      // Arrow from input to output.
      drawRect(x + IN_LEFT + IN_WIDTH + 4, y + TANK_TOP + 24, x + OUT_LEFT - 6, y + TANK_TOP + 30, this.container.active == 1 ? 0xFF4FB04F : 0xFF6E7A7D);

      // Energy.
      drawRect(x + ENERGY_LEFT, y + 38, x + ENERGY_LEFT + 20, y + 95, 0xFF33454C);
      drawRect(x + ENERGY_LEFT + 2, y + 40, x + ENERGY_LEFT + 18, y + 93, 0xFF111C22);
      int energy = (int)(53L * Math.max(0, Math.min(MAX_ENERGY, this.container.energy)) / MAX_ENERGY);
      drawRect(x + ENERGY_LEFT + 2, y + 93 - energy, x + ENERGY_LEFT + 18, y + 93, 0xFFDA8A56);
   }

   private static void tankFrame(int left, int top, int width) {
      drawRect(left - 1, top - 1, left + width + 1, top + TANK_HEIGHT + 1, 0xFF33454C);
      drawRect(left, top, left + width, top + TANK_HEIGHT, 0xFF111C22);
   }

   private static void ticks(int left, int top) {
      for (int line = 1; line < 4; line++) {
         drawRect(left, top + line * 13, left + 5, top + line * 13 + 1, 0xFFCDDADB);
      }
   }

   private static int color(int fluidId) {
      Fluid fluid = FluidRegistry.getFluid(fluidId);
      if (fluid == null) {
         return 0xFF6E7A7D;
      }
      int c = fluid.getColor() & 0xFFFFFF;
      return c == 0xFFFFFF ? 0xFF3F76E4 : 0xFF000000 | c;
   }

   @Override
   protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
      this.fontRendererObj.drawString(tr("title"), 9, 8, 0xFFFFFF);
      this.fontRendererObj.drawString(tr("input"), IN_LEFT - 4, 27, 0x1F333C);
      this.fontRendererObj.drawString(tr("output"), OUT_LEFT, 27, 0x1F333C);
      this.fontRendererObj.drawString("RF", ENERGY_LEFT + 1, 27, 0x1F333C);
      this.fontRendererObj.drawString(this.container.inputAmount + " mB", IN_LEFT - 2, 99, 0x1F333C);
      int total = 0;
      for (int amount : this.container.outputAmounts) {
         total += amount;
      }
      this.fontRendererObj.drawString(total + " mB", OUT_LEFT, 99, 0x1F333C);
      String status = this.container.machine.isTransactionQuarantined()
         ? tr("status.quarantined")
         : (this.container.active == 1 ? tr("status.active") : tr("status.standby"));
      this.fontRendererObj.drawString(this.fontRendererObj.trimStringToWidth(status, 190), 14, 120, 0x30474F);
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      super.drawScreen(mouseX, mouseY, partialTicks);
      int lx = mouseX - this.guiLeft;
      int ly = mouseY - this.guiTop;
      List<String> tooltip = new ArrayList<>();
      if (ly >= TANK_TOP - 1 && ly <= TANK_TOP + TANK_HEIGHT + 1) {
         if (lx >= IN_LEFT - 1 && lx <= IN_LEFT + IN_WIDTH + 1) {
            tooltip.add(EnumChatFormatting.AQUA + tr("input"));
            Fluid fluid = FluidRegistry.getFluid(this.container.inputFluid);
            tooltip.add(fluid == null ? tr("empty") : new FluidStack(fluid, 1).getLocalizedName());
            tooltip.add(this.container.inputAmount + " / " + this.container.inputCapacity + " mB");
         } else if (lx >= OUT_LEFT - 1 && lx <= OUT_LEFT + OUT_WIDTH + 1) {
            tooltip.add(EnumChatFormatting.GOLD + tr("output"));
            for (int i = 0; i < ContainerDistillationTower.OUTPUTS; i++) {
               Fluid fluid = FluidRegistry.getFluid(this.container.outputFluids[i]);
               if (fluid != null && this.container.outputAmounts[i] > 0) {
                  tooltip.add(new FluidStack(fluid, 1).getLocalizedName() + ": " + this.container.outputAmounts[i] + " mB");
               }
            }
            if (tooltip.size() == 1) {
               tooltip.add(tr("empty"));
            }
            tooltip.add(EnumChatFormatting.GRAY + "/ " + this.container.outputCapacity + " mB");
         } else if (lx >= ENERGY_LEFT && lx <= ENERGY_LEFT + 20) {
            tooltip.add(this.container.energy + " / " + MAX_ENERGY + " RF");
         }
      }
      if (!tooltip.isEmpty()) {
         this.drawHoveringText(tooltip, mouseX, mouseY, this.fontRendererObj);
      }
   }

   private static String tr(String key) {
      return StatCollector.translateToLocal("gui.immersivepetroleum.distillation." + key);
   }
}
