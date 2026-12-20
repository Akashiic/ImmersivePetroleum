package flaxbeard.immersivepetroleum.common.blocks;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import flaxbeard.immersivepetroleum.common.tile.TileEntitySeismicSurvey;
import java.util.ArrayList;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public final class BlockSeismicSurvey extends BlockContainer {
   public BlockSeismicSurvey() {
      super(Material.iron);
      this.setBlockName("immersivepetroleum.seismicSurvey");
      this.setBlockTextureName("iron_block");
      this.setHardness(5.0F);
      this.setResistance(6.0F);
      this.setStepSound(soundTypeMetal);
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
      return new TileEntitySeismicSurvey();
   }

   public int damageDropped(int meta) {
      return 0;
   }

   public Item getItemDropped(int meta, Random random, int fortune) {
      return null;
   }

   public boolean canPlaceBlockAt(World world, int x, int y, int z) {
      if (y >= 0 && y + 2 < world.getActualHeight()) {
         for (int i = 0; i < 3; i++) {
            if (!world.blockExists(x, y + i, z) || !world.isAirBlock(x, y + i, z) || world.getTileEntity(x, y + i, z) != null) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hx, float hy, float hz) {
      TileEntity tile = world.getTileEntity(x, y, z);
      return tile instanceof TileEntitySeismicSurvey && ((TileEntitySeismicSurvey)tile).interact(player);
   }

   public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean willHarvest) {
      if (!world.isRemote) {
         TileEntity tile = world.getTileEntity(x, y, z);
         TileEntitySeismicSurvey master = tile instanceof TileEntitySeismicSurvey ? ((TileEntitySeismicSurvey)tile).master() : null;
         if (master != null && !master.preparePlayerBreak(player)) {
            return false;
         }
      }

      return super.removedByPlayer(world, player, x, y, z, false);
   }

   public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int meta, int fortune) {
      ArrayList<ItemStack> drops = new ArrayList<>();
      TileEntity tile = world.getTileEntity(x, y, z);
      TileEntitySeismicSurvey master = tile instanceof TileEntitySeismicSurvey ? ((TileEntitySeismicSurvey)tile).master() : null;
      if (master != null && !master.isPackedPublished()) {
         drops.add(master.createPackedStack());
      }

      return drops;
   }

   public void breakBlock(World world, int x, int y, int z, Block replacement, int meta) {
      int baseY = y - meta;
      world.removeTileEntity(x, y, z);
      if (meta >= 0 && meta <= 2) {
         for (int i = 0; i < 3; i++) {
            int atY = baseY + i;
            if (atY != y && world.blockExists(x, atY, z) && world.getBlock(x, atY, z) == this && world.getBlockMetadata(x, atY, z) == i) {
               world.setBlockToAir(x, atY, z);
            }
         }
      }

      super.breakBlock(world, x, y, z, replacement, meta);
   }
}
