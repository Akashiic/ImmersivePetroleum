package flaxbeard.immersivepetroleum.common.machine.pumpjack;

import java.util.List;

public final class PumpjackTransactionEngine {
   public static final PumpjackTransactionEngine.Settings MODERN_DEFAULTS = new PumpjackTransactionEngine.Settings(1024, 15);

   private PumpjackTransactionEngine() {
   }

   public static PumpjackTransactionEngine.Result runTick(
      boolean enabled,
      PumpjackTransactionEngine.Settings settings,
      PumpjackTransactionEngine.EnergyAccount energy,
      List<? extends PumpjackTransactionEngine.SourceTap> taps,
      PumpjackTransactionEngine.OutputPort east,
      PumpjackTransactionEngine.OutputPort west
   ) {
      if (settings == null) {
         throw new IllegalArgumentException("settings");
      } else if (energy == null) {
         throw new IllegalArgumentException("energy");
      } else if (taps == null) {
         throw new IllegalArgumentException("taps");
      } else if (!enabled) {
         return PumpjackTransactionEngine.Result.idle(PumpjackTransactionEngine.Status.DISABLED);
      } else if (taps.isEmpty()) {
         return PumpjackTransactionEngine.Result.idle(PumpjackTransactionEngine.Status.NO_SOURCE);
      } else {
         int energyProbe;
         try {
            energyProbe = energy.extract(settings.energyPerTick, true);
         } catch (RuntimeException var19) {
            return PumpjackTransactionEngine.Result.uncertainFailure(
               PumpjackTransactionEngine.Status.ENERGY_PROTOCOL_ERROR,
               0,
               0,
               0,
               "energy simulate threw " + var19.getClass().getSimpleName() + "; energy mutation is unknown"
            );
         }

         if (!validBounded(energyProbe, settings.energyPerTick)) {
            return PumpjackTransactionEngine.Result.uncertainFailure(
               PumpjackTransactionEngine.Status.ENERGY_PROTOCOL_ERROR,
               0,
               0,
               0,
               "energy simulate returned impossible value " + energyProbe + "; energy mutation is unknown"
            );
         } else if (energyProbe < settings.energyPerTick) {
            return PumpjackTransactionEngine.Result.idle(PumpjackTransactionEngine.Status.NO_ENERGY);
         } else {
            PumpjackTransactionEngine.Result pressureFailure = findPressureBlock(taps);
            if (pressureFailure != null) {
               return pressureFailure;
            } else {
               PumpjackTransactionEngine.Preflight preflight = preflight(settings, taps, east, west);
               if (preflight.failure != null) {
                  return preflight.failure;
               } else if (!preflight.hasFluid) {
                  return PumpjackTransactionEngine.Result.idle(PumpjackTransactionEngine.Status.NO_FLUID);
               } else if (!preflight.canTransfer) {
                  return PumpjackTransactionEngine.Result.idle(PumpjackTransactionEngine.Status.OUTPUT_BLOCKED);
               } else {
                  int committed;
                  try {
                     committed = energy.extract(settings.energyPerTick, false);
                  } catch (RuntimeException var18) {
                     return PumpjackTransactionEngine.Result.uncertainFailure(
                        PumpjackTransactionEngine.Status.ENERGY_PROTOCOL_ERROR,
                        0,
                        0,
                        0,
                        "energy execute threw " + var18.getClass().getSimpleName() + "; energy mutation is unknown"
                     );
                  }

                  if (!validBounded(committed, settings.energyPerTick)) {
                     return PumpjackTransactionEngine.Result.uncertainFailure(
                        PumpjackTransactionEngine.Status.ENERGY_PROTOCOL_ERROR,
                        0,
                        0,
                        0,
                        "energy execute returned impossible value " + committed + "; energy mutation is unknown"
                     );
                  } else if (committed != settings.energyPerTick) {
                     PumpjackTransactionEngine.EnergyRollback rollback = restoreEnergy(energy, committed);
                     return !rollback.success
                        ? PumpjackTransactionEngine.Result.uncertainFailure(
                           PumpjackTransactionEngine.Status.ENERGY_RESTORE_FAILED,
                           committed,
                           0,
                           0,
                           "partial energy commit; rollback failed: " + rollback.detail
                        )
                        : PumpjackTransactionEngine.Result.failure(
                           PumpjackTransactionEngine.Status.ENERGY_COMMIT_FAILED, 0, 0, 0, "energy changed after successful preflight"
                        );
                  } else {
                     int finiteTransferred = 0;
                     int infiniteTransferred = 0;

                     for (PumpjackTransactionEngine.SourceTap tap : taps) {
                        if (tap == null) {
                           return PumpjackTransactionEngine.Result.failure(
                              PumpjackTransactionEngine.Status.SOURCE_PROTOCOL_ERROR, committed, finiteTransferred, infiniteTransferred, "null source tap"
                           );
                        }

                        String fluidId = tap.getFluidId();
                        if (!validFluidId(fluidId)) {
                           return PumpjackTransactionEngine.Result.failure(
                              PumpjackTransactionEngine.Status.SOURCE_PROTOCOL_ERROR, committed, finiteTransferred, infiniteTransferred, "invalid fluid id"
                           );
                        }

                        PumpjackTransactionEngine.TransferResult transferred = tap.isInfinite()
                           ? transferInfinite(tap, fluidId, east, west)
                           : transferFinite(tap, fluidId, settings.extractionPerTap, east, west);
                        finiteTransferred += transferred.finite;
                        infiniteTransferred += transferred.infinite;
                        if (transferred.failure != null) {
                           int totalTransferred = finiteTransferred + infiniteTransferred;
                           if (totalTransferred == 0 && !transferred.uncertainMutation) {
                              PumpjackTransactionEngine.EnergyRollback rollback = restoreEnergy(energy, committed);
                              if (!rollback.success) {
                                 return PumpjackTransactionEngine.Result.uncertainFailure(
                                    PumpjackTransactionEngine.Status.ENERGY_RESTORE_FAILED,
                                    committed,
                                    finiteTransferred,
                                    infiniteTransferred,
                                    transferred.detail + "; energy rollback failed: " + rollback.detail
                                 );
                              }

                              return PumpjackTransactionEngine.Result.failure(
                                 transferred.failure, 0, finiteTransferred, infiniteTransferred, transferred.detail
                              );
                           }

                           return transferred.uncertainMutation
                              ? PumpjackTransactionEngine.Result.uncertainFailure(
                                 transferred.failure, committed, finiteTransferred, infiniteTransferred, transferred.detail
                              )
                              : PumpjackTransactionEngine.Result.failure(
                                 transferred.failure, committed, finiteTransferred, infiniteTransferred, transferred.detail
                              );
                        }
                     }

                     if (finiteTransferred + infiniteTransferred <= 0) {
                        PumpjackTransactionEngine.EnergyRollback rollback = restoreEnergy(energy, committed);
                        return !rollback.success
                           ? PumpjackTransactionEngine.Result.uncertainFailure(
                              PumpjackTransactionEngine.Status.ENERGY_RESTORE_FAILED,
                              committed,
                              0,
                              0,
                              "outputs changed after preflight; energy rollback failed: " + rollback.detail
                           )
                           : PumpjackTransactionEngine.Result.failure(
                              PumpjackTransactionEngine.Status.NO_TRANSFER_AFTER_COMMIT, 0, 0, 0, "outputs changed after preflight"
                           );
                     } else {
                        return PumpjackTransactionEngine.Result.active(committed, finiteTransferred, infiniteTransferred);
                     }
                  }
               }
            }
         }
      }
   }

