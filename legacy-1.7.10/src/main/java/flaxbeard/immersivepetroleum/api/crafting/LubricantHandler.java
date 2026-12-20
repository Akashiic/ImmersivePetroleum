package flaxbeard.immersivepetroleum.api.crafting;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

public final class LubricantHandler {
   private static final Map<String, Integer> LUBRICANTS = new LinkedHashMap<>();

   private LubricantHandler() {
   }

   public static synchronized void register(Fluid fluid, int amount) {
      if (fluid != null && FluidRegistry.getFluid(fluid.getName()) == fluid && amount > 0 && amount <= 21474836) {
         LUBRICANTS.put(fluid.getName(), amount);
      } else {
         throw new IllegalArgumentException("registered fluid and positive lubricant cost required");
      }
   }

   public static synchronized int getLubeAmount(Fluid fluid) {
      Integer value = fluid == null ? null : LUBRICANTS.get(fluid.getName());
      return value == null ? 0 : value;
   }

   public static boolean isValidLube(Fluid fluid) {
      return getLubeAmount(fluid) > 0;
   }

   public static synchronized Map<String, Integer> getRegisteredLubricants() {
      return Collections.unmodifiableMap(new LinkedHashMap<>(LUBRICANTS));
   }
}
