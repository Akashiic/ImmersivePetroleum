package flaxbeard.immersivepetroleum.common.items;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

public final class ItemOilTankRecovery extends Item {
   public ItemOilTankRecovery() {
      this.setUnlocalizedName("immersivepetroleum.oilTankRecovery");
      this.setTextureName("minecraft:paper");
      this.setMaxStackSize(1);
   }

   @SideOnly(Side.CLIENT)
   public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
      lines.add(StatCollector.translateToLocal("item.immersivepetroleum.oilTankRecovery.desc"));
   }
}
