package flaxbeard.immersivepetroleum.common.reservoir;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirTypeRegistry;

public final class ReservoirRuntime {
   private static volatile ReservoirTypeRegistry registry = DefaultReservoirTypes.createRegistry();
   private static volatile ReservoirResolver resolver = new ReservoirResolver(registry);

   private ReservoirRuntime() {
   }

   public static ReservoirTypeRegistry getRegistry() {
      return registry;
   }

   public static ReservoirResolver getResolver() {
      return resolver;
   }

   /** Swaps in the reservoir types read from the config folder. Saved reservoirs keep their type ids. */
   public static synchronized void install(ReservoirTypeRegistry loaded) {
      if (loaded == null || loaded.size() == 0) {
         throw new IllegalArgumentException("reservoir registry");
      }
      registry = loaded;
      resolver = new ReservoirResolver(loaded);
   }

   public static void clearCaches() {
      resolver.clearFieldCache();
   }
}
