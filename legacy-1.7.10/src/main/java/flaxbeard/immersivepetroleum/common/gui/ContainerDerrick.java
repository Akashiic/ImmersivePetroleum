package flaxbeard.immersivepetroleum.common.gui;

import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickGrid;
import flaxbeard.immersivepetroleum.common.network.DerrickGridMessage;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDerrick;
import java.security.SecureRandom;
import java.util.Arrays;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;

public final class ContainerDerrick extends Container {
   public static final int GRID_NONE = 0;
   public static final int GRID_SAVED = 1;
   public static final int GRID_LOCKED = 2;
   public static final int GRID_STALE = 3;
   public static final int GRID_INVALID = 4;
   public static final int GRID_RATE_LIMIT = 5;
   private static final SecureRandom TOKENS = new SecureRandom();
   public final TileEntityDerrick machine;
   private final EntityPlayer owner;
   public int energy;
   public int fluidAmount;
   public int progress;
   public int target;
   public int active;
   public int fluidId = -1;
   private final int[] last = new int[]{-1, -1, -1, -1, -1, -2};
   public long gridSessionToken;
   public int gridRevision;
   public boolean gridEditable;
   public int gridResult;
   public int gridSnapshotSequence;
   public boolean gridSnapshotReady;
   private DerrickGrid configuredGrid;
   private boolean observedGrid;
   private boolean closed;
   private boolean forceGridSync;
   private long nextGridActionTick;
   private long nextGridReplyTick;
   private final int[] gridValues = new int[11];
   private int[] lastGridValues;
   private int[] gridDescriptor = new int[]{-1, -1, -1};

   public DerrickGrid getGridSnapshot() {
      return this.configuredGrid;
   }

   public ContainerDerrick(InventoryPlayer inventory, final TileEntityDerrick machine) {
      if (machine == null) {
         throw new IllegalArgumentException("machine");
      } else {
         this.machine = machine;
         this.owner = inventory.player;
         if (machine.getWorldObj() != null && !machine.getWorldObj().isRemote) {
            do {
               this.gridSessionToken = TOKENS.nextLong();
            } while (this.gridSessionToken == 0L);
         }

         this.addSlotToContainer(new Slot(machine, 0, 92, 55) {
            public boolean isItemValid(ItemStack stack) {
               return machine.isItemValidForSlot(0, stack);
            }
         });

         for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
               this.addSlotToContainer(new Slot(inventory, 9 + row * 9 + column, 20 + column * 18, 82 + row * 18));
            }
         }

