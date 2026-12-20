package flaxbeard.immersivepetroleum.client.render.obj;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/**
 * Full-bright "machine running" overlay quads drawn just outside a model face, like upstream's
 * active overlays (64x64 texture, regions given in pixels). Coordinates are in template space.
 */
@SideOnly(Side.CLIENT)
public final class ActiveOverlay {
   /** Showcase/screenshot aid: {@code -Dimmersivepetroleum.showcaseActive=true} draws overlays on idle machines. */
   public static final boolean FORCED = Boolean.getBoolean("immersivepetroleum.showcaseActive");

   private final ResourceLocation texture;
   private final Tessellator tes = Tessellator.instance;
   private boolean flipU;

   public ActiveOverlay(String texturePath) {
      this.texture = IPObjRender.texture(texturePath);
   }

   /** Binds the overlay texture and switches to full-bright, unlit drawing. */
   public ActiveOverlay begin(boolean reflected) {
      this.flipU = reflected;
      IPObjRender.bind(this.texture);
      GL11.glDisable(GL11.GL_LIGHTING);
      OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
      this.tes.startDrawingQuads();
      this.tes.setColorOpaque_F(1.0F, 1.0F, 1.0F);
      return this;
   }

   public void end() {
      this.tes.draw();
   }

   /** Quad on the plane x = {@code x}, spanning z0..z1 and y0..y1; u runs from z0 to z1. */
   public ActiveOverlay planeX(double x, double z0, double z1, double y0, double y1, int px, int py, int pw, int ph) {
      double[] u = this.u(px, pw);
      double v0 = py / 64.0;
      double v1 = (py + ph) / 64.0;
      this.tes.addVertexWithUV(x, y1, z0, u[0], v0);
      this.tes.addVertexWithUV(x, y1, z1, u[1], v0);
      this.tes.addVertexWithUV(x, y0, z1, u[1], v1);
      this.tes.addVertexWithUV(x, y0, z0, u[0], v1);
      return this;
   }

   /** Quad on the plane z = {@code z}, spanning x0..x1 and y0..y1; u runs from x0 to x1. */
   public ActiveOverlay planeZ(double z, double x0, double x1, double y0, double y1, int px, int py, int pw, int ph) {
      double[] u = this.u(px, pw);
      double v0 = py / 64.0;
      double v1 = (py + ph) / 64.0;
      this.tes.addVertexWithUV(x0, y1, z, u[0], v0);
      this.tes.addVertexWithUV(x1, y1, z, u[1], v0);
      this.tes.addVertexWithUV(x1, y0, z, u[1], v1);
      this.tes.addVertexWithUV(x0, y0, z, u[0], v1);
      return this;
   }

   private double[] u(int px, int pw) {
      double a = px / 64.0;
      double b = (px + pw) / 64.0;
      return this.flipU ? new double[]{b, a} : new double[]{a, b};
   }
}
