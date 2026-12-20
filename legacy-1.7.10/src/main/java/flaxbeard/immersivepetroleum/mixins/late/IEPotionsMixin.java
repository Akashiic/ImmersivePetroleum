package flaxbeard.immersivepetroleum.mixins.late;

import blusunrize.immersiveengineering.common.util.IEPotions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

/** IE 1.7.10 resolves a configured potion id and then returns the default one; return the resolved id. */
@Mixin(value = IEPotions.class, remap = false)
public abstract class IEPotionsMixin {
   @Inject(method = "getPotionID", at = @At("RETURN"), cancellable = true, locals = LocalCapture.CAPTURE_FAILSOFT, require = 0)
   private static void immersivepetroleum$returnResolvedId(int id, String name, CallbackInfoReturnable<Integer> cir, int potionID) {
      cir.setReturnValue(potionID);
   }
}
