package flaxbeard.immersivepetroleum.common.reservoir;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirBiomeFilter;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirDimensionFilter;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirType;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirTypeRegistry;

public final class DefaultReservoirTypes {
   private DefaultReservoirTypes() {
   }

   public static ReservoirTypeRegistry createRegistry() {
      ReservoirDimensionFilter exceptEnd = new ReservoirDimensionFilter(ReservoirDimensionFilter.Mode.BLACKLIST, 1);
      ReservoirDimensionFilter overworldOnly = new ReservoirDimensionFilter(ReservoirDimensionFilter.Mode.WHITELIST, 0);
      ReservoirBiomeFilter anywhere = ReservoirBiomeFilter.allowAll();
      ReservoirType oil = new ReservoirType(
         "immersivepetroleum:oil", "oil", "immersivepetroleum:crudeoil", 2500000L, 32500000L, 6L, 0L, 40, exceptEnd, anywhere
      );
      ReservoirType aquifer = new ReservoirType(
         "immersivepetroleum:aquifer", "aquifer", "minecraft:water", 5000000L, 10000000L, 25L, 2000000L, 30, overworldOnly, anywhere
      );
      ReservoirType lava = new ReservoirType("immersivepetroleum:lava", "lava", "minecraft:lava", 250000L, 1000000L, 0L, 0L, 30, exceptEnd, anywhere);
      return ReservoirTypeRegistry.of(oil, aquifer, lava);
   }
}
