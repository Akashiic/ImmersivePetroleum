package flaxbeard.immersivepetroleum.common.reservoir;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirTypeRegistry;

public final class ReservoirRuntime {
   private static final ReservoirTypeRegistry REGISTRY = DefaultReservoirTypes.createRegistry();
   private static final ReservoirResolver RESOLVER = new ReservoirResolver(REGISTRY);

   private ReservoirRuntime() {
   }

   public static ReservoirTypeRegistry getRegistry() {
      return REGISTRY;
   }

   public static ReservoirResolver getResolver() {
      return RESOLVER;
   }

   public static void clearCaches() {
      RESOLVER.clearFieldCache();
   }
}
