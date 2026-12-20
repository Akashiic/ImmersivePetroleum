package flaxbeard.immersivepetroleum.common.blocks;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.util.ForgeDirection;

public final class BlockPetroleumMaterial extends Block {
   public final BlockPetroleumMaterial.Kind kind;

   public BlockPetroleumMaterial(BlockPetroleumMaterial.Kind kind) {
      super(kind == BlockPetroleumMaterial.Kind.PARAFFIN_WAX ? Material.clay : Material.rock);
      this.kind = kind;
      this.setBlockName(
         "immersivepetroleum."
            + (kind == BlockPetroleumMaterial.Kind.ASPHALT ? "asphalt" : (kind == BlockPetroleumMaterial.Kind.PETCOKE ? "petcokeBlock" : "paraffinWaxBlock"))
      );
      this.setBlockTextureName(
         "immersivepetroleum:" + (kind == BlockPetroleumMaterial.Kind.PARAFFIN_WAX ? "paraffin_wax_block" : (kind == BlockPetroleumMaterial.Kind.PETCOKE ? "petcoke_block" : "asphalt"))
      );
      this.setHardness(kind == BlockPetroleumMaterial.Kind.PARAFFIN_WAX ? 0.5F : 2.0F);
      this.setResistance(kind == BlockPetroleumMaterial.Kind.PARAFFIN_WAX ? 0.4F : 10.0F);
      this.setStepSound(kind == BlockPetroleumMaterial.Kind.PARAFFIN_WAX ? soundTypeSnow : soundTypeStone);
      if (kind != BlockPetroleumMaterial.Kind.PARAFFIN_WAX) {
         this.setHarvestLevel("pickaxe", 0);
      } else {
         this.slipperiness = 1.05F;
      }

      this.setCreativeTab(ImmersiveEngineering.creativeTab);
   }

   public int getFlammability(IBlockAccess world, int x, int y, int z, ForgeDirection face) {
      return this.kind == BlockPetroleumMaterial.Kind.ASPHALT ? 0 : 100;
   }

   @SideOnly(Side.CLIENT)
   public int getRenderColor(int meta) {
      return this.kind == BlockPetroleumMaterial.Kind.ASPHALT ? 6449002 : (this.kind == BlockPetroleumMaterial.Kind.PARAFFIN_WAX ? 16774082 : 13290186);
   }

   @SideOnly(Side.CLIENT)
   public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
      return this.getRenderColor(0);
   }

   public static enum Kind {
      ASPHALT,
      PETCOKE,
      PARAFFIN_WAX;
   }
}
