package flaxbeard.immersivepetroleum.common.gui;

import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationFluidState;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidContainerItem;

/**
 * The distillation tower GUI: input tank, up to {@link #OUTPUTS} output fluids (largest first),
 * energy and running state, synced as 16-bit progress bars. Like upstream it has two bucket
 * slot pairs: a filled container on the left empties into the input tank, an empty container
 * on the right is filled with the largest output fluid. The slots belong to the screen, not
 * the tower, and give their items back when it closes.
 */
public final class ContainerDistillationTower extends Container {
   public static final int OUTPUTS = 6;
   private static final int PROPERTIES = 9 + OUTPUTS * 3;
   public final TileEntityDistillationTower machine;
   private final EntityPlayer owner;
   public int energy;
   public int active;
   public int inputAmount;
   public int inputFluid = -1;
   public int inputCapacity;
   public int outputCapacity;
   public final int[] outputAmounts = new int[OUTPUTS];
   public final int[] outputFluids = new int[OUTPUTS];
   private final int[] last = new int[PROPERTIES];
   /** 0 filled input, 1 its empty container, 2 empty container to fill, 3 the filled result. */
   private final InventoryBasic buckets = new InventoryBasic("distillation", false, 4);

   public ContainerDistillationTower(EntityPlayer player, TileEntityDistillationTower machine) {
      if (player == null || machine == null) {
         throw new IllegalArgumentException("player/machine");
      }
      this.owner = player;
      this.machine = machine;
      Arrays.fill(this.outputFluids, -1);
      Arrays.fill(this.last, Integer.MIN_VALUE);
      this.addSlotToContainer(new Slot(this.buckets, 0, 12, 17) {
         @Override
         public boolean isItemValid(ItemStack stack) {
            return containedFluid(stack) != null;
         }
      });
      this.addSlotToContainer(new OutputSlot(this.buckets, 1, 12, 53));
      this.addSlotToContainer(new Slot(this.buckets, 2, 134, 17) {
         @Override
         public boolean isItemValid(ItemStack stack) {
            return isEmptyContainer(stack);
         }
      });
      this.addSlotToContainer(new OutputSlot(this.buckets, 3, 134, 53));
      InventoryPlayer inv = player.inventory;
      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 9; col++) {
            this.addSlotToContainer(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 85 + row * 18));
         }
      }
      for (int col = 0; col < 9; col++) {
         this.addSlotToContainer(new Slot(inv, col, 8 + col * 18, 143));
      }
   }

   private static final class OutputSlot extends Slot {
      OutputSlot(IInventory inv, int index, int x, int y) {
         super(inv, index, x, y);
      }

      @Override
      public boolean isItemValid(ItemStack stack) {
         return false;
      }
   }

   static FluidStack containedFluid(ItemStack stack) {
      if (stack == null) {
         return null;
      }
      if (stack.getItem() instanceof IFluidContainerItem) {
         FluidStack fs = ((IFluidContainerItem)stack.getItem()).getFluid(stack);
         return fs != null && fs.amount > 0 ? fs : null;
      }
      return FluidContainerRegistry.getFluidForFilledItem(stack);
   }

   static boolean isEmptyContainer(ItemStack stack) {
      if (stack == null) {
         return false;
      }
      if (stack.getItem() instanceof IFluidContainerItem) {
         IFluidContainerItem item = (IFluidContainerItem)stack.getItem();
         FluidStack fs = item.getFluid(stack);
         return (fs == null || fs.amount < item.getCapacity(stack)) && item.getCapacity(stack) > 0;
      }
      return FluidContainerRegistry.isEmptyContainer(stack);
   }

   /** Server side: move fluid between the bucket slots and the tower. */
   private void processBuckets() {
      boolean changed = this.emptyInputContainer() | this.fillOutputContainer();
      if (changed) {
         this.buckets.markDirty();
      }
   }

   private boolean emptyInputContainer() {
      ItemStack in = this.buckets.getStackInSlot(0);
      FluidStack fluid = containedFluid(in);
      if (fluid == null || fluid.getFluid() == null) {
         return false;
      }
      String name = fluid.getFluid().getName();
      ItemStack single = in.copy();
      single.stackSize = 1;
      if (single.getItem() instanceof IFluidContainerItem) {
         // Tank items (canisters, jerrycans) empty as far as the tower has room.
         if (in.stackSize != 1) {
            return false;
         }
         int room = this.machine.fillFromGui(name, fluid.amount, true);
         FluidStack drained = room <= 0 ? null : ((IFluidContainerItem)single.getItem()).drain(single, room, true);
         if (drained == null || drained.amount <= 0) {
            return false;
         }
         boolean nowEmpty = containedFluid(single) == null;
         if (nowEmpty && !this.canMerge(1, single)) {
            return false;
         }
         this.machine.fillFromGui(name, drained.amount, false);
         if (nowEmpty) {
            this.buckets.setInventorySlotContents(0, null);
            this.merge(1, single);
         } else {
            this.buckets.setInventorySlotContents(0, single);
         }
         return true;
      }
      if (this.machine.fillFromGui(name, fluid.amount, true) != fluid.amount) {
         return false;
      }
      ItemStack result = FluidContainerRegistry.drainFluidContainer(single);
      if (result != null && !this.canMerge(1, result)) {
         return false;
      }
      this.machine.fillFromGui(name, fluid.amount, false);
      this.buckets.setInventorySlotContents(0, this.shrink(in));
      if (result != null) {
         this.merge(1, result);
      }
      return true;
   }

   private boolean fillOutputContainer() {
      ItemStack empty = this.buckets.getStackInSlot(2);
      if (!isEmptyContainer(empty)) {
         return false;
      }
      TileEntityDistillationTower master = this.machine.master();
      DistillationFluidState state = this.machine.getFluidState();
      if (master == null || state == null) {
         return false;
      }
      List<Map.Entry<String, Integer>> outputs = new ArrayList<>(state.getOutputsSnapshot().entrySet());
      outputs.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
      for (Map.Entry<String, Integer> entry : outputs) {
         if (FluidRegistry.getFluid(entry.getKey()) == null || entry.getValue() <= 0) {
            continue;
         }
         ItemStack single = empty.copy();
         single.stackSize = 1;
         FluidStack offer = new FluidStack(FluidRegistry.getFluid(entry.getKey()), entry.getValue());
         ItemStack filled;
         int amount;
         if (single.getItem() instanceof IFluidContainerItem) {
            IFluidContainerItem item = (IFluidContainerItem)single.getItem();
            amount = item.fill(single, offer, false);
            if (amount <= 0) {
               continue;
            }
            filled = single;
            item.fill(filled, new FluidStack(offer.getFluid(), amount), true);
         } else {
            filled = FluidContainerRegistry.fillFluidContainer(offer, single);
            FluidStack inside = containedFluid(filled);
            if (filled == null || inside == null) {
               continue;
            }
            amount = inside.amount;
         }
         if (this.machine.drainFromGui(entry.getKey(), amount, true) != amount || !this.canMerge(3, filled)) {
            continue;
         }
         this.machine.drainFromGui(entry.getKey(), amount, false);
         this.buckets.setInventorySlotContents(2, this.shrink(empty));
         this.merge(3, filled);
         return true;
      }
      return false;
   }

   private ItemStack shrink(ItemStack stack) {
      stack.stackSize--;
      return stack.stackSize <= 0 ? null : stack;
   }

   private boolean canMerge(int slot, ItemStack stack) {
      ItemStack there = this.buckets.getStackInSlot(slot);
      return there == null
         || there.isItemEqual(stack) && ItemStack.areItemStackTagsEqual(there, stack) && there.stackSize + stack.stackSize <= there.getMaxStackSize();
   }

   private void merge(int slot, ItemStack stack) {
      ItemStack there = this.buckets.getStackInSlot(slot);
      if (there == null) {
         this.buckets.setInventorySlotContents(slot, stack.copy());
      } else {
         there.stackSize += stack.stackSize;
      }
   }

   @Override
   public void onContainerClosed(EntityPlayer player) {
      super.onContainerClosed(player);
      if (player.worldObj.isRemote) {
         return;
      }
      for (int i = 0; i < this.buckets.getSizeInventory(); i++) {
         ItemStack stack = this.buckets.getStackInSlotOnClosing(i);
         if (stack != null && !player.inventory.addItemStackToInventory(stack)) {
            player.dropPlayerItemWithRandomChoice(stack, false);
         }
      }
   }

   @Override
   public boolean canInteractWith(EntityPlayer player) {
      return player == this.owner && this.machine.isUseableByPlayer(player);
   }

   @Override
   public ItemStack transferStackInSlot(EntityPlayer player, int index) {
      Slot slot = (Slot)this.inventorySlots.get(index);
      if (slot == null || !slot.getHasStack()) {
         return null;
      }
      ItemStack stack = slot.getStack();
      ItemStack copy = stack.copy();
      if (index < 4) {
         if (!this.mergeItemStack(stack, 4, 40, true)) {
            return null;
         }
      } else if (containedFluid(stack) != null) {
         if (!this.mergeItemStack(stack, 0, 1, false)) {
            return null;
         }
      } else if (isEmptyContainer(stack)) {
         if (!this.mergeItemStack(stack, 2, 3, false)) {
            return null;
         }
      } else {
         return null;
      }
      if (stack.stackSize == 0) {
         slot.putStack(null);
      } else {
         slot.onSlotChanged();
      }
      return stack.stackSize == copy.stackSize ? null : copy;
   }

   @Override
   public void addCraftingToCrafters(ICrafting listener) {
      super.addCraftingToCrafters(listener);
      this.refresh();
      for (int i = 0; i < PROPERTIES; i++) {
         listener.sendProgressBarUpdate(this, i, this.value(i));
      }
   }

   @Override
   public void detectAndSendChanges() {
      if (this.machine.getWorldObj() != null && !this.machine.getWorldObj().isRemote) {
         this.processBuckets();
      }
      super.detectAndSendChanges();
      this.refresh();
      for (int i = 0; i < PROPERTIES; i++) {
         int current = this.value(i);
         if (current != this.last[i]) {
            for (Object raw : this.crafters) {
               ((ICrafting)raw).sendProgressBarUpdate(this, i, current);
            }
            this.last[i] = current;
         }
      }
   }

   private void refresh() {
      if (this.machine.getWorldObj() == null || this.machine.getWorldObj().isRemote) {
         return;
      }
      TileEntityDistillationTower master = this.machine.master();
      DistillationFluidState state = this.machine.getFluidState();
      this.energy = master == null ? 0 : master.energyStorage.getEnergyStored();
      this.active = master != null && master.active ? 1 : 0;
      Arrays.fill(this.outputAmounts, 0);
      Arrays.fill(this.outputFluids, -1);
      if (state == null) {
         this.inputAmount = 0;
         this.inputFluid = -1;
         return;
      }
      this.inputAmount = state.getInputAmount();
      this.inputFluid = id(state.getInputFluid());
      this.inputCapacity = state.getInputCapacity();
      this.outputCapacity = state.getOutputCapacity();
      List<Map.Entry<String, Integer>> outputs = new ArrayList<>(state.getOutputsSnapshot().entrySet());
      outputs.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
      for (int i = 0; i < OUTPUTS && i < outputs.size(); i++) {
         this.outputAmounts[i] = outputs.get(i).getValue();
         this.outputFluids[i] = id(outputs.get(i).getKey());
      }
   }

   private static int id(String fluid) {
      return fluid == null || FluidRegistry.getFluid(fluid) == null ? -1 : FluidRegistry.getFluidID(fluid);
   }

   private int value(int property) {
      switch (property) {
         case 0: return this.energy & 0xFFFF;
         case 1: return this.energy >>> 16;
         case 2: return this.active;
         case 3: return this.inputAmount & 0xFFFF;
         case 4: return this.inputAmount >>> 16;
         case 5: return this.inputFluid & 0xFFFF;
         case 6: return this.inputFluid >>> 16;
         case 7: return Math.min(0xFFFF, this.inputCapacity / 8);
         case 8: return Math.min(0xFFFF, this.outputCapacity / 8);
         default:
            int i = (property - 9) / 3;
            int k = (property - 9) % 3;
            return k == 0 ? Math.min(0xFFFF, this.outputAmounts[i] / 8) : k == 1 ? this.outputFluids[i] & 0xFFFF : this.outputFluids[i] >>> 16;
      }
   }

   @Override
   public void updateProgressBar(int property, int value) {
      value &= 0xFFFF;
      switch (property) {
         case 0: this.energy = word(this.energy, value, 0); break;
         case 1: this.energy = word(this.energy, value, 1); break;
         case 2: this.active = value == 1 ? 1 : 0; break;
         case 3: this.inputAmount = word(this.inputAmount, value, 0); break;
         case 4: this.inputAmount = word(this.inputAmount, value, 1); break;
         case 5: this.inputFluid = word(this.inputFluid, value, 0); break;
         case 6: this.inputFluid = word(this.inputFluid, value, 1); break;
         case 7: this.inputCapacity = value * 8; break;
         case 8: this.outputCapacity = value * 8; break;
         default:
            if (property < 0 || property >= PROPERTIES) {
               return;
            }
            int i = (property - 9) / 3;
            int k = (property - 9) % 3;
            if (k == 0) {
               this.outputAmounts[i] = value * 8;
            } else {
               this.outputFluids[i] = word(this.outputFluids[i], value, k - 1);
            }
      }
   }

   private static int word(int old, int value, int high) {
      return high == 0 ? (old & 0xFFFF0000) | value : (old & 0xFFFF) | (value << 16);
   }
}
