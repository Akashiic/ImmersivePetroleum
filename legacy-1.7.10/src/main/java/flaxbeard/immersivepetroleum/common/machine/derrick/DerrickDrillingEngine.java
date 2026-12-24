package flaxbeard.immersivepetroleum.common.machine.derrick;

import flaxbeard.immersivepetroleum.common.WorldHeight;
import flaxbeard.immersivepetroleum.common.well.WellState;

public final class DerrickDrillingEngine {
   public static final int ENERGY_PER_ACTIVE_TICK = 512;

   private static int energy() {
      return flaxbeard.immersivepetroleum.common.PetroleumConfig.derrickConsumption;
   }
   public static final int MATERIAL_PER_PROGRESS = 125;
   public static final int TIMER_RESET = 10;
   public static final String CONCRETE = "concrete";
   public static final String WATER = "water";

   private DerrickDrillingEngine() {
   }

   public static DerrickDrillingEngine.Result runTick(
      boolean enabled,
      DerrickDrillingEngine.State state,
      WellState well,
      int realPipeLength,
      DerrickDrillingEngine.EnergyAccount energy,
      DerrickDrillingEngine.PipeInventory pipes,
      DerrickDrillingEngine.FluidBuffer fluid,
      DerrickDrillingEngine.PhysicalWorld world
   ) {
      if (state == null) {
         throw new IllegalArgumentException("state");
      } else if (well == null) {
         throw new IllegalArgumentException("well");
      } else if (energy == null) {
         throw new IllegalArgumentException("energy");
      } else if (pipes == null) {
         throw new IllegalArgumentException("pipes");
      } else if (fluid == null) {
         throw new IllegalArgumentException("fluid");
      } else if (world == null) {
         throw new IllegalArgumentException("world");
      } else if (realPipeLength < 0 || realPipeLength > WorldHeight.MAX_Y - WorldHeight.MIN_Y) {
         throw new IllegalArgumentException("realPipeLength");
      } else if (!enabled) {
         return clean(DerrickDrillingEngine.Status.DISABLED, false, false, false, 0, 0, 0);
      } else if (well.isDrillingCompleted()) {
         return clean(DerrickDrillingEngine.Status.WELL_COMPLETE, false, false, false, 0, 0, 0);
      } else {
         DerrickDrillingEngine.EnergyProbe preflight = probeEnergy(energy);
         if (preflight.failure != null) {
            return preflight.failure;
         } else if (preflight.amount < energy()) {
            return clean(DerrickDrillingEngine.Status.NO_ENERGY, false, false, false, 0, 0, 0);
         } else {
            DerrickDrillingEngine.PipeLoad pipeLoad = ensurePipeBudget(well, pipes);
            if (pipeLoad.failure != null) {
               return pipeLoad.failure;
            } else if (!pipeLoad.available) {
               return clean(DerrickDrillingEngine.Status.NEED_PIPE, false, false, false, 0, 0, 0);
            } else {
               boolean physicalPhase = well.getPhysicalPipeYs().size() < realPipeLength && well.getWellPipeLength() < realPipeLength;
               return physicalPhase
                  ? tickPhysical(state, well, realPipeLength, energy, fluid, world, pipeLoad.loaded)
                  : tickVirtual(state, well, realPipeLength, energy, fluid, world, pipeLoad.loaded);
            }
         }
      }
   }

