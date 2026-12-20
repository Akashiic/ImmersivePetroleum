package flaxbeard.immersivepetroleum.common.fluids;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

public final class PetroleumFluids {
   private static final double DEFAULT_MOTION = 0.014;
   private static final int DEFAULT_TICK_DELAY = 5;
   private static final double DEFAULT_SLOWDOWN = 0.8;
   private static final List<PetroleumFluidSpec> SPECS = buildSpecs();
   private static final Map<String, PetroleumFluids.RegisteredFluid> BY_CANONICAL = new LinkedHashMap<>();
   private static final Map<String, PetroleumFluids.RegisteredFluid> BY_NAME = new LinkedHashMap<>();
   private static PetroleumFluids.State state = PetroleumFluids.State.NEW;

   private PetroleumFluids() {
   }

   public static synchronized void registerAll() {
      if (state != PetroleumFluids.State.REGISTERED) {
         if (state != PetroleumFluids.State.NEW) {
            throw new IllegalStateException("Fluid registry state is " + state);
         } else {
            state = PetroleumFluids.State.REGISTERING;

            try {
               for (PetroleumFluidSpec spec : SPECS) {
                  PetroleumFluid candidate = new PetroleumFluid(spec);
                  boolean becameDefault = FluidRegistry.registerFluid(candidate);
                  String ownerId = FluidRegistry.getDefaultFluidName(candidate);
                  if (!spec.getCanonicalId().equals(ownerId)) {
                     throw new IllegalStateException("Fluid owner mismatch for " + spec + ": " + ownerId);
                  }

                  PetroleumFluids.RegisteredFluid registered = new PetroleumFluids.RegisteredFluid(spec, candidate, becameDefault, ownerId);
                  BY_CANONICAL.put(spec.getCanonicalId(), registered);
                  BY_NAME.put(spec.getRegistryName(), registered);
               }

               if (BY_CANONICAL.size() != SPECS.size()) {
                  throw new IllegalStateException("Fluid registration count mismatch");
               } else {
                  state = PetroleumFluids.State.REGISTERED;
               }
            } catch (RuntimeException var6) {
               state = PetroleumFluids.State.FAILED;
               throw var6;
            }
         }
      }
   }

   public static boolean isRegistered() {
      return state == PetroleumFluids.State.REGISTERED;
   }

   public static PetroleumFluids.RegisteredFluid getByCanonicalId(String canonicalId) {
      requireRegistered();
      return BY_CANONICAL.get(canonicalId);
   }

   public static PetroleumFluids.RegisteredFluid getByRegistryName(String registryName) {
      requireRegistered();
      return BY_NAME.get(registryName);
   }

   public static List<PetroleumFluidSpec> getSpecs() {
      return SPECS;
   }

   public static List<PetroleumFluids.RegisteredFluid> getRegisteredFluids() {
      requireRegistered();
      return Collections.unmodifiableList(new ArrayList<>(BY_CANONICAL.values()));
   }

   private static void requireRegistered() {
      if (state != PetroleumFluids.State.REGISTERED) {
         throw new IllegalStateException("Petroleum fluids are not registered: " + state);
      }
   }

   private static List<PetroleumFluidSpec> buildSpecs() {
      List<PetroleumFluidSpec> specs = new ArrayList<>();
      specs.add(spec("crudeoil", 1000, 2250, 0.007, 20, 0.4, 2169366));
      specs.add(spec("diesel_sulfur", 789, 1750, 0.014, 5, 0.8, 11045679));
      specs.add(spec("diesel", 789, 1750, 0.014, 5, 0.8, 12821575));
      specs.add(spec("lubricant", 925, 1000, 0.014, 5, 0.8, 9407029));
      specs.add(spec("gasoline", 789, 1200, 0.014, 5, 0.8, 14077861));
      specs.add(spec("naphtha", 750, 750, 0.014, 5, 0.8, 14272937));
      specs.add(spec("benzol", 876, 700, 0.014, 5, 0.8, 13088140));
      specs.add(spec("petroleum_gas", 2, 1, 0.014, 5, 0.8, 13163750));
      specs.add(spec("kerosene", 810, 900, 0.014, 5, 0.8, 13089118));
      specs.add(spec("napalm", 1000, 4000, 0.0105, 10, 0.7, 13785636));
      specs.add(spec("acetaldehyde", 788, 210, 0.014, 5, 0.8, 16777215));
      return Collections.unmodifiableList(specs);
   }

   private static PetroleumFluidSpec spec(String name, int density, int viscosity, double motion, int tickDelay, double slowdown, int tint) {
      return new PetroleumFluidSpec(name, density, viscosity, motion, tickDelay, slowdown, tint);
   }

   public static final class RegisteredFluid {
      private final PetroleumFluidSpec spec;
      private final PetroleumFluid candidate;
      private final boolean defaultAtRegistration;
      private final String ownerId;

      private RegisteredFluid(PetroleumFluidSpec spec, PetroleumFluid candidate, boolean defaultAtRegistration, String ownerId) {
         this.spec = spec;
         this.candidate = candidate;
         this.defaultAtRegistration = defaultAtRegistration;
         this.ownerId = ownerId;
      }

      public PetroleumFluidSpec getSpec() {
         return this.spec;
      }

      public Fluid getCandidate() {
         return this.candidate;
      }

      public Fluid getCurrentDefault() {
         return FluidRegistry.getFluid(this.spec.getRegistryName());
      }

      public boolean wasDefaultAtRegistration() {
         return this.defaultAtRegistration;
      }

      public String getOwnerId() {
         return this.ownerId;
      }

      public boolean isCurrentDefaultOwnedByPetroleum() {
         return this.candidate == this.getCurrentDefault();
      }
   }

   private static enum State {
      NEW,
      REGISTERING,
      REGISTERED,
      FAILED;
   }
}
