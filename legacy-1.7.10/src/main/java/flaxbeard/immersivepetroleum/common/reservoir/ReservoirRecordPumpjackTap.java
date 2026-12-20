package flaxbeard.immersivepetroleum.common.reservoir;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirState;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirType;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackTransactionEngine;

public final class ReservoirRecordPumpjackTap implements PumpjackTransactionEngine.SourceTap {
   private final ReservoirRecord record;
   private final ReservoirType type;
   private final double fieldStrength;

   public ReservoirRecordPumpjackTap(ReservoirRecord record, ReservoirType type, double fieldStrength) {
      if (record == null) {
         throw new IllegalArgumentException("record");
      } else if (type == null) {
         throw new IllegalArgumentException("type");
      } else if (!record.getTypeId().equals(type.getId())) {
         throw new IllegalArgumentException("record/type mismatch");
      } else if (!Double.isNaN(fieldStrength) && !Double.isInfinite(fieldStrength) && !(fieldStrength < 0.0)) {
         this.record = record;
         this.type = type;
         this.fieldStrength = Math.min(1.0, fieldStrength);
      } else {
         throw new IllegalArgumentException("fieldStrength");
      }
   }

   public ReservoirRecord getRecord() {
      return this.record;
   }

   public ReservoirType getType() {
      return this.type;
   }

   @Override
   public String getFluidId() {
      return this.type.getFluidId();
   }

   @Override
   public boolean isInfinite() {
      return this.record.isInfinite();
   }

   @Override
   public double getPressure() {
      return this.record.getPressure(this.fieldStrength);
   }

   @Override
   public int getInfiniteFlowRate() {
      return this.record.getInfiniteFlowRate();
   }

   @Override
   public int extract(int amount, boolean simulate) {
      long extracted = this.record.extract(amount, simulate ? ReservoirState.Action.SIMULATE : ReservoirState.Action.EXECUTE);
      if (extracted >= 0L && extracted <= 2147483647L) {
         return (int)extracted;
      } else {
         throw new IllegalStateException("reservoir extract outside int range: " + extracted);
      }
   }

   @Override
   public void restore(int amount) {
      this.record.restoreReserved(amount);
   }
}