   private static DerrickDrillingEngine.Result tickPhysical(
      DerrickDrillingEngine.State state,
      WellState well,
      int realPipeLength,
      DerrickDrillingEngine.EnergyAccount energy,
      DerrickDrillingEngine.FluidBuffer fluid,
      DerrickDrillingEngine.PhysicalWorld world,
      boolean pipeLoaded
   ) {
      DerrickDrillingEngine.FluidProbe material = probeFluid(fluid, "concrete");
      if (material.failure != null) {
         return material.failureWithPipe(pipeLoaded);
      } else if (material.amount < 125) {
         return clean(DerrickDrillingEngine.Status.NEED_CONCRETE, pipeLoaded, false, false, 0, 0, 0);
      } else {
         DerrickDrillingEngine.EnergyCommit commit = commitEnergy(energy);
         if (commit.failure != null) {
            return commit.failureWithPipe(pipeLoaded);
         } else {
            int timerBeforeAdvance = state.getTimer();
            boolean progressTick = state.advanceTimer();
            if (!progressTick) {
               return clean(DerrickDrillingEngine.Status.PHYSICAL_DRILLING, pipeLoaded, true, false, energy(), 0, 0);
            } else {
               DerrickDrillingEngine.PlacementResult placement;
               try {
                  placement = world.placeNextPhysicalPipe();
               } catch (RuntimeException var15) {
                  return uncertain(
                     DerrickDrillingEngine.Status.WORLD_PROTOCOL_ERROR, pipeLoaded, energy(), "physical placement threw " + var15.getClass().getSimpleName()
                  );
               }

               if (placement == null) {
                  return uncertain(DerrickDrillingEngine.Status.WORLD_PROTOCOL_ERROR, pipeLoaded, energy(), "physical placement returned null");
               } else if (placement.getStatus() == DerrickDrillingEngine.PlacementStatus.BLOCKED) {
                  return clean(DerrickDrillingEngine.Status.PHYSICAL_BLOCKED, pipeLoaded, true, false, energy(), 0, 0);
               } else {
                  int y = placement.getY();
                  if (WorldHeight.isValid(y) && !well.getPhysicalPipeYs().contains(y)) {
                     DerrickDrillingEngine.FluidCommit concrete = commitFluid(fluid, "concrete");
                     if (concrete.failure != null) {
                        return rollbackPlacementAndEnergy(state, timerBeforeAdvance, world, y, energy, pipeLoaded, concrete.detail, concrete.uncertain);
                     } else {
                        try {
                           well.addPhysicalPipeY(y);
                           well.usePipeUnit();
                           if (well.getPhysicalPipeYs().size() >= realPipeLength && well.getWellPipeLength() >= realPipeLength) {
                              well.setPastPhysicalPart(true);
                           }
                        } catch (RuntimeException var16) {
                           return uncertain(
                              DerrickDrillingEngine.Status.WELL_PROTOCOL_ERROR,
                              pipeLoaded,
                              energy(),
                              "Well mutation failed after physical commit: " + var16.getClass().getSimpleName()
                           );
                        }

                        return clean(DerrickDrillingEngine.Status.PHYSICAL_PROGRESS, pipeLoaded, true, true, energy(), 125, 0);
                     }
                  } else {
                     return rollbackPlacementOrUncertain(state, timerBeforeAdvance, world, y, energy, pipeLoaded, "invalid or duplicate physical pipe Y " + y);
                  }
               }
            }
         }
      }
   }

   private static DerrickDrillingEngine.Result tickVirtual(
      DerrickDrillingEngine.State state,
      WellState well,
      int realPipeLength,
      DerrickDrillingEngine.EnergyAccount energy,
      DerrickDrillingEngine.FluidBuffer fluid,
      DerrickDrillingEngine.PhysicalWorld world,
      boolean pipeLoaded
   ) {
      DerrickDrillingEngine.FluidSnapshot snapshot = queryFluid(fluid);
      if (snapshot.failure != null) {
         return withPipe(snapshot.failure, pipeLoaded);
      } else {
         String currentFluid = snapshot.name;
         int currentAmount = snapshot.amount;
         if (currentAmount > 0 && "concrete".equals(currentFluid)) {
            int discarded;
            try {
               discarded = fluid.discardAll("concrete");
            } catch (RuntimeException var16) {
               return uncertain(DerrickDrillingEngine.Status.FLUID_PROTOCOL_ERROR, pipeLoaded, 0, "concrete purge threw " + var16.getClass().getSimpleName());
            }

            return discarded >= 0 && discarded <= currentAmount && discarded == currentAmount
               ? clean(DerrickDrillingEngine.Status.CONCRETE_PURGED, pipeLoaded, false, false, 0, 0, discarded)
               : uncertain(DerrickDrillingEngine.Status.FLUID_PROTOCOL_ERROR, pipeLoaded, 0, "concrete purge returned " + discarded + " for " + currentAmount);
         } else {
            DerrickDrillingEngine.FluidProbe material = probeFluid(fluid, "water");
            if (material.failure != null) {
               return material.failureWithPipe(pipeLoaded);
            } else if (material.amount < 125) {
               return clean(DerrickDrillingEngine.Status.NEED_WATER, pipeLoaded, false, false, 0, 0, 0);
            } else {
               DerrickDrillingEngine.EnergyCommit commit = commitEnergy(energy);
               if (commit.failure != null) {
                  return commit.failureWithPipe(pipeLoaded);
               } else {
                  int timerBeforeAdvance = state.getTimer();
                  boolean progressTick = state.advanceTimer();
                  if (!progressTick) {
                     return clean(DerrickDrillingEngine.Status.VIRTUAL_DRILLING, pipeLoaded, true, false, energy(), 0, 0);
                  } else {
                     try {
                        world.repairPhysicalPipes(well.getWellPipeLength(), realPipeLength);
                     } catch (RuntimeException var18) {
                        return uncertain(
                           DerrickDrillingEngine.Status.WORLD_PROTOCOL_ERROR, pipeLoaded, energy(), "physical repair threw " + var18.getClass().getSimpleName()
                        );
                     }

                     DerrickDrillingEngine.FluidCommit water = commitFluid(fluid, "water");
                     if (water.failure != null) {
                        return uncertain(
                           DerrickDrillingEngine.Status.FLUID_PROTOCOL_ERROR, pipeLoaded, energy(), "water commit failed after physical repair: " + water.detail
                        );
                     } else {
                        try {
                           well.usePipeUnit();
                        } catch (RuntimeException var17) {
                           return uncertain(
                              DerrickDrillingEngine.Status.WELL_PROTOCOL_ERROR,
                              pipeLoaded,
                              energy(),
                              "Well mutation failed after virtual commit: " + var17.getClass().getSimpleName()
                           );
                        }

                        return clean(DerrickDrillingEngine.Status.VIRTUAL_PROGRESS, pipeLoaded, true, true, energy(), 125, 0);
                     }
                  }
               }
            }
         }
      }
   }

