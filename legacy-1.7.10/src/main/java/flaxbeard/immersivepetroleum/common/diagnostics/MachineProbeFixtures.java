package flaxbeard.immersivepetroleum.common.diagnostics;

import blusunrize.immersiveengineering.common.blocks.metal.TileEntityFluidPipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

public final class MachineProbeFixtures {
   private MachineProbeFixtures() {
   }

   /** Gives a pipe a colour and a closed bottom, to see whether both survive */
   public static void changePipe(TileEntityFluidPipe pipe, int colour) {
      NBTTagCompound data = pipeData(pipe);
      data.setInteger("colour", colour);
      data.setIntArray("sideConfig", new int[]{0, 1, 1, 1, 1, 1});
      pipe.readFromNBT(data);
   }

   public static NBTTagCompound pipeData(TileEntityFluidPipe pipe) {
      NBTTagCompound data = new NBTTagCompound();
      pipe.writeToNBT(data);
      return data;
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
