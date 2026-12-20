package flaxbeard.immersivepetroleum.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.client.render.obj.TileRenderObjMultiblock;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityCokerUnit;

/** Coker unit drawn with the original Immersive Petroleum model (multiblock/cokerunit.obj). */
@SideOnly(Side.CLIENT)
public final class TileRenderCokerUnit extends TileRenderObjMultiblock<TileEntityCokerUnit> {
   public TileRenderCokerUnit() {
      super(TileEntityCokerUnit.class, "multiblock/cokerunit.obj", "multiblock/cokerunit.png");
   }

   @Override
   protected boolean shouldRender(TileEntityCokerUnit tile) {
      return tile.isFormed() && tile.isMasterPart();
   }

   @Override
   protected int[] worldOffset(TileEntityCokerUnit tile, int dx, int dz) {
      CokerStructure.WorldPos origin = CokerStructure.toWorld(0, 0, 0, tile.getFacing(), tile.isMirrored(), CokerStructure.MASTER);
      CokerStructure.WorldPos moved = CokerStructure.toWorld(
         0, 0, 0, tile.getFacing(), tile.isMirrored(), new CokerStructure.LocalPos(CokerStructure.MASTER.x + dx, CokerStructure.MASTER.y, CokerStructure.MASTER.z + dz)
      );
      return new int[]{moved.x - origin.x, moved.z - origin.z};
   }
}
