package flaxbeard.immersivepetroleum.common.diagnostics;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

public final class MachineProbeFixtures {
   private MachineProbeFixtures() {
   }

   public static void injectForeignTile(WorldServer world, int x, int y, int z, TileEntity tile) {
      if (world.blockExists(x, y, z) && world.getTileEntity(x, y, z) == null && tile != null) {
         tile.setWorldObj(world);
         tile.xCoord = x;
         tile.yCoord = y;
         tile.zCoord = z;
         tile.validate();
         Chunk chunk = world.getChunkFromChunkCoords(x >> 4, z >> 4);
         chunk.chunkTileEntityMap.put(new ChunkPosition(x & 15, y, z & 15), tile);
         if (world.getTileEntity(x, y, z) != tile) {
            throw new IllegalStateException("foreign tile fixture not installed");
         }
      } else {
         throw new IllegalStateException("foreign tile fixture precondition");
      }
   }
}