   private static DerrickDrillingEngine.PipeLoad ensurePipeBudget(WellState well, DerrickDrillingEngine.PipeInventory pipes) {
      if (well.getPipeUnits() > 0) {
         return DerrickDrillingEngine.PipeLoad.available(false);
      } else {
         int count;
         try {
            count = pipes.getCount();
         } catch (RuntimeException var9) {
            return DerrickDrillingEngine.PipeLoad.failure(
               uncertain(DerrickDrillingEngine.Status.PIPE_PROTOCOL_ERROR, false, 0, "pipe inventory query threw " + var9.getClass().getSimpleName())
            );
         }

         if (count < 0) {
            return DerrickDrillingEngine.PipeLoad.failure(
               uncertain(DerrickDrillingEngine.Status.PIPE_PROTOCOL_ERROR, false, 0, "pipe inventory returned negative count " + count)
            );
         } else if (count == 0) {
            return DerrickDrillingEngine.PipeLoad.unavailable();
         } else {
            boolean consumed;
            try {
               consumed = pipes.consumeOne();
            } catch (RuntimeException var8) {
               return DerrickDrillingEngine.PipeLoad.failure(
                  uncertain(DerrickDrillingEngine.Status.PIPE_PROTOCOL_ERROR, false, 0, "pipe consume threw " + var8.getClass().getSimpleName())
               );
            }

            if (!consumed) {
               return DerrickDrillingEngine.PipeLoad.failure(clean(DerrickDrillingEngine.Status.PIPE_PROTOCOL_ERROR, false, false, false, 0, 0, 0));
            } else {
               try {
                  well.loadPipeItem();
               } catch (RuntimeException var7) {
                  try {
                     pipes.restoreOne();
                  } catch (RuntimeException var6) {
                     return DerrickDrillingEngine.PipeLoad.failure(
                        uncertain(
                           DerrickDrillingEngine.Status.PIPE_PROTOCOL_ERROR,
                           false,
                           0,
                           "Well rejected loaded pipe and inventory rollback failed: " + var6.getClass().getSimpleName()
                        )
                     );
                  }

                  return DerrickDrillingEngine.PipeLoad.failure(clean(DerrickDrillingEngine.Status.WELL_PROTOCOL_ERROR, false, false, false, 0, 0, 0));
               }

               return DerrickDrillingEngine.PipeLoad.available(true);
            }
         }
      }
   }

   private static DerrickDrillingEngine.EnergyProbe probeEnergy(DerrickDrillingEngine.EnergyAccount energy) {
      int amount;
      try {
         amount = energy.extract(energy(), true);
      } catch (RuntimeException var3) {
         return DerrickDrillingEngine.EnergyProbe.failure(
            uncertain(DerrickDrillingEngine.Status.ENERGY_PROTOCOL_ERROR, false, 0, "energy simulate threw " + var3.getClass().getSimpleName())
         );
      }

      return amount >= 0 && amount <= energy()
         ? DerrickDrillingEngine.EnergyProbe.success(amount)
         : DerrickDrillingEngine.EnergyProbe.failure(
            uncertain(DerrickDrillingEngine.Status.ENERGY_PROTOCOL_ERROR, false, 0, "energy simulate returned impossible amount " + amount)
         );
   }

