package flaxbeard.immersivepetroleum.api.reservoir;

public final class ReservoirMath {
   public static final long MAX_AMOUNT = 4294967295L;
   public static final int MIN_MB_PER_TICK = 15;
   public static final int MAX_MB_PER_TICK = 2500;

   private ReservoirMath() {
   }

   public static long clampCapacity(long capacity) {
      return clamp(capacity, 0L, 4294967295L);
   }

   public static long clampAmount(long amount, long capacity) {
      return clamp(amount, 0L, clampCapacity(capacity));
   }

   public static double clampUnit(double value) {
      return Double.isNaN(value) ? 0.0 : Math.max(0.0, Math.min(1.0, value));
   }

   public static long clamp(long value, long min, long max) {
      return Math.min(Math.max(value, min), max);
   }

   public static double pressure(long amount, long capacity, double fieldStrength) {
      long safeCapacity = clampCapacity(capacity);
      long safeAmount = clampAmount(amount, safeCapacity);
      if (safeCapacity == 0L) {
         return 0.0;
      } else {
         double half = safeCapacity * 0.5;
         if (safeAmount <= half) {
            return 0.0;
         } else {
            double fillPressure = (safeAmount - half) / half;
            return clampUnit(fillPressure * clampUnit(fieldStrength));
         }
      }
   }

   public static int flowFromPressure(double pressure) {
      double p = clampUnit(pressure);
      return 15 + (int)Math.floor(2485.0 * p);
   }
}
