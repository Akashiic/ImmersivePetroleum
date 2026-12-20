package flaxbeard.immersivepetroleum.common.fluids;

import blusunrize.immersiveengineering.api.energy.DieselHandler;
import net.minecraftforge.fluids.Fluid;

public final class PetroleumFuelIntegration {
   private static boolean registered;

   private PetroleumFuelIntegration() {
   }

   public static synchronized void register() {
      if (!registered) {
         fuel("diesel", 322);
         fuel("diesel_sulfur", 285);
         fuel("kerosene", 208);
         registered = true;
      }
   }

   private static void fuel(String name, int burnTime) {
      Fluid fluid = PetroleumFluids.getByRegistryName(name).getCurrentDefault();
      DieselHandler.registerFuel(fluid, burnTime);
      DieselHandler.registerDrillFuel(fluid);
   }
}
