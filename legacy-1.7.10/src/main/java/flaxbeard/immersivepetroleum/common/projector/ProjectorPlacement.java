package flaxbeard.immersivepetroleum.common.projector;

import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import java.util.function.BooleanSupplier;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.ForgeEventFactory;

public final class ProjectorPlacement {
   private ProjectorPlacement() {
   }

   public static boolean place(World world, EntityPlayer player, Block block, int metadata, int x, int y, int z, BooleanSupplier authorized) {
      if (world != null
         && !world.isRemote
         && player != null
         && player.worldObj == world
         && block != null
         && authorized != null
         && world.blockExists(x, y, z)
         && authorized.getAsBoolean()) {
         Block prior = world.getBlock(x, y, z);
         int priorMeta = world.getBlockMetadata(x, y, z);
         if (world.getTileEntity(x, y, z) == null && prior.isReplaceable(world, x, y, z)) {
            BlockSnapshot eventSnapshot = BlockSnapshot.getBlockSnapshot(world, x, y, z);
            if (!authorized.getAsBoolean()
               || !world.blockExists(x, y, z)
               || world.getBlock(x, y, z) != prior
               || world.getBlockMetadata(x, y, z) != priorMeta
               || world.getTileEntity(x, y, z) != null) {
               return false;
            } else if (!world.setBlock(x, y, z, block, metadata, 2)) {
               return false;
            } else {
               IEParts.raiseSlab(world, x, y, z, block);
               ProjectorPlacement.OwnedCell own = new ProjectorPlacement.OwnedCell(world, block, metadata, x, y, z, prior, priorMeta);

               try {
                  if (!own.sameOwner()) {
                     throw new IllegalStateException("projector installed cell identity changed");
                  } else {
                     boolean canceled = ForgeEventFactory.onPlayerBlockPlace(player, eventSnapshot, ForgeDirection.UP).isCanceled();
                     if (canceled || !authorized.getAsBoolean()) {
                        own.rollback();
                        return false;
                     } else if (!own.sameOwner()) {
                        throw new IllegalStateException("projector placement replaced by callback");
                     } else {
                        world.markBlockForUpdate(x, y, z);
                        world.notifyBlockChange(x, y, z, block);
                        if (!authorized.getAsBoolean()) {
                           own.rollback();
                           return false;
                        } else if (!own.sameOwner()) {
                           throw new IllegalStateException("projector notification changed cell owner");
                        } else {
                           return true;
                        }
                     }
                  }
               } catch (RuntimeException var15) {
                  try {
                     own.rollback();
                  } catch (RuntimeException var14) {
                     var15.addSuppressed(var14);
                  }

                  throw var15;
               }
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private static final class OwnedCell {
      final World world;
      final Block installed;
      final Block prior;
      final int meta;
      final int priorMeta;
      final int x;
      final int y;
      final int z;
      final TileEntity tile;
      final NBTTagCompound originalTile;

      OwnedCell(World world, Block block, int meta, int x, int y, int z, Block prior, int priorMeta) {
         this.world = world;
         this.installed = block;
         this.meta = meta;
         this.x = x;
         this.y = y;
         this.z = z;
         this.prior = prior;
         this.priorMeta = priorMeta;
         this.tile = world.getTileEntity(x, y, z);
         this.originalTile = tileData(this.tile);
      }

      boolean sameOwner() {
         return this.world.blockExists(this.x, this.y, this.z)
            && this.world.getBlock(this.x, this.y, this.z) == this.installed
            && this.world.getBlockMetadata(this.x, this.y, this.z) == this.meta
            && this.world.getTileEntity(this.x, this.y, this.z) == this.tile;
      }

      void rollback() {
         if (this.sameOwner()) {
            NBTTagCompound current = tileData(this.tile);
            if (this.originalTile == null ? current == null : this.originalTile.equals(current)) {
               if (this.sameOwner()) {
                  this.world.setBlock(this.x, this.y, this.z, this.prior, this.priorMeta, 2);
                  if (this.world.blockExists(this.x, this.y, this.z)
                     && this.world.getBlock(this.x, this.y, this.z) == this.prior
                     && this.world.getBlockMetadata(this.x, this.y, this.z) == this.priorMeta
                     && this.world.getTileEntity(this.x, this.y, this.z) == null) {
                     this.world.markBlockForUpdate(this.x, this.y, this.z);
                  } else {
                     throw new IllegalStateException("projector owned placement restoration failed");
                  }
               }
            }
         }
      }

      private static NBTTagCompound tileData(TileEntity tile) {
         if (tile == null) {
            return null;
         } else {
            NBTTagCompound data = new NBTTagCompound();
            tile.writeToNBT(data);
            return data;
         }
      }
   }
}
