package flaxbeard.immersivepetroleum.common.machine.derrick;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirState;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirType;
import flaxbeard.immersivepetroleum.common.fluids.ReservoirFluidBinding;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRecord;

public final class DerrickPressureTapAdapter implements DerrickPressureEngine.PressureTap {
   private final ReservoirRecord record;
   private final ReservoirType type;
   private final double strength;

   public DerrickPressureTapAdapter(ReservoirRecord record, ReservoirType type, double strength) {
      if (record == null || type == null || !record.getTypeId().equals(type.getId())) {
         throw new IllegalArgumentException("record/type");
      } else if (!Double.isNaN(strength) && !Double.isInfinite(strength) && !(strength < 0.0) && !(strength > 1.0)) {
         this.record = record;
         this.type = type;
         this.strength = strength;
      } else {
         throw new IllegalArgumentException("strength");
      }
   }

   @Override
   public boolean isInfinite() {
      return this.record.isInfinite();
   }

   @Override
   public String getFluidName() {
      ReservoirFluidBinding.Result binding = ReservoirFluidBinding.resolve(this.type);
      if (!binding.isSuccess()) {
         throw new IllegalStateException("reservoir fluid binding " + binding.getStatus() + ": " + binding.getReason());
      } else {
         return binding.getEffectiveFluid().getName();
      }
   }

   @Override
   public int extractWithPressure() {
      return !this.record.isInfinite() && this.record.getPressure(this.strength) > 0.0 && this.record.getAmount() > 0L
         ? (int)this.record.extract(this.record.getPressureLimitedFlow(this.strength), ReservoirState.Action.EXECUTE)
         : 0;
   }
}
