package flaxbeard.immersivepetroleum.common.blocks;

import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.tile.TileEntityCokerUnit;
import java.util.ArrayList;
import java.util.Random;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public final class BlockCokerUnitMultiblock extends BlockContainer {
   public BlockCokerUnitMultiblock() {
      super(Material.iron);
      this.setBlockName("immersivepetroleum.cokerUnitMultiblock");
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
      return new TileEntityCokerUnit();
   }

   public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX, float hitY, float hitZ) {
      if (player != null && !player.isSneaking()) {
         TileEntity t = world.getTileEntity(x, y, z);
         if (!(t instanceof TileEntityCokerUnit)) {
            return false;
         } else {
            TileEntityCokerUnit m = ((TileEntityCokerUnit)t).master();
            if (m != null && m.isUseableByPlayer(player)) {
               if (!world.isRemote) {
                  player.openGui(ImmersivePetroleum.instance, 2, world, m.xCoord, m.yCoord, m.zCoord);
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

   public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean harvest) {
      TileEntity t = world.getTileEntity(x, y, z);
      return !world.isRemote && t instanceof TileEntityCokerUnit && !((TileEntityCokerUnit)t).breakByPlayer()
         ? false
         : super.removedByPlayer(world, player, x, y, z, harvest);
   }

   public Item getItemDropped(int meta, Random random, int fortune) {
      return null;
   }

   public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int metadata, int fortune) {
      return new ArrayList<>();
   }

   public boolean hasComparatorInputOverride() {
      return true;
   }

   public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
      TileEntity t = world.getTileEntity(x, y, z);
      return t instanceof TileEntityCokerUnit ? ((TileEntityCokerUnit)t).getComparatorValue() : 0;
   }
}
