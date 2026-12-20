package flaxbeard.immersivepetroleum.mixins.late;

import blusunrize.immersiveengineering.api.energy.DieselHandler.RefineryRecipe;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityRefinery;
import flaxbeard.immersivepetroleum.common.compat.refinery.PetroleumCatalystRefinery;
import java.util.Arrays;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the catalyst slot (index 6) and catalyst-aware recipes, energy and input matching to the IE refinery. */
@Mixin(value = TileEntityRefinery.class, remap = false)
public abstract class TileEntityRefineryMixin {
   private static final String UPDATE = "updateEntity()V";
   private static final String UPDATE_SRG = "func_145845_h()V";

   @Shadow
   public ItemStack[] inventory;

   @Shadow
   public abstract RefineryRecipe getRecipe(boolean checkCapacity);

   @Unique
   private RefineryRecipe immersivepetroleum$tickRecipe;

   @Inject(method = "<init>", at = @At("RETURN"), require = 0)
   private void immersivepetroleum$growInventory(CallbackInfo ci) {
      if (this.inventory != null && this.inventory.length < 7) {
         this.inventory = Arrays.copyOf(this.inventory, 7);
      }
   }

   @ModifyArg(
      method = "readCustomNBT",
      at = @At(value = "INVOKE", target = "Lblusunrize/immersiveengineering/common/util/Utils;readInventory(Lnet/minecraft/nbt/NBTTagList;I)[Lnet/minecraft/item/ItemStack;"),
      index = 1,
      require = 0
   )
   private int immersivepetroleum$persistedSize(int size) {
      return Math.max(size, 7);
   }

   @Redirect(
      method = "getRecipe",
      at = @At(value = "INVOKE", target = "Lblusunrize/immersiveengineering/api/energy/DieselHandler;findRefineryRecipe(Lnet/minecraftforge/fluids/FluidStack;Lnet/minecraftforge/fluids/FluidStack;)Lblusunrize/immersiveengineering/api/energy/DieselHandler$RefineryRecipe;"),
      require = 0
   )
   private RefineryRecipe immersivepetroleum$findRecipe(FluidStack left, FluidStack right) {
      return PetroleumCatalystRefinery.findRecipe(left, right, (TileEntityRefinery)(Object)this);
   }

   @Redirect(
      method = {UPDATE, UPDATE_SRG},
      at = @At(value = "INVOKE", target = "Lblusunrize/immersiveengineering/common/blocks/metal/TileEntityRefinery;getRecipe(Z)Lblusunrize/immersiveengineering/api/energy/DieselHandler$RefineryRecipe;"),
      require = 0
   )
   private RefineryRecipe immersivepetroleum$rememberRecipe(TileEntityRefinery self, boolean checkCapacity) {
      RefineryRecipe recipe = this.getRecipe(checkCapacity);
      this.immersivepetroleum$tickRecipe = recipe;
      return recipe;
   }

   @Redirect(
      method = {UPDATE, UPDATE_SRG},
      at = @At(value = "INVOKE", target = "Lblusunrize/immersiveengineering/common/Config;getInt(Ljava/lang/String;)I"),
      require = 0
   )
   private int immersivepetroleum$energyCost(String key) {
      return PetroleumCatalystRefinery.energyCost(key, this.immersivepetroleum$tickRecipe);
   }

   @Redirect(
      method = {UPDATE, UPDATE_SRG},
      at = @At(value = "INVOKE", target = "Lnet/minecraftforge/fluids/FluidStack;isFluidEqual(Lnet/minecraftforge/fluids/FluidStack;)Z"),
      require = 0
   )
   private boolean immersivepetroleum$fluidEqual(FluidStack left, FluidStack right) {
      return PetroleumCatalystRefinery.fluidEqual(left, right);
   }

}