   private static PumpjackTransactionEngine.Result findPressureBlock(List<? extends PumpjackTransactionEngine.SourceTap> taps) {
      for (PumpjackTransactionEngine.SourceTap tap : taps) {
         if (tap == null) {
            return PumpjackTransactionEngine.Result.failure(PumpjackTransactionEngine.Status.SOURCE_PROTOCOL_ERROR, 0, 0, 0, "null source tap");
         }

         if (!tap.isInfinite()) {
            double pressure = tap.getPressure();
            if (Double.isNaN(pressure) || Double.isInfinite(pressure) || pressure < 0.0 || pressure > 1.0) {
               return PumpjackTransactionEngine.Result.failure(
                  PumpjackTransactionEngine.Status.SOURCE_PROTOCOL_ERROR, 0, 0, 0, "invalid finite pressure " + pressure
               );
            }

            if (pressure > 0.0) {
               return PumpjackTransactionEngine.Result.idle(PumpjackTransactionEngine.Status.PRESSURIZED);
            }
         }
      }

      return null;
   }

   private static PumpjackTransactionEngine.Preflight preflight(
      PumpjackTransactionEngine.Settings settings,
      List<? extends PumpjackTransactionEngine.SourceTap> taps,
      PumpjackTransactionEngine.OutputPort east,
      PumpjackTransactionEngine.OutputPort west
   ) {
      boolean hasFluid = false;
      boolean canTransfer = false;

      for (PumpjackTransactionEngine.SourceTap tap : taps) {
         if (tap == null || !validFluidId(tap.getFluidId())) {
            return PumpjackTransactionEngine.Preflight.failure(PumpjackTransactionEngine.Status.SOURCE_PROTOCOL_ERROR, "invalid source tap/fluid id");
         }

         int offered;
         if (tap.isInfinite()) {
            offered = tap.getInfiniteFlowRate();
            if (offered < 1) {
               return PumpjackTransactionEngine.Preflight.failure(PumpjackTransactionEngine.Status.SOURCE_PROTOCOL_ERROR, "invalid infinite flow " + offered);
            }
         } else {
            offered = tap.extract(settings.extractionPerTap, true);
            if (!validBounded(offered, settings.extractionPerTap)) {
               return PumpjackTransactionEngine.Preflight.failure(PumpjackTransactionEngine.Status.SOURCE_PROTOCOL_ERROR, "source simulate returned " + offered);
            }
         }

         if (offered > 0) {
            hasFluid = true;
            if (!canTransfer) {
               PumpjackTransactionEngine.FillProbe first = simulateFill(east, tap.getFluidId(), offered);
               if (first.failure != null) {
                  return PumpjackTransactionEngine.Preflight.failure(first.failure, first.detail);
               }

               if (first.amount > 0) {
                  canTransfer = true;
               } else {
                  PumpjackTransactionEngine.FillProbe second = simulateFill(west, tap.getFluidId(), offered);
                  if (second.failure != null) {
                     return PumpjackTransactionEngine.Preflight.failure(second.failure, second.detail);
                  }

                  if (second.amount > 0) {
                     canTransfer = true;
                  }
               }
            }
         }
      }

      return new PumpjackTransactionEngine.Preflight(hasFluid, canTransfer, null);
   }

