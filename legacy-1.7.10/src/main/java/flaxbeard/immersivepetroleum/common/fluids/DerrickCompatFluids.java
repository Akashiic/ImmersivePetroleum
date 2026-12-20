package flaxbeard.immersivepetroleum.common.fluids;

import net.minecraft.util.IIcon;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

public final class DerrickCompatFluids {
   public static final String CONCRETE_NAME = "concrete";
   public static final int CONCRETE_DENSITY = 2400;
   public static final int CONCRETE_VISCOSITY = 4000;
   private static DerrickCompatFluids.ConcreteCompatFluid candidate;
   private static boolean defaultAtRegistration;
   private static String ownerId;
   private static DerrickCompatFluids.State state = DerrickCompatFluids.State.NEW;

   private DerrickCompatFluids() {
   }

   public static synchronized void registerAll() {
      if (state != DerrickCompatFluids.State.REGISTERED) {
         if (state != DerrickCompatFluids.State.NEW) {
            throw new IllegalStateException("Derrick fluid state is " + state);
         } else {
            state = DerrickCompatFluids.State.REGISTERING;

            try {
               candidate = new DerrickCompatFluids.ConcreteCompatFluid();
               defaultAtRegistration = FluidRegistry.registerFluid(candidate);
               ownerId = FluidRegistry.getDefaultFluidName(candidate);
               if (ownerId == null || !ownerId.endsWith(":concrete")) {
                  throw new IllegalStateException("Concrete fluid owner mismatch: " + ownerId);
               } else if (FluidRegistry.getFluid("concrete") == null) {
                  throw new IllegalStateException("Concrete fluid has no global default after registration");
               } else {
                  state = DerrickCompatFluids.State.REGISTERED;
               }
            } catch (RuntimeException var1) {
               state = DerrickCompatFluids.State.FAILED;
               throw var1;
            }
         }
      }
   }

   public static boolean isRegistered() {
      return state == DerrickCompatFluids.State.REGISTERED;
   }

   public static Fluid getCandidate() {
      requireRegistered();
      return candidate;
   }

   public static Fluid getCurrentDefault() {
      requireRegistered();
      return FluidRegistry.getFluid("concrete");
   }

   public static boolean wasDefaultAtRegistration() {
      requireRegistered();
      return defaultAtRegistration;
   }

   public static String getOwnerId() {
      requireRegistered();
      return ownerId;
   }

   public static boolean isCurrentDefaultOwnedByPetroleum() {
      requireRegistered();
      return candidate == getCurrentDefault();
   }

   private static void requireRegistered() {
      if (state != DerrickCompatFluids.State.REGISTERED) {
         throw new IllegalStateException("Derrick compatibility fluids are not registered: " + state);
      }
   }

   private static final class ConcreteCompatFluid extends Fluid {
      private ConcreteCompatFluid() {
         super("concrete");
         this.setDensity(2400);
         this.setViscosity(4000);
         this.setUnlocalizedName("immersivepetroleum.concrete");
      }

      public int getColor() {
         return 9079426;
      }

      public IIcon getStillIcon() {
         IIcon icon = super.getStillIcon();
         return icon != null ? icon : FluidRegistry.WATER.getStillIcon();
      }

      public IIcon getFlowingIcon() {
         IIcon icon = super.getFlowingIcon();
         return icon != null ? icon : FluidRegistry.WATER.getFlowingIcon();
      }
   }

   private static enum State {
      NEW,
      REGISTERING,
      REGISTERED,
      FAILED;
   }
}
