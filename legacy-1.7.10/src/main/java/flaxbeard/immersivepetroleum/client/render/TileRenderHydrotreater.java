package flaxbeard.immersivepetroleum.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.client.render.obj.TileRenderObjMultiblock;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityHydrotreater;

/** Hydrotreater drawn with the original Immersive Petroleum model (multiblock/hydrotreater.obj). */
@SideOnly(Side.CLIENT)
public final class TileRenderHydrotreater extends TileRenderObjMultiblock<TileEntityHydrotreater> {
   public TileRenderHydrotreater() {
      super(TileEntityHydrotreater.class, "multiblock/hydrotreater.obj", "multiblock/hydrotreater.png");
   }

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
}
