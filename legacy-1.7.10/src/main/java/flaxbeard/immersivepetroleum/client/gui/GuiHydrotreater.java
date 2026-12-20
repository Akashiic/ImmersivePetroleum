package flaxbeard.immersivepetroleum.client.gui;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.gui.ContainerHydrotreater;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;

/** Hydrotreater screen with the upstream layout: feed, water, product tanks and energy. */
@SideOnly(Side.CLIENT)
public final class GuiHydrotreater extends GuiContainer {
   private static final ResourceLocation TEXTURE = new ResourceLocation("immersivepetroleum", "textures/gui/hydrotreater.png");
   private static final int CAPACITY = 12000;
   private static final int MAX_ENERGY = 8000;
   private static final int[] TANK_X = {9, 32, 90};
   private static final int TANK_Y = 9;
   private static final int ENERGY_X = 120;
   private static final int ENERGY_Y = 10;
   private final ContainerHydrotreater container;

   public GuiHydrotreater(ContainerHydrotreater container) {
      super(container);
      this.container = container;
      this.xSize = 140;
      this.ySize = 69;
   }

   @Override
   protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
      GuiParts.background(TEXTURE, this.guiLeft, this.guiTop, this.xSize, this.ySize);
      for (int i = 0; i < 3; i++) {
         GuiParts.tank(this.guiLeft + TANK_X[i], this.guiTop + TANK_Y, this.container.fluidIds[i], this.container.amounts[i], CAPACITY);
      }
      GuiParts.energy(this.guiLeft + ENERGY_X, this.guiTop + ENERGY_Y, this.container.energy, MAX_ENERGY);
   }

   @Override
   protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      super.drawScreen(mouseX, mouseY, partialTicks);
      int x = this.guiLeft;
      int y = this.guiTop;
      List<String> tooltip = new ArrayList<>();
      String[] names = {
         EnumChatFormatting.AQUA + tr("primary"), EnumChatFormatting.AQUA + tr("secondary"), EnumChatFormatting.GOLD + tr("output")
      };
      for (int i = 0; i < 3; i++) {
         if (GuiParts.inside(mouseX, mouseY, x + TANK_X[i], y + TANK_Y, GuiParts.TANK_W, GuiParts.TANK_H)) {
            GuiParts.fluidTooltip(tooltip, names[i], this.container.fluidIds[i], this.container.amounts[i], CAPACITY);
         }
      }
      if (GuiParts.inside(mouseX, mouseY, x + ENERGY_X, y + ENERGY_Y, GuiParts.ENERGY_W, GuiParts.ENERGY_H)) {
         tooltip.add(this.container.energy + "/" + MAX_ENERGY + " RF");
      }
      // The arrow between the inputs and the product tank reports the machine state.
      if (GuiParts.inside(mouseX, mouseY, x + 56, y + 24, 28, 22)) {
         tooltip.add(this.container.machine.isTransactionQuarantined()
            ? tr("status.quarantined")
            : (this.container.active == 1 ? tr("status.active") : tr("status.standby")));
         if (this.container.target > 0) {
            tooltip.add(EnumChatFormatting.GRAY.toString() + (100L * Math.max(0, this.container.progress) / this.container.target) + "%");
         }
      }
      if (!tooltip.isEmpty()) {
         this.drawHoveringText(tooltip, mouseX, mouseY, this.fontRendererObj);
      }
   }

   private static String tr(String key) {
      return StatCollector.translateToLocal("gui.immersivepetroleum.hydrotreater." + key);
   }
}
