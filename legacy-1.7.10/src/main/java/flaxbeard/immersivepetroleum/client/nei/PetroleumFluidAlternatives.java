package flaxbeard.immersivepetroleum.client.nei;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

public final class PetroleumFluidAlternatives {
   private PetroleumFluidAlternatives() {
   }

   public static List<String> visible(List<String> declared, Predicate<String> registered) {
      if (declared != null && !declared.isEmpty() && registered != null) {
         List<String> result = new ArrayList<>();

         for (String name : declared) {
            if (name == null || name.isEmpty()) {
               throw new IllegalArgumentException("empty fluid identity");
            }

            if (registered.test(name) && !result.contains(name)) {
               result.add(name);
            }
         }

         if (result.isEmpty()) {
            result.add(declared.get(0));
         }

         return Collections.unmodifiableList(result);
      } else {
         throw new IllegalArgumentException("fluid alternatives context");
      }
   }
}
