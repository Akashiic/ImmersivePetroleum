package flaxbeard.immersivepetroleum.common.blocks;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import blusunrize.immersiveengineering.common.IEContent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.item.Item;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

public final class BlockSteelGratingSlabCompat extends BlockSlab {
   public static final int META_BOTTOM = 0;
   public static final int META_TOP = 8;

   public BlockSteelGratingSlabCompat() {
      super(false, Material.iron);
      this.setBlockName("immersivepetroleum.steelGratingSlab");
      this.setHardness(3.0F);
      this.setResistance(15.0F);
      this.setStepSound(soundTypeMetal);
      this.setLightOpacity(0);
      this.setCreativeTab(ImmersiveEngineering.creativeTab);
   }

   public int damageDropped(int meta) {
      return 0;
   }

   public int getDamageValue(World world, int x, int y, int z) {
      return 0;
   }

   @SideOnly(Side.CLIENT)
   public Item getItem(World world, int x, int y, int z) {
      return Item.getItemFromBlock(this);
   }

   @SideOnly(Side.CLIENT)
   public void registerBlockIcons(IIconRegister register) {
   }

   @SideOnly(Side.CLIENT)
   public IIcon getIcon(int side, int meta) {
      return IEContent.blockMetalDecoration.getIcon(side, 1);
   }

   public String func_150002_b(int meta) {
      return this.getUnlocalizedName();
   }
}