   private static DerrickDrillingEngine.EnergyCommit commitEnergy(DerrickDrillingEngine.EnergyAccount energy) {
      int amount;
      try {
         amount = energy.extract(energy(), false);
      } catch (RuntimeException var3) {
         return DerrickDrillingEngine.EnergyCommit.failure(
            uncertain(DerrickDrillingEngine.Status.ENERGY_PROTOCOL_ERROR, false, 0, "energy execute threw " + var3.getClass().getSimpleName())
         );
      }

      if (amount < 0 || amount > energy()) {
         return DerrickDrillingEngine.EnergyCommit.failure(
            uncertain(DerrickDrillingEngine.Status.ENERGY_PROTOCOL_ERROR, false, amount > 0 ? amount : 0, "energy execute returned impossible amount " + amount)
         );
      } else if (amount == energy()) {
         return DerrickDrillingEngine.EnergyCommit.success();
      } else {
         return !restoreEnergy(energy, amount)
            ? DerrickDrillingEngine.EnergyCommit.failure(
               uncertain(DerrickDrillingEngine.Status.ENERGY_RESTORE_FAILED, false, amount, "partial energy commit rollback failed")
            )
            : DerrickDrillingEngine.EnergyCommit.failure(clean(DerrickDrillingEngine.Status.ENERGY_COMMIT_FAILED, false, false, false, 0, 0, 0));
      }
   }

   private static boolean restoreEnergy(DerrickDrillingEngine.EnergyAccount energy, int amount) {
      if (amount <= 0) {
         return true;
      } else {
         try {
            energy.restore(amount);
            return true;
         } catch (RuntimeException var3) {
            return false;
         }
      }
   }

   private static DerrickDrillingEngine.FluidProbe probeFluid(DerrickDrillingEngine.FluidBuffer fluid, String name) {
      int amount;
      try {
         amount = fluid.drain(name, 125, true);
      } catch (RuntimeException var4) {
         return DerrickDrillingEngine.FluidProbe.failure(
            uncertain(DerrickDrillingEngine.Status.FLUID_PROTOCOL_ERROR, false, 0, "fluid simulate threw " + var4.getClass().getSimpleName())
         );
      }

      return amount >= 0 && amount <= 125
         ? DerrickDrillingEngine.FluidProbe.success(amount)
         : DerrickDrillingEngine.FluidProbe.failure(
            uncertain(DerrickDrillingEngine.Status.FLUID_PROTOCOL_ERROR, false, 0, "fluid simulate returned impossible amount " + amount)
         );
   }

   private static DerrickDrillingEngine.FluidCommit commitFluid(DerrickDrillingEngine.FluidBuffer fluid, String name) {
      int amount;
      try {
         amount = fluid.drain(name, 125, false);
      } catch (RuntimeException var5) {
         return DerrickDrillingEngine.FluidCommit.failure(true, "fluid execute threw " + var5.getClass().getSimpleName());
      }

      if (amount < 0 || amount > 125) {
         return DerrickDrillingEngine.FluidCommit.failure(true, "fluid execute returned impossible amount " + amount);
      } else if (amount == 125) {
         return DerrickDrillingEngine.FluidCommit.success();
      } else {
         if (amount > 0) {
            try {
               fluid.restore(name, amount);
            } catch (RuntimeException var4) {
               return DerrickDrillingEngine.FluidCommit.failure(true, "partial fluid rollback failed");
            }
         }

         return DerrickDrillingEngine.FluidCommit.failure(false, "fluid changed after simulate");
      }
   }

