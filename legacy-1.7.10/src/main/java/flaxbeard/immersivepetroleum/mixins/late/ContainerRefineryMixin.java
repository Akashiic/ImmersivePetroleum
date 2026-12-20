package flaxbeard.immersivepetroleum.mixins.late;

import blusunrize.immersiveengineering.common.blocks.metal.TileEntityRefinery;
import blusunrize.immersiveengineering.common.gui.ContainerRefinery;
import flaxbeard.immersivepetroleum.common.compat.refinery.PetroleumCatalystRefinery;
import net.minecraft.inventory.Container;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the catalyst slot right after the refinery's own slots, before the player inventory. */
@Mixin(value = ContainerRefinery.class, remap = false)
public abstract class ContainerRefineryMixin extends Container {
   @Shadow
   TileEntityRefinery tile;

   @Shadow
   int slotCount;

   @Inject(
      method = "<init>",
      at = @At(value = "FIELD", target = "Lblusunrize/immersiveengineering/common/gui/ContainerRefinery;slotCount:I", opcode = 181, shift = At.Shift.AFTER),
      require = 0
   )
   private void immersivepetroleum$addCatalystSlot(CallbackInfo ci) {
      if (this.slotCount == 6) {
         this.addSlotToContainer(PetroleumCatalystRefinery.createCatalystSlot(this.tile));
         this.slotCount = 7;
      }
   }
}
