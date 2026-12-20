package flaxbeard.immersivepetroleum.common.items;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.fluids.DerrickCompatFluids;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.ItemFluidContainer;

public final class ItemConcreteBucket extends ItemFluidContainer {
   public ItemConcreteBucket() {
      super(0, 1000);
      this.setMaxStackSize(1);
      this.setUnlocalizedName("immersivepetroleum.concreteBucket");
      this.setTextureName("minecraft:bucket_water");
      this.setCreativeTab(ImmersiveEngineering.creativeTab);
   }

   public int fill(ItemStack container, FluidStack resource, boolean doFill) {
      if (this.validContainer(container) && resource != null && resource.amount > 0 && allowed(resource.getFluid())) {
         return container.hasTagCompound() && container.getTagCompound().hasKey("Fluid") && this.getFluid(container) == null
            ? 0
            : super.fill(container, resource, doFill);
      } else {
         return 0;
      }
   }

   public FluidStack getFluid(ItemStack container) {
      if (this.validContainer(container) && container.hasTagCompound()) {
         NBTTagCompound tag = container.getTagCompound();
         if (tag.hasKey("Fluid", 10) && tag.getCompoundTag("Fluid").hasKey("Amount", 3)) {
            FluidStack fluid = super.getFluid(container);
            return fluid != null && allowed(fluid.getFluid()) && fluid.amount > 0 && fluid.amount <= 1000 ? fluid : null;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   public FluidStack drain(ItemStack container, int maxDrain, boolean doDrain) {
      return maxDrain > 0 && this.getFluid(container) != null ? super.drain(container, maxDrain, doDrain) : null;
   }

   private boolean validContainer(ItemStack container) {
      return container != null && container.getItem() == this && container.stackSize == 1;
   }

   private static boolean allowed(Fluid fluid) {
      return fluid != null && (fluid == FluidRegistry.WATER || fluid == DerrickCompatFluids.getCurrentDefault());
   }

   public ItemStack filledBucket() {
      ItemStack stack = new ItemStack(this);
      if (this.fill(stack, new FluidStack(DerrickCompatFluids.getCurrentDefault(), 1000), true) != 1000) {
         throw new IllegalStateException("Concrete bucket could not be filled");
      } else {
         return stack;
      }
   }

   @SideOnly(Side.CLIENT)
   public int getColorFromItemStack(ItemStack stack, int pass) {
      return 10263698;
   }

   @SideOnly(Side.CLIENT)
   public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
      FluidStack fluid = this.getFluid(stack);
      lines.add((fluid == null ? 0 : fluid.amount) + " / 1000 mB");
      if (fluid != null) {
         lines.add(fluid.getLocalizedName());
      }

      lines.add(StatCollector.translateToLocal("item.immersivepetroleum.concreteBucket.desc"));
   }
}