   private static DerrickDrillingEngine.FluidSnapshot queryFluid(DerrickDrillingEngine.FluidBuffer fluid) {
      String name;
      int amount;
      try {
         name = fluid.getFluidName();
         amount = fluid.getAmount();
      } catch (RuntimeException var4) {
         return DerrickDrillingEngine.FluidSnapshot.failure(
            uncertain(DerrickDrillingEngine.Status.FLUID_PROTOCOL_ERROR, false, 0, "fluid query threw " + var4.getClass().getSimpleName())
         );
      }

      if (amount < 0) {
         return DerrickDrillingEngine.FluidSnapshot.failure(
            uncertain(DerrickDrillingEngine.Status.FLUID_PROTOCOL_ERROR, false, 0, "fluid query returned negative amount " + amount)
         );
      } else {
         return amount <= 0 || name != null && !name.isEmpty()
            ? DerrickDrillingEngine.FluidSnapshot.success(name, amount)
            : DerrickDrillingEngine.FluidSnapshot.failure(
               uncertain(DerrickDrillingEngine.Status.FLUID_PROTOCOL_ERROR, false, 0, "non-empty fluid buffer has no fluid name")
            );
      }
   }

   private static DerrickDrillingEngine.Result rollbackPlacementOrUncertain(
      DerrickDrillingEngine.State state,
      int timerBeforeAdvance,
      DerrickDrillingEngine.PhysicalWorld world,
      int y,
      DerrickDrillingEngine.EnergyAccount energy,
      boolean pipeLoaded,
      String detail
   ) {
      try {
         world.rollbackPlacement(y);
      } catch (RuntimeException var8) {
         return uncertain(
            DerrickDrillingEngine.Status.WORLD_PROTOCOL_ERROR, pipeLoaded, energy(), detail + "; placement rollback failed: " + var8.getClass().getSimpleName()
         );
      }

      state.restoreTimer(timerBeforeAdvance);
      return !restoreEnergy(energy, energy())
         ? uncertain(DerrickDrillingEngine.Status.ENERGY_RESTORE_FAILED, pipeLoaded, energy(), detail + "; energy rollback failed")
         : clean(DerrickDrillingEngine.Status.WORLD_PROTOCOL_ERROR, pipeLoaded, false, false, 0, 0, 0);
   }

   private static DerrickDrillingEngine.Result rollbackPlacementAndEnergy(
      DerrickDrillingEngine.State state,
      int timerBeforeAdvance,
      DerrickDrillingEngine.PhysicalWorld world,
      int y,
      DerrickDrillingEngine.EnergyAccount energy,
      boolean pipeLoaded,
      String detail,
      boolean mutationUncertain
   ) {
      try {
         world.rollbackPlacement(y);
      } catch (RuntimeException var9) {
         return uncertain(
            DerrickDrillingEngine.Status.WORLD_PROTOCOL_ERROR, pipeLoaded, energy(), detail + "; placement rollback failed: " + var9.getClass().getSimpleName()
         );
      }

      state.restoreTimer(timerBeforeAdvance);
      if (mutationUncertain) {
         return uncertain(DerrickDrillingEngine.Status.FLUID_PROTOCOL_ERROR, pipeLoaded, energy(), detail);
      } else {
         return !restoreEnergy(energy, energy())
            ? uncertain(DerrickDrillingEngine.Status.ENERGY_RESTORE_FAILED, pipeLoaded, energy(), detail + "; energy rollback failed")
            : clean(DerrickDrillingEngine.Status.FLUID_PROTOCOL_ERROR, pipeLoaded, false, false, 0, 0, 0);
      }
   }

   private static DerrickDrillingEngine.Result clean(
      DerrickDrillingEngine.Status status, boolean pipeLoaded, boolean drilling, boolean progressed, int energy, int material, int discarded
   ) {
      return new DerrickDrillingEngine.Result(status, energy, material, discarded, pipeLoaded, drilling, progressed, false, null);
   }

   private static DerrickDrillingEngine.Result uncertain(DerrickDrillingEngine.Status status, boolean pipeLoaded, int energyConsumed, String detail) {
      return new DerrickDrillingEngine.Result(status, energyConsumed, 0, 0, pipeLoaded, false, false, true, detail);
   }

   private static DerrickDrillingEngine.Result withPipe(DerrickDrillingEngine.Result result, boolean pipeLoaded) {
      return result != null && pipeLoaded && !result.pipeItemConsumed
         ? new DerrickDrillingEngine.Result(
            result.status,
            result.energyConsumed,
            result.materialConsumed,
            result.materialDiscarded,
            true,
            result.drilling,
            result.progressed,
            result.uncertainMutation,
            result.detail
         )
         : result;
   }

   public interface EnergyAccount {
      int extract(int var1, boolean var2);

      void restore(int var1);
   }

   private static final class EnergyCommit {
      private final DerrickDrillingEngine.Result failure;