   private static PumpjackTransactionEngine.TransferResult transferInfinite(
      PumpjackTransactionEngine.SourceTap tap, String fluidId, PumpjackTransactionEngine.OutputPort east, PumpjackTransactionEngine.OutputPort west
   ) {
      int flow = tap.getInfiniteFlowRate();
      if (flow < 1) {
         return PumpjackTransactionEngine.TransferResult.failure(PumpjackTransactionEngine.Status.SOURCE_PROTOCOL_ERROR, 0, 0, "invalid infinite flow " + flow);
      } else {
         PumpjackTransactionEngine.FillExecution first = executeInfinitePort(east, fluidId, flow);
         if (first.failure != null) {
            return first.uncertainAmount > 0
               ? PumpjackTransactionEngine.TransferResult.uncertain(first.failure, 0, first.amount, first.detail)
               : PumpjackTransactionEngine.TransferResult.failure(first.failure, 0, first.amount, first.detail);
         } else {
            PumpjackTransactionEngine.FillExecution second = executeInfinitePort(west, fluidId, flow);
            if (second.failure != null) {
               return second.uncertainAmount > 0
                  ? PumpjackTransactionEngine.TransferResult.uncertain(second.failure, 0, first.amount + second.amount, second.detail)
                  : PumpjackTransactionEngine.TransferResult.failure(second.failure, 0, first.amount + second.amount, second.detail);
            } else {
               return PumpjackTransactionEngine.TransferResult.success(0, first.amount + second.amount);
            }
         }
      }
   }

