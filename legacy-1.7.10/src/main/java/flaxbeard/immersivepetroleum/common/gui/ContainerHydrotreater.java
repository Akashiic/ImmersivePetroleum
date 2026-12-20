package flaxbeard.immersivepetroleum.common.gui;

import flaxbeard.immersivepetroleum.common.tile.TileEntityHydrotreater;
import java.util.Arrays;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;

public final class ContainerHydrotreater extends Container {
   public final TileEntityHydrotreater machine;
   private final EntityPlayer owner;
   public int energy;
   public int progress;
   public int target;
   public int active;
   public int pendingItems;
   public final int[] amounts = new int[3];
   public final int[] fluidIds = new int[]{-1, -1, -1};
   private final int[] last = new int[16];

   public ContainerHydrotreater(EntityPlayer player, TileEntityHydrotreater machine) {
      if (player != null && machine != null) {
         this.owner = player;
         this.machine = machine;
         Arrays.fill(this.last, Integer.MIN_VALUE);
      } else {
         throw new IllegalArgumentException("player/machine");
      }
   }

   public boolean canInteractWith(EntityPlayer player) {
      return player == this.owner && this.machine.isUseableByPlayer(player);
   }

   public ItemStack transferStackInSlot(EntityPlayer player, int index) {
      return null;
   }

   public void addCraftingToCrafters(ICrafting listener) {
      super.addCraftingToCrafters(listener);
      this.refresh();

      for (int i = 0; i < this.last.length; i++) {
         listener.sendProgressBarUpdate(this, i, this.value(i));
      }
   }

   public void detectAndSendChanges() {
      super.detectAndSendChanges();
      this.refresh();

      for (int i = 0; i < this.last.length; i++) {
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
      if (this.machine.getWorldObj() != null && !this.machine.getWorldObj().isRemote) {
         this.energy = this.machine.getEnergyStored();
         this.progress = this.machine.getProgress();
         this.target = this.machine.getTarget();
         this.active = this.machine.isActive() ? 1 : 0;
         this.pendingItems = this.machine.getPendingItemCount();

         for (int i = 0; i < 3; i++) {
            this.amounts[i] = this.machine.getTankAmount(i);
            String fluid = this.machine.getTankFluidName(i);
            this.fluidIds[i] = flaxbeard.immersivepetroleum.common.fluids.FluidIds.of(fluid);
         }
      }
   }

   private int value(int property) {
      if (property == 0) {
         return this.energy;
      } else if (property <= 3) {
         return this.amounts[property - 1];
      } else if (property <= 9) {
         int i = (property - 4) / 2;
         return this.fluidIds[i] >>> 16 * ((property - 4) % 2) & 65535;
      } else if (property == 10) {
         return this.progress & 65535;
      } else if (property == 11) {
         return this.progress >>> 16;
      } else if (property == 12) {
         return this.target & 65535;
      } else if (property == 13) {
         return this.target >>> 16;
      } else {
         return property == 14 ? this.active : this.pendingItems;
      }
   }

   public void updateProgressBar(int property, int value) {
      if (property >= 0 && property < 16) {
         if (property == 0) {
            this.energy = Math.max(0, Math.min(8000, value));
         } else if (property <= 3) {
            this.amounts[property - 1] = Math.max(0, Math.min(12000, value));
         } else if (property <= 9) {
            int i = (property - 4) / 2;
            this.fluidIds[i] = word(this.fluidIds[i], value, (property - 4) % 2);
         } else if (property == 10 || property == 11) {
            this.progress = word(this.progress, value, property - 10);
         } else if (property == 12 || property == 13) {
            this.target = word(this.target, value, property - 12);
         } else if (property == 14) {
            this.active = value == 1 ? 1 : 0;
         } else {
            this.pendingItems = Math.max(0, Math.min(64, value));
         }
      }
   }

   private static int word(int old, int value, int high) {
      return high == 0 ? old & -65536 | value & 65535 : old & 65535 | value << 16;
   }
}
