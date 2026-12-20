package flaxbeard.immersivepetroleum.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.client.render.obj.TileRenderObjMultiblock;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;

/** Distillation tower drawn with the original Immersive Petroleum model (multiblock/distillationtower.obj). */
@SideOnly(Side.CLIENT)
public final class TileRenderDistillationTower extends TileRenderObjMultiblock<TileEntityDistillationTower> {
   public TileRenderDistillationTower() {
      super(TileEntityDistillationTower.class, "multiblock/distillationtower.obj", "multiblock/distillation_tower.png");
   }

   @Override
   protected boolean shouldRender(TileEntityDistillationTower tile) {
      return tile.formed && tile.isMasterPart();
   }

   @Override
   protected int[] worldOffset(TileEntityDistillationTower tile, int dx, int dz) {
      DistillationStructure.WorldPos origin = DistillationStructure.toWorld(0, 0, 0, tile.getFacing(), tile.mirrored, DistillationStructure.MASTER);
      DistillationStructure.WorldPos moved = DistillationStructure.toWorld(
         0, 0, 0, tile.getFacing(), tile.mirrored, new DistillationStructure.LocalPos(DistillationStructure.MASTER.x + dx, DistillationStructure.MASTER.y, DistillationStructure.MASTER.z + dz)
      );
      return new int[]{moved.x - origin.x, moved.z - origin.z};
   }
}