   private static PumpjackTransactionEngine.TransferResult transferFinite(
      PumpjackTransactionEngine.SourceTap tap,
      String fluidId,
      int extractionLimit,
      PumpjackTransactionEngine.OutputPort east,
      PumpjackTransactionEngine.OutputPort west
   ) {
      int reserved;
      try {
         reserved = tap.extract(extractionLimit, false);
      } catch (RuntimeException var10) {
         return PumpjackTransactionEngine.TransferResult.uncertain(
            PumpjackTransactionEngine.Status.SOURCE_PROTOCOL_ERROR,
            0,
            0,
            "source reserve threw " + var10.getClass().getSimpleName() + "; source mutation is unknown"
         );
      }

      if (!validBounded(reserved, extractionLimit)) {
         return PumpjackTransactionEngine.TransferResult.uncertain(
            PumpjackTransactionEngine.Status.SOURCE_PROTOCOL_ERROR,
            0,
            0,
            "source reserve returned impossible value " + reserved + "; no rollback attempted because source mutation is unknown"
         );
      } else if (reserved == 0) {
         return PumpjackTransactionEngine.TransferResult.success(0, 0);
      } else {
         int transferred = 0;
         PumpjackTransactionEngine.FillExecution first = executeFill(east, fluidId, reserved);
         if (first.failure != null) {
            return finiteFailureAfterFill(tap, reserved, transferred, first);
         } else {
            transferred += first.amount;
            int remaining = reserved - first.amount;
            if (remaining > 0) {
               PumpjackTransactionEngine.FillExecution second = executeFill(west, fluidId, remaining);
               if (second.failure != null) {
                  return finiteFailureAfterFill(tap, remaining, transferred, second);
               }

               transferred += second.amount;
               remaining -= second.amount;
            }

            if (remaining > 0) {
               PumpjackTransactionEngine.RestoreResult rollback = restore(tap, remaining);
               if (!rollback.success) {
                  return PumpjackTransactionEngine.TransferResult.uncertain(
                     PumpjackTransactionEngine.Status.SOURCE_PROTOCOL_ERROR,
                     transferred,
                     0,
                     "source remainder restore failed; source mutation is unknown: " + rollback.detail
                  );
               }
            }

            return PumpjackTransactionEngine.TransferResult.success(transferred, 0);
         }
      }
   }

   private static PumpjackTransactionEngine.TransferResult finiteFailureAfterFill(
      PumpjackTransactionEngine.SourceTap tap, int remainingBefore, int transferredBefore, PumpjackTransactionEngine.FillExecution failed
   ) {
      boolean uncertain = failed.uncertainAmount > 0;
      int safelyRestorable = remainingBefore - failed.uncertainAmount;
      if (safelyRestorable > 0) {
         PumpjackTransactionEngine.RestoreResult rollback = restore(tap, safelyRestorable);
         if (!rollback.success) {
            String detail = failed.detail + "; rollback failed; source mutation is unknown: " + rollback.detail;
            return PumpjackTransactionEngine.TransferResult.uncertain(
               PumpjackTransactionEngine.Status.SOURCE_PROTOCOL_ERROR, transferredBefore + failed.amount, 0, detail
            );
         }
      }

      return uncertain
         ? PumpjackTransactionEngine.TransferResult.uncertain(failed.failure, transferredBefore + failed.amount, 0, failed.detail)
         : PumpjackTransactionEngine.TransferResult.failure(failed.failure, transferredBefore + failed.amount, 0, failed.detail);
   }

   private static PumpjackTransactionEngine.RestoreResult restore(PumpjackTransactionEngine.SourceTap tap, int amount) {
      if (amount <= 0) {
         return PumpjackTransactionEngine.RestoreResult.success();
      } else {
         try {
            tap.restore(amount);
            return PumpjackTransactionEngine.RestoreResult.success();
         } catch (RuntimeException var3) {
            return PumpjackTransactionEngine.RestoreResult.failure(var3.getClass().getSimpleName() + ": " + var3.getMessage());
         }
      }
   }

   private static PumpjackTransactionEngine.EnergyRollback restoreEnergy(PumpjackTransactionEngine.EnergyAccount energy, int amount) {
      if (amount <= 0) {
         return PumpjackTransactionEngine.EnergyRollback.success();
      } else {
         try {
            energy.restore(amount);
            return PumpjackTransactionEngine.EnergyRollback.success();
         } catch (RuntimeException var3) {
            return PumpjackTransactionEngine.EnergyRollback.failure(var3.getClass().getSimpleName() + ": " + var3.getMessage());
         }
      }
   }

