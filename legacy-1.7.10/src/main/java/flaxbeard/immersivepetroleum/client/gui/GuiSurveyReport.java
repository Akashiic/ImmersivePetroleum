package flaxbeard.immersivepetroleum.client.gui;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.survey.SurveyReport;
import java.util.Locale;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class GuiSurveyReport extends GuiScreen {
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
      int scale = Math.max(1, Math.min(4, Math.min((this.width - 188) / 65, (this.height - 76) / 65)));
      this.mapSize = this.report.isMap() ? 65 * scale : 0;
      this.panelWidth = this.report.isMap() ? this.mapSize + 176 : Math.min(340, this.width - 16);
      this.panelHeight = this.report.isMap() ? this.mapSize + 68 : 202;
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
         this.buttonList.add(new GuiButton(0, this.left + this.mapSize + 22, this.top + this.panelHeight - 31, 144, 20, tr("map_signal")));
      }

      this.buttonList.add(new GuiButton(1, this.left + this.panelWidth - 24, this.top + 5, 18, 18, "X"));
   }

   private void updatePixels() {
      int[] data = this.pixels.getTextureData();

      for (int i = 0; i < 4225; i++) {
         int value = this.report.intensity(i);
         if (this.depositsOnly) {
            data[i] = this.report.hasDeposit(i) ? -2709940 : -15258315;
         } else {
            data[i] = 0xFF000000 | 24 + value * 190 / 255 << 16 | 36 + value * 155 / 255 << 8 | 40 + value * 77 / 255;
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
      drawRect(this.left, this.top, this.left + this.panelWidth, this.top + this.panelHeight, -2173768);
      drawRect(this.left + 4, this.top + 4, this.left + this.panelWidth - 4, this.top + 30, -14270651);
      this.fontRendererObj.drawString(tr(this.report.isMap() ? "map_title" : "detail_title"), this.left + 12, this.top + 13, 15721147);
      if (this.report.isMap()) {
         this.drawMap(mouseX, mouseY);
      } else {
         this.drawDetails();
      }

      super.drawScreen(mouseX, mouseY, partialTicks);
   }

   private void drawMap(int mouseX, int mouseY) {
      int mx = this.left + 12;
      int my = this.top + 42;
      int side = this.left + this.mapSize + 23;
      this.mc.getTextureManager().bindTexture(this.texture);
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      GL11.glTexParameteri(3553, 10241, 9728);
      GL11.glTexParameteri(3553, 10240, 9728);
      func_146110_a(mx, my, 0.0F, 0.0F, this.mapSize, this.mapSize, this.mapSize, this.mapSize);
      int centre = this.mapSize / 2;
      drawRect(mx + centre - 3, my + centre, mx + centre + 4, my + centre + 1, -462373);
      drawRect(mx + centre, my + centre - 3, mx + centre + 1, my + centre + 4, -462373);
      this.fontRendererObj.drawString("N", mx + centre - 2, my - 10, 2506565);
      this.fontRendererObj.drawString("S", mx + centre - 2, my + this.mapSize + 3, 2506565);
      this.text(tr("origin"), side, this.top + 43);
      this.text("X " + this.report.getX(), side, this.top + 57);
      this.text("Z " + this.report.getZ(), side, this.top + 69);
      this.text("DIM " + this.report.getDimension(), side, this.top + 81);
      int cx = (mouseX - mx) * 65 / this.mapSize;
      int cz = (mouseY - my) * 65 / this.mapSize;
      if (mouseX >= mx && mouseX < mx + this.mapSize && mouseY >= my && mouseY < my + this.mapSize) {
         this.text("X " + (this.report.getX() + cx - 32), side, this.top + 105);
         this.text("Z " + (this.report.getZ() + cz - 32), side, this.top + 117);
         this.fontRendererObj.drawSplitString(tr(this.report.hasDeposit(cz * 65 + cx) ? "deposit" : "noise"), side, this.top + 132, 140, 3229003);
      } else {
         this.fontRendererObj.drawSplitString(tr("map_hint"), side, this.top + 105, 140, 3229003);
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
