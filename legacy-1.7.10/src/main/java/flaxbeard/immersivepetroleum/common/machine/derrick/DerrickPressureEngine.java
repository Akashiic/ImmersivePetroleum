package flaxbeard.immersivepetroleum.common.machine.derrick;

import java.util.List;
import java.util.Locale;

public final class DerrickPressureEngine {
   public static final int MAX_OUTPUT_ATTEMPTS = 10;

   private DerrickPressureEngine() {
   }

   public static DerrickPressureEngine.Result runTick(List<? extends DerrickPressureEngine.PressureTap> taps, DerrickPressureEngine.OutputPort output) {
      if (taps != null && !taps.isEmpty()) {
         String selectedFluid = null;
         int extracted = 0;

         for (int i = 0; i < taps.size(); i++) {
            DerrickPressureEngine.PressureTap tap = taps.get(i);
            if (tap == null) {
               return result(DerrickPressureEngine.Status.SOURCE_PROTOCOL_ERROR, selectedFluid, extracted, 0, extracted, 0, false, "null tap at index " + i);
            }

            String fluid;
            try {
               boolean infinite = tap.isInfinite();
               if (infinite) {
                  continue;
               }

               fluid = normalizeFluid(tap.getFluidName());
            } catch (RuntimeException var14) {
               return result(
                  DerrickPressureEngine.Status.SOURCE_PROTOCOL_ERROR,
                  selectedFluid,
                  extracted,
                  0,
                  extracted,
                  0,
                  false,
                  "tap metadata failed at index " + i + ": " + var14.getClass().getSimpleName()
               );
            }

            if (selectedFluid == null) {
               selectedFluid = fluid;
            }

            if (selectedFluid.equals(fluid)) {
               int amount;
               try {
                  amount = tap.extractWithPressure();
               } catch (RuntimeException var13) {
                  return uncertainSource(selectedFluid, extracted, "pressure extraction threw at index " + i + ": " + var13.getClass().getSimpleName());
               }

               if (amount < 0 || amount > 2500) {
                  return uncertainSource(selectedFluid, extracted, "pressure extraction returned impossible amount " + amount + " at index " + i);
               }

               if (Integer.MAX_VALUE - extracted < amount) {
                  return uncertainSource(selectedFluid, extracted, "aggregate pressure flow overflow");
               }

               extracted += amount;
            }
         }

         if (selectedFluid != null && extracted > 0) {
            if (output == null) {
               return result(DerrickPressureEngine.Status.SPILLING, selectedFluid, extracted, 0, extracted, 0, false, null);
            } else {
               int remaining = extracted;
               int delivered = 0;
               int attempts = 0;

               while (remaining > 0 && attempts < 10) {
                  attempts++;

                  int accepted;
                  try {
                     accepted = output.fill(selectedFluid, remaining, true);
                  } catch (RuntimeException var12) {
                     return uncertainOutput(selectedFluid, extracted, delivered, attempts, "simulate threw " + var12.getClass().getSimpleName());
                  }

                  if (accepted < 0 || accepted > remaining) {
                     return uncertainOutput(selectedFluid, extracted, delivered, attempts, "simulate returned impossible amount " + accepted);
                  }

                  if (accepted != 0) {
                     int offer = Math.min(remaining, accepted);

                     int executed;
                     try {
                        executed = output.fill(selectedFluid, offer, false);
                     } catch (RuntimeException var11) {
                        return uncertainOutput(selectedFluid, extracted, delivered, attempts, "execute threw " + var11.getClass().getSimpleName());
                     }

                     if (executed >= 0 && executed <= offer) {
                        delivered += executed;
                        remaining -= executed;
                        continue;
                     }

                     return uncertainOutput(selectedFluid, extracted, delivered, attempts, "execute returned impossible amount " + executed);
                  }
                  break;
               }

               DerrickPressureEngine.Status status = remaining > 0 ? DerrickPressureEngine.Status.SPILLING : DerrickPressureEngine.Status.OUTPUT_COMPLETE;
               return result(status, selectedFluid, extracted, delivered, remaining, attempts, false, null);
            }
         } else {
            return result(DerrickPressureEngine.Status.NO_PRESSURE, selectedFluid, 0, 0, 0, 0, false, null);
         }
      } else {
         return result(DerrickPressureEngine.Status.NO_TAPS, null, 0, 0, 0, 0, false, null);
      }
   }

   private static DerrickPressureEngine.Result uncertainSource(String fluid, int extracted, String detail) {
      return result(DerrickPressureEngine.Status.SOURCE_PROTOCOL_ERROR, fluid, extracted, 0, -1, 0, true, detail);
   }

   private static DerrickPressureEngine.Result uncertainOutput(String fluid, int extracted, int delivered, int attempts, String detail) {
      return result(DerrickPressureEngine.Status.OUTPUT_PROTOCOL_ERROR, fluid, extracted, delivered, -1, attempts, true, detail);
   }

   private static String normalizeFluid(String fluid) {
      if (fluid == null) {
         throw new IllegalArgumentException("fluid");
      } else {
         String normalized = fluid.trim().toLowerCase(Locale.ENGLISH);
         if (!normalized.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException("invalid fluid name: " + fluid);
         } else {
            return normalized;
         }
      }
   }

   private static DerrickPressureEngine.Result result(
      DerrickPressureEngine.Status status, String fluidName, int extracted, int delivered, int spilled, int attempts, boolean uncertain, String detail
   ) {
      return new DerrickPressureEngine.Result(status, fluidName, extracted, delivered, spilled, attempts, uncertain, detail);
   }

   public interface OutputPort {
      int fill(String var1, int var2, boolean var3);
   }

   public interface PressureTap {
      boolean isInfinite();

      String getFluidName();

      int extractWithPressure();
   }

   public static final class Result {
      private final DerrickPressureEngine.Status status;
      private final String fluidName;
      private final int extracted;
      private final int delivered;
      private final int spilled;
      private final int attempts;
      private final boolean uncertainMutation;
      private final String detail;

      private Result(
         DerrickPressureEngine.Status status,
         String fluidName,
         int extracted,
         int delivered,
         int spilled,
         int attempts,
         boolean uncertainMutation,
         String detail
      ) {
         this.status = status;
         this.fluidName = fluidName;
         this.extracted = extracted;
         this.delivered = delivered;
         this.spilled = spilled;
         this.attempts = attempts;
         this.uncertainMutation = uncertainMutation;
         this.detail = detail;
      }

      public DerrickPressureEngine.Status getStatus() {
         return this.status;
      }

      public String getFluidName() {
         return this.fluidName;
      }

      public int getExtracted() {
         return this.extracted;
      }

      public int getDelivered() {
         return this.delivered;
      }

      public int getSpilled() {
         return this.spilled;
      }

      public int getAttempts() {
         return this.attempts;
      }

      public boolean hasUncertainMutation() {
         return this.uncertainMutation;
      }

      public String getDetail() {
         return this.detail;
      }
   }

   public static enum Status {
      NO_TAPS,
      NO_PRESSURE,
      SPILLING,
      OUTPUT_COMPLETE,
      SOURCE_PROTOCOL_ERROR,
      OUTPUT_PROTOCOL_ERROR;
   }
}
