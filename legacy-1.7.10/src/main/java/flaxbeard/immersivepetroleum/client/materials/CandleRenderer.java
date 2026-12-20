package flaxbeard.immersivepetroleum.client.materials;

import cpw.mods.fml.client.registry.ISimpleBlockRenderingHandler;
import flaxbeard.immersivepetroleum.common.compat.materials.PetroleumCandleGeometry;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import org.lwjgl.opengl.GL11;

public final class CandleRenderer implements ISimpleBlockRenderingHandler {
   private final int id;

   public CandleRenderer(int id) {
      this.id = id;
   }

   public int getRenderId() {
      return this.id;
   }

   public boolean shouldRender3DInInventory(int modelId) {
      return true;
   }

   public boolean renderWorldBlock(IBlockAccess world, int x, int y, int z, Block block, int modelId, RenderBlocks renderer) {
      int count = PetroleumCandleGeometry.count(world.getBlockMetadata(x, y, z));
      boolean rendered = false;

      for (int i = 0; i < count; i++) {
         double cx = PetroleumCandleGeometry.flameX(count, i);
         double cz = PetroleumCandleGeometry.flameZ(count, i);
         double h = PetroleumCandleGeometry.bodyHeight(count, i);
         renderer.setRenderBounds(cx - 0.0625, 0.0, cz - 0.0625, cx + 0.0625, h, cz + 0.0625);
         rendered |= renderer.renderStandardBlock(block, x, y, z);
         renderer.setRenderBounds(cx - 0.015625, h, cz - 0.015625, cx + 0.015625, PetroleumCandleGeometry.flameY(count, i), cz + 0.015625);
         rendered |= renderer.renderStandardBlock(Blocks.coal_block, x, y, z);
      }

      return rendered;
   }

   public void renderInventoryBlock(Block block, int metadata, int modelId, RenderBlocks renderer) {
      GL11.glPushAttrib(8257);
      GL11.glPushMatrix();

      try {
         GL11.glTranslatef(-0.5F, -0.15F, -0.5F);
         double cx = 0.5;
         double cz = 0.5;
         double h = PetroleumCandleGeometry.bodyHeight(1, 0);
         GL11.glColor4f(0.9490196F, 0.8784314F, 0.6431373F, 1.0F);
         cuboid(renderer, block, cx - 0.0625, 0.0, cz - 0.0625, cx + 0.0625, h, cz + 0.0625, block.getIcon(0, 0));
         GL11.glColor4f(0.12F, 0.1F, 0.08F, 1.0F);
         cuboid(
            renderer,
            Blocks.coal_block,
            cx - 0.015625,
            h,
            cz - 0.015625,
            cx + 0.015625,
            PetroleumCandleGeometry.flameY(1, 0),
            cz + 0.015625,
            Blocks.coal_block.getIcon(0, 0)
         );
      } finally {
         GL11.glPopMatrix();
         GL11.glPopAttrib();
      }
   }

   private static void cuboid(RenderBlocks renderer, Block block, double minX, double minY, double minZ, double maxX, double maxY, double maxZ, IIcon icon) {
      renderer.setRenderBounds(minX, minY, minZ, maxX, maxY, maxZ);
      Tessellator t = Tessellator.instance;
      t.startDrawingQuads();
      t.setNormal(0.0F, -1.0F, 0.0F);
      renderer.renderFaceYNeg(block, 0.0, 0.0, 0.0, icon);
      t.draw();
      t.startDrawingQuads();
      t.setNormal(0.0F, 1.0F, 0.0F);
      renderer.renderFaceYPos(block, 0.0, 0.0, 0.0, icon);
      t.draw();
      t.startDrawingQuads();
      t.setNormal(0.0F, 0.0F, -1.0F);
      renderer.renderFaceZNeg(block, 0.0, 0.0, 0.0, icon);
      t.draw();
      t.startDrawingQuads();
      t.setNormal(0.0F, 0.0F, 1.0F);
      renderer.renderFaceZPos(block, 0.0, 0.0, 0.0, icon);
      t.draw();
      t.startDrawingQuads();
      t.setNormal(-1.0F, 0.0F, 0.0F);
      renderer.renderFaceXNeg(block, 0.0, 0.0, 0.0, icon);
      t.draw();
      t.startDrawingQuads();
      t.setNormal(1.0F, 0.0F, 0.0F);
      renderer.renderFaceXPos(block, 0.0, 0.0, 0.0, icon);
      t.draw();
   }
}
