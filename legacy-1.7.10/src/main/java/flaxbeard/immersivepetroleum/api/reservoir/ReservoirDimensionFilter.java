package flaxbeard.immersivepetroleum.api.reservoir;

import java.util.Arrays;

public final class ReservoirDimensionFilter {
   private static final ReservoirDimensionFilter ALLOW_ALL = new ReservoirDimensionFilter(ReservoirDimensionFilter.Mode.WHITELIST);
   private final ReservoirDimensionFilter.Mode mode;
   private final int[] dimensionIds;

   public ReservoirDimensionFilter(ReservoirDimensionFilter.Mode mode, int... dimensionIds) {
      if (mode == null) {
         throw new IllegalArgumentException("mode");
      } else {
         this.mode = mode;
         this.dimensionIds = normalize(dimensionIds);
      }
   }

   public static ReservoirDimensionFilter allowAll() {
      return ALLOW_ALL;
   }

   public ReservoirDimensionFilter.Mode getMode() {
      return this.mode;
   }

   public int[] getDimensionIds() {
      return (int[])this.dimensionIds.clone();
   }

   public boolean isValid(int dimensionId) {
      if (this.dimensionIds.length == 0) {
         return true;
      } else {
         boolean matched = Arrays.binarySearch(this.dimensionIds, dimensionId) >= 0;
         return this.mode == ReservoirDimensionFilter.Mode.BLACKLIST ? !matched : matched;
      }
   }

   private static int[] normalize(int[] input) {
      if (input != null && input.length != 0) {
         int[] sorted = (int[])input.clone();
         Arrays.sort(sorted);
         int unique = 1;

         for (int i = 1; i < sorted.length; i++) {
            if (sorted[i] != sorted[unique - 1]) {
               sorted[unique++] = sorted[i];
            }
         }

         return unique == sorted.length ? sorted : Arrays.copyOf(sorted, unique);
      } else {
         return new int[0];
      }
   }

   public static enum Mode {
      WHITELIST,
      BLACKLIST;
   }
}
