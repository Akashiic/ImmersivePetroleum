package flaxbeard.immersivepetroleum.common.compat.drilloil;

import blusunrize.immersiveengineering.api.tool.IDrillHead;
import blusunrize.immersiveengineering.common.items.ItemDrill;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;

public final class PetroleumDrillOil {
   public static final String UPGRADE = "immersivepetroleumOiled";

   private PetroleumDrillOil() {
   }

   public static void damageHead(IDrillHead head, ItemStack headStack, int amount, ItemStack drill, EntityLivingBase user) {
      boolean oiled = drill != null
         && drill.getItem() instanceof ItemDrill
         && ((ItemDrill)drill.getItem()).getUpgrades(drill).getBoolean("immersivepetroleumOiled");
      if (!oiled || user == null || user.worldObj == null || user.worldObj.rand.nextInt(4) == 0) {
         head.damageHead(headStack, amount);
      }
   }
}
