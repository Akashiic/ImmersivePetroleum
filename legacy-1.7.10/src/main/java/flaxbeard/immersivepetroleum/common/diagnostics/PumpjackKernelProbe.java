package flaxbeard.immersivepetroleum.common.diagnostics;

import cofh.api.energy.EnergyStorage;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirState;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirType;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.CoFHEnergyAccount;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.ForgeFluidOutputPort;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackTransactionEngine;
import flaxbeard.immersivepetroleum.common.reservoir.DefaultReservoirTypes;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRecord;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRecordPumpjackTap;
import java.util.Collections;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;

public final class PumpjackKernelProbe {
   public static final String PROPERTY = "immersivepetroleum.pumpjackKernelProbe";

   private PumpjackKernelProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.pumpjackKernelProbe", "").trim();
      if (!mode.isEmpty()) {
         if (!"verify".equals(mode)) {
            throw new IllegalArgumentException("Unknown Pumpjack probe mode: " + mode);
         } else if (server == null) {
            throw new IllegalStateException("Pumpjack probe requires server");
         } else {
            ReservoirType oil = DefaultReservoirTypes.createRegistry().get("immersivepetroleum:oil");
            if (oil == null) {
               throw new IllegalStateException("Default oil reservoir type missing");
            } else {
               verifyFiniteSplit(oil);
               verifyUnderfillRollback(oil);
               verifyOutputChangeRollback(oil);
               verifyPressureBlock(oil);
               verifyInfiniteRetries(oil);
               ImmersivePetroleum.logger.info("PUMPJACK_KERNEL_PROBE_PASS finite=15 underfill=4 energyRollback=restored pressure=blocked infinite=2500");
               server.initiateShutdown();
            }
         }
      }
   }

   private static void verifyFiniteSplit(ReservoirType oil) {
      ReservoirRecord record = record(oil, 1000L, 1000L);
      EnergyStorage storage = energy(4096);
      PumpjackKernelProbe.ProbeHandler east = new PumpjackKernelProbe.ProbeHandler(7, Integer.MAX_VALUE, Integer.MAX_VALUE);
      PumpjackKernelProbe.ProbeHandler west = new PumpjackKernelProbe.ProbeHandler(1000, Integer.MAX_VALUE, Integer.MAX_VALUE);
      PumpjackTransactionEngine.Result result = run(oil, record, storage, east, west);
      require(result.getStatus() == PumpjackTransactionEngine.Status.ACTIVE, "finite split status");
      require(result.getFiniteTransferred() == 15, "finite split amount");
      require(record.getAmount() == 985L, "finite source delta");
      require(east.stored == 7 && west.stored == 8, "finite east/west split");
      require(storage.getEnergyStored() == 3072, "finite energy cost");
   }

   private static void verifyUnderfillRollback(ReservoirType oil) {
      ReservoirRecord record = record(oil, 1000L, 1000L);
      EnergyStorage storage = energy(4096);
      PumpjackKernelProbe.ProbeHandler east = new PumpjackKernelProbe.ProbeHandler(1000, 15, 4);
      PumpjackKernelProbe.ProbeHandler west = new PumpjackKernelProbe.ProbeHandler(0, 0, 0);
      PumpjackTransactionEngine.Result result = run(oil, record, storage, east, west);
      require(result.getStatus() == PumpjackTransactionEngine.Status.ACTIVE, "underfill status");
      require(result.getFiniteTransferred() == 4, "underfill transfer");
      require(record.getAmount() == 996L, "underfill rollback conservation");
      require(east.stored == 4, "underfill sink amount");
      require(storage.getEnergyStored() == 3072, "underfill energy cost");
   }

   private static void verifyOutputChangeRollback(ReservoirType oil) {
      ReservoirRecord record = record(oil, 1000L, 1000L);
      EnergyStorage storage = energy(4096);
      PumpjackKernelProbe.ProbeHandler east = new PumpjackKernelProbe.ProbeHandler(1000, 15, 15).vanishAfterFirstSimulation();
      PumpjackTransactionEngine.Result result = run(oil, record, storage, east, null);
      require(result.getStatus() == PumpjackTransactionEngine.Status.NO_TRANSFER_AFTER_COMMIT, "vanishing output status");
      require(result.getEnergyConsumed() == 0, "vanishing output energy result");
      require(storage.getEnergyStored() == 4096, "vanishing output energy rollback");
      require(record.getAmount() == 1000L, "vanishing output source rollback");
      require(east.stored == 0, "vanishing output sink mutation");
   }

   private static void verifyPressureBlock(ReservoirType oil) {
      ReservoirRecord record = record(oil, 1000L, 750L);
      EnergyStorage storage = energy(4096);
      PumpjackKernelProbe.ProbeHandler east = new PumpjackKernelProbe.ProbeHandler(1000, Integer.MAX_VALUE, Integer.MAX_VALUE);
      ReservoirRecordPumpjackTap tap = new ReservoirRecordPumpjackTap(record, oil, 1.0);
      PumpjackTransactionEngine.Result result = PumpjackTransactionEngine.runTick(
         true,
         PumpjackTransactionEngine.MODERN_DEFAULTS,
         new CoFHEnergyAccount(storage),
         Collections.singletonList(tap),
         new ForgeFluidOutputPort(east, ForgeDirection.WEST),
         null
      );
      require(result.getStatus() == PumpjackTransactionEngine.Status.PRESSURIZED, "pressure status");
      require(record.getAmount() == 750L, "pressure source mutation");
      require(east.stored == 0, "pressure output mutation");
      require(storage.getEnergyStored() == 4096, "pressure energy mutation");
   }

   private static void verifyInfiniteRetries(ReservoirType oil) {
      ReservoirRecord record = record(oil, 1000L, 1000L);
      record.setInfinite(true);
      record.setInfiniteFlowRate(2500);
      EnergyStorage storage = energy(4096);
      PumpjackKernelProbe.ProbeHandler east = new PumpjackKernelProbe.ProbeHandler(10000, 1000, 1000);
      PumpjackTransactionEngine.Result result = run(oil, record, storage, east, null);
      require(result.getStatus() == PumpjackTransactionEngine.Status.ACTIVE, "infinite status");
      require(result.getInfiniteTransferred() == 2500, "infinite transfer");
      require(record.getAmount() == 1000L, "infinite source must not deplete");
      require(east.stored == 2500 && east.executeCalls == 3, "infinite retry behavior");
      require(storage.getEnergyStored() == 3072, "infinite energy cost");
   }

   private static PumpjackTransactionEngine.Result run(
      ReservoirType oil, ReservoirRecord record, EnergyStorage storage, PumpjackKernelProbe.ProbeHandler east, PumpjackKernelProbe.ProbeHandler west
   ) {
      ReservoirRecordPumpjackTap tap = new ReservoirRecordPumpjackTap(record, oil, 0.0);
      return PumpjackTransactionEngine.runTick(
         true,
         PumpjackTransactionEngine.MODERN_DEFAULTS,
         new CoFHEnergyAccount(storage),
         Collections.singletonList(tap),
         east == null ? null : new ForgeFluidOutputPort(east, ForgeDirection.WEST),
         west == null ? null : new ForgeFluidOutputPort(west, ForgeDirection.EAST)
      );
   }

   private static ReservoirRecord record(ReservoirType oil, long capacity, long amount) {
      return new ReservoirRecord(1, 0, 0, oil.getId(), new ReservoirState(capacity, amount));
   }

   private static EnergyStorage energy(int amount) {
      EnergyStorage storage = new EnergyStorage(16000, 16000);
      storage.setEnergyStored(amount);
      return storage;
   }

   private static void require(boolean condition, String detail) {
      if (!condition) {
         throw new IllegalStateException("Pumpjack kernel probe failed: " + detail);
      }
   }

   private static final class ProbeHandler implements IFluidHandler {
      private final int capacity;
      private final int simulatePerCall;
      private final int executePerCall;
      private int stored;
      private int executeCalls;
      private int simulationCalls;
      private boolean vanishAfterFirstSimulation;

      ProbeHandler(int capacity, int simulatePerCall, int executePerCall) {
         this.capacity = Math.max(0, capacity);
         this.simulatePerCall = Math.max(0, simulatePerCall);
         this.executePerCall = Math.max(0, executePerCall);
      }

      PumpjackKernelProbe.ProbeHandler vanishAfterFirstSimulation() {
         this.vanishAfterFirstSimulation = true;
         return this;
      }

      public int fill(ForgeDirection from, FluidStack resource, boolean doFill) {
         if (resource != null && resource.amount > 0) {
            Fluid expected = FluidRegistry.getFluid("crudeoil");
            if (expected != null && resource.getFluid() == expected) {
               int room = Math.max(0, this.capacity - this.stored);
               if (!doFill) {
                  this.simulationCalls++;
                  if (this.vanishAfterFirstSimulation && this.simulationCalls > 1) {
                     return 0;
                  }
               }

               int limit = doFill ? this.executePerCall : this.simulatePerCall;
               int accepted = Math.min(resource.amount, Math.min(room, limit));
               if (doFill) {
                  this.stored += accepted;
                  this.executeCalls++;
               }

               return accepted;
            } else {
               throw new IllegalStateException("Probe received non-default crudeoil fluid");
            }
         } else {
            return 0;
         }
      }

      public FluidStack drain(ForgeDirection from, FluidStack resource, boolean doDrain) {
         return null;
      }

      public FluidStack drain(ForgeDirection from, int maxDrain, boolean doDrain) {
         return null;
      }

      public boolean canFill(ForgeDirection from, Fluid fluid) {
         return fluid == FluidRegistry.getFluid("crudeoil");
      }

      public boolean canDrain(ForgeDirection from, Fluid fluid) {
         return false;
      }

      public FluidTankInfo[] getTankInfo(ForgeDirection from) {
         return new FluidTankInfo[0];
      }
   }
}
