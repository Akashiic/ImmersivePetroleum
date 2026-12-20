package flaxbeard.immersivepetroleum.common.diagnostics;

import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirType;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluidSpec;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluids;
import flaxbeard.immersivepetroleum.common.fluids.ReservoirFluidBinding;
import flaxbeard.immersivepetroleum.common.reservoir.DefaultReservoirTypes;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class FluidRegistrationProbe {
   public static final String PROPERTY = "immersivepetroleum.fluidProbe";

   private FluidRegistrationProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.fluidProbe", "").trim();
      if (!mode.isEmpty()) {
         if (!"verify".equals(mode)) {
            throw new IllegalArgumentException("Unknown fluid probe: " + mode);
         } else if (server == null) {
            throw new IllegalStateException("Fluid probe requires server");
         } else {
            verifyRegistry();
            verifyReservoirBindings();
            FluidRegistry.validateFluidRegistry();
            server.initiateShutdown();
         }
      }
   }

   private static void verifyRegistry() {
      if (!PetroleumFluids.isRegistered()) {
         throw new IllegalStateException("Petroleum fluids not registered");
      } else {
         List<PetroleumFluids.RegisteredFluid> beforeRepeat = PetroleumFluids.getRegisteredFluids();
         PetroleumFluids.registerAll();
         List<PetroleumFluids.RegisteredFluid> afterRepeat = PetroleumFluids.getRegisteredFluids();
         if (afterRepeat.size() != beforeRepeat.size()) {
            throw new IllegalStateException("Repeated fluid registration changed registry size");
         } else {
            for (int i = 0; i < beforeRepeat.size(); i++) {
               if (beforeRepeat.get(i).getCandidate() != afterRepeat.get(i).getCandidate()) {
                  throw new IllegalStateException("Repeated registration replaced candidate at index " + i);
               }
            }

            if (PetroleumFluids.getRegisteredFluids().size() != 10) {
               throw new IllegalStateException("Expected 10 Petroleum fluids");
            } else {
               int ownDefaults = 0;
               int delegatedDefaults = 0;

               for (PetroleumFluids.RegisteredFluid registered : PetroleumFluids.getRegisteredFluids()) {
                  PetroleumFluidSpec spec = registered.getSpec();
                  Fluid candidate = registered.getCandidate();
                  Fluid effective = registered.getCurrentDefault();
                  if (candidate != null && effective != null) {
                     if (!FluidRegistry.isFluidRegistered(candidate)) {
                        throw new IllegalStateException("Candidate is not registered: " + spec);
                     }

                     if (!spec.getCanonicalId().equals(FluidRegistry.getDefaultFluidName(candidate))) {
                        throw new IllegalStateException("Candidate owner mismatch: " + spec);
                     }

                     if (candidate.getDensity() == spec.getDensity() && candidate.getViscosity() == spec.getViscosity()) {
                        if (registered.isCurrentDefaultOwnedByPetroleum()) {
                           ownDefaults++;
                        } else {
                           delegatedDefaults++;
                        }
                        continue;
                     }

                     throw new IllegalStateException("Candidate physical properties drifted: " + spec);
                  }

                  throw new IllegalStateException("Missing registered/effective fluid for " + spec);
               }

               ImmersivePetroleum.logger
                  .info(
                     "FLUID_REGISTRY_VERIFIED registered={} ownDefaults={} delegatedDefaults={}",
                     new Object[]{PetroleumFluids.getRegisteredFluids().size(), ownDefaults, delegatedDefaults}
                  );
            }
         }
      }
   }

   private static void verifyReservoirBindings() {
      StringBuilder detail = new StringBuilder();

      for (ReservoirType type : DefaultReservoirTypes.createRegistry().getTypes()) {
         ReservoirFluidBinding.Result binding = ReservoirFluidBinding.resolve(type);
         if (!binding.isSuccess()) {
            throw new IllegalStateException("Reservoir fluid binding failed for " + type.getId() + ": " + binding.getStatus() + " / " + binding.getReason());
         }

         FluidStack stack = binding.createStack(1000);
         if (stack.getFluid() != binding.getEffectiveFluid()) {
            throw new IllegalStateException("Binding delegate mismatch for " + type.getId());
         }

         if (detail.length() > 0) {
            detail.append(',');
         }

         detail.append(type.getId()).append("->").append(stack.getFluid().getName()).append('(').append(binding.getStatus()).append(')');
      }

      ImmersivePetroleum.logger.info("FLUID_BINDINGS_VERIFIED {}", new Object[]{detail.toString()});
      ImmersivePetroleum.logger.info("FLUID_PROBE_PASS registered=10");
   }
}
