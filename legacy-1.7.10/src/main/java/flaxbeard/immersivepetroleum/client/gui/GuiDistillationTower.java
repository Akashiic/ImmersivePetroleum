package flaxbeard.immersivepetroleum.client.gui;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.gui.ContainerDistillationTower;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

/**
 * Distillation tower screen with the upstream texture: bucket slots on both sides, input tank,
 * stacked output tank, energy bar, and the player inventory.
 */
@SideOnly(Side.CLIENT)
public final class GuiDistillationTower extends GuiContainer {
   private static final ResourceLocation TEXTURE = new ResourceLocation("immersivepetroleum", "textures/gui/distillation.png");
   private static final int MAX_ENERGY = 16000;
   private static final int IN_X = 50;
   private static final int IN_Y = 20;
   private static final int OUT_X = 110;
   private static final int OUT_Y = 19;
   private static final int ENERGY_X = 156;
   private static final int ENERGY_Y = 20;
   private final ContainerDistillationTower container;

   public GuiDistillationTower(ContainerDistillationTower container) {
      super(container);
      this.container = container;
      this.xSize = 176;
      this.ySize = 166;
   }

   @Override
   protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
      int x = this.guiLeft;
      int y = this.guiTop;
      GuiParts.background(TEXTURE, x, y, this.xSize, this.ySize);
      GuiParts.tank(x + IN_X, y + IN_Y, this.container.inputFluid, this.container.inputAmount, this.container.inputCapacity);
      GuiParts.multiTank(x + OUT_X, y + OUT_Y, this.container.outputFluids, this.container.outputAmounts, this.container.outputCapacity);
      GuiParts.energy(x + ENERGY_X, y + ENERGY_Y, this.container.energy, MAX_ENERGY);
   }

   @Override
   protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      super.drawScreen(mouseX, mouseY, partialTicks);
      int lx = mouseX - this.guiLeft;
      int ly = mouseY - this.guiTop;
      List<String> tooltip = new ArrayList<>();
      if (GuiParts.inside(lx, ly, IN_X, IN_Y, GuiParts.TANK_W, GuiParts.TANK_H)) {
         GuiParts.fluidTooltip(tooltip, EnumChatFormatting.AQUA + tr("input"), this.container.inputFluid, this.container.inputAmount, this.container.inputCapacity);
      } else if (GuiParts.inside(lx, ly, OUT_X, OUT_Y, GuiParts.TANK_W, GuiParts.TANK_H)) {
         tooltip.add(EnumChatFormatting.GOLD + tr("output"));
         int total = 0;
         for (int i = 0; i < ContainerDistillationTower.OUTPUTS; i++) {
            Fluid fluid = FluidRegistry.getFluid(this.container.outputFluids[i]);
            if (fluid != null && this.container.outputAmounts[i] > 0) {
               tooltip.add(new FluidStack(fluid, 1).getLocalizedName() + ": " + this.container.outputAmounts[i] + " mB");
               total += this.container.outputAmounts[i];
            }
         }
         if (tooltip.size() == 1) {
            tooltip.add(StatCollector.translateToLocal("gui.immersivepetroleum.empty"));
         }
         tooltip.add(EnumChatFormatting.GRAY + (total + "/" + this.container.outputCapacity + " mB"));
      } else if (GuiParts.inside(lx, ly, ENERGY_X, ENERGY_Y, GuiParts.ENERGY_W, GuiParts.ENERGY_H)) {
         tooltip.add(StatCollector.translateToLocal("gui.immersivepetroleum.energy"));
         tooltip.add(EnumChatFormatting.GRAY + (this.container.energy + "/" + MAX_ENERGY + " RF"));
      } else if (GuiParts.inside(lx, ly, 40, 0, 40, 72)) {
         String status = this.container.machine.isTransactionQuarantined()
            ? tr("status.quarantined")
            : (this.container.active == 1 ? tr("status.active") : tr("status.standby"));
         tooltip.add(tr("title"));
         tooltip.add(EnumChatFormatting.GRAY + status);
      }
      if (!tooltip.isEmpty()) {
         this.drawHoveringText(tooltip, mouseX, mouseY, this.fontRendererObj);
      }
   }

   private static String tr(String key) {
      return StatCollector.translateToLocal("gui.immersivepetroleum.distillation." + key);
   }
}
