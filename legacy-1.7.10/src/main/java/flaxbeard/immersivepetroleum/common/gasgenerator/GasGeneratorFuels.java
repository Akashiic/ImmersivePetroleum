package flaxbeard.immersivepetroleum.common.gasgenerator;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraftforge.fluids.Fluid;

public final class GasGeneratorFuels {
   private static volatile Map<String, GasGeneratorFuels.Fuel> FUELS = Collections.emptyMap();

   private GasGeneratorFuels() {
   }

   public static synchronized void register(String name, int batchUse, int flux) {
      if (name != null && !name.isEmpty() && name.length() <= 128 && batchUse >= 1 && batchUse <= 8000 && flux >= 1) {
         Map<String, GasGeneratorFuels.Fuel> copy = new LinkedHashMap<>(FUELS);
         copy.put(name, new GasGeneratorFuels.Fuel(batchUse, flux));
         FUELS = Collections.unmodifiableMap(copy);
      } else {
         throw new IllegalArgumentException("generator fuel");
      }
   }

   public static synchronized void configure(String[] definitions) {
      if (definitions == null) {
         throw new IllegalArgumentException("generator fuel definitions");
      } else {
         Map<String, GasGeneratorFuels.Fuel> next = new LinkedHashMap<>();

         for (String definition : definitions) {
            if (definition != null && !definition.trim().isEmpty()) {
               String[] parts = definition.split(",", -1);
               if (parts.length != 3) {
                  throw new IllegalArgumentException("generator fuel format");
               }

               String name = parts[0].trim();
               if (name.startsWith("immersivepetroleum:")) {
                  name = name.substring("immersivepetroleum:".length());
               }

               int use = Integer.parseInt(parts[1].trim());
               int flux = Integer.parseInt(parts[2].trim());
               if (name.isEmpty() || name.length() > 128 || use < 1 || use > 8000 || flux < 1 || next.containsKey(name)) {
                  throw new IllegalArgumentException("generator fuel bounds/duplicate");
               }

               next.put(name, new GasGeneratorFuels.Fuel(use, flux));
            }
         }

         FUELS = Collections.unmodifiableMap(next);
      }
   }

   public static GasGeneratorFuels.Fuel get(Fluid fluid) {
      return fluid == null ? null : FUELS.get(fluid.getName());
   }

   public static Map<String, GasGeneratorFuels.Fuel> snapshot() {
      return Collections.unmodifiableMap(new LinkedHashMap<>(FUELS));
   }

   static {
      register("naphtha", 9, 256);
      register("gasoline", 6, 256);
      register("benzol", 6, 256);
   }

   public static final class Fuel {
      public final int batchUse;
      public final int flux;

      private Fuel(int batchUse, int flux) {
         this.batchUse = batchUse;
         this.flux = flux;
      }
   }
}