      private EnergyCommit(DerrickDrillingEngine.Result failure) {
         this.failure = failure;
      }

      static DerrickDrillingEngine.EnergyCommit success() {
         return new DerrickDrillingEngine.EnergyCommit(null);
      }

      static DerrickDrillingEngine.EnergyCommit failure(DerrickDrillingEngine.Result result) {
         return new DerrickDrillingEngine.EnergyCommit(result);
      }

      DerrickDrillingEngine.Result failureWithPipe(boolean pipeLoaded) {
         return DerrickDrillingEngine.withPipe(this.failure, pipeLoaded);
      }
   }

   private static final class EnergyProbe {
      private final int amount;
      private final DerrickDrillingEngine.Result failure;

      private EnergyProbe(int amount, DerrickDrillingEngine.Result failure) {
         this.amount = amount;
         this.failure = failure;
      }

      static DerrickDrillingEngine.EnergyProbe success(int amount) {
         return new DerrickDrillingEngine.EnergyProbe(amount, null);
      }

      static DerrickDrillingEngine.EnergyProbe failure(DerrickDrillingEngine.Result result) {
         return new DerrickDrillingEngine.EnergyProbe(0, result);
      }
   }

   public interface FluidBuffer {
      String getFluidName();

      int getAmount();

      int drain(String var1, int var2, boolean var3);

      void restore(String var1, int var2);

      int discardAll(String var1);
   }

   private static final class FluidCommit {
      private final boolean uncertain;
      private final String detail;
      private final DerrickDrillingEngine.Result failure;

      private FluidCommit(boolean uncertain, String detail, DerrickDrillingEngine.Result failure) {
         this.uncertain = uncertain;
         this.detail = detail;
         this.failure = failure;
      }

      static DerrickDrillingEngine.FluidCommit success() {
         return new DerrickDrillingEngine.FluidCommit(false, null, null);
      }

      static DerrickDrillingEngine.FluidCommit failure(boolean uncertain, String detail) {
         return new DerrickDrillingEngine.FluidCommit(
            uncertain,
            detail,
            uncertain
               ? DerrickDrillingEngine.uncertain(DerrickDrillingEngine.Status.FLUID_PROTOCOL_ERROR, false, 0, detail)
               : DerrickDrillingEngine.clean(DerrickDrillingEngine.Status.FLUID_PROTOCOL_ERROR, false, false, false, 0, 0, 0)
         );
      }
   }

   private static final class FluidProbe {
      private final int amount;
      private final DerrickDrillingEngine.Result failure;

      private FluidProbe(int amount, DerrickDrillingEngine.Result failure) {
         this.amount = amount;
         this.failure = failure;
      }

      static DerrickDrillingEngine.FluidProbe success(int amount) {
         return new DerrickDrillingEngine.FluidProbe(amount, null);
      }

      static DerrickDrillingEngine.FluidProbe failure(DerrickDrillingEngine.Result result) {
         return new DerrickDrillingEngine.FluidProbe(0, result);
      }

      DerrickDrillingEngine.Result failureWithPipe(boolean pipeLoaded) {
         return DerrickDrillingEngine.withPipe(this.failure, pipeLoaded);
      }
   }

   private static final class FluidSnapshot {
      private final String name;
      private final int amount;
      private final DerrickDrillingEngine.Result failure;

      private FluidSnapshot(String name, int amount, DerrickDrillingEngine.Result failure) {
         this.name = name;
         this.amount = amount;
         this.failure = failure;
      }

      static DerrickDrillingEngine.FluidSnapshot success(String name, int amount) {
         return new DerrickDrillingEngine.FluidSnapshot(name, amount, null);
      }

      static DerrickDrillingEngine.FluidSnapshot failure(DerrickDrillingEngine.Result result) {
         return new DerrickDrillingEngine.FluidSnapshot(null, 0, result);
      }
   }

   public interface PhysicalWorld {
      DerrickDrillingEngine.PlacementResult placeNextPhysicalPipe();

      void rollbackPlacement(int var1);

      void repairPhysicalPipes(int var1, int var2);
   }

   public interface PipeInventory {
      int getCount();

      boolean consumeOne();

      void restoreOne();
   }

   private static final class PipeLoad {
      private final boolean available;
      private final boolean loaded;
      private final DerrickDrillingEngine.Result failure;

      private PipeLoad(boolean available, boolean loaded, DerrickDrillingEngine.Result failure) {
         this.available = available;
         this.loaded = loaded;
         this.failure = failure;
      }

