package flaxbeard.immersivepetroleum.common.reservoir;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirState;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirType;

public final class ReservoirRecord {
   private final int algorithmVersion;
   private final int anchorX;
   private final int anchorZ;
   private String typeId;
   private final ReservoirState state;
   private ReservoirRecord.DirtyCallback dirtyCallback;

   public ReservoirRecord(int algorithmVersion, int anchorX, int anchorZ, String typeId, ReservoirState state) {
      if (algorithmVersion < 1) {
         throw new IllegalArgumentException("algorithmVersion");
      } else if (state == null) {
         throw new IllegalArgumentException("state");
      } else {
         this.algorithmVersion = algorithmVersion;
         this.anchorX = anchorX;
         this.anchorZ = anchorZ;
         this.typeId = normalizeTypeId(typeId);
         this.state = state;
      }
   }

   public int getAlgorithmVersion() {
      return this.algorithmVersion;
   }

   public int getAnchorX() {
      return this.anchorX;
   }

   public int getAnchorZ() {
      return this.anchorZ;
   }

   public String getTypeId() {
      return this.typeId;
   }

   public long getCapacity() {
      return this.state.getCapacity();
   }

   public long getAmount() {
      return this.state.getAmount();
   }

   public long getLastEqualizationTick() {
      return this.state.getLastEqualizationTick();
   }

   public boolean isInfinite() {
      return this.state.isInfinite();
   }

   public int getInfiniteFlowRate() {
      return this.state.getInfiniteFlowRate();
   }

   public double getPressure(double fieldStrength) {
      return this.state.getPressure(fieldStrength);
   }

   public int getPressureLimitedFlow(double fieldStrength) {
      return this.state.getPressureLimitedFlow(fieldStrength);
   }

   public long extract(long requested, ReservoirState.Action action) {
      long before = this.state.getAmount();
      long extracted = this.state.extract(requested, action);
      if (action == ReservoirState.Action.EXECUTE && this.state.getAmount() != before) {
         this.markDirty();
      }

      return extracted;
   }

   void restoreReserved(int amount) {
      if (amount < 0) {
         throw new IllegalArgumentException("amount");
      } else if (amount != 0) {
         if (this.state.isInfinite()) {
            throw new IllegalStateException("cannot restore finite reservation to infinite reservoir");
         } else {
            long current = this.state.getAmount();
            long capacity = this.state.getCapacity();
            if (amount > capacity - current) {
               throw new IllegalStateException("reservation restore would exceed reservoir capacity");
            } else {
               this.state.setAmount(current + amount);
               this.markDirty();
            }
         }
      }
   }

   public long equalize(long gameTick, long equilibrium, long residualPerTick) {
      long added = this.state.equalize(gameTick, equilibrium, residualPerTick);
      if (added > 0L) {
         this.markDirty();
      }

      return added;
   }

   public void setInfinite(boolean infinite) {
      if (this.state.isInfinite() != infinite) {
         this.state.setInfinite(infinite);
         this.markDirty();
      }
   }

   public void setInfiniteFlowRate(int infiniteFlowRate) {
      int before = this.state.getInfiniteFlowRate();
      this.state.setInfiniteFlowRate(infiniteFlowRate);
      if (this.state.getInfiniteFlowRate() != before) {
         this.markDirty();
      }
   }

   public void setTypeId(String typeId) {
      String normalized = normalizeTypeId(typeId);
      if (!normalized.equals(this.typeId)) {
         this.typeId = normalized;
         this.markDirty();
      }
   }

   public void setCapacity(long capacity) {
      if (this.state.getCapacity() != capacity) {
         this.state.setCapacity(capacity);
         this.markDirty();
      }
   }

   public void setAmount(long amount) {
      if (this.state.getAmount() != amount) {
         this.state.setAmount(amount);
         this.markDirty();
      }
   }

   public ReservoirState copyState() {
      return new ReservoirState(
         this.state.getCapacity(), this.state.getAmount(), this.state.getLastEqualizationTick(), this.state.isInfinite(), this.state.getInfiniteFlowRate()
      );
   }

   public void attachDirtyCallback(ReservoirRecord.DirtyCallback dirtyCallback) {
      this.dirtyCallback = dirtyCallback;
   }

   private void markDirty() {
      if (this.dirtyCallback != null) {
         this.dirtyCallback.markDirty();
      }
   }

   private static String normalizeTypeId(String typeId) {
      return ReservoirType.canonicalId(typeId, "typeId");
   }

   public interface DirtyCallback {
      void markDirty();
   }
}
