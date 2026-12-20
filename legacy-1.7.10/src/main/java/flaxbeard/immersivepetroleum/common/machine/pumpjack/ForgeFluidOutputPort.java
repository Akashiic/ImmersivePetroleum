package flaxbeard.immersivepetroleum.common.machine.pumpjack;

import flaxbeard.immersivepetroleum.common.fluids.ReservoirFluidBinding;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidHandler;

public final class ForgeFluidOutputPort implements PumpjackTransactionEngine.OutputPort {
   private final IFluidHandler handler;
   private final ForgeDirection side;

   public ForgeFluidOutputPort(IFluidHandler handler, ForgeDirection side) {
      if (handler == null) {
         throw new IllegalArgumentException("handler");
      } else if (side == null) {
         throw new IllegalArgumentException("side");
      } else {
         this.handler = handler;
         this.side = side;
      }
   }

   public IFluidHandler getHandler() {
      return this.handler;
   }

   public ForgeDirection getSide() {
      return this.side;
   }

   @Override
   public int fill(String fluidId, int amount, boolean simulate) {
      if (amount < 0) {
         throw new IllegalArgumentException("amount");
      } else if (amount == 0) {
         return 0;
      } else {
         ReservoirFluidBinding.Result binding = ReservoirFluidBinding.resolve(fluidId);
         if (!binding.isSuccess()) {
            throw new IllegalStateException("Cannot bind output fluid " + fluidId + ": " + binding.getStatus() + " " + binding.getReason());
         } else {
            FluidStack stack = binding.createStack(amount);
            return this.handler.fill(this.side, stack, !simulate);
         }
      }
   }
}
