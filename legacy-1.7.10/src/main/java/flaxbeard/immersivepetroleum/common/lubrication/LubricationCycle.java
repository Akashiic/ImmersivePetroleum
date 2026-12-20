package flaxbeard.immersivepetroleum.common.lubrication;

public final class LubricationCycle {
   private int phase;

   public LubricationCycle() {
   }

   public LubricationCycle(int phase) {
      if (phase >= 0 && phase <= 3) {
         this.phase = phase;
      } else {
         throw new IllegalArgumentException("lubrication phase");
      }
   }

   public int getPhase() {
      return this.phase;
   }

   public boolean isDue() {
      return this.phase == 0;
   }

   public void advance() {
      this.phase = this.phase + 1 & 3;
   }

   public static int manualCost(int automaticCost) {
      if (automaticCost > 0 && automaticCost <= 21474836) {
         return automaticCost * 100;
      } else {
         throw new IllegalArgumentException("lubrication cost");
      }
   }

   public static boolean canRefresh(int remaining, int offered) {
      return offered > 0 && remaining < offered;
   }
}
