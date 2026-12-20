package flaxbeard.immersivepetroleum.common.fluids;

import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

/** Null-safe fluid ids: Forge 1.7.10's FluidRegistry.getFluidID(String) throws for an empty or unknown name. */
public final class FluidIds {
   private FluidIds() {
   }

   /** The fluid's registry id, or -1 for null, empty or unknown names. */
   public static int of(String name) {
      if (name == null || name.isEmpty()) {
         return -1;
      }
      Fluid fluid = FluidRegistry.getFluid(name);
      return fluid == null ? -1 : fluid.getID();
   }
}
