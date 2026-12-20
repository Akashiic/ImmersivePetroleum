package flaxbeard.immersivepetroleum.common.blocks;

import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDerrick;
import java.util.ArrayList;
import java.util.Random;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public final class BlockDerrickMultiblock extends BlockContainer {
   public BlockDerrickMultiblock() {
      super(Material.iron);
      this.setBlockName("immersivepetroleum.derrickMultiblock");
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
      return new TileEntityDerrick();
   }

   public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX, float hitY, float hitZ) {
      if (player != null && !player.isSneaking()) {
         TileEntity tile = world.getTileEntity(x, y, z);
         if (!(tile instanceof TileEntityDerrick)) {
            return false;
         } else {
            TileEntityDerrick master = ((TileEntityDerrick)tile).master();
            if (master != null && master.isFormed()) {
               if (!world.isRemote) {
                  if (master.fillFromHeldContainer(player)) {
                     return true;
                  }

                  player.openGui(ImmersivePetroleum.instance, 0, world, master.xCoord, master.yCoord, master.zCoord);
               }

               return true;
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean willHarvest) {
      if (!world.isRemote) {
         TileEntity tile = world.getTileEntity(x, y, z);
         if (tile instanceof TileEntityDerrick && !((TileEntityDerrick)tile).prepareForBreak()) {
            return false;
         }
      }

      return super.removedByPlayer(world, player, x, y, z, willHarvest);
   }

   public Item getItemDropped(int meta, Random random, int fortune) {
      return null;
   }

   public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int metadata, int fortune) {
      return new ArrayList<>();
   }
}
