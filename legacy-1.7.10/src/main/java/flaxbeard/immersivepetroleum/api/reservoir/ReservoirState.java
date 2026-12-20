package flaxbeard.immersivepetroleum.api.reservoir;

public final class ReservoirState {
   private long capacity;
   private long amount;
   private long lastEqualizationTick = Long.MIN_VALUE;
   private boolean infinite;
   private int infiniteFlowRate = 15;

   public ReservoirState(long capacity, long amount) {
      this(capacity, amount, Long.MIN_VALUE, false, 15);
   }

   public ReservoirState(long capacity, long amount, long lastEqualizationTick, boolean infinite, int infiniteFlowRate) {
      this.setCapacity(capacity);
      this.setAmount(amount);
      this.lastEqualizationTick = lastEqualizationTick;
      this.infinite = infinite;
      this.setInfiniteFlowRate(infiniteFlowRate);
   }

   public long getCapacity() {
      return this.capacity;
   }

   public long getAmount() {
      return this.amount;
   }

   public long getLastEqualizationTick() {
      return this.lastEqualizationTick;
   }

   public boolean isInfinite() {
      return this.infinite;
   }

   public int getInfiniteFlowRate() {
      return this.infiniteFlowRate;
   }

   public boolean isEmpty() {
      return !this.infinite && this.amount <= 0L;
   }

   public void setCapacity(long capacity) {
      this.capacity = ReservoirMath.clampCapacity(capacity);
      this.amount = ReservoirMath.clampAmount(this.amount, this.capacity);
   }

   public void setAmount(long amount) {
      this.amount = ReservoirMath.clampAmount(amount, this.capacity);
   }

   public void setInfinite(boolean infinite) {
      this.infinite = infinite;
   }

   public void setInfiniteFlowRate(int infiniteFlowRate) {
      this.infiniteFlowRate = (int)ReservoirMath.clamp(infiniteFlowRate, 1L, 10000L);
   }

   public long extract(long requested, ReservoirState.Action action) {
      if (action == null) {
         throw new IllegalArgumentException("action");
      } else if (requested <= 0L) {
         return 0L;
      } else if (this.infinite) {
         return Math.min(requested, (long)this.infiniteFlowRate);
      } else {
         long extracted = Math.min(requested, this.amount);
         if (action == ReservoirState.Action.EXECUTE) {
            this.amount -= extracted;
         }

         return extracted;
      }
   }

   public double getPressure(double fieldStrength) {
      return this.infinite ? 0.0 : ReservoirMath.pressure(this.amount, this.capacity, fieldStrength);
   }

   public int getPressureLimitedFlow(double fieldStrength) {
      return ReservoirMath.flowFromPressure(this.getPressure(fieldStrength));
   }

   public long equalize(long gameTick, long equilibrium, long residualPerTick) {
      if (!this.infinite && residualPerTick > 0L && gameTick != this.lastEqualizationTick) {
         long safeEquilibrium = ReservoirMath.clampAmount(equilibrium, this.capacity);
         if (this.amount > safeEquilibrium) {
            return 0L;
         } else {
            this.lastEqualizationTick = gameTick;
            long before = this.amount;
            long residual = Math.max(0L, residualPerTick);
            this.amount = Math.min(this.capacity, this.amount + Math.min(residual, this.capacity - this.amount));
            return this.amount - before;
         }
      } else {
         return 0L;
      }
   }

   public static enum Action {
      SIMULATE,
      EXECUTE;
   }
}
