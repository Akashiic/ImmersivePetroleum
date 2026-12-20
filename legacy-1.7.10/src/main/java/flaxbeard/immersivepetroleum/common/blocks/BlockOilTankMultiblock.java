package flaxbeard.immersivepetroleum.common.blocks;

import blusunrize.immersiveengineering.common.IEContent;
import flaxbeard.immersivepetroleum.common.tile.TileEntityOilTank;
import java.util.ArrayList;
import java.util.Random;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

public final class BlockOilTankMultiblock extends BlockContainer {
   public BlockOilTankMultiblock() {
      super(Material.iron);
      this.setBlockName("immersivepetroleum.oilTankMultiblock");
      this.setBlockTextureName("iron_block");
      this.setHardness(3.0F);
      this.setResistance(15.0F);
      this.setStepSound(soundTypeMetal);
      this.setLightOpacity(0);
      this.disableStats();
   }

   public int getRenderType() {
      return -1;
   }

   public boolean isOpaqueCube() {
      return false;
   }

   public boolean renderAsNormalBlock() {
      return false;
   }

   public TileEntity createNewTileEntity(World world, int meta) {
      return new TileEntityOilTank();
   }

   public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hx, float hy, float hz) {
      if (player == null) {
         return false;
      } else {
         TileEntity raw = world.getTileEntity(x, y, z);
         if (!(raw instanceof TileEntityOilTank)) {
            return false;
         } else {
            TileEntityOilTank tile = (TileEntityOilTank)raw;
            if (tile.master() != null && tile.isFormed()) {
               ItemStack held = player.getCurrentEquippedItem();
               if (held != null && held.getItem() == IEContent.itemTool && held.getItemDamage() == 0) {
                  if (world.isRemote) {
                     return true;
                  } else {
                     boolean changed = player.isSneaking() ? tile.toggleRedstone() : tile.togglePort();
                     if (changed) {
                        player.addChatComponentMessage(new ChatComponentTranslation("chat.immersivepetroleum.oilTank.configured", new Object[0]));
                     }

                     return changed;
                  }
               } else if (tile.interactContainer(player)) {
                  return true;
               } else {
                  if (!world.isRemote && !player.isSneaking()) {
                     player.addChatComponentMessage(
                        new ChatComponentTranslation(
                           "chat.immersivepetroleum.oilTank.contents",
                           new Object[]{tile.getTankAmount(), 1024000, tile.getTankFluidName() == null ? "-" : tile.getTankFluidName()}
                        )
                     );
                  }

                  return !player.isSneaking();
               }
            } else {
               return false;
            }
         }
      }
   }

   public boolean hasComparatorInputOverride() {
      return true;
   }

   public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
      TileEntity raw = world.getTileEntity(x, y, z);
      return raw instanceof TileEntityOilTank ? ((TileEntityOilTank)raw).getComparatorOutput() : 0;
   }

   public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean harvest) {
      if (!world.isRemote) {
         TileEntity raw = world.getTileEntity(x, y, z);
         if (raw instanceof TileEntityOilTank && !((TileEntityOilTank)raw).breakByPlayer()) {
            return false;
         }
      }

      return super.removedByPlayer(world, player, x, y, z, harvest);
   }

   public Item getItemDropped(int meta, Random random, int fortune) {
      return null;
   }

   public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int meta, int fortune) {
      return new ArrayList<>();
   }
}
