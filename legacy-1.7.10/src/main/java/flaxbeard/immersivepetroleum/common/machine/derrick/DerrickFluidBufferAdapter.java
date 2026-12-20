package flaxbeard.immersivepetroleum.common.machine.derrick;

public final class DerrickFluidBufferAdapter implements DerrickDrillingEngine.FluidBuffer {
   private final DerrickFluidState tank;

   public DerrickFluidBufferAdapter(DerrickFluidState tank) {
      if (tank == null) {
         throw new IllegalArgumentException("tank");
      } else {
         this.tank = tank;
      }
   }

   @Override
   public String getFluidName() {
      return this.tank.getFluidName();
   }

   @Override
   public int getAmount() {
      return this.tank.getAmount();
   }

   @Override
   public int drain(String name, int amount, boolean simulate) {
      return this.tank.drain(name, amount, simulate);
   }

   @Override
   public void restore(String name, int amount) {
      if (amount >= 0 && amount <= this.tank.getCapacity() - this.tank.getAmount() && (this.tank.getAmount() <= 0 || name.equals(this.tank.getFluidName()))) {
         this.tank.restorePersisted(name, this.tank.getAmount() + amount);
      } else {
         throw new IllegalStateException("invalid fluid rollback");
      }
   }

   @Override
   public int discardAll(String name) {
      if (!"concrete".equals(name)) {
         throw new IllegalArgumentException("name");
      } else {
         return this.tank.voidConcrete();
      }
   }
}
