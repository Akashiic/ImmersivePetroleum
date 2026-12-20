package flaxbeard.immersivepetroleum.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.client.render.obj.ActiveOverlay;
import flaxbeard.immersivepetroleum.client.render.obj.TileRenderObjMultiblock;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityHydrotreater;

/** Hydrotreater drawn with the original Immersive Petroleum model (multiblock/hydrotreater.obj). */
@SideOnly(Side.CLIENT)
public final class TileRenderHydrotreater extends TileRenderObjMultiblock<TileEntityHydrotreater> {
   public TileRenderHydrotreater() {
      super(TileEntityHydrotreater.class, "multiblock/hydrotreater.obj", "multiblock/hydrotreater.png");
   }

   private final ActiveOverlay overlay = new ActiveOverlay("multiblock/overlay/hydrotreater_active.png");

   @Override
   protected boolean shouldRender(TileEntityHydrotreater tile) {
      return tile.isFormed() && tile.isMasterPart();
   }

   @Override
   protected int[] worldOffset(TileEntityHydrotreater tile, int dx, int dz) {
      HydrotreaterStructure.WorldPos origin = HydrotreaterStructure.toWorld(0, 0, 0, tile.getFacing(), tile.isMirrored(), HydrotreaterStructure.MASTER);
      HydrotreaterStructure.WorldPos moved = HydrotreaterStructure.toWorld(
         0, 0, 0, tile.getFacing(), tile.isMirrored(), new HydrotreaterStructure.LocalPos(HydrotreaterStructure.MASTER.x + dx, HydrotreaterStructure.MASTER.y, HydrotreaterStructure.MASTER.z + dz)
      );
      return new int[]{moved.x - origin.x, moved.z - origin.z};
   }

   /** Upstream's full-bright "running" overlay on the heater faces while the machine works. */
   @Override
   protected void renderDynamic(TileEntityHydrotreater tile, float partialTicks, boolean reflected) {
      if (!(ActiveOverlay.FORCED || tile.isActive())) {
         return;
      }

      this.overlay.begin(reflected)
         .planeX(2.0015, 1.0, 2.0, 0.5, 3.0, 32, 0, 16, 40)
         .planeX(-0.0015, 2.0, 1.0, 0.5, 3.0, 32, 0, 16, 40)
         .planeZ(2.0015, 0.0, 2.0, 0.5, 3.0, 0, 0, 32, 40);
      this.overlay.end();
   }
}
