package flaxbeard.immersivepetroleum.common.compat.materials;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public final class ItemErsatzLeather extends Item {
   public ItemErsatzLeather() {
      this.setUnlocalizedName("immersivepetroleum.ersatzLeather");
      this.setTextureName("minecraft:leather");
      this.setCreativeTab(ImmersiveEngineering.creativeTab);
   }

   @SideOnly(Side.CLIENT)
   public int getColorFromItemStack(ItemStack stack, int pass) {
      return 10187602;
   }
}