      static DerrickDrillingEngine.PipeLoad available(boolean loaded) {
         return new DerrickDrillingEngine.PipeLoad(true, loaded, null);
      }

      static DerrickDrillingEngine.PipeLoad unavailable() {
         return new DerrickDrillingEngine.PipeLoad(false, false, null);
      }

      static DerrickDrillingEngine.PipeLoad failure(DerrickDrillingEngine.Result result) {
         return new DerrickDrillingEngine.PipeLoad(false, false, result);
      }
   }

   public static final class PlacementResult {
      private final DerrickDrillingEngine.PlacementStatus status;
      private final int y;

      private PlacementResult(DerrickDrillingEngine.PlacementStatus status, int y) {
         this.status = status;
         this.y = y;
      }

      public static DerrickDrillingEngine.PlacementResult placed(int y) {
         return new DerrickDrillingEngine.PlacementResult(DerrickDrillingEngine.PlacementStatus.PLACED, y);
      }

      public static DerrickDrillingEngine.PlacementResult blocked() {
         return new DerrickDrillingEngine.PlacementResult(DerrickDrillingEngine.PlacementStatus.BLOCKED, Integer.MIN_VALUE);
      }

      public DerrickDrillingEngine.PlacementStatus getStatus() {
         return this.status;
      }

      public int getY() {
         return this.y;
      }
   }

   public static enum PlacementStatus {
      PLACED,
      BLOCKED;
   }

   public static final class Result {
      private final DerrickDrillingEngine.Status status;
      private final int energyConsumed;
      private final int materialConsumed;
      private final int materialDiscarded;
      private final boolean pipeItemConsumed;
      private final boolean drilling;
      private final boolean progressed;
      private final boolean uncertainMutation;
      private final String detail;

      private Result(
         DerrickDrillingEngine.Status status,
         int energyConsumed,
         int materialConsumed,
         int materialDiscarded,
         boolean pipeItemConsumed,
         boolean drilling,
         boolean progressed,
         boolean uncertainMutation,
         String detail
      ) {
         this.status = status;
         this.energyConsumed = energyConsumed;
         this.materialConsumed = materialConsumed;
         this.materialDiscarded = materialDiscarded;
         this.pipeItemConsumed = pipeItemConsumed;
         this.drilling = drilling;
         this.progressed = progressed;
         this.uncertainMutation = uncertainMutation;
         this.detail = detail;
      }

      public DerrickDrillingEngine.Status getStatus() {
         return this.status;
      }

      public int getEnergyConsumed() {
         return this.energyConsumed;
      }

      public int getMaterialConsumed() {
         return this.materialConsumed;
      }

      public int getMaterialDiscarded() {
         return this.materialDiscarded;
      }

      public boolean didConsumePipeItem() {
         return this.pipeItemConsumed;
      }

      public boolean isDrilling() {
         return this.drilling;
      }

      public boolean didProgress() {
         return this.progressed;
      }

      public boolean hasUncertainMutation() {
         return this.uncertainMutation;
      }

      public String getDetail() {
         return this.detail;
      }
   }

   public static final class State {
      private int timer;

      public int getTimer() {
         return this.timer;
      }

      public void resetTimer() {
         this.timer = 0;
      }

      public void restoreTimer(int timer) {
         if (timer >= 0 && timer <= 10) {
            this.timer = timer;
         } else {
            throw new IllegalArgumentException("timer");
         }
      }

      private boolean advanceTimer() {
         if (this.timer-- <= 0) {
            this.timer = 10;
            return true;
         } else {
            return false;
         }
      }
   }

   public static enum Status {
      DISABLED,
      WELL_COMPLETE,
      NO_ENERGY,
      NEED_PIPE,
      NEED_CONCRETE,
      NEED_WATER,
      CONCRETE_PURGED,
      PHYSICAL_DRILLING,
      PHYSICAL_PROGRESS,
      PHYSICAL_BLOCKED,
      VIRTUAL_DRILLING,
      VIRTUAL_PROGRESS,
      ENERGY_PROTOCOL_ERROR,
      ENERGY_COMMIT_FAILED,
      ENERGY_RESTORE_FAILED,
      PIPE_PROTOCOL_ERROR,
      FLUID_PROTOCOL_ERROR,
      WORLD_PROTOCOL_ERROR,
      WELL_PROTOCOL_ERROR;
   }
}
