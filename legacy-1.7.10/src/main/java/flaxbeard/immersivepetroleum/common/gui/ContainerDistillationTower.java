package flaxbeard.immersivepetroleum.common.gui;

import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationFluidState;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;

/**
 * Read-only view of the distillation tower for its GUI: input tank, up to {@link #OUTPUTS}
 * output fluids (largest first), energy and running state, synced as 16-bit progress bars.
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

   public ContainerDistillationTower(EntityPlayer player, TileEntityDistillationTower machine) {
      if (player == null || machine == null) {
         throw new IllegalArgumentException("player/machine");
      }
      this.owner = player;
      this.machine = machine;
      Arrays.fill(this.outputFluids, -1);
      Arrays.fill(this.last, Integer.MIN_VALUE);
   }

   @Override
   public boolean canInteractWith(EntityPlayer player) {
      return player == this.owner && this.machine.isUseableByPlayer(player);
   }

   @Override
   public ItemStack transferStackInSlot(EntityPlayer player, int index) {
      return null;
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
