package flaxbeard.immersivepetroleum.common.blocks;

import blusunrize.immersiveengineering.common.IEContent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.tile.TileEntityHydrotreater;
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

public final class BlockHydrotreaterMultiblock extends BlockContainer {
   public BlockHydrotreaterMultiblock() {
      super(Material.iron);
      this.setBlockName("immersivepetroleum.hydrotreaterMultiblock");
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
      return new TileEntityHydrotreater();
   }

   public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hx, float hy, float hz) {
      if (player == null) {
         return false;
      } else {
         TileEntity raw = world.getTileEntity(x, y, z);
         if (!(raw instanceof TileEntityHydrotreater)) {
            return false;
         } else {
            TileEntityHydrotreater tile = (TileEntityHydrotreater)raw;
            if (tile.master() != null && tile.isFormed()) {
               ItemStack held = player.getCurrentEquippedItem();
               if (held != null && held.getItem() == IEContent.itemTool && held.getItemDamage() == 0 && player.isSneaking()) {
                  if (world.isRemote) {
                     return true;
                  } else {
                     boolean changed = tile.toggleRedstone(player);
                     if (changed) {
                        player.addChatComponentMessage(new ChatComponentTranslation("chat.immersivepetroleum.hydrotreater.redstone", new Object[0]));
                     }

                     return changed;
                  }
               } else if (player.isSneaking()) {
                  return false;
               } else {
                  if (!world.isRemote) {
                     TileEntityHydrotreater master = tile.master();
                     player.openGui(ImmersivePetroleum.instance, 1, world, master.xCoord, master.yCoord, master.zCoord);
                  }

                  return true;
               }
            } else {
               return false;
            }
         }
      }
   }

   public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean harvest) {
      if (!world.isRemote) {
         TileEntity raw = world.getTileEntity(x, y, z);
         if (raw instanceof TileEntityHydrotreater && !((TileEntityHydrotreater)raw).breakByPlayer()) {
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
