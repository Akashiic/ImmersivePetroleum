package flaxbeard.immersivepetroleum.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.client.render.obj.IPObjRender;
import flaxbeard.immersivepetroleum.client.render.obj.TileRenderObjMultiblock;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDerrick;
import org.lwjgl.opengl.GL11;

/** Derrick drawn with the original Immersive Petroleum model (multiblock/derrick.obj). */
@SideOnly(Side.CLIENT)
public final class TileRenderDerrick extends TileRenderObjMultiblock<TileEntityDerrick> {
   public TileRenderDerrick() {
      super(TileEntityDerrick.class, "multiblock/derrick.obj", "multiblock/derrick.png");
   }

   @Override
   protected boolean shouldRender(TileEntityDerrick tile) {
      return tile.isFormed() && tile.isMasterPart();
   }

   @Override
   protected int[] worldOffset(TileEntityDerrick tile, int dx, int dz) {
      DerrickStructure.WorldPos origin = DerrickStructure.toWorld(0, 0, 0, tile.getFacing(), tile.isMirrored(), DerrickStructure.MASTER);
      DerrickStructure.WorldPos moved = DerrickStructure.toWorld(
         0, 0, 0, tile.getFacing(), tile.isMirrored(), new DerrickStructure.LocalPos(DerrickStructure.MASTER.x + dx, DerrickStructure.MASTER.y, DerrickStructure.MASTER.z + dz)
      );
      return new int[]{moved.x - origin.x, moved.z - origin.z};
   }

   @Override
   protected void renderDynamic(TileEntityDerrick tile, float partialTicks, boolean reflected) {
      // Same motion as upstream: the drill spins on top of the master block and the pipe string
      // sinks one block for every full turn.
      float rot = tile.rotation + (tile.isActive() ? 10.0F * partialTicks : 0.0F);
      GL11.glPushMatrix();
      GL11.glTranslatef(0.5F, 1.0F, 0.5F);
      GL11.glRotatef(reflected ? -rot : rot, 0.0F, 1.0F, 0.0F);
      IPObjRender.model("multiblock/derrick_drill.obj").renderAll();
      float pipeHeight = -(rot / 360.0F);

      for (int i = 0; i < 6; i++) {
         float y = pipeHeight + i;
         if (y > -1.0F) {
            GL11.glPushMatrix();
            GL11.glTranslatef(0.0F, y + 0.75F, 0.0F);
            IPObjRender.model(i < 5 ? "multiblock/derrick_pipe_segment.obj" : "multiblock/derrick_pipe_top.obj").renderAll();
            GL11.glPopMatrix();
         }
      }

      GL11.glPopMatrix();
   }
}
