package flaxbeard.immersivepetroleum.common.machine.distillation;

import cofh.api.energy.EnergyStorage;

public final class DistillationCoFHEnergyAccount implements DistillationTransactionEngine.EnergyAccount {
   private final EnergyStorage storage;

   public DistillationCoFHEnergyAccount(EnergyStorage storage) {
      if (storage == null) {
         throw new IllegalArgumentException("storage");
      } else {
         this.storage = storage;
      }
   }

   @Override
   public int getStored() {
      return this.storage.getEnergyStored();
   }

   @Override
   public int extract(int amount, boolean simulate) {
      if (amount < 0) {
         throw new IllegalArgumentException("amount");
      } else {
         return this.storage.extractEnergy(amount, simulate);
      }
   }

   @Override
   public void restore(int amount) {
      if (amount < 0) {
         throw new IllegalArgumentException("amount");
      } else if (amount != 0) {
         int before = this.storage.getEnergyStored();
         if (amount > this.storage.getMaxEnergyStored() - before) {
            throw new IllegalStateException("energy rollback exceeds capacity");
         } else {
            this.storage.modifyEnergyStored(amount);
            if (this.storage.getEnergyStored() != before + amount) {
               throw new IllegalStateException("energy rollback was not exact");
            }
         }
      }
   }
}
