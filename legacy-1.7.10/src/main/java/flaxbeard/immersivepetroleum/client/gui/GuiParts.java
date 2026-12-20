package flaxbeard.immersivepetroleum.client.gui;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import org.lwjgl.opengl.GL11;

/**
 * The upstream GUI parts (textures/gui/parts.png, 128x128): tank frame and gauge, energy bar,
 * bucket slot frames. Coordinates are absolute screen pixels.
 */
@SideOnly(Side.CLIENT)
public final class GuiParts {
   public static final ResourceLocation PARTS = new ResourceLocation("immersivepetroleum", "textures/gui/parts.png");
   public static final int TANK_W = 20;
   public static final int TANK_H = 51;
   public static final int ENERGY_W = 11;
   public static final int ENERGY_H = 50;

   private GuiParts() {
   }

   public static void bind(ResourceLocation texture) {
      Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
   }

   /** Draws part (u, v, w, h) of a texture of size texW x texH at (x, y). */
   public static void blit(int x, int y, int u, int v, int w, int h, int texW, int texH) {
      double fu = 1.0 / texW;
      double fv = 1.0 / texH;
      Tessellator t = Tessellator.instance;
      t.startDrawingQuads();
      t.addVertexWithUV(x, y + h, 0, u * fu, (v + h) * fv);
      t.addVertexWithUV(x + w, y + h, 0, (u + w) * fu, (v + h) * fv);
      t.addVertexWithUV(x + w, y, 0, (u + w) * fu, v * fv);
      t.addVertexWithUV(x, y, 0, u * fu, v * fv);
      t.draw();
   }

   /** Machine background from a 256x256 GUI texture. */
   public static void background(ResourceLocation texture, int x, int y, int w, int h) {
      GL11.glColor4f(1F, 1F, 1F, 1F);
      bind(texture);
      blit(x, y, 0, 0, w, h, 256, 256);
   }

   /** A single-fluid tank: frame, fluid, gauge lines. */
   public static void tank(int x, int y, int fluidId, int amount, int capacity) {
      GL11.glColor4f(1F, 1F, 1F, 1F);
      bind(PARTS);
      blit(x, y, 0, 0, TANK_W, TANK_H, 128, 128);
      fluidColumn(x + 2, y + 2, TANK_W - 4, TANK_H - 4, new int[]{fluidId}, new int[]{amount}, capacity);
      GL11.glColor4f(1F, 1F, 1F, 1F);
      bind(PARTS);
      blit(x, y, 20, 0, TANK_W, TANK_H, 128, 128);
   }

   /** A tank holding several fluids stacked bottom-up in the given order. */
   public static void multiTank(int x, int y, int[] fluidIds, int[] amounts, int capacity) {
      GL11.glColor4f(1F, 1F, 1F, 1F);
      bind(PARTS);
      blit(x, y, 0, 0, TANK_W, TANK_H, 128, 128);
      fluidColumn(x + 2, y + 2, TANK_W - 4, TANK_H - 4, fluidIds, amounts, capacity);
      GL11.glColor4f(1F, 1F, 1F, 1F);
      bind(PARTS);
      blit(x, y, 20, 0, TANK_W, TANK_H, 128, 128);
   }

   private static void fluidColumn(int x, int y, int w, int h, int[] ids, int[] amounts, int capacity) {
      if (capacity <= 0) {
         return;
      }
      bind(TextureMap.locationBlocksTexture);
      int bottom = y + h;
      for (int i = 0; i < ids.length; i++) {
         Fluid fluid = FluidRegistry.getFluid(ids[i]);
         if (fluid == null || amounts[i] <= 0) {
            continue;
         }
         int ph = Math.max(1, (int)((long)h * Math.min(capacity, amounts[i]) / capacity));
         ph = Math.min(ph, bottom - y);
         if (ph <= 0) {
            break;
         }
         IIcon icon = fluid.getStillIcon() != null ? fluid.getStillIcon() : fluid.getIcon();
         int color = fluid.getColor();
         GL11.glColor4f((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, 1F);
         for (int drawn = 0; drawn < ph; drawn += 16) {
            int seg = Math.min(16, ph - drawn);
            int top = bottom - drawn - seg;
            if (icon == null) {
               continue;
            }
            for (int dx = 0; dx < w; dx += 16) {
               int sw = Math.min(16, w - dx);
               Tessellator t = Tessellator.instance;
               double u0 = icon.getMinU();
               double u1 = icon.getInterpolatedU(sw);
               double v0 = icon.getInterpolatedV(16 - seg);
               double v1 = icon.getMaxV();
               t.startDrawingQuads();
               t.addVertexWithUV(x + dx, top + seg, 0, u0, v1);
               t.addVertexWithUV(x + dx + sw, top + seg, 0, u1, v1);
               t.addVertexWithUV(x + dx + sw, top, 0, u1, v0);
               t.addVertexWithUV(x + dx, top, 0, u0, v0);
               t.draw();
            }
         }
         bottom -= ph;
      }
      GL11.glColor4f(1F, 1F, 1F, 1F);
   }

   /** The upstream energy bar (red gradient), 11x50. */
   public static void energy(int x, int y, int stored, int max) {
      GL11.glColor4f(1F, 1F, 1F, 1F);
      bind(PARTS);
      blit(x, y, 78, 1, ENERGY_W, ENERGY_H, 128, 128);
      int barH = 46;
      int h = max <= 0 ? 0 : (int)((long)barH * Math.max(0, Math.min(max, stored)) / max);
      if (h > 0) {
         blit(x + 2, y + 2 + barH - h, 89, 3 + barH - h, 7, h, 128, 128);
      }
   }

   public static boolean inside(int mx, int my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   public static void fluidTooltip(List<String> tooltip, String title, int fluidId, int amount, int capacity) {
      if (title != null) {
         tooltip.add(title);
      }
      Fluid fluid = FluidRegistry.getFluid(fluidId);
      tooltip.add(fluid == null || amount <= 0 ? StatCollector.translateToLocal("gui.immersivepetroleum.empty") : new FluidStack(fluid, amount).getLocalizedName());
      tooltip.add(EnumChatFormatting.GRAY + (capacity > 0 ? amount + "/" + capacity + " mB" : amount + " mB"));
   }
}
