package flaxbeard.immersivepetroleum.common.blocks;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.PetroleumMaterialContent;
import java.util.Random;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.material.Material;
import net.minecraft.item.Item;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

public final class BlockAsphaltSlab extends BlockSlab {
   public BlockAsphaltSlab(boolean doubled) {
      super(doubled, Material.rock);
      this.setBlockName("immersivepetroleum.asphaltSlab");
      this.setBlockTextureName("immersivepetroleum:asphalt");
      this.setHardness(2.0F);
      this.setResistance(10.0F);
      this.setStepSound(soundTypeStone);
      this.setHarvestLevel("pickaxe", 0);
      if (!doubled) {
         this.setCreativeTab(ImmersiveEngineering.creativeTab);
      }
   }

   public String func_150002_b(int meta) {
      return this.getUnlocalizedName();
   }

   public Item getItemDropped(int meta, Random random, int fortune) {
      return Item.getItemFromBlock(PetroleumMaterialContent.ASPHALT_SLAB);
   }

   public int damageDropped(int meta) {
      return 0;
   }

   @SideOnly(Side.CLIENT)
   public Item getItem(World world, int x, int y, int z) {
      return Item.getItemFromBlock(PetroleumMaterialContent.ASPHALT_SLAB);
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
