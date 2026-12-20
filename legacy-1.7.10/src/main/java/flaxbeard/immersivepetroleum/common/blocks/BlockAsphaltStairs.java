package flaxbeard.immersivepetroleum.common.blocks;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.BlockStairs;
import net.minecraft.world.IBlockAccess;

public final class BlockAsphaltStairs extends BlockStairs {
   public BlockAsphaltStairs(Block base) {
      super(base, 0);
      this.setBlockName("immersivepetroleum.asphaltStairs");
      this.setCreativeTab(ImmersiveEngineering.creativeTab);
      this.setHarvestLevel("pickaxe", 0);
   }

   @SideOnly(Side.CLIENT)
   public int getRenderColor(int meta) {
      return 6449002;
   }

   @SideOnly(Side.CLIENT)
   public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
      return this.getRenderColor(0);
   }
}
