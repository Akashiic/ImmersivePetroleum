package flaxbeard.immersivepetroleum.common.compat.materials;

import flaxbeard.immersivepetroleum.common.placement.OwnedItemPlacement;
import flaxbeard.immersivepetroleum.common.placement.OwnedMetadataPlacement;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

public final class ItemBlockPetroleumCandle extends ItemBlock {
   public ItemBlockPetroleumCandle(Block block) {
      super(block);
      this.setMaxStackSize(64);
   }

   public boolean onItemUse(
      ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ
   ) {
      if (stack != null
         && stack.stackSize > 0
         && player != null
         && player.getCurrentEquippedItem() == stack
         && world.blockExists(x, y, z)
         && side >= 0
         && side <= 5) {
         BlockPetroleumCandle candle = PetroleumLegacyMaterialContent.CANDLE;
         int oldMetadata = world.getBlockMetadata(x, y, z);
         if (player.isSneaking() || world.getBlock(x, y, z) != candle || PetroleumCandleGeometry.count(oldMetadata) >= 4) {
            Block clicked = world.getBlock(x, y, z);
            if (!clicked.isReplaceable(world, x, y, z)) {
               ForgeDirection direction = ForgeDirection.getOrientation(side);
               x += direction.offsetX;
               y += direction.offsetY;
               z += direction.offsetZ;
            }

            final int px = x;
            final int py = y;
            final int pz = z;
            if (!world.blockExists(x, y, z) || !candle.canPlaceBlockAt(world, x, y, z)) {
               return false;
            } else {
               return world.isRemote
                  ? true
                  : OwnedItemPlacement.placeStackable(
                     stack,
                     player,
                     world,
                     candle,
                     x,
                     y,
                     z,
                     side,
                     new int[]{PetroleumCandleGeometry.metadata(1, false)},
                     true,
                     new OwnedItemPlacement.Builder() {
                        @Override
                        public void build(OwnedItemPlacement.Context context) {
                           context.set(0);
                        }

                        @Override
                        public boolean valid(OwnedItemPlacement.Context context) {
                           return context.tiles[0] == null && context.world.isSideSolid(px, py - 1, pz, ForgeDirection.UP);
                        }

                        @Override
                        public void abort(OwnedItemPlacement.Context context) {
                        }

                        @Override
                        public void commit(OwnedItemPlacement.Context context) {
                        }
                     }
                  );
            }
         } else if (world.isRemote) {
            return true;
         } else {
            int next = PetroleumCandleGeometry.metadata(PetroleumCandleGeometry.count(oldMetadata) + 1, PetroleumCandleGeometry.lit(oldMetadata));
            return OwnedMetadataPlacement.change(stack, player, world, candle, x, y, z, side, oldMetadata, next, true);
         }
      } else {
         return false;
      }
   }

   public int getMetadata(int damage) {
      return 0;
   }
}
