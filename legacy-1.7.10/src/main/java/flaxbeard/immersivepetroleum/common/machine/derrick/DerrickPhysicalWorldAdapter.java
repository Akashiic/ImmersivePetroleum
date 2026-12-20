package flaxbeard.immersivepetroleum.common.machine.derrick;

import flaxbeard.immersivepetroleum.common.blocks.BlockWellPipe;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.tile.TileEntityWell;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public final class DerrickPhysicalWorldAdapter implements DerrickDrillingEngine.PhysicalWorld {
   private final World world;
   private final TileEntityWell well;
   private final int x;
   private final int topY;
   private final int z;
   private int pendingY = Integer.MIN_VALUE;
   private Block pendingBlock;
   private int pendingMeta;

   public DerrickPhysicalWorldAdapter(World world, TileEntityWell well, int x, int topY, int z) {
      if (world != null && !world.isRemote && well != null) {
         this.world = world;
         this.well = well;
         this.x = x;
         this.topY = topY;
         this.z = z;
      } else {
         throw new IllegalArgumentException("server world/well");
      }
   }

   @Override
   public DerrickDrillingEngine.PlacementResult placeNextPhysicalPipe() {
      this.pendingY = Integer.MIN_VALUE;

      for (int y = this.topY - 1; y > this.well.yCoord; y--) {
         if (!this.world.blockExists(this.x, y, this.z)) {
            return DerrickDrillingEngine.PlacementResult.blocked();
         }

         Block block = this.world.getBlock(this.x, y, this.z);
         int meta = this.world.getBlockMetadata(this.x, y, this.z);
         if (block != PetroleumBlocks.WELL_PIPE || BlockWellPipe.isBroken(meta)) {
            if (!this.canReplace(block, y)) {
               return DerrickDrillingEngine.PlacementResult.blocked();
            } else {
               this.pendingY = y;
               this.pendingBlock = block;
               this.pendingMeta = meta;
               this.setPipe(y, block);
               return DerrickDrillingEngine.PlacementResult.placed(y);
            }
         }
      }

      return DerrickDrillingEngine.PlacementResult.blocked();
   }

   private boolean canReplace(Block block, int y) {
      if (block != Blocks.bedrock && block != PetroleumBlocks.WELL && !(block.getBlockHardness(this.world, this.x, y, this.z) < 0.0F)) {
         TileEntity tile = this.world.getTileEntity(this.x, y, this.z);
         return tile == null || block == PetroleumBlocks.WELL_PIPE;
      } else {
         return false;
      }
   }

   private void setPipe(int y, Block before) {
      boolean changed = before == PetroleumBlocks.WELL_PIPE
         ? this.world.setBlockMetadataWithNotify(this.x, y, this.z, 0, 3)
         : this.world.setBlock(this.x, y, this.z, PetroleumBlocks.WELL_PIPE, 0, 3);
      if (!changed
         || this.world.getBlock(this.x, y, this.z) != PetroleumBlocks.WELL_PIPE
         || BlockWellPipe.isBroken(this.world.getBlockMetadata(this.x, y, this.z))) {
         throw new IllegalStateException("physical pipe placement rejected or replaced at " + y);
      }
   }

   @Override
   public void rollbackPlacement(int y) {
      if (y == this.pendingY
         && this.pendingBlock != null
         && this.world.blockExists(this.x, y, this.z)
         && this.world.getBlock(this.x, y, this.z) == PetroleumBlocks.WELL_PIPE) {
         this.world.setBlockMetadataWithNotify(this.x, y, this.z, 1, 2);
         if (this.world.getBlock(this.x, y, this.z) == PetroleumBlocks.WELL_PIPE && BlockWellPipe.isBroken(this.world.getBlockMetadata(this.x, y, this.z))) {
            boolean restored = this.pendingBlock == PetroleumBlocks.WELL_PIPE
               ? this.world.setBlockMetadataWithNotify(this.x, y, this.z, this.pendingMeta, 3)
               : this.world.setBlock(this.x, y, this.z, this.pendingBlock, this.pendingMeta, 3);
            if ((restored || this.world.getBlockMetadata(this.x, y, this.z) == this.pendingMeta)
               && this.world.getBlock(this.x, y, this.z) == this.pendingBlock) {
               this.pendingY = Integer.MIN_VALUE;
               this.pendingBlock = null;
            } else {
               throw new IllegalStateException("physical rollback failed");
            }
         } else {
            throw new IllegalStateException("rollback could not suppress pipe removal accounting");
         }
      } else {
         throw new IllegalStateException("physical rollback ownership lost");
      }
   }

   @Override
   public void repairPhysicalPipes(int wellPipeLength, int realPipeLength) {
      int count = Math.min(wellPipeLength, realPipeLength);

      for (int i = 1; i < count; i++) {
         int y = this.topY - i;
         if (!this.world.blockExists(this.x, y, this.z)) {
            throw new IllegalStateException("repair column unloaded");
         }

         Block before = this.world.getBlock(this.x, y, this.z);
         if (before != PetroleumBlocks.WELL_PIPE && !this.canReplace(before, y)) {
            throw new IllegalStateException("repair blocked at " + y);
         }
      }

      for (int i = 1; i < count; i++) {
         int yx = this.topY - i;
         if (!this.world.blockExists(this.x, yx, this.z)) {
            throw new IllegalStateException("repair column unloaded during commit");
         }

         Block before = this.world.getBlock(this.x, yx, this.z);
         if (before != PetroleumBlocks.WELL_PIPE) {
            if (!this.canReplace(before, yx)) {
               throw new IllegalStateException("repair target changed at " + yx);
            }

            this.setPipe(yx, before);
         }
      }
   }
}
