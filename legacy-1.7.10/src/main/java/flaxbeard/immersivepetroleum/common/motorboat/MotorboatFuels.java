package flaxbeard.immersivepetroleum.common.motorboat;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class MotorboatFuels {
   private final Map<String, Integer> rates;

   public MotorboatFuels(String[] definitions) {
      if (definitions != null && definitions.length <= 256) {
         Map<String, Integer> parsed = new LinkedHashMap<>();

         for (String definition : definitions) {
            if (definition == null) {
               throw new IllegalArgumentException("null motorboat fuel");
            }

            String[] fields = definition.split(",", -1);
            if (fields.length != 2) {
               throw new IllegalArgumentException("motorboat fuel needs fluid,rate");
            }

            String fluid = fields[0].trim();
            int rate = Integer.parseInt(fields[1].trim());
            if (!validName(fluid) || rate < 1 || rate > 16000 || parsed.put(fluid, rate) != null) {
               throw new IllegalArgumentException("motorboat fuel identity/rate");
            }
         }

         this.rates = Collections.unmodifiableMap(parsed);
      } else {
         throw new IllegalArgumentException("motorboat fuel list");
      }
   }

   public static MotorboatFuels defaults() {
      return new MotorboatFuels(new String[]{"gasoline,1", "naphtha,2", "benzol,2"});
   }

   public int rate(String fluid) {
      Integer value = this.rates.get(fluid);
      return value == null ? 0 : value;
   }

   public Map<String, Integer> all() {
      return this.rates;
   }

   static boolean validName(String fluid) {
      return fluid != null && fluid.length() > 0 && fluid.length() <= 128 && fluid.matches("[a-z0-9_.-]+");
   }
}
