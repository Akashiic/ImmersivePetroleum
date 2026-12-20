package flaxbeard.immersivepetroleum.common.blocks;

import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;
import java.util.ArrayList;
import java.util.Random;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public final class BlockDistillationTowerMultiblock extends BlockContainer {
   public BlockDistillationTowerMultiblock() {
      super(Material.iron);
      this.setBlockName("immersivepetroleum.distillationTowerMultiblock");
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
      return new TileEntityDistillationTower();
   }

   public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean harvest) {
      if (!world.isRemote) {
         TileEntity raw = world.getTileEntity(x, y, z);
         if (raw instanceof TileEntityDistillationTower && !((TileEntityDistillationTower)raw).canRemoveByPlayer()) {
            return false;
         }
      }

      return super.removedByPlayer(world, player, x, y, z, harvest);
   }

   public Item getItemDropped(int meta, Random random, int fortune) {
      return null;
   }

   public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int metadata, int fortune) {
      return new ArrayList<>();
   }
}
