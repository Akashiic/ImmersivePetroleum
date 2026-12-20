package flaxbeard.immersivepetroleum.common.gui;

import flaxbeard.immersivepetroleum.common.tile.TileEntityCokerUnit;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

public final class ContainerCokerUnit extends Container {
   public final TileEntityCokerUnit machine;
   public final int[] values = new int[26];
   private final EntityPlayer owner;
   private boolean closed;

   public ContainerCokerUnit(InventoryPlayer player, final TileEntityCokerUnit machine) {
      this.machine = machine;
      this.owner = player.player;
      this.addSlotToContainer(new Slot(machine, 0, 20, 71) {
         public boolean isItemValid(ItemStack s) {
            return machine.isItemValidForSlot(0, s);
         }
      });
      int[] xs = new int[]{9, 9, 175, 175};
      int[] ys = new int[]{14, 45, 14, 45};

      for (int i = 1; i < 5; i++) {
         final int slot = i;
         this.addSlotToContainer(new Slot(machine, i, xs[i - 1], ys[i - 1]) {
            public boolean isItemValid(ItemStack s) {
               return machine.isItemValidForSlot(slot, s);
            }
         });
      }

      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 9; col++) {
            this.addSlotToContainer(new Slot(player, 9 + row * 9 + col, 20 + col * 18, 105 + row * 18));
         }
      }

      for (int col = 0; col < 9; col++) {
         this.addSlotToContainer(new Slot(player, col, 20 + col * 18, 163));
      }

      for (int i = 0; i < this.values.length; i++) {
         this.values[i] = machine.getGuiValue(i);
      }
   }

   public boolean canInteractWith(EntityPlayer player) {
      return !this.closed && player != null && player == this.owner && this.machine.isUseableByPlayer(player);
   }

   public void addCraftingToCrafters(ICrafting listener) {
      super.addCraftingToCrafters(listener);

      for (int i = 0; i < this.values.length; i++) {
         listener.sendProgressBarUpdate(this, i, this.machine.getGuiValue(i));
      }
   }

   public void detectAndSendChanges() {
      super.detectAndSendChanges();

      for (int i = 0; i < this.values.length; i++) {
         int next = this.machine.getGuiValue(i);
         if (this.values[i] != next) {
            this.values[i] = next;

            for (Object raw : this.crafters) {
               ((ICrafting)raw).sendProgressBarUpdate(this, i, next);
            }
         }
      }
   }

   public void updateProgressBar(int id, int value) {
      if (id >= 0 && id < this.values.length) {
         this.values[id] = value & 65535;
      }
   }

   public ItemStack transferStackInSlot(EntityPlayer player, int index) {
      if (this.canInteractWith(player) && index >= 0 && index < this.inventorySlots.size()) {
         Slot slot = (Slot)this.inventorySlots.get(index);
         if (!slot.getHasStack()) {
            return null;
         } else {
            ItemStack stack = slot.getStack();
            ItemStack copy = stack.copy();
            if (index < 5) {
               if (!this.mergeItemStack(stack, 5, 41, true)) {
                  return null;
               }
            } else if (this.machine.isItemValidForSlot(0, stack)) {
               if (!this.mergeItemStack(stack, 0, 1, false)) {
                  return null;
               }
            } else if (this.machine.isItemValidForSlot(1, stack)) {
               if (!this.mergeItemStack(stack, 1, 2, false)) {
                  return null;
               }
            } else {
               if (!this.machine.isItemValidForSlot(3, stack)) {
                  return null;
               }

               if (!this.mergeItemStack(stack, 3, 4, false)) {
                  return null;
               }
            }

            if (stack.stackSize == 0) {
               slot.putStack(null);
            } else {
               slot.onSlotChanged();
            }

            if (stack.stackSize == copy.stackSize) {
               return null;
            } else {
               slot.onPickupFromSlot(player, stack);
               return copy;
            }
         }
      } else {
         return null;
      }
   }

   public ItemStack slotClick(int slot, int button, int mode, EntityPlayer player) {
      return this.canInteractWith(player) ? super.slotClick(slot, button, mode, player) : null;
   }

   public void onContainerClosed(EntityPlayer player) {
      this.closed = true;
      super.onContainerClosed(player);
   }
}
