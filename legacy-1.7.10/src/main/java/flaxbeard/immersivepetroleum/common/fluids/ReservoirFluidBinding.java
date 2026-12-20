package flaxbeard.immersivepetroleum.common.fluids;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirType;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class ReservoirFluidBinding {
   private ReservoirFluidBinding() {
   }

   public static ReservoirFluidBinding.Result resolve(ReservoirType type) {
      return type == null
         ? ReservoirFluidBinding.Result.failure(ReservoirFluidBinding.Status.INVALID_ID, "reservoir type is null")
         : resolve(type.getFluidId());
   }

   public static ReservoirFluidBinding.Result resolve(String canonicalId) {
      String normalized;
      try {
         normalized = ReservoirType.canonicalId(canonicalId, "fluidId");
      } catch (IllegalArgumentException var9) {
         return ReservoirFluidBinding.Result.failure(ReservoirFluidBinding.Status.INVALID_ID, var9.getMessage());
      }

      int colon = normalized.indexOf(58);
      String namespace = normalized.substring(0, colon);
      String path = normalized.substring(colon + 1);
      if ("immersivepetroleum".equals(namespace)) {
         if (!PetroleumFluids.isRegistered()) {
            return ReservoirFluidBinding.Result.failure(ReservoirFluidBinding.Status.NOT_READY, "Petroleum fluids are not registered");
         } else {
            PetroleumFluids.RegisteredFluid own = PetroleumFluids.getByCanonicalId(normalized);
            if (own == null) {
               return ReservoirFluidBinding.Result.failure(ReservoirFluidBinding.Status.MISSING, normalized);
            } else {
               Fluid effective = own.getCurrentDefault();
               if (effective == null) {
                  return ReservoirFluidBinding.Result.failure(ReservoirFluidBinding.Status.MISSING, path);
               } else {
                  ReservoirFluidBinding.Status status = own.isCurrentDefaultOwnedByPetroleum()
                     ? ReservoirFluidBinding.Status.OWN_DEFAULT
                     : ReservoirFluidBinding.Status.DELEGATED_DEFAULT;
                  return ReservoirFluidBinding.Result.success(status, normalized, effective, effective);
               }
            }
         }
      } else {
         Fluid effective = FluidRegistry.getFluid(path);
         if (effective == null) {
            return ReservoirFluidBinding.Result.failure(ReservoirFluidBinding.Status.MISSING, normalized);
         } else {
            String effectiveOwner;
            try {
               effectiveOwner = FluidRegistry.getDefaultFluidName(effective);
            } catch (RuntimeException var8) {
               return ReservoirFluidBinding.Result.failure(ReservoirFluidBinding.Status.REGISTRY_ERROR, var8.getMessage());
            }

            ReservoirFluidBinding.Status status = normalized.equals(effectiveOwner)
               ? ReservoirFluidBinding.Status.EXACT_EXTERNAL_DEFAULT
               : ReservoirFluidBinding.Status.GLOBAL_NAME_FALLBACK;
            return ReservoirFluidBinding.Result.success(status, normalized, effective, effective);
         }
      }
   }

   public static final class Result {
      private final ReservoirFluidBinding.Status status;
      private final String canonicalId;
      private final Fluid stackSource;
      private final Fluid effectiveFluid;
      private final String reason;

      private Result(ReservoirFluidBinding.Status status, String canonicalId, Fluid stackSource, Fluid effectiveFluid, String reason) {
         this.status = status;
         this.canonicalId = canonicalId;
         this.stackSource = stackSource;
         this.effectiveFluid = effectiveFluid;
         this.reason = reason;
      }

      static ReservoirFluidBinding.Result success(ReservoirFluidBinding.Status status, String canonicalId, Fluid stackSource, Fluid effectiveFluid) {
         return new ReservoirFluidBinding.Result(status, canonicalId, stackSource, effectiveFluid, null);
      }

      static ReservoirFluidBinding.Result failure(ReservoirFluidBinding.Status status, String reason) {
         return new ReservoirFluidBinding.Result(status, null, null, null, reason);
      }

      public ReservoirFluidBinding.Status getStatus() {
         return this.status;
      }

      public boolean isSuccess() {
         return this.stackSource != null && this.effectiveFluid != null;
      }

      public String getCanonicalId() {
         return this.canonicalId;
      }

      public Fluid getStackSource() {
         return this.stackSource;
      }

      public Fluid getEffectiveFluid() {
         return this.effectiveFluid;
      }

      public String getReason() {
         return this.reason;
      }

      public FluidStack createStack(int amount) {
         if (!this.isSuccess()) {
            throw new IllegalStateException("Fluid binding failed: " + this.status);
         } else if (amount < 0) {
            throw new IllegalArgumentException("amount");
         } else {
            return new FluidStack(this.stackSource, amount);
         }
      }
   }

   public static enum Status {
      OWN_DEFAULT,
      DELEGATED_DEFAULT,
      EXACT_EXTERNAL_DEFAULT,
      GLOBAL_NAME_FALLBACK,
      NOT_READY,
      MISSING,
      INVALID_ID,
      REGISTRY_ERROR;
   }
}