         for (int column = 0; column < 9; column++) {
            this.addSlotToContainer(new Slot(inventory, column, 20 + column * 18, 140));
         }
      }
   }

   public boolean canInteractWith(EntityPlayer player) {
      return this.machine.isUseableByPlayer(player);
   }

   public void addCraftingToCrafters(ICrafting listener) {
      super.addCraftingToCrafters(listener);
      this.refreshValues();

      for (int i = 0; i < this.last.length; i++) {
         listener.sendProgressBarUpdate(this, i, this.value(i));
      }

      this.refreshGridValues();
      this.sendGridSnapshot(listener);
   }

   public void detectAndSendChanges() {
      super.detectAndSendChanges();
      this.refreshValues();

      for (int i = 0; i < this.last.length; i++) {
         int current = this.value(i);
         if (current != this.last[i]) {
            for (Object receiver : this.crafters) {
               ((ICrafting)receiver).sendProgressBarUpdate(this, i, current);
            }

            this.last[i] = current;
         }
      }

      this.refreshGridValues();
      if (this.forceGridSync || this.lastGridValues == null || !Arrays.equals(this.gridValues, this.lastGridValues)) {
         for (Object receiver : this.crafters) {
            this.sendGridSnapshot((ICrafting)receiver);
         }

         this.lastGridValues = (int[])this.gridValues.clone();
         this.forceGridSync = false;
      }
   }

   private void refreshGridValues() {
      if (this.machine.getWorldObj() != null && !this.machine.getWorldObj().isRemote) {
         DerrickGrid next = this.machine.getConfiguredGrid();
         if (!this.observedGrid || next != this.configuredGrid) {
            if (this.observedGrid && this.gridRevision < Integer.MAX_VALUE) {
               this.gridRevision++;
            }

            this.observedGrid = true;
            this.configuredGrid = next;
            this.gridDescriptor = next == null ? new int[]{-1, -1, -1} : next.toDirectionalDescriptor();
         }

         this.gridEditable = !this.closed && this.gridRevision < Integer.MAX_VALUE && this.machine.canConfigureGrid(this.owner);

         for (int i = 0; i < 4; i++) {
            this.gridValues[i] = (int)(this.gridSessionToken >>> 16 * i & 65535L);
         }

         this.gridValues[4] = this.gridRevision & 65535;
         this.gridValues[5] = this.gridRevision >>> 16 & 65535;
         this.gridValues[6] = this.gridEditable ? 1 : 0;
         this.gridValues[7] = this.gridDescriptor[0];
         this.gridValues[8] = this.gridDescriptor[1];
         this.gridValues[9] = this.gridDescriptor[2];
         this.gridValues[10] = this.gridResult;
      }
   }

   private void sendGridSnapshot(ICrafting listener) {
      for (int i = 0; i < this.gridValues.length; i++) {
         listener.sendProgressBarUpdate(this, 6 + i, this.gridValues[i]);
      }

      listener.sendProgressBarUpdate(this, 17, ++this.gridSnapshotSequence & 32767);
   }

   public boolean applyGridRequest(EntityPlayerMP player, DerrickGridMessage request, long tick) {
      if (!this.closed
         && player == this.owner
         && player.openContainer == this
         && this.canInteractWith(player)
         && request != null
         && request.isValid()
         && request.windowId == this.windowId
         && request.token == this.gridSessionToken
         && this.machine.getWorldObj() != null
         && !this.machine.getWorldObj().isRemote) {
         if (tick >= this.nextGridReplyTick) {
            this.forceGridSync = true;
            this.nextGridReplyTick = tick + 5L;
         }

         this.refreshGridValues();
         if (!this.gridEditable) {
            this.gridResult = 2;
            return false;
         } else if (request.revision != this.gridRevision) {
            this.gridResult = 3;
            return false;
         } else if (tick < this.nextGridActionTick) {
            this.gridResult = 5;
            return false;
         } else {
            this.nextGridActionTick = tick + 5L;

            DerrickGrid grid;
            try {
               grid = request.reconstruct();
            } catch (RuntimeException var7) {
               this.gridResult = 4;
               return false;
            }

            if (!this.machine.configureGrid(player, grid == null ? DerrickGrid.empty() : grid)) {
               this.gridResult = 2;
               return false;
            } else {
               this.gridResult = 1;
               this.refreshGridValues();
               return true;
            }
         }
      } else {
         return false;
      }
   }

   private void refreshValues() {
      if (this.machine.getWorldObj() != null && !this.machine.getWorldObj().isRemote) {
         this.energy = this.machine.getEnergyStored();
         this.fluidAmount = this.machine.getTankAmount();
         this.progress = this.machine.getDrillingProgress();
         this.target = this.machine.getDrillingTarget();
         this.active = this.machine.isActive() ? 1 : 0;
         String fluid = this.machine.getTankFluidName();
         // getFluidID throws for an empty or unknown name, which crashed the server on an empty tank.
         this.fluidId = flaxbeard.immersivepetroleum.common.fluids.FluidIds.of(fluid);
      }
   }

   private int value(int id) {
      switch (id) {
         case 0:
            return this.energy;
         case 1:
            return this.fluidAmount;
         case 2:
            return this.progress;
         case 3:
            return this.target;
         case 4:
            return this.active;
         case 5:
            return this.fluidId;
         default:
            throw new IllegalArgumentException("property");
      }
   }

   public void updateProgressBar(int id, int value) {
      if (id >= 6 && id <= 16) {
         this.gridValues[id - 6] = value;
      } else if (id != 17) {
         switch (id) {
            case 0:
               this.energy = value;
               break;
            case 1:
               this.fluidAmount = value;
               break;
            case 2:
               this.progress = value;
               break;
            case 3:
               this.target = value;
               break;
            case 4:
               this.active = value;
               break;
            case 5:
               this.fluidId = value;
         }
      } else {
         long token = 0L;

         for (int i = 0; i < 4; i++) {
            token |= (long)(this.gridValues[i] & 65535) << 16 * i;
         }

         int revision = this.gridValues[4] & 65535 | (this.gridValues[5] & 65535) << 16;

         try {
            DerrickGrid grid = this.gridValues[7] == -1 ? null : DerrickGrid.directional(this.gridValues[7], this.gridValues[8], this.gridValues[9]);
            this.gridSessionToken = token;
            this.gridRevision = revision;
            this.gridEditable = this.gridValues[6] == 1;
            this.gridResult = this.gridValues[10];
            this.configuredGrid = grid;
            this.gridSnapshotSequence = value;
            this.gridSnapshotReady = token != 0L && revision >= 0;
         } catch (RuntimeException var7) {
            this.gridSnapshotReady = false;
            this.gridEditable = false;
         }
      }
   }

   public void onContainerClosed(EntityPlayer player) {
      this.closed = true;
      super.onContainerClosed(player);
   }

   public ItemStack transferStackInSlot(EntityPlayer player, int index) {
      if (this.canInteractWith(player) && index >= 0 && index < this.inventorySlots.size()) {
         Slot slot = (Slot)this.inventorySlots.get(index);
         if (slot != null && slot.getHasStack()) {
            ItemStack moving = slot.getStack();
            ItemStack original = moving.copy();
            if (index == 0) {
               if (!this.mergeItemStack(moving, 1, this.inventorySlots.size(), true)) {
                  return null;
               }
            } else if (!this.machine.isItemValidForSlot(0, moving) || !this.mergeItemStack(moving, 0, 1, false)) {
               return null;
            }

            if (moving.stackSize <= 0) {
               slot.putStack(null);
            } else {
               slot.onSlotChanged();
            }

            if (moving.stackSize == original.stackSize) {
               return null;
            } else {
               slot.onPickupFromSlot(player, moving);
               return original;
            }
         } else {
            return null;
         }
      } else {
         return null;
      }
   }
}
