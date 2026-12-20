package flaxbeard.immersivepetroleum.common.motorboat;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import blusunrize.immersiveengineering.api.tool.IUpgrade;
import java.util.Collections;
import java.util.HashMap;
import java.util.Set;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public final class ItemMotorboatUpgrade extends Item implements IUpgrade {
   public final MotorboatUpgrade upgrade;

   public ItemMotorboatUpgrade(MotorboatUpgrade upgrade) {
      this.upgrade = upgrade;
      this.setMaxStackSize(1);
      this.setUnlocalizedName("immersivepetroleum.motorboatUpgrade." + upgrade.id);
      this.setTextureName("minecraft:" + (upgrade == MotorboatUpgrade.PADDLES ? "stick" : (upgrade == MotorboatUpgrade.TANK ? "bucket" : "iron_ingot")));
      this.setCreativeTab(ImmersiveEngineering.creativeTab);
   }

   public Set<String> getUpgradeTypes(ItemStack stack) {
      return Collections.singleton("MOTORBOAT");
   }

   public boolean canApplyUpgrades(ItemStack tool, ItemStack stack) {
      return tool != null
         && tool.getItem() == MotorboatContent.BOAT
         && stack != null
         && stack.stackSize == 1
         && !ItemMotorboat.readState(tool).isQuarantined()
         && !ItemMotorboat.readState(tool).has(this.upgrade);
   }

   public void applyUpgrades(ItemStack tool, ItemStack stack, HashMap<String, Object> changes) {
      changes.put(this.upgrade.id, Boolean.TRUE);
   }
}
