package flaxbeard.immersivepetroleum.common.tile;

import net.minecraft.tileentity.TileEntity;

public final class TileEntityWellPipe extends TileEntity {
   public TileEntityWell getWell() {
      if (this.worldObj == null) {
         return null;
      } else {
         for (int y = this.yCoord - 1; this.worldObj.blockExists(this.xCoord, y, this.zCoord); y--) {
            TileEntity lower = this.worldObj.getTileEntity(this.xCoord, y, this.zCoord);
            if (lower instanceof TileEntityWell) {
               return (TileEntityWell)lower;
            }

            if (!(lower instanceof TileEntityWellPipe)) {
               break;
            }
         }

         return null;
      }
   }

   public TileEntityWell findWellBelowForRemoval() {
      if (this.worldObj == null) {
         return null;
      } else {
         for (int y = this.yCoord - 1; this.worldObj.blockExists(this.xCoord, y, this.zCoord); y--) {
            TileEntity lower = this.worldObj.getTileEntity(this.xCoord, y, this.zCoord);
            if (lower instanceof TileEntityWell) {
               return (TileEntityWell)lower;
            }
         }

         return null;
      }
   }
}
