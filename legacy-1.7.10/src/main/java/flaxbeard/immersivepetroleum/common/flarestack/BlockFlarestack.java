package flaxbeard.immersivepetroleum.common.flarestack;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import blusunrize.immersiveengineering.common.IEContent;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

public final class BlockFlarestack extends Block {
   public BlockFlarestack() {
      super(Material.iron);
      this.setBlockName("immersivepetroleum.flarestack");
      this.setBlockTextureName("iron_block");
      this.setHardness(3.0F);
      this.setResistance(15.0F);
      this.setStepSound(soundTypeMetal);
      this.setHarvestLevel("pickaxe", 0);
      this.setLightOpacity(0);
      this.setCreativeTab(ImmersiveEngineering.creativeTab);
      this.setBlockBounds(0.0625F, 0.0F, 0.0625F, 0.9375F, 1.0F, 0.9375F);
   }

   public boolean hasTileEntity(int meta) {
      return meta == 0;
   }

   public TileEntity createTileEntity(World world, int meta) {
      return meta == 0 ? new TileEntityFlarestack() : null;
   }

   public boolean isOpaqueCube() {
      return false;
   }

   public boolean renderAsNormalBlock() {
      return false;
   }

   public int getRenderType() {
      return -1;
   }

   public boolean canPlaceBlockAt(World world, int x, int y, int z) {
      if (y >= 0 && y + 1 < world.getHeight()) {
         for (int i = 0; i < 2; i++) {
            if (!world.blockExists(x, y + i, z)
               || !world.getBlock(x, y + i, z).isReplaceable(world, x, y + i, z)
               || world.getTileEntity(x, y + i, z) != null) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   public TileEntityFlarestack master(World world, int x, int y, int z) {
      if (world.blockExists(x, y, z) && world.getBlock(x, y, z) == this) {
         int meta = world.getBlockMetadata(x, y, z);
         if (meta >= 0 && meta <= 1) {
            int base = y - meta;
            if (world.blockExists(x, base, z) && world.getBlock(x, base, z) == this && world.getBlockMetadata(x, base, z) == 0) {
               TileEntity raw = world.getTileEntity(x, base, z);
               return raw instanceof TileEntityFlarestack ? (TileEntityFlarestack)raw : null;
            } else {
               return null;
            }
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hx, float hy, float hz) {
      TileEntityFlarestack tile = this.master(world, x, y, z);
      if (tile == null || player == null) {
         return false;
      } else if (world.isRemote) {
         return true;
      } else if (!tile.near(player)) {
         return false;
      } else {
         ItemStack held = player.getCurrentEquippedItem();
         if (held == null || held.getItem() != IEContent.itemTool || held.getItemDamage() != 0) {
            player.addChatComponentMessage(new ChatComponentTranslation("flarestack.immersivepetroleum.contents", new Object[]{tile.getAmount(), tile.getDrained()}));
            return true;
         } else if (!tile.invert(player)) {
            return false;
         } else {
            player.addChatComponentMessage(new ChatComponentTranslation("flarestack.immersivepetroleum." + (tile.isInverted() ? "inverted" : "normal"), new Object[0]));
            return true;
         }
      }
   }

   public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean harvest) {
      if (world.isRemote) {
         return super.removedByPlayer(world, player, x, y, z, false);
      } else {
         TileEntityFlarestack tile = this.master(world, x, y, z);
         return tile == null ? super.removedByPlayer(world, player, x, y, z, false) : tile.prepareBreak(player) && tile.removeColumn();
      }
   }

   public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int meta, int fortune) {
      ArrayList<ItemStack> drops = new ArrayList<>();
      TileEntityFlarestack tile = this.master(world, x, y, z);
      if (meta == 0 && tile != null && !tile.isPublished() && !tile.isBusy()) {
         drops.add(tile.packedStack());
      }

      return drops;
   }

   public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbor) {
      if (!world.isRemote) {
         TileEntityFlarestack tile = this.master(world, x, y, z);
         if (tile != null) {
            if (!tile.isBusy() && !tile.complete() && tile.prepareBreak(null)) {
               tile.removeColumn();
            }
         } else if (world.getBlockMetadata(x, y, z) == 1) {
            world.setBlockToAir(x, y, z);
         }
      }
   }

   public void onEntityCollidedWithBlock(World world, int x, int y, int z, Entity entity) {
      if (!world.isRemote
         && entity != null
         && !entity.isImmuneToFire()
         && world.getBlockMetadata(x, y, z) == 1
         && PetroleumFlarestackContent.BLOCK_FLARESTACK.master(world, x, y, z) != null
         && !PetroleumFlarestackContent.BLOCK_FLARESTACK.master(world, x, y, z).isBusy()) {
         entity.attackEntityFrom(DamageSource.inFire, 1.0F);
      }
   }

   public void setBlockBoundsBasedOnState(IBlockAccess world, int x, int y, int z) {
      this.setBlockBounds(0.0625F, 0.0F, 0.0625F, 0.9375F, world.getBlockMetadata(x, y, z) == 1 ? 0.75F : 1.0F, 0.9375F);
   }

   public void addCollisionBoxesToList(World world, int x, int y, int z, AxisAlignedBB mask, List boxes, Entity entity) {
      boolean upper = world.getBlockMetadata(x, y, z) == 1;
      add(mask, boxes, AxisAlignedBB.getBoundingBox(x + 0.125, y, z + 0.125, x + 0.875, y + 0.75, z + 0.875));
      add(mask, boxes, AxisAlignedBB.getBoundingBox(x + 0.0625, y + (upper ? 0.0 : 0.5), z + 0.0625, x + 0.9375, y + (upper ? 0.375 : 1.0), z + 0.9375));
   }

   private static void add(AxisAlignedBB mask, List boxes, AxisAlignedBB box) {
      if (mask.intersectsWith(box)) {
         boxes.add(box);
      }
   }
}
