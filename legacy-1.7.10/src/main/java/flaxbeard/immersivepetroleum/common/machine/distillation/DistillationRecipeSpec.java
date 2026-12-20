package flaxbeard.immersivepetroleum.common.machine.distillation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class DistillationRecipeSpec {
   private final String recipeId;
   private final List<String> acceptedInputFluids;
   private final int inputAmount;
   private final List<DistillationRecipeSpec.FluidOutput> fluidOutputs;
   private final List<DistillationRecipeSpec.Byproduct> byproducts;
   private final int totalEnergy;
   private final int processTime;
   private final int totalFluidOutput;

   public DistillationRecipeSpec(
      String recipeId,
      List<String> acceptedInputFluids,
      int inputAmount,
      List<DistillationRecipeSpec.FluidOutput> fluidOutputs,
      List<DistillationRecipeSpec.Byproduct> byproducts,
      int totalEnergy,
      int processTime
   ) {
      this.recipeId = requireResourceId(recipeId, "recipeId");
      if (acceptedInputFluids != null && !acceptedInputFluids.isEmpty()) {
         Set<String> normalizedInputs = new LinkedHashSet<>();

         for (String fluid : acceptedInputFluids) {
            normalizedInputs.add(requireFluidName(fluid, "input fluid"));
         }

         this.acceptedInputFluids = Collections.unmodifiableList(new ArrayList<>(normalizedInputs));
         if (inputAmount < 1) {
            throw new IllegalArgumentException("inputAmount");
         } else {
            this.inputAmount = inputAmount;
            if (fluidOutputs != null && !fluidOutputs.isEmpty()) {
               this.fluidOutputs = Collections.unmodifiableList(new ArrayList<>(fluidOutputs));
               long outputSum = 0L;

               for (DistillationRecipeSpec.FluidOutput output : this.fluidOutputs) {
                  if (output == null) {
                     throw new IllegalArgumentException("null fluid output");
                  }

                  outputSum += output.getAmount();
                  if (outputSum > 2147483647L) {
                     throw new IllegalArgumentException("fluid output total overflow");
                  }
               }

               this.totalFluidOutput = (int)outputSum;
               if (byproducts == null) {
                  throw new IllegalArgumentException("byproducts");
               } else {
                  this.byproducts = Collections.unmodifiableList(new ArrayList<>(byproducts));

                  for (DistillationRecipeSpec.Byproduct byproduct : this.byproducts) {
                     if (byproduct == null) {
                        throw new IllegalArgumentException("null byproduct");
                     }
                  }

                  if (totalEnergy < 0) {
                     throw new IllegalArgumentException("totalEnergy");
                  } else if (processTime < 1) {
                     throw new IllegalArgumentException("processTime");
                  } else {
                     this.totalEnergy = totalEnergy;
                     this.processTime = processTime;
                  }
               }
            } else {
               throw new IllegalArgumentException("fluidOutputs");
            }
         }
      } else {
         throw new IllegalArgumentException("acceptedInputFluids");
      }
   }

   public String getRecipeId() {
      return this.recipeId;
   }

   public List<String> getAcceptedInputFluids() {
      return this.acceptedInputFluids;
   }

   public int getInputAmount() {
      return this.inputAmount;
   }

   public List<DistillationRecipeSpec.FluidOutput> getFluidOutputs() {
      return this.fluidOutputs;
   }

   public List<DistillationRecipeSpec.Byproduct> getByproducts() {
      return this.byproducts;
   }

   public int getTotalEnergy() {
      return this.totalEnergy;
   }

   public int getProcessTime() {
      return this.processTime;
   }

   public int getTotalFluidOutput() {
      return this.totalFluidOutput;
   }

   public int getEnergyPerTick() {
      return this.totalEnergy / this.processTime;
   }

   public boolean acceptsInput(String fluidName) {
      return fluidName == null ? false : this.acceptedInputFluids.contains(fluidName.toLowerCase(Locale.ENGLISH));
   }

   private static String requireFluidName(String value, String label) {
      if (value == null) {
         throw new IllegalArgumentException(label);
      } else {
         String normalized = value.trim().toLowerCase(Locale.ENGLISH);
         if (!normalized.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException(label + ": " + value);
         } else {
            return normalized;
         }
      }
   }

   private static String requireResourceId(String value, String label) {
      if (value == null) {
         throw new IllegalArgumentException(label);
      } else {
         String normalized = value.trim().toLowerCase(Locale.ENGLISH);
         if (!normalized.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
            throw new IllegalArgumentException(label + ": " + value);
         } else {
            return normalized;
         }
      }
   }

   public static final class Byproduct {
      private final String itemId;
      private final int count;
      private final double chance;

      public Byproduct(String itemId, int count, double chance) {
         this.itemId = DistillationRecipeSpec.requireResourceId(itemId, "byproduct item");
         if (count < 1) {
            throw new IllegalArgumentException("byproduct count");
         } else if (!Double.isNaN(chance) && !Double.isInfinite(chance) && !(chance < 0.0) && !(chance > 1.0)) {
            this.count = count;
            this.chance = chance;
         } else {
            throw new IllegalArgumentException("byproduct chance");
         }
      }

      public String getItemId() {
         return this.itemId;
      }

      public int getCount() {
         return this.count;
      }

      public double getChance() {
         return this.chance;
      }
   }

   public static final class FluidOutput {
      private final String fluidName;
      private final int amount;

      public FluidOutput(String fluidName, int amount) {
         this.fluidName = DistillationRecipeSpec.requireFluidName(fluidName, "fluid output");
         if (amount < 1) {
            throw new IllegalArgumentException("fluid output amount");
         } else {
            this.amount = amount;
         }
      }

      public String getFluidName() {
         return this.fluidName;
      }

      public int getAmount() {
         return this.amount;
      }
   }
}
