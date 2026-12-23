package flaxbeard.immersivepetroleum.client.render;

import blusunrize.immersiveengineering.common.IEContent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.lubrication.LubricationMachines;
import flaxbeard.immersivepetroleum.common.tile.TileEntityAutoLubricator;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class TileRenderAutoLubricator extends TileEntitySpecialRenderer {
   private static List<TileRenderAutoLubricator.Face> compiling;
   private static final List<TileRenderAutoLubricator.Face> MODEL = build(false);
   private static final List<TileRenderAutoLubricator.Face> CAN = build(true);
   private static final List<TileRenderAutoLubricator.Face> LIQUID = liquid();
   private static final List<TileRenderAutoLubricator.Face> GAUGE = gauge();

   private static List<TileRenderAutoLubricator.Face> build(boolean can) {
      compiling = new ArrayList<>();
      if (can) {
         drawCan(0, 0);
      } else {
         drawModel(0, false, 0);
      }

      List<TileRenderAutoLubricator.Face> result = compiling;
      compiling = null;
      return result;
   }

   private static List<TileRenderAutoLubricator.Face> liquid() {
      compiling = new ArrayList<>();
      cylinder(0.235, 0.0, 1.0, 1, 0.67F, 0.59F, 0.17F);
      List<TileRenderAutoLubricator.Face> result = compiling;
      compiling = null;
      return result;
   }

   private static List<TileRenderAutoLubricator.Face> gauge() {
      compiling = new ArrayList<>();
      box(0.0, 0.13, -0.181, 1.0, 0.2, -0.177, 1, 0.86F, 0.75F, 0.22F);
      List<TileRenderAutoLubricator.Face> result = compiling;
      compiling = null;
      return result;
   }

   public void renderTileEntityAt(TileEntity raw, double x, double y, double z, float partial) {
      if (raw instanceof TileEntityAutoLubricator && !((TileEntityAutoLubricator)raw).isUpper()) {
         TileEntityAutoLubricator tile = (TileEntityAutoLubricator)raw;
         GL11.glPushMatrix();
         boolean cull = GL11.glIsEnabled(2884);

         try {
            this.bindTexture(TextureMap.locationBlocksTexture);
            GL11.glDisable(2884);
            GL11.glTranslated(x + 0.5, y, z + 0.5);
            rotate(tile.getFacing());
            int brightness = tile.getWorldObj() == null
               ? 15728880
               : tile.getWorldObj().getLightBrightnessForSkyBlocks(tile.xCoord, tile.yCoord + 1, tile.zCoord, 0);
            drawModel(tile.getFluidAmount(), tile.isActive(), brightness);
            LubricationMachines.Target connected = LubricationMachines.adjacent(
               tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord, tile.getFacing()
            );
            if (connected != null) {
               renderPipes(connected, tile.getFacing(), brightness);
            }
         } finally {
            if (cull) {
               GL11.glEnable(2884);
            } else {
               GL11.glDisable(2884);
            }

            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glPopMatrix();
         }
      }
   }

   private static final net.minecraft.util.ResourceLocation PIPE_TEXTURE = flaxbeard.immersivepetroleum.client.render.obj.IPObjRender.texture("models/lube_pipe.png");

   /** The pipes are drawn from the corner of the block, along the axes of the world */
   private static void renderPipes(LubricationMachines.Target target, ForgeDirection facing, int brightness) {
      LubricationMachines.Placement place = LubricationMachines.getPlacement(target);
      if (place == null) {
         return;
      }
      boolean crusher = target.kind.equals("crusher");
      int behind = crusher ? 3 : (target.kind.equals("excavator") ? 5 : 2);
      GL11.glPushMatrix();
      GL11.glRotatef(-degrees(facing), 0.0F, 1.0F, 0.0F);
      GL11.glTranslated(-0.5, 0.0, -0.5);
      boolean mirrored = place.mirrored;
      switch (place.front) {
         case NORTH:
            GL11.glRotatef(90.0F, 0.0F, 1.0F, 0.0F);
            GL11.glTranslatef(-behind, 0.0F, crusher ? 0 : (mirrored ? 1 : -3));
            break;
         case SOUTH:
            GL11.glRotatef(270.0F, 0.0F, 1.0F, 0.0F);
            GL11.glTranslatef(1 - behind, 0.0F, crusher ? -1 : (mirrored ? 0 : -4));
            break;
         case EAST:
            GL11.glTranslatef(1 - behind, 0.0F, crusher ? 0 : (mirrored ? 1 : -3));
            break;
         default:
            GL11.glRotatef(180.0F, 0.0F, 1.0F, 0.0F);
            GL11.glTranslatef(-behind, 0.0F, crusher ? -1 : (mirrored ? 0 : -4));
      }
      flaxbeard.immersivepetroleum.client.render.obj.IPObjRender.bind(PIPE_TEXTURE);
      net.minecraft.client.renderer.OpenGlHelper.setLightmapTextureCoords(
         net.minecraft.client.renderer.OpenGlHelper.lightmapTexUnit, brightness & 65535, brightness >> 16
      );
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      flaxbeard.immersivepetroleum.client.model.ModelLubricantPipes.get(target.kind, mirrored).render();
      GL11.glPopMatrix();
   }

   private static float degrees(ForgeDirection facing) {
      return facing == ForgeDirection.EAST ? -90.0F : (facing == ForgeDirection.SOUTH ? 180.0F : (facing == ForgeDirection.WEST ? 90.0F : 0.0F));
   }

   public static void rotate(ForgeDirection facing) {
      GL11.glRotatef(degrees(facing), 0.0F, 1.0F, 0.0F);
   }

   private static final net.minecraft.util.ResourceLocation LUBRICATOR_TEXTURE = flaxbeard.immersivepetroleum.client.render.obj.IPObjRender.texture("models/lubricator.png");

   /** Lubricant column inside the glass, as upstream: x/z 0.25..0.75, from y 0.875 up by the fill level. */
   private static void drawLubricant(double level) {
      net.minecraftforge.fluids.Fluid fluid = net.minecraftforge.fluids.FluidRegistry.getFluid("lubricant");
      IIcon icon = fluid == null ? null : fluid.getStillIcon();
      if (icon == null) {
         return;
      }
      flaxbeard.immersivepetroleum.client.render.obj.IPObjRender.bind(TextureMap.locationBlocksTexture);
      double r = 0.25;
      double y0 = 0.875;
      double y1 = y0 + level;
      double u0 = icon.getMinU();
      double u1 = icon.getInterpolatedU(8.0);
      double v0 = icon.getInterpolatedV(16.0 * (1.0 - level));
      double v1 = icon.getMaxV();
      int color = fluid.getColor();
      Tessellator t = Tessellator.instance;
      t.startDrawingQuads();
      t.setColorOpaque((color >> 16) & 255, (color >> 8) & 255, color & 255);
      double[][] sides = {{-r, -r, r, -r}, {r, -r, r, r}, {r, r, -r, r}, {-r, r, -r, -r}};
      for (double[] e : sides) {
         t.addVertexWithUV(e[0], y0, e[1], u0, v1);
         t.addVertexWithUV(e[2], y0, e[3], u1, v1);
         t.addVertexWithUV(e[2], y1, e[3], u1, v0);
         t.addVertexWithUV(e[0], y1, e[1], u0, v0);
      }
      double tv = icon.getInterpolatedV(8.0);
      t.addVertexWithUV(-r, y1, -r, u0, icon.getMinV());
      t.addVertexWithUV(-r, y1, r, u0, tv);
      t.addVertexWithUV(r, y1, r, u1, tv);
      t.addVertexWithUV(r, y1, -r, u1, icon.getMinV());
      t.draw();
   }

   public static void drawModel(int amount, boolean active, int brightness) {
      if (compiling == null) {
         GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
         if (amount > 0) {
            drawLubricant(Math.min(1.0, amount / (double)flaxbeard.immersivepetroleum.common.tile.TileEntityAutoLubricator.CAPACITY));
         }
         // Upstream blockstate: east 0, south 90, west 180, north 270; callers turn north to 0.
         GL11.glEnable(GL11.GL_BLEND);
         GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
         flaxbeard.immersivepetroleum.client.render.obj.IPObjRender.renderBlockModel("block/autolubricator.obj", LUBRICATOR_TEXTURE, -0.5, 0.0, -0.5, 270);
         GL11.glDisable(GL11.GL_BLEND);
         flaxbeard.immersivepetroleum.client.render.obj.IPObjRender.bind(TextureMap.locationBlocksTexture);
      } else {
         int wood = 0;
         int metal = 1;
         box(-0.43, 0.0, -0.43, 0.43, 0.12, 0.43, wood, 0.65F, 0.4F, 0.23F);
         box(-0.36, 0.12, -0.36, 0.36, 0.48, 0.36, wood, 0.7F, 0.45F, 0.24F);
         cylinder(0.37, 0.45, 0.54, metal, 0.6F, 0.59F, 0.51F);
         cylinder(0.27, 1.65, 1.73, metal, 0.65F, 0.57F, 0.3F);
         cylinder(0.14, 1.72, 1.92, metal, 0.38F, 0.41F, 0.41F);
         cylinder(0.18, 1.91, 2.0, metal, 0.28F, 0.48F, 0.66F);

         for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
               box(sx * 0.23 - 0.025, 0.52, sz * 0.23 - 0.025, sx * 0.23 + 0.025, 1.68, sz * 0.23 + 0.025, metal, 0.63F, 0.58F, 0.33F);
            }
         }

         if (amount > 0) {
            cylinder(0.235, 0.55, 0.55 + 1.06 * Math.min(8000, amount) / 8000.0, metal, 0.67F, 0.59F, 0.17F);
         }

         for (int i = 0; i <= 8; i++) {
            box(0.24, 0.56 + i * 0.13, -0.29, 0.31, 0.575 + i * 0.13, -0.25, metal, 0.88F, 0.87F, 0.65F);
         }

         box(-0.07, 0.65, -0.52, 0.07, 0.79, -0.27, metal, 0.65F, 0.4F, 0.2F);
         box(-0.055, 0.72, -0.56, 0.055, 1.25, -0.45, metal, 0.65F, 0.4F, 0.2F);
         box(-0.055, 1.14, -0.72, 0.055, 1.25, -0.45, metal, 0.65F, 0.4F, 0.2F);
         box(-0.15, 0.18, -0.38, 0.15, 0.31, -0.36, metal, active ? 0.25F : 0.24F, active ? 0.83F : 0.27F, 0.18F);
      }
   }

   public static void drawCan(int amount, int brightness) {
      if (compiling == null) {
         draw(CAN, brightness);
         if (amount > 0) {
            GL11.glPushMatrix();

            try {
               GL11.glTranslated(-0.16, 0.0, 0.0);
               GL11.glScaled(0.32 * Math.min(8000, amount) / 8000.0, 1.0, 1.0);
               draw(GAUGE, brightness);
            } finally {
               GL11.glPopMatrix();
            }
         }
      } else {
         int metal = 1;
         box(-0.3, 0.0, -0.17, 0.3, 0.58, 0.17, metal, 0.63F, 0.12F, 0.09F);
         box(-0.23, 0.58, -0.12, 0.23, 0.67, 0.12, metal, 0.72F, 0.18F, 0.12F);
         box(-0.18, 0.65, -0.07, -0.1, 0.86, 0.07, metal, 0.37F, 0.37F, 0.33F);
         box(0.1, 0.65, -0.07, 0.18, 0.86, 0.07, metal, 0.37F, 0.37F, 0.33F);
         box(-0.18, 0.8, -0.07, 0.18, 0.88, 0.07, metal, 0.37F, 0.37F, 0.33F);
         box(0.25, 0.42, -0.055, 0.55, 0.5, 0.055, metal, 0.7F, 0.6F, 0.25F);
         box(0.48, 0.48, -0.04, 0.56, 0.7, 0.04, metal, 0.7F, 0.6F, 0.25F);
         box(-0.2, 0.11, -0.175, 0.2, 0.44, -0.17, metal, 0.17F, 0.19F, 0.18F);
         if (amount > 0) {
            box(-0.16, 0.13, -0.181, -0.16 + 0.32 * Math.min(8000, amount) / 8000.0, 0.2, -0.177, metal, 0.86F, 0.75F, 0.22F);
         }
      }
   }

   private static void cylinder(double r, double y0, double y1, int icon, float red, float green, float blue) {
      for (int i = 0; i < 24; i++) {
         double a = i * Math.PI / 12.0;
         double b = (i + 1) * Math.PI / 12.0;
         double x0 = Math.cos(a) * r;
         double z0 = Math.sin(a) * r;
         double x1 = Math.cos(b) * r;
         double z1 = Math.sin(b) * r;
         quad(icon, red, green, blue, x0, y0, z0, x1, y0, z1, x1, y1, z1, x0, y1, z0);
         quad(icon, red, green, blue, 0.0, y1, 0.0, x0, y1, z0, x1, y1, z1, 0.0, y1, 0.0);
         quad(icon, red, green, blue, 0.0, y0, 0.0, x1, y0, z1, x0, y0, z0, 0.0, y0, 0.0);
      }
   }

   private static void box(double x0, double y0, double z0, double x1, double y1, double z1, int icon, float r, float g, float b) {
      quad(icon, r, g, b, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
      quad(icon, r, g, b, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
      quad(icon, r, g, b, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
      quad(icon, r, g, b, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1);
      quad(icon, r, g, b, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0);
      quad(icon, r, g, b, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
   }

   private static void quad(int icon, float r, float g, float b, double... p) {
      compiling.add(new TileRenderAutoLubricator.Face(icon, r, g, b, p));
   }

   private static void draw(List<TileRenderAutoLubricator.Face> faces, int brightness) {
      Tessellator t = Tessellator.instance;
      t.startDrawingQuads();
      t.setBrightness(brightness);
      IIcon wood = IEContent.blockTreatedWood.getIcon(0, 0);
      IIcon metal = Blocks.iron_block.getIcon(0, 0);
      if (wood == null) {
         wood = Blocks.planks.getIcon(0, 0);
      }

      for (TileRenderAutoLubricator.Face f : faces) {
         IIcon icon = f.material == 0 ? wood : metal;
         if (icon != null) {
            t.setColorOpaque_F(f.r, f.g, f.b);
            t.setNormal(f.nx, f.ny, f.nz);

            for (int i = 0; i < 4; i++) {
               t.addVertexWithUV(
                  f.p[i * 3],
                  f.p[i * 3 + 1],
                  f.p[i * 3 + 2],
                  i != 0 && i != 3 ? icon.getMaxU() : icon.getMinU(),
                  i < 2 ? icon.getMinV() : icon.getMaxV()
               );
            }
         }
      }

      t.draw();
   }

   private static final class Face {
      final int material;
      final float r;
      final float g;
      final float b;
      final float nx;
      final float ny;
      final float nz;
      final double[] p;

      Face(int material, float r, float g, float b, double[] p) {
         this.material = material;
         this.r = r;
         this.g = g;
         this.b = b;
         this.p = p;
         double ax = p[3] - p[0];
         double ay = p[4] - p[1];
         double az = p[5] - p[2];
         double bx = p[6] - p[0];
         double by = p[7] - p[1];
         double bz = p[8] - p[2];
         double x = ay * bz - az * by;
         double y = az * bx - ax * bz;
         double z = ax * by - ay * bx;
         double length = Math.sqrt(x * x + y * y + z * z);
         this.nx = length == 0.0 ? 0.0F : (float)(x / length);
         this.ny = length == 0.0 ? 1.0F : (float)(y / length);
         this.nz = length == 0.0 ? 0.0F : (float)(z / length);
      }
   }
}
