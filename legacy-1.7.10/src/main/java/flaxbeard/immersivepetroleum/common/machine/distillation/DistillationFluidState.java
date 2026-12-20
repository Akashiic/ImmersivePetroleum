package flaxbeard.immersivepetroleum.common.machine.distillation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class DistillationFluidState {
   public static final int MODERN_CAPACITY = 24000;
   private final int inputCapacity;
   private final int outputCapacity;
   private String inputFluid;
   private int inputAmount;
   private final Map<String, Integer> outputs = new LinkedHashMap<>();
   private int outputAmount;

   public DistillationFluidState() {
      this(24000, 24000);
   }

   public DistillationFluidState(int inputCapacity, int outputCapacity) {
      if (inputCapacity < 1) {
         throw new IllegalArgumentException("inputCapacity");
      } else if (outputCapacity < 1) {
         throw new IllegalArgumentException("outputCapacity");
      } else {
         this.inputCapacity = inputCapacity;
         this.outputCapacity = outputCapacity;
      }
   }

   public String getInputFluid() {
      return this.inputFluid;
   }

   public int getInputAmount() {
      return this.inputAmount;
   }

   public int getInputCapacity() {
      return this.inputCapacity;
   }

   public int getOutputAmount() {
      return this.outputAmount;
   }

   public int getOutputCapacity() {
      return this.outputCapacity;
   }

   public Map<String, Integer> getOutputsSnapshot() {
      return Collections.unmodifiableMap(new LinkedHashMap<>(this.outputs));
   }

   public int getOutputAmount(String fluidName) {
      if (fluidName == null) {
         return 0;
      } else {
         Integer amount = this.outputs.get(normalizeFluid(fluidName));
         return amount == null ? 0 : amount;
      }
   }

   public int fillInput(String fluidName, int amount, boolean simulate) {
      if (amount <= 0) {
         return 0;
      } else {
         String normalized = normalizeFluid(fluidName);
         if (this.inputAmount > 0 && !normalized.equals(this.inputFluid)) {
            return 0;
         } else {
            int accepted = Math.min(amount, this.inputCapacity - this.inputAmount);
            if (!simulate && accepted > 0) {
               this.inputFluid = normalized;
               this.inputAmount += accepted;
            }

            return accepted;
         }
      }
   }

   public boolean hasInput(String fluidName, int amount) {
      return amount >= 0 && this.inputAmount >= amount && this.inputFluid != null ? normalizeFluid(fluidName).equals(this.inputFluid) : false;
   }

   public int drainInput(String fluidName, int amount, boolean simulate) {
      if (amount > 0 && this.inputFluid != null) {
         if (!normalizeFluid(fluidName).equals(this.inputFluid)) {
            return 0;
         } else {
            int drained = Math.min(amount, this.inputAmount);
            if (!simulate && drained > 0) {
               this.inputAmount -= drained;
               if (this.inputAmount == 0) {
                  this.inputFluid = null;
               }
            }

            return drained;
         }
      } else {
         return 0;
      }
   }

   public boolean canAccept(List<DistillationRecipeSpec.FluidOutput> additions) {
      if (additions == null) {
         return false;
      } else {
         long total = this.outputAmount;

         for (DistillationRecipeSpec.FluidOutput output : additions) {
            if (output == null) {
               return false;
            }

            total += output.getAmount();
            if (total > this.outputCapacity) {
               return false;
            }
         }

         return true;
      }
   }

   public void addOutputs(List<DistillationRecipeSpec.FluidOutput> additions) {
      if (!this.canAccept(additions)) {
         throw new IllegalStateException("output capacity exceeded");
      } else {
         for (DistillationRecipeSpec.FluidOutput output : additions) {
            String fluid = normalizeFluid(output.getFluidName());
            int previous = this.getOutputAmount(fluid);
            this.outputs.put(fluid, previous + output.getAmount());
            this.outputAmount = this.outputAmount + output.getAmount();
         }
      }
   }

   public int drainOutput(String fluidName, int amount, boolean simulate) {
      if (amount <= 0) {
         return 0;
      } else {
         String fluid = normalizeFluid(fluidName);
         int available = this.getOutputAmount(fluid);
         int drained = Math.min(amount, available);
         if (!simulate && drained > 0) {
            int remaining = available - drained;
            if (remaining == 0) {
               this.outputs.remove(fluid);
            } else {
               this.outputs.put(fluid, remaining);
            }

            this.outputAmount -= drained;
         }

         return drained;
      }
   }

   private static String normalizeFluid(String fluidName) {
      if (fluidName == null) {
         throw new IllegalArgumentException("fluidName");
      } else {
         String normalized = fluidName.trim().toLowerCase(Locale.ENGLISH);
         if (!normalized.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException("invalid fluid name: " + fluidName);
         } else {
            return normalized;
         }
      }
   }
}
