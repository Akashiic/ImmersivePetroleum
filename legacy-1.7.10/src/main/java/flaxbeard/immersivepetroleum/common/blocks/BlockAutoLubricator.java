package flaxbeard.immersivepetroleum.common.blocks;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import flaxbeard.immersivepetroleum.common.lubrication.LubricationMachines;
import flaxbeard.immersivepetroleum.common.tile.TileEntityAutoLubricator;
import java.util.ArrayList;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

public final class BlockAutoLubricator extends BlockContainer {
   public BlockAutoLubricator() {
      super(Material.wood);
      this.setBlockName("immersivepetroleum.autoLubricator");
      this.setBlockTextureName("planks_oak");
      this.setHardness(5.0F);
      this.setResistance(6.0F);
      this.setStepSound(soundTypeWood);
      this.setLightOpacity(0);
      this.setCreativeTab(ImmersiveEngineering.creativeTab);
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
      return new TileEntityAutoLubricator();
   }

   public Item getItemDropped(int meta, Random random, int fortune) {
      return null;
   }

   public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int meta, int fortune) {
      return new ArrayList<>();
   }

   public int getMobilityFlag() {
      return 2;
   }

   public boolean canPlaceBlockAt(World world, int x, int y, int z) {
      if (y >= 0 && y + 1 < world.getActualHeight()) {
         for (int i = 0; i < 2; i++) {
            if (!world.blockExists(x, y + i, z) || !world.isAirBlock(x, y + i, z) || world.getTileEntity(x, y + i, z) != null) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   public void setBlockBoundsBasedOnState(IBlockAccess world, int x, int y, int z) {
      float inset = world.getBlockMetadata(x, y, z) == 1 ? 0.1875F : 0.0625F;
      this.setBlockBounds(inset, 0.0F, inset, 1.0F - inset, 1.0F, 1.0F - inset);
   }

   public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hx, float hy, float hz) {
      TileEntity tile = world.getTileEntity(x, y, z);
      return tile instanceof TileEntityAutoLubricator && ((TileEntityAutoLubricator)tile).interact(player);
   }

   public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean harvest) {
      if (!world.isRemote) {
         TileEntity raw = world.getTileEntity(x, y, z);
         if (raw instanceof TileEntityAutoLubricator && !((TileEntityAutoLubricator)raw).preparePlayerBreak(player)) {
            return false;
         }
      }

      return super.removedByPlayer(world, player, x, y, z, false);
   }

   public void breakBlock(World world, int x, int y, int z, Block replacement, int meta) {
      TileEntity raw = world.getTileEntity(x, y, z);
      TileEntityAutoLubricator tile = raw instanceof TileEntityAutoLubricator ? (TileEntityAutoLubricator)raw : null;
      TileEntityAutoLubricator master = tile == null ? null : tile.master();
      String token = tile == null ? "" : tile.getToken();
      int otherY = y + (meta == 1 ? -1 : 1);
      if (master != null && !world.isRemote) {
         master.escrowExternalBreak();
      }

      world.removeTileEntity(x, y, z);
      TileEntity other = LubricationMachines.loadedTile(world, x, otherY, z);
      if (!token.isEmpty()
         && other instanceof TileEntityAutoLubricator
         && token.equals(((TileEntityAutoLubricator)other).getToken())
         && world.getBlock(x, otherY, z) == this) {
         ((TileEntityAutoLubricator)other).abortPlacement();
         world.setBlockToAir(x, otherY, z);
      }

      super.breakBlock(world, x, y, z, replacement, meta);
   }
}
