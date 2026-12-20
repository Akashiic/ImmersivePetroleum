package flaxbeard.immersivepetroleum.mixins.late;

import blusunrize.immersiveengineering.api.tool.IDrillHead;
import blusunrize.immersiveengineering.common.items.ItemDrill;
import flaxbeard.immersivepetroleum.common.compat.drilloil.PetroleumDrillOil;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Drill head wear goes through the drill-oil hook, so oiled drills wear slower. */
@Mixin(value = ItemDrill.class, remap = false)
public abstract class ItemDrillMixin {
   @Redirect(
      method = {
         "onBlockDestroyed(Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;Lnet/minecraft/block/Block;IIILnet/minecraft/entity/EntityLivingBase;)Z",
         "func_150894_a(Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;Lnet/minecraft/block/Block;IIILnet/minecraft/entity/EntityLivingBase;)Z"
      },
      at = @At(value = "INVOKE", target = "Lblusunrize/immersiveengineering/api/tool/IDrillHead;damageHead(Lnet/minecraft/item/ItemStack;I)V"),
      require = 0
   )
   private void immersivepetroleum$damageHead(
      IDrillHead head, ItemStack headStack, int amount, ItemStack drill, World world, Block block, int x, int y, int z, EntityLivingBase user
   ) {
      PetroleumDrillOil.damageHead(head, headStack, amount, drill, user);
   }
}
