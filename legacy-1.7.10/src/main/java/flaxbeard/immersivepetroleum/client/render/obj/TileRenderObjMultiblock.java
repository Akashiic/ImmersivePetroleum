package flaxbeard.immersivepetroleum.client.render.obj;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.model.IModelCustom;

/**
 * Base renderer for a formed multiblock drawn with an upstream Wavefront model in template space.
 * Subclasses say whether a tile is a formed master and how template offsets map to world offsets.
 */
@SideOnly(Side.CLIENT)
public abstract class TileRenderObjMultiblock<T extends TileEntity> extends TileEntitySpecialRenderer {
   private final Class<T> type;
   private final String modelPath;
   private final ResourceLocation texture;

   protected TileRenderObjMultiblock(Class<T> type, String modelPath, String texturePath) {
      this.type = type;
      this.modelPath = modelPath;
      this.texture = IPObjRender.texture(texturePath);
   }

   /** True only for the formed master tile, which draws the whole machine. */
   protected abstract boolean shouldRender(T tile);

   /**
    * World offset of the template cell {@code master + (dx, 0, dz)}; called with (1,0) and (0,1)
    * to recover the facing/mirroring axes. Returns {x, z}.
    */
   protected abstract int[] worldOffset(T tile, int dx, int dz);

   /** Extra parts drawn in template space after the static model (texture is still bound). */
   protected void renderDynamic(T tile, float partialTicks, boolean reflected) {
   }

   protected final IModelCustom model() {
      return IPObjRender.model(this.modelPath);
   }

   @Override
   public final void renderTileEntityAt(TileEntity raw, double x, double y, double z, float partialTicks) {
      if (!this.type.isInstance(raw)) {
         return;
      }

      T tile = this.type.cast(raw);
      if (tile.getWorldObj() == null || !this.shouldRender(tile)) {
         return;
      }

      int[] xAxis = this.worldOffset(tile, 1, 0);
      int[] zAxis = this.worldOffset(tile, 0, 1);
      IPObjRender.begin(tile, tile.xCoord, tile.yCoord + 1, tile.zCoord);

      try {
         IPObjRender.applyTemplateTransform(x, y, z, xAxis[0], xAxis[1], zAxis[0], zAxis[1]);
         IPObjRender.bind(this.texture);
         this.model().renderAll();
         this.renderDynamic(tile, partialTicks, IPObjRender.isReflection(xAxis[0], xAxis[1], zAxis[0], zAxis[1]));
      } finally {
         IPObjRender.end();
      }
   }
}
