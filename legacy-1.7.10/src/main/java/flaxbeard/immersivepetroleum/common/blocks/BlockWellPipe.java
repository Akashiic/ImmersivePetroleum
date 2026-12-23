package flaxbeard.immersivepetroleum.common.blocks;

import flaxbeard.immersivepetroleum.common.tile.TileEntityWell;
import flaxbeard.immersivepetroleum.common.tile.TileEntityWellPipe;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.util.IIcon;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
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
      this.setHardness(75.0F);
      this.setResistance(10.0F);
      this.setStepSound(soundTypePiston);
   }

   @SideOnly(Side.CLIENT)
   private IIcon top;
   @SideOnly(Side.CLIENT)
   private IIcon cracked;

   /** Upstream well_pipe model: pipe end on top/bottom, IE concrete sides (cracked when broken). */
   @SideOnly(Side.CLIENT)
   public void registerBlockIcons(IIconRegister register) {
      this.blockIcon = register.registerIcon("immersiveengineering:stone_decoration/concrete/concrete0");
      this.top = register.registerIcon("immersivepetroleum:well_pipe_top");
      this.cracked = register.registerIcon("immersivepetroleum:concrete_cracked");
   }

   @SideOnly(Side.CLIENT)
   public IIcon getIcon(int side, int meta) {
      if (side < 2) {
         return this.top;
      }
      return isBroken(meta) ? this.cracked : this.blockIcon;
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
