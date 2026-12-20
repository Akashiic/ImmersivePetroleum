package flaxbeard.immersivepetroleum.common.machine.derrick;

import flaxbeard.immersivepetroleum.common.well.WellState;
import java.util.Locale;

public final class DerrickFluidState {
   public static final int CAPACITY = 8000;
   public static final String CONCRETE = "concrete";
   public static final String WATER = "water";
   public static final int REQUIRED_CONCRETE_PER_ADVANCE = 125;
   public static final int REQUIRED_WATER_PER_ADVANCE = 125;
   private String fluidName;
   private int amount;

   public String getFluidName() {
      return this.fluidName;
   }

   public int getAmount() {
      return this.amount;
   }

   public int getCapacity() {
      return 8000;
   }

   public int fillForWell(String offeredFluid, int offeredAmount, WellState well, int realPipeLength, boolean simulate) {
      if (well == null) {
         throw new IllegalArgumentException("well");
      } else if (realPipeLength < 0) {
         throw new IllegalArgumentException("realPipeLength");
      } else if (offeredAmount <= 0) {
         return 0;
      } else {
         String normalized = normalize(offeredFluid);
         if (!"concrete".equals(normalized) && !"water".equals(normalized)) {
            return 0;
         } else if (this.amount > 0 && !normalized.equals(this.fluidName)) {
            return 0;
         } else {
            long concreteNeeded = 125L * Math.max(0, realPipeLength - well.getWellPipeLength());
            if (concreteNeeded > 0L) {
               if (!"concrete".equals(normalized)) {
                  return 0;
               } else {
                  return this.amount < concreteNeeded && offeredAmount <= concreteNeeded ? this.fillInternal(normalized, offeredAmount, simulate) : 0;
               }
            } else {
               long waterNeeded = 125L * Math.max(0, well.getMaxPipeLength() - well.getWellPipeLength());
               if (waterNeeded > 0L && "water".equals(normalized)) {
                  return this.amount < waterNeeded && offeredAmount <= waterNeeded ? this.fillInternal(normalized, offeredAmount, simulate) : 0;
               } else {
                  return 0;
               }
            }
         }
      }
   }

   public boolean has(String expectedFluid, int requiredAmount) {
      if (requiredAmount < 0) {
         throw new IllegalArgumentException("requiredAmount");
      } else {
         return requiredAmount == 0 || this.fluidName != null && normalize(expectedFluid).equals(this.fluidName) && this.amount >= requiredAmount;
      }
   }

   public int drain(String expectedFluid, int requested, boolean simulate) {
      if (requested > 0 && this.fluidName != null) {
         if (!normalize(expectedFluid).equals(this.fluidName)) {
            return 0;
         } else {
            int drained = Math.min(requested, this.amount);
            if (!simulate && drained > 0) {
               this.amount -= drained;
               if (this.amount == 0) {
                  this.fluidName = null;
               }
            }

            return drained;
         }
      } else {
         return 0;
      }
   }

   public int voidConcrete() {
      if ("concrete".equals(this.fluidName) && this.amount > 0) {
         int removed = this.amount;
         this.amount = 0;
         this.fluidName = null;
         return removed;
      } else {
         return 0;
      }
   }

   void restorePersisted(String persistedFluid, int persistedAmount) {
      if (persistedAmount < 0 || persistedAmount > 8000) {
         throw new IllegalArgumentException("persistedAmount");
      } else if (persistedAmount != 0) {
         String normalized = normalize(persistedFluid);
         if (!"concrete".equals(normalized) && !"water".equals(normalized)) {
            throw new IllegalArgumentException("unsupported persisted Derrick fluid");
         } else {
            this.fluidName = normalized;
            this.amount = persistedAmount;
         }
      } else if (persistedFluid != null && !persistedFluid.trim().isEmpty()) {
         throw new IllegalArgumentException("empty tank may not carry fluid id");
      } else {
         this.fluidName = null;
         this.amount = 0;
      }
   }

   private int fillInternal(String normalized, int offeredAmount, boolean simulate) {
      int accepted = Math.min(offeredAmount, 8000 - this.amount);
      if (!simulate && accepted > 0) {
         this.fluidName = normalized;
         this.amount += accepted;
      }

      return accepted;
   }

   private static String normalize(String fluid) {
      if (fluid == null) {
         throw new IllegalArgumentException("fluid");
      } else {
         String normalized = fluid.trim().toLowerCase(Locale.ENGLISH);
         if (!normalized.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException("invalid fluid name: " + fluid);
         } else {
            return normalized;
         }
      }
   }
}
