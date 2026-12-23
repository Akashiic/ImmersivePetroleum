package flaxbeard.immersivepetroleum.client.gasgenerator;

import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.gasgenerator.TileEntityGasGenerator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class GasGeneratorRenderer extends TileEntitySpecialRenderer {
   public void renderTileEntityAt(TileEntity raw, double x, double y, double z, float partial) {
      if (raw instanceof TileEntityGasGenerator) {
         TileEntityGasGenerator tile = (TileEntityGasGenerator)raw;
         GL11.glPushAttrib(8193);
         GL11.glPushMatrix();

         try {
            this.bindTexture(TextureMap.locationBlocksTexture);
            GL11.glTranslated(x + 0.5, y, z + 0.5);
            ForgeDirection facing = tile.getFront();
            GL11.glRotatef(
               facing == ForgeDirection.EAST ? -90.0F : (facing == ForgeDirection.SOUTH ? 180.0F : (facing == ForgeDirection.WEST ? 90.0F : 0.0F)),
               0.0F,
               1.0F,
               0.0F
            );
            draw(tile.isActive(), tile.getWorldObj().getLightBrightnessForSkyBlocks(tile.xCoord, tile.yCoord, tile.zCoord, 0));
         } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
         }
      }
   }

   private static final net.minecraft.util.ResourceLocation TEXTURE = flaxbeard.immersivepetroleum.client.render.obj.IPObjRender.texture("block/obj/generator.png");

   /** Draws the original portable generator model; origin is the block's bottom centre, front to -Z. */
   public static void draw(boolean active, int brightness) {
      GL11.glDisable(2884);
      GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
      // Upstream blockstate turns the model 180 degrees for a north-facing generator.
      flaxbeard.immersivepetroleum.client.render.obj.IPObjRender.renderBlockModel("block/generator.obj", TEXTURE, -0.5, 0.0, -0.5, 180);
      flaxbeard.immersivepetroleum.client.render.obj.IPObjRender.bind(TextureMap.locationBlocksTexture);
   }
}