   private static PumpjackTransactionEngine.FillProbe simulateFill(PumpjackTransactionEngine.OutputPort port, String fluidId, int offered) {
      if (port != null && offered > 0) {
         int accepted;
         try {
            accepted = port.fill(fluidId, offered, true);
         } catch (RuntimeException var5) {
            return PumpjackTransactionEngine.FillProbe.failure(
               PumpjackTransactionEngine.Status.OUTPUT_PROTOCOL_ERROR, "output simulate threw " + var5.getClass().getSimpleName()
            );
         }

         return !validBounded(accepted, offered)
            ? PumpjackTransactionEngine.FillProbe.failure(
               PumpjackTransactionEngine.Status.OUTPUT_PROTOCOL_ERROR, "output simulate returned " + accepted + " for offered=" + offered
            )
            : PumpjackTransactionEngine.FillProbe.success(accepted);
      } else {
         return PumpjackTransactionEngine.FillProbe.success(0);
      }
   }

   private static PumpjackTransactionEngine.FillExecution executeInfinitePort(PumpjackTransactionEngine.OutputPort port, String fluidId, int offered) {
      if (port != null && offered > 0) {
         int remaining = offered;
         int total = 0;

         for (int attempt = 0; remaining > 0 && attempt < 10; attempt++) {
            PumpjackTransactionEngine.FillExecution one = executeFill(port, fluidId, remaining);
            total += one.amount;
            remaining -= one.amount;
            if (one.failure != null) {
               return new PumpjackTransactionEngine.FillExecution(total, one.uncertainAmount, one.failure, one.detail);
            }

            if (one.amount == 0) {
               break;
            }
         }

         return PumpjackTransactionEngine.FillExecution.success(total);
      } else {
         return PumpjackTransactionEngine.FillExecution.success(0);
      }
   }

   private static PumpjackTransactionEngine.FillExecution executeFill(PumpjackTransactionEngine.OutputPort port, String fluidId, int offered) {
      PumpjackTransactionEngine.FillProbe simulated = simulateFill(port, fluidId, offered);
      if (simulated.failure != null) {
         return PumpjackTransactionEngine.FillExecution.failure(simulated.failure, simulated.detail, 0);
      } else if (simulated.amount <= 0) {
         return PumpjackTransactionEngine.FillExecution.success(0);
      } else {
         int request = Math.min(offered, simulated.amount);

         int executed;
         try {
            executed = port.fill(fluidId, request, false);
         } catch (RuntimeException var7) {
            return PumpjackTransactionEngine.FillExecution.uncertain(
               PumpjackTransactionEngine.Status.OUTPUT_PROTOCOL_ERROR, "output execute threw " + var7.getClass().getSimpleName(), request
            );
         }

         return !validBounded(executed, request)
            ? PumpjackTransactionEngine.FillExecution.uncertain(
               PumpjackTransactionEngine.Status.OUTPUT_PROTOCOL_ERROR, "output execute returned " + executed + " for request=" + request, request
            )
            : PumpjackTransactionEngine.FillExecution.success(executed);
      }
   }

   private static boolean validBounded(int value, int max) {
      return value >= 0 && value <= max;
   }

   private static boolean validFluidId(String fluidId) {
      if (fluidId == null) {
         return false;
      } else {
         String value = fluidId.trim();
         if (!value.isEmpty() && value.equals(fluidId)) {
            int colon = value.indexOf(58);
            if (colon > 0 && colon == value.lastIndexOf(58) && colon != value.length() - 1) {
               for (int i = 0; i < value.length(); i++) {
                  char c = value.charAt(i);
                  if (c != ':') {
                     boolean valid = c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.' || i > colon && c == '/';
                     if (!valid) {
                        return false;
                     }
                  }
               }

               return true;
            } else {
               return false;
            }
         } else {
            return false;
         }
      }
   }

   public interface EnergyAccount {
      int extract(int var1, boolean var2);

      void restore(int var1);
   }

   private static final class EnergyRollback {
      private final boolean success;
      private final String detail;

      private EnergyRollback(boolean success, String detail) {
         this.success = success;
         this.detail = detail;
      }

