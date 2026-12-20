package flaxbeard.immersivepetroleum.common.diagnostics;

import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.tile.TileEntityCokerUnit;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidContainerItem;

final class CokerContainerServerProbe {
   private CokerContainerServerProbe() {
   }

   static void verify(WorldServer world, TileEntityCokerUnit master, TileEntityCokerUnit input, TileEntityCokerUnit energy) {
      NBTTagCompound pristine = save(master);

      try {
         for (int mode = 1; mode <= 4; mode++) {
            master.readFromNBT(pristine);
            NBTTagCompound seeded = save(master);
            seeded.getCompoundTag("cokerState").setInteger("residue", 1000);
            master.readFromNBT(seeded);
            CokerContainerServerProbe.TestContainer item = new CokerContainerServerProbe.TestContainer(mode);
            ItemStack held = new ItemStack(item);
            if (mode == 1) {
               held.setTagCompound(new NBTTagCompound());
               held.getTagCompound().setInteger("volume", 500);
            }

            master.setInventorySlotContents(mode == 1 ? 1 : 3, held);
            item.retained = held;
            master.updateEntity();
            require(master.isTransactionQuarantined(), "container callback mode " + mode + " escaped quarantine");
            NBTTagCompound result = save(master);
            NBTTagCompound state = result.getCompoundTag("cokerState");
            require(state.getInteger("water") == 0 && state.getInteger("residue") == 1000, "container callback changed fluid budget mode " + mode);
            require(result.getTagList("inventory", 10).tagCount() == 1, "container callback published output mode " + mode);
            if (mode != 4) {
               require(held.stackSize == 1, "container callback mutated source mode " + mode);
            }
         }

         master.readFromNBT(pristine);
         CokerContainerServerProbe.TestContainer normal = new CokerContainerServerProbe.TestContainer(0);
         ItemStack filled = new ItemStack(normal);
         filled.setTagCompound(new NBTTagCompound());
         filled.getTagCompound().setInteger("volume", 500);
         master.setInventorySlotContents(1, filled);
         master.updateEntity();
         require(
            !master.isTransactionQuarantined()
               && master.getInputFluidAmount() == 500
               && master.getStackInSlot(1) == null
               && master.getStackInSlot(2).stackSize == 1,
            "normal container drain failed"
         );
         master.readFromNBT(pristine);
         NBTTagCompound seededx = save(master);
         seededx.getCompoundTag("cokerState").setInteger("residue", 1000);
         master.readFromNBT(seededx);
         master.setInventorySlotContents(3, new ItemStack(normal));
         master.updateEntity();
         require(
            !master.isTransactionQuarantined()
               && master.getOutputFluidAmount() == 0
               && master.getStackInSlot(3) == null
               && master.getStackInSlot(4).stackSize == 1,
            "normal container fill failed"
         );
      } finally {
         master.readFromNBT(pristine);
      }

      ImmersivePetroleum.logger
         .info("COKER_CONTAINER_CALLBACK_PASS inflatedDrain=true inflatedFill=true limitMutation=true retainedReference=true normal=true");
      boolean var20 = PetroleumConfig.enableCokerUnit;

      try {
         PetroleumConfig.enableCokerUnit = false;
         require(
            input.fill(ForgeDirection.SOUTH, new FluidStack(FluidRegistry.WATER, 1000), true) == 0 && !input.canFill(ForgeDirection.SOUTH, FluidRegistry.WATER),
            "paused fluid admission"
         );
         require(energy.receiveEnergy(ForgeDirection.SOUTH, 1000, false) == 0 && !energy.canConnectEnergy(ForgeDirection.SOUTH), "paused RF admission");
         master.setInventorySlotContents(0, new ItemStack(PetroleumItems.BITUMEN, 7));
         master.updateEntity();
         require(master.getStackInSlot(0) == null && master.getInputFluidAmount() == 0 && master.getEnergyStored() == 0, "paused inventory/state admission");
      } finally {
         PetroleumConfig.enableCokerUnit = var20;
         master.readFromNBT(pristine);
      }

      TileEntityCokerUnit var22 = detached(world, master);
      TileEntityCokerUnit var24 = detached(world, input);
      TileEntityCokerUnit var25 = detached(world, energy);
      require(var22.master() == null && var24.master() == null && var25.master() == null, "orphan resolved live master");
      var22.setInventorySlotContents(0, new ItemStack(PetroleumItems.BITUMEN, 7));
      var22.updateEntity();
      require(
         var24.fill(ForgeDirection.SOUTH, new FluidStack(FluidRegistry.WATER, 1000), true) == 0 && var25.receiveEnergy(ForgeDirection.SOUTH, 1000, false) == 0,
         "orphan admitted resources"
      );
      require(save(master).equals(pristine), "orphan changed live master");
      TileEntityCokerUnit invalid = new TileEntityCokerUnit();
      invalid.readFromNBT(pristine);
      invalid.invalidate();
      invalid.setWorldObj(world);
      require(invalid.isInvalid() && invalid.master() == null, "invalid tile resolved master");
      ImmersivePetroleum.logger.info("COKER_LIFECYCLE_ADMISSION_PASS paused=true orphan=true invalid=true unchanged=true");
   }

   private static TileEntityCokerUnit detached(WorldServer world, TileEntityCokerUnit source) {
      TileEntityCokerUnit tile = new TileEntityCokerUnit();
      tile.readFromNBT(save(source));
      tile.setWorldObj(world);
      return tile;
   }

   private static NBTTagCompound save(TileEntityCokerUnit tile) {
      NBTTagCompound tag = new NBTTagCompound();
      tile.writeToNBT(tag);
      return tag;
   }

   private static void require(boolean ok, String detail) {
      if (!ok) {
         throw new IllegalStateException(detail);
      }
   }

   private static final class TestContainer extends Item implements IFluidContainerItem {
      final int mode;
      ItemStack retained;

      TestContainer(int mode) {
         this.mode = mode;
      }

      public FluidStack getFluid(ItemStack stack) {
         int volume = stack.hasTagCompound() ? stack.getTagCompound().getInteger("volume") : 0;
         return volume <= 0
            ? null
            : new FluidStack(stack.getTagCompound().getBoolean("output") ? FluidRegistry.getFluid("diesel_sulfur") : FluidRegistry.WATER, volume);
      }

      public int getCapacity(ItemStack stack) {
         return 1000;
      }

      public int fill(ItemStack stack, FluidStack resource, boolean commit) {
         int amount = Math.min(1000, resource.amount);
         if (commit) {
            if (!stack.hasTagCompound()) {
               stack.setTagCompound(new NBTTagCompound());
            }

            stack.getTagCompound().setInteger("volume", amount);
            stack.getTagCompound().setBoolean("output", true);
            if (this.mode == 2) {
               stack.stackSize = 2;
            }

            if (this.mode == 4) {
               this.retained.stackSize = 2;
            }
         }

         return amount;
      }

      public FluidStack drain(ItemStack stack, int amount, boolean commit) {
         FluidStack fluid = this.getFluid(stack);
         if (fluid == null) {
            return null;
         } else {
            fluid.amount = Math.min(amount, fluid.amount);
            if (commit) {
               stack.getTagCompound().setInteger("volume", stack.getTagCompound().getInteger("volume") - fluid.amount);
               if (this.mode == 1) {
                  stack.stackSize = 2;
               }
            }

            return fluid;
         }
      }

      public int getItemStackLimit(ItemStack stack) {
         if (this.mode == 3 && stack.hasTagCompound() && stack.getTagCompound().getBoolean("output")) {
            stack.stackSize = 2;
         }

         return 64;
      }
   }
}
