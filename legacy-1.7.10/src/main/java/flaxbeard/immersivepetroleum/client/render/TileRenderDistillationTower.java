package flaxbeard.immersivepetroleum.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.client.render.obj.ActiveOverlay;
import flaxbeard.immersivepetroleum.client.render.obj.TileRenderObjMultiblock;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;

/** Distillation tower drawn with the original Immersive Petroleum model (multiblock/distillationtower.obj). */
@SideOnly(Side.CLIENT)
public final class TileRenderDistillationTower extends TileRenderObjMultiblock<TileEntityDistillationTower> {
   public TileRenderDistillationTower() {
      super(TileEntityDistillationTower.class, "multiblock/distillationtower.obj", "multiblock/distillation_tower.png");
   }

   private final ActiveOverlay overlay = new ActiveOverlay("multiblock/overlay/distillation_tower_active.png");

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

   /** Upstream's full-bright "running" overlay on the heater faces while the machine works. */
   @Override
   protected void renderDynamic(TileEntityDistillationTower tile, float partialTicks, boolean reflected) {
      if (!(ActiveOverlay.FORCED || tile.active || tile.cooldownTicks > 0)) {
         return;
      }

      this.overlay.begin(reflected)
         .planeX(2.0015, 0.0, 2.0, 0.5, 2.0, 16, 0, 32, 24)
         .planeX(0.9985, 2.0, 0.0, 0.5, 2.0, 16, 24, 32, 24)
         .planeZ(2.0015, 2.0, 1.0, 0.5, 2.0, 0, 0, 16, 24);
      this.overlay.end();
   }
}