      static PumpjackTransactionEngine.EnergyRollback success() {
         return new PumpjackTransactionEngine.EnergyRollback(true, null);
      }

      static PumpjackTransactionEngine.EnergyRollback failure(String detail) {
         return new PumpjackTransactionEngine.EnergyRollback(false, detail);
      }
   }

   private static final class FillExecution {
      private final int amount;
      private final int uncertainAmount;
      private final PumpjackTransactionEngine.Status failure;
      private final String detail;

      private FillExecution(int amount, int uncertainAmount, PumpjackTransactionEngine.Status failure, String detail) {
         this.amount = amount;
         this.uncertainAmount = uncertainAmount;
         this.failure = failure;
         this.detail = detail;
      }

      static PumpjackTransactionEngine.FillExecution success(int amount) {
         return new PumpjackTransactionEngine.FillExecution(amount, 0, null, null);
      }

      static PumpjackTransactionEngine.FillExecution failure(PumpjackTransactionEngine.Status status, String detail, int amount) {
         return new PumpjackTransactionEngine.FillExecution(amount, 0, status, detail);
      }

      static PumpjackTransactionEngine.FillExecution uncertain(PumpjackTransactionEngine.Status status, String detail, int uncertainAmount) {
         return new PumpjackTransactionEngine.FillExecution(0, uncertainAmount, status, detail);
      }
   }

   private static final class FillProbe {
      private final int amount;
      private final PumpjackTransactionEngine.Status failure;
      private final String detail;

      private FillProbe(int amount, PumpjackTransactionEngine.Status failure, String detail) {
         this.amount = amount;
         this.failure = failure;
         this.detail = detail;
      }

      static PumpjackTransactionEngine.FillProbe success(int amount) {
         return new PumpjackTransactionEngine.FillProbe(amount, null, null);
      }

      static PumpjackTransactionEngine.FillProbe failure(PumpjackTransactionEngine.Status failure, String detail) {
         return new PumpjackTransactionEngine.FillProbe(0, failure, detail);
      }
   }

   public interface OutputPort {
      int fill(String var1, int var2, boolean var3);
   }

   private static final class Preflight {
      private final boolean hasFluid;
      private final boolean canTransfer;
      private final PumpjackTransactionEngine.Result failure;

      private Preflight(boolean hasFluid, boolean canTransfer, PumpjackTransactionEngine.Result failure) {
         this.hasFluid = hasFluid;
         this.canTransfer = canTransfer;
         this.failure = failure;
      }

      static PumpjackTransactionEngine.Preflight transferable() {
         return new PumpjackTransactionEngine.Preflight(true, true, null);
      }

      static PumpjackTransactionEngine.Preflight failure(PumpjackTransactionEngine.Status status, String detail) {
         return new PumpjackTransactionEngine.Preflight(false, false, PumpjackTransactionEngine.Result.failure(status, 0, 0, 0, detail));
      }
   }

   private static final class RestoreResult {
      private final boolean success;
      private final String detail;

      private RestoreResult(boolean success, String detail) {
         this.success = success;
         this.detail = detail;
      }

      static PumpjackTransactionEngine.RestoreResult success() {
         return new PumpjackTransactionEngine.RestoreResult(true, null);
      }

      static PumpjackTransactionEngine.RestoreResult failure(String detail) {
         return new PumpjackTransactionEngine.RestoreResult(false, detail);
      }
   }

   public static final class Result {
      private final PumpjackTransactionEngine.Status status;
      private final int energyConsumed;
      private final int finiteTransferred;
      private final int infiniteTransferred;
      private final String detail;
      private final boolean uncertainMutation;

      private Result(
         PumpjackTransactionEngine.Status status, int energyConsumed, int finiteTransferred, int infiniteTransferred, String detail, boolean uncertainMutation
      ) {
         this.status = status;
         this.energyConsumed = energyConsumed;
         this.finiteTransferred = finiteTransferred;
         this.infiniteTransferred = infiniteTransferred;
         this.detail = detail;
         this.uncertainMutation = uncertainMutation;
      }

      public PumpjackTransactionEngine.Status getStatus() {
         return this.status;
      }

      public boolean isActive() {
         return this.status == PumpjackTransactionEngine.Status.ACTIVE;
      }

