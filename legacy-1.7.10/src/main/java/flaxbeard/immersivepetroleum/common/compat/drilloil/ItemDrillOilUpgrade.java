package flaxbeard.immersivepetroleum.common.compat.drilloil;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import blusunrize.immersiveengineering.api.tool.IUpgrade;
import blusunrize.immersiveengineering.common.items.ItemDrill;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

public final class ItemDrillOilUpgrade extends Item implements IUpgrade {
   public ItemDrillOilUpgrade() {
      this.setUnlocalizedName("immersivepetroleum.drillOilUpgrade");
      this.setTextureName("minecraft:bucket_water");
      this.setMaxStackSize(1);
      this.setCreativeTab(ImmersiveEngineering.creativeTab);
   }

   public Set<String> getUpgradeTypes(ItemStack upgrade) {
      return Collections.singleton("DRILL");
   }

   public boolean canApplyUpgrades(ItemStack target, ItemStack upgrade) {
      return target != null
         && target.getItem() instanceof ItemDrill
         && upgrade != null
         && upgrade.getItem() == this
         && upgrade.stackSize == 1
         && !((ItemDrill)target.getItem()).getUpgrades(target).getBoolean("immersivepetroleumOiled");
   }

   public void applyUpgrades(ItemStack target, ItemStack upgrade, HashMap<String, Object> modifications) {
      if (target != null && target.getItem() instanceof ItemDrill && upgrade != null && upgrade.getItem() == this && upgrade.stackSize == 1) {
         modifications.put("immersivepetroleumOiled", Boolean.TRUE);
      }
   }

   @SideOnly(Side.CLIENT)
   public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
      lines.add(StatCollector.translateToLocal("item.immersivepetroleum.drillOilUpgrade.desc"));
   }
}
