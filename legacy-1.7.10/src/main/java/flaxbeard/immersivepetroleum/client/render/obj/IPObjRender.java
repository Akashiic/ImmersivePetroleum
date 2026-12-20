package flaxbeard.immersivepetroleum.client.render.obj;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.model.AdvancedModelLoader;
import net.minecraftforge.client.model.IModelCustom;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

/**
 * Renders the original Immersive Petroleum Wavefront models in 1.7.10.
 *
 * <p>The upstream multiblock models are authored in "template space": one unit per block, with the
 * origin on the minimum corner of the master block of the multiblock template. Every backport
 * structure uses the same template coordinates and masters as upstream, so a model vertex
 * {@code m} sits at template position {@code master + m}. The backport maps a template cell to the
 * world with {@code world = master + X*(lx - mx) + Z*(lz - mz) + Y*(ly - my)}, where X and Z are
 * horizontal unit directions that depend on facing and mirroring. {@link #applyTemplateTransform}
 * builds exactly that affine map (including reflections for mirrored builds), so the model always
 * covers the blocks the player actually placed.</p>
 */
@SideOnly(Side.CLIENT)
public final class IPObjRender {
   private static final Map<String, IModelCustom> MODELS = new HashMap<>();
   private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);

   private IPObjRender() {
   }

   public static IModelCustom model(String path) {
      IModelCustom model = MODELS.get(path);
      if (model == null) {
         model = AdvancedModelLoader.loadModel(new ResourceLocation("immersivepetroleum", "models/" + path));
         MODELS.put(path, model);
      }

      return model;
   }

   public static ResourceLocation texture(String path) {
      return new ResourceLocation("immersivepetroleum", "textures/" + path);
   }

   public static void bind(ResourceLocation texture) {
      Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
   }

   /**
    * Multiplies the current matrix so that template-space model coordinates land on the world blocks.
    *
    * @param ax x component of the world direction of template +X
    * @param az z component of the world direction of template +X
    * @param bx x component of the world direction of template +Z
    * @param bz z component of the world direction of template +Z
    */
   public static void applyTemplateTransform(double renderX, double renderY, double renderZ, int ax, int az, int bx, int bz) {
      GL11.glTranslated(renderX, renderY, renderZ);
      double tx = 0.5 - 0.5 * ax - 0.5 * bx;
      double tz = 0.5 - 0.5 * az - 0.5 * bz;
      MATRIX.clear();
      MATRIX.put(new float[]{ax, 0.0F, az, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, bx, 0.0F, bz, 0.0F, (float)tx, 0.0F, (float)tz, 1.0F});
      MATRIX.flip();
      GL11.glMultMatrix(MATRIX);
   }

   /** Determinant sign of the horizontal part; negative means the model is mirrored. */
   public static boolean isReflection(int ax, int az, int bx, int bz) {
      return ax * bz - az * bx < 0;
   }

   /** Saves GL state and sets up lighting for a large static model. */
   public static void begin(TileEntity tile, int lightProbeX, int lightProbeY, int lightProbeZ) {
      GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT | GL11.GL_COLOR_BUFFER_BIT);
      GL11.glPushMatrix();
      GL11.glDisable(GL11.GL_CULL_FACE);
      GL11.glEnable(GL11.GL_ALPHA_TEST);
      GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
      GL11.glEnable(org.lwjgl.opengl.GL12.GL_RESCALE_NORMAL);
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      World world = tile.getWorldObj();
      if (world != null) {
         int brightness = world.getLightBrightnessForSkyBlocks(lightProbeX, lightProbeY, lightProbeZ, 0);
         OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, brightness % 65536, brightness / 65536);
      }
   }

   public static void end() {
      GL11.glPopMatrix();
      GL11.glPopAttrib();
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
   }

   /**
    * Draws a one-block Wavefront model (0..1 block space, like upstream block models) at the current
    * render origin, turned the way a blockstate "y" rotation of {@code blockstateY} degrees turns it.
    * The caller wraps this in {@link #begin} / {@link #end}.
    */
   public static void renderBlockModel(String modelPath, ResourceLocation texture, double x, double y, double z, int blockstateY) {
      GL11.glPushMatrix();
      GL11.glTranslated(x + 0.5, y, z + 0.5);
      GL11.glRotatef(-blockstateY, 0.0F, 1.0F, 0.0F);
      GL11.glTranslated(-0.5, 0.0, -0.5);
      bind(texture);
      model(modelPath).renderAll();
      GL11.glPopMatrix();
   }
}
