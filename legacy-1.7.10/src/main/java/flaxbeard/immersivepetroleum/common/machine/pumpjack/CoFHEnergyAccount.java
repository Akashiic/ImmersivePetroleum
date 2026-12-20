package flaxbeard.immersivepetroleum.common.machine.pumpjack;

import cofh.api.energy.EnergyStorage;

public final class CoFHEnergyAccount implements PumpjackTransactionEngine.EnergyAccount {
   private final EnergyStorage storage;

   public CoFHEnergyAccount(EnergyStorage storage) {
      if (storage == null) {
         throw new IllegalArgumentException("storage");
      } else {
         this.storage = storage;
      }
   }

   public EnergyStorage getStorage() {
      return this.storage;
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
         int capacity = this.storage.getMaxEnergyStored();
         if (amount > capacity - before) {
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
