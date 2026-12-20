package flaxbeard.immersivepetroleum.common.flarestack;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraftforge.fluids.Fluid;

public final class FlarestackFuels {
   private static final String[] DEFAULTS = new String[]{
      "lubricant", "diesel", "diesel_sulfur", "gasoline", "naphtha", "benzol", "petroleum_gas", "kerosene", "plantoil", "creosote", "ethanol"
   };
   private static volatile Set<String> fuels = validated(DEFAULTS);

   private FlarestackFuels() {
   }

   public static String[] defaults() {
      return (String[])DEFAULTS.clone();
   }

   public static void configure(String[] names) {
      fuels = validated(names);
   }

   public static Set<String> snapshot() {
      return fuels;
   }

   public static boolean accepts(Fluid fluid) {
      return fluid != null && fuels.contains(fluid.getName());
   }

   private static Set<String> validated(String[] names) {
      if (names == null) {
         throw new IllegalArgumentException("null flarestack whitelist");
      } else {
         Set<String> result = new LinkedHashSet<>();

         for (String raw : names) {
            if (raw == null) {
               throw new IllegalArgumentException("null fluid name");
            }

            String name = raw.trim();
            if (name.startsWith("immersivepetroleum:")) {
               name = name.substring("immersivepetroleum:".length());
            }

            if (name.isEmpty() || name.length() > 128 || !name.matches("[a-z0-9_.:-]+")) {
               throw new IllegalArgumentException("invalid fluid name: " + name);
            }

            result.add(name);
         }

         return Collections.unmodifiableSet(result);
      }
   }
}
