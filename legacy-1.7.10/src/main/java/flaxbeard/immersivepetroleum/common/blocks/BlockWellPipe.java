package flaxbeard.immersivepetroleum.common.blocks;

import flaxbeard.immersivepetroleum.common.tile.TileEntityWell;
import flaxbeard.immersivepetroleum.common.tile.TileEntityWellPipe;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public final class BlockWellPipe extends BlockContainer {
   public static final int META_INTACT = 0;
   public static final int META_BROKEN = 1;

   public BlockWellPipe() {
      super(Material.rock);
      this.setBlockName("immersivepetroleum.wellPipe");
      this.setBlockTextureName("stone");
      this.setHardness(75.0F);
      this.setResistance(10.0F);
      this.setStepSound(soundTypePiston);
   }

   public static boolean isBroken(int meta) {
      return (meta & 1) != 0;
   }

   public TileEntity createNewTileEntity(World world, int meta) {
      return new TileEntityWellPipe();
   }

   public Item getItemDropped(int meta, Random random, int fortune) {
      return null;
   }

   public float getPlayerRelativeBlockHardness(EntityPlayer player, World world, int x, int y, int z) {
      float base = super.getPlayerRelativeBlockHardness(player, world, x, y, z);
      return isBroken(world.getBlockMetadata(x, y, z)) ? base * 5.0F : base;
   }

   public void breakBlock(World world, int x, int y, int z, Block brokenBlock, int meta) {
      TileEntity tile = world.getTileEntity(x, y, z);
      if (!world.isRemote && !isBroken(meta) && tile instanceof TileEntityWellPipe) {
         TileEntityWell well = ((TileEntityWellPipe)tile).findWellBelowForRemoval();
         if (well != null) {
            well.removePhysicalPipeBeforeVirtualPhase(y);
         }
      }

      super.breakBlock(world, x, y, z, brokenBlock, meta);
   }
}
