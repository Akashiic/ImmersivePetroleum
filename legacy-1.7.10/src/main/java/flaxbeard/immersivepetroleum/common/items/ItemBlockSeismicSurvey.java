package flaxbeard.immersivepetroleum.common.items;

import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.survey.PetroleumSurveyContent;
import flaxbeard.immersivepetroleum.common.tile.TileEntitySeismicSurvey;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public final class ItemBlockSeismicSurvey extends ItemBlock {
   public ItemBlockSeismicSurvey(Block block) {
      super(block);
      this.setMaxStackSize(1);
   }

   public boolean placeBlockAt(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hx, float hy, float hz, int metadata) {
      Block block = PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY;
      if (!block.canPlaceBlockAt(world, x, y, z)) {
         return false;
      } else {
         for (int i = 0; i < 3; i++) {
            if (!player.canPlayerEdit(x, y + i, z, side, stack)) {
               return false;
            }
         }

         try {
            for (int ix = 0; ix < 3; ix++) {
               if (!world.blockExists(x, y + ix, z) || !world.isAirBlock(x, y + ix, z) || !world.setBlock(x, y + ix, z, block, ix, 2)) {
                  throw new IllegalStateException("seismic placement rejected");
               }

               if (!(world.getTileEntity(x, y + ix, z) instanceof TileEntitySeismicSurvey)) {
                  throw new IllegalStateException("seismic tile missing");
               }
            }

            TileEntity tile = world.getTileEntity(x, y, z);
            if (stack.hasTagCompound() && stack.getTagCompound().hasKey("seismicState")) {
               ((TileEntitySeismicSurvey)tile).readState(stack.getTagCompound().getTag("seismicState"));
            }
         } catch (RuntimeException var16) {
            for (int ix = 2; ix >= 0; ix--) {
               if (world.blockExists(x, y + ix, z) && world.getBlock(x, y + ix, z) == block) {
                  world.setBlockToAir(x, y + ix, z);
               }
            }

            return false;
         }

         for (int ixx = 0; ixx < 3; ixx++) {
            try {
               world.markBlockForUpdate(x, y + ixx, z);
               world.notifyBlockChange(x, y + ixx, z, block);
            } catch (RuntimeException var15) {
               ImmersivePetroleum.logger.error("Seismic placement publication failed at {},{},{}: {}", new Object[]{x, y + ixx, z, var15.toString()});
            }
         }

         for (int ixx = 0; ixx < 3; ixx++) {
            if (!world.blockExists(x, y + ixx, z)
               || world.getBlock(x, y + ixx, z) != block
               || world.getBlockMetadata(x, y + ixx, z) != ixx
               || !(world.getTileEntity(x, y + ixx, z) instanceof TileEntitySeismicSurvey)) {
               ImmersivePetroleum.logger.warn("Committed Seismic placement was altered during publication at {},{},{}", new Object[]{x, y, z});
               break;
            }
         }

         return true;
      }
   }
}