      public int getEnergyConsumed() {
         return this.energyConsumed;
      }

      public int getFiniteTransferred() {
         return this.finiteTransferred;
      }

      public int getInfiniteTransferred() {
         return this.infiniteTransferred;
      }

      public int getTotalTransferred() {
         return this.finiteTransferred + this.infiniteTransferred;
      }

      public String getDetail() {
         return this.detail;
      }

      public boolean hasUncertainMutation() {
         return this.uncertainMutation;
      }

      static PumpjackTransactionEngine.Result idle(PumpjackTransactionEngine.Status status) {
         return new PumpjackTransactionEngine.Result(status, 0, 0, 0, null, false);
      }

      static PumpjackTransactionEngine.Result failure(
         PumpjackTransactionEngine.Status status, int energyConsumed, int finiteTransferred, int infiniteTransferred, String detail
      ) {
         return new PumpjackTransactionEngine.Result(status, energyConsumed, finiteTransferred, infiniteTransferred, detail, false);
      }

      static PumpjackTransactionEngine.Result uncertainFailure(
         PumpjackTransactionEngine.Status status, int energyConsumed, int finiteTransferred, int infiniteTransferred, String detail
      ) {
         return new PumpjackTransactionEngine.Result(status, energyConsumed, finiteTransferred, infiniteTransferred, detail, true);
      }

      static PumpjackTransactionEngine.Result active(int energyConsumed, int finiteTransferred, int infiniteTransferred) {
         return new PumpjackTransactionEngine.Result(
            PumpjackTransactionEngine.Status.ACTIVE, energyConsumed, finiteTransferred, infiniteTransferred, null, false
         );
      }
   }

   public static final class Settings {
      private final int energyPerTick;
      private final int extractionPerTap;

      public Settings(int energyPerTick, int extractionPerTap) {
         if (energyPerTick < 0) {
            throw new IllegalArgumentException("energyPerTick");
         } else if (extractionPerTap < 1) {
            throw new IllegalArgumentException("extractionPerTap");
         } else {
            this.energyPerTick = energyPerTick;
            this.extractionPerTap = extractionPerTap;
         }
      }

      public int getEnergyPerTick() {
         return this.energyPerTick;
      }

      public int getExtractionPerTap() {
         return this.extractionPerTap;
      }
   }

   public interface SourceTap {
      String getFluidId();

      boolean isInfinite();

      double getPressure();

      int getInfiniteFlowRate();

      int extract(int var1, boolean var2);

      void restore(int var1);
   }

   public static enum Status {
      ACTIVE,
      DISABLED,
      NO_SOURCE,
      NO_ENERGY,
      PRESSURIZED,
      NO_FLUID,
      OUTPUT_BLOCKED,
      ENERGY_COMMIT_FAILED,
      ENERGY_RESTORE_FAILED,
      ENERGY_PROTOCOL_ERROR,
      NO_TRANSFER_AFTER_COMMIT,
      SOURCE_PROTOCOL_ERROR,
      OUTPUT_PROTOCOL_ERROR;
   }

   private static final class TransferResult {
      private final int finite;
      private final int infinite;
      private final PumpjackTransactionEngine.Status failure;
      private final String detail;
      private final boolean uncertainMutation;

      private TransferResult(int finite, int infinite, PumpjackTransactionEngine.Status failure, String detail, boolean uncertainMutation) {
         this.finite = finite;
         this.infinite = infinite;
         this.failure = failure;
         this.detail = detail;
         this.uncertainMutation = uncertainMutation;
      }

      static PumpjackTransactionEngine.TransferResult success(int finite, int infinite) {
         return new PumpjackTransactionEngine.TransferResult(finite, infinite, null, null, false);
      }

      static PumpjackTransactionEngine.TransferResult failure(PumpjackTransactionEngine.Status failure, int finite, int infinite, String detail) {
         return new PumpjackTransactionEngine.TransferResult(finite, infinite, failure, detail, false);
      }

      static PumpjackTransactionEngine.TransferResult uncertain(PumpjackTransactionEngine.Status failure, int finite, int infinite, String detail) {
         return new PumpjackTransactionEngine.TransferResult(finite, infinite, failure, detail, true);
      }
   }
}
