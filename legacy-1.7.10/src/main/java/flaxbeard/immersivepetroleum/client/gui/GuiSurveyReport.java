package flaxbeard.immersivepetroleum.client.gui;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.survey.SurveyReport;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class GuiSurveyReport extends GuiScreen {
   private static final ResourceLocation OVERLAY_TEXTURE = new ResourceLocation("immersivepetroleum", "textures/gui/seismicsurvey_overlay.png");
   private static final ResourceLocation FRAME_TEXTURE = new ResourceLocation("immersivepetroleum", "textures/gui/seismicsurvey_gui.png");
   private static final int FRAME = 154;
   private static DynamicTexture sharedPixels;
   private static ResourceLocation sharedTexture;
   private final SurveyReport report;
   private ResourceLocation texture;
   private DynamicTexture pixels;
   private int left;
   private int top;
   private int mapSize;
   private int panelWidth;
   private int panelHeight;
   private boolean depositsOnly;

   public GuiSurveyReport(SurveyReport report) {
      if (report == null) {
         throw new IllegalArgumentException("report");
      } else {
         this.report = report;
      }
   }

   public void initGui() {
      // Map reports use the upstream 154x154 frame with the 65x65 scan at 2x.
      this.mapSize = this.report.isMap() ? 130 : 0;
      this.panelWidth = this.report.isMap() ? FRAME : Math.min(340, this.width - 16);
      this.panelHeight = this.report.isMap() ? FRAME : 202;
      this.left = (this.width - this.panelWidth) / 2;
      this.top = (this.height - this.panelHeight) / 2;
      this.buttonList.clear();
      if (this.report.isMap()) {
         if (sharedPixels == null) {
            sharedPixels = new DynamicTexture(65, 65);
            sharedTexture = this.mc.getTextureManager().getDynamicTextureLocation("petroleum_survey", sharedPixels);
         }

         this.pixels = sharedPixels;
         this.texture = sharedTexture;
         this.updatePixels();
         this.buttonList.add(new GuiButton(0, this.left, this.top + FRAME + 4, FRAME, 20, tr(this.depositsOnly ? "map_deposits" : "map_signal")));
      } else {
         this.buttonList.add(new GuiButton(1, this.left + this.panelWidth - 24, this.top + 5, 18, 18, "X"));
      }
   }

   private void updatePixels() {
      int[] data = this.pixels.getTextureData();

      for (int i = 0; i < 4225; i++) {
         int value = this.report.intensity(i);
         // Greyscale seismic signal like upstream; the deposits view tints possible reservoirs amber.
         int grey = value & 0xFF;
         if (this.depositsOnly && this.report.hasDeposit(i)) {
            data[i] = 0xFF000000 | 0xD6 << 16 | (0x8A + grey / 8) << 8 | 0x2C;
         } else if (this.depositsOnly) {
            data[i] = 0xFF000000 | (grey / 3) * 0x010101;
         } else {
            data[i] = 0xFF000000 | grey * 0x010101;
         }
      }

      this.pixels.updateDynamicTexture();
   }

   protected void actionPerformed(GuiButton button) {
      if (button.id == 1) {
         this.mc.displayGuiScreen(null);
      } else {
         this.depositsOnly = !this.depositsOnly;
         this.updatePixels();
         button.displayString = tr(this.depositsOnly ? "map_deposits" : "map_signal");
      }
   }

   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      this.drawDefaultBackground();
      if (this.report.isMap()) {
         GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
         this.mc.getTextureManager().bindTexture(FRAME_TEXTURE);
         this.drawTexturedModalRect(this.left, this.top, 0, 0, FRAME, FRAME);
         super.drawScreen(mouseX, mouseY, partialTicks);
         this.drawMap(mouseX, mouseY);
         return;
      }
      drawRect(this.left, this.top, this.left + this.panelWidth, this.top + this.panelHeight, -2173768);
      drawRect(this.left + 4, this.top + 4, this.left + this.panelWidth - 4, this.top + 30, -14270651);
      this.fontRendererObj.drawString(tr("detail_title"), this.left + 12, this.top + 13, 15721147);
      this.drawDetails();
      super.drawScreen(mouseX, mouseY, partialTicks);
   }

   private void drawMap(int mouseX, int mouseY) {
      int mx = this.left + 12;
      int my = this.top + 12;
      this.mc.getTextureManager().bindTexture(this.texture);
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      GL11.glTexParameteri(3553, 10241, 9728);
      GL11.glTexParameteri(3553, 10240, 9728);
      func_146110_a(mx, my, 0.0F, 0.0F, this.mapSize, this.mapSize, this.mapSize, this.mapSize);
      // Upstream grid overlay over the scan.
      this.mc.getTextureManager().bindTexture(OVERLAY_TEXTURE);
      GL11.glEnable(GL11.GL_BLEND);
      GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
      func_146110_a(mx, my, 0.0F, 0.0F, this.mapSize, this.mapSize, this.mapSize, this.mapSize);
      GL11.glDisable(GL11.GL_BLEND);
      List<String> tooltip = new ArrayList<>();
      if (mouseX >= this.left + 70 && mouseX <= this.left + 83 && mouseY >= this.top + 4 && mouseY <= this.top + 10) {
         tooltip.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal("gui.immersivepetroleum.dirs.north"));
      }
      if (mouseX >= mx && mouseX < mx + this.mapSize && mouseY >= my && mouseY < my + this.mapSize) {
         int cx = (mouseX - mx) / 2;
         int cz = (mouseY - my) / 2;
         int index = cz * 65 + cx;
         // Hollow box on the hovered sample, black on light pixels and white on dark ones.
         int color = (this.report.intensity(index) & 0xFF) < 0x7F ? 0xFFFFFFFF : 0xFF000000;
         int bx = mx + cx * 2;
         int bz = my + cz * 2;
         drawRect(bx - 1, bz - 1, bx + 3, bz, color);
         drawRect(bx - 1, bz + 2, bx + 3, bz + 3, color);
         drawRect(bx - 1, bz, bx, bz + 2, color);
         drawRect(bx + 2, bz, bx + 3, bz + 2, color);
         tooltip.add(StatCollector.translateToLocalFormatted("gui.immersivepetroleum.seismicsurvey.worldcoords", this.report.getX() + cx - 32, this.report.getZ() + cz - 32));
         if (cx == 32 && cz == 32) {
            tooltip.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("gui.immersivepetroleum.seismicsurvey.takenhere"));
         }
         if (this.report.hasDeposit(index)) {
            tooltip.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("gui.immersivepetroleum.seismicsurvey.possibility"));
         }
      }
      if (!tooltip.isEmpty()) {
         this.func_146283_a(tooltip, mouseX, mouseY);
      }
   }

   @Override
   protected void keyTyped(char character, int keyCode) {
      if (keyCode == this.mc.gameSettings.keyBindInventory.getKeyCode()) {
         this.mc.displayGuiScreen(null);
      } else {
         super.keyTyped(character, keyCode);
      }
   }

   private void drawDetails() {
      Fluid fluid = FluidRegistry.getFluid(this.report.getFluid());
      String fluidName = fluid == null ? this.report.getFluid() : fluid.getLocalizedName(new FluidStack(fluid, 1));
      this.text(this.fontRendererObj.trimStringToWidth(fluidName, this.panelWidth - 24), this.left + 12, this.top + 43);
      this.text("X " + this.report.getX() + "   Z " + this.report.getZ() + "   DIM " + this.report.getDimension(), this.left + 12, this.top + 61);
      this.text(tr("amount") + " " + String.format(Locale.ENGLISH, "%,.3f", this.report.getAmount() / 1000.0) + " B", this.left + 12, this.top + 83);
      this.text(tr("fill") + " " + this.report.getPercentage() + "%", this.left + 12, this.top + 99);
      drawRect(this.left + 12, this.top + 114, this.left + this.panelWidth - 12, this.top + 122, -5461873);
      drawRect(this.left + 12, this.top + 114, this.left + 12 + (this.panelWidth - 24) * this.report.getPercentage() / 100, this.top + 122, -6786514);
      this.text(tr("flow") + " " + this.report.getExpected() + " mB/t", this.left + 12, this.top + 135);
      this.fontRendererObj.drawSplitString(tr(this.report.isInfinite() ? "infinite" : "snapshot"), this.left + 12, this.top + 153, this.panelWidth - 24, 3229003);
   }

   private void text(String text, int x, int y) {
      this.fontRendererObj.drawString(text, x, y, 2506565);
   }

   private static String tr(String key) {
      return StatCollector.translateToLocal("survey.immersivepetroleum." + key);
   }

   public boolean doesGuiPauseGame() {
      return false;
   }

   public void onGuiClosed() {
      this.texture = null;
      this.pixels = null;
   }
}
