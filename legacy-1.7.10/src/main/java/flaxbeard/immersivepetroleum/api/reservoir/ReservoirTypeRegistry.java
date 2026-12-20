package flaxbeard.immersivepetroleum.api.reservoir;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.biome.BiomeGenBase;

public final class ReservoirTypeRegistry {
   private final List<ReservoirType> types;
   private final Map<String, ReservoirType> byId;

   public ReservoirTypeRegistry(Collection<ReservoirType> input) {
      if (input == null) {
         throw new IllegalArgumentException("input");
      } else {
         List<ReservoirType> sorted = new ArrayList<>(input);

         for (ReservoirType type : sorted) {
            if (type == null) {
               throw new IllegalArgumentException("null reservoir type");
            }
         }

         Collections.sort(sorted, new Comparator<ReservoirType>() {
            public int compare(ReservoirType left, ReservoirType right) {
               return left.getId().compareTo(right.getId());
            }
         });
         LinkedHashMap<String, ReservoirType> index = new LinkedHashMap<>();

         for (ReservoirType typex : sorted) {
            if (index.put(typex.getId(), typex) != null) {
               throw new IllegalArgumentException("duplicate reservoir type: " + typex.getId());
            }
         }

         this.types = Collections.unmodifiableList(sorted);
         this.byId = Collections.unmodifiableMap(index);
      }
   }

   public static ReservoirTypeRegistry of(ReservoirType... types) {
      if (types == null) {
         throw new IllegalArgumentException("types");
      } else {
         List<ReservoirType> list = new ArrayList<>(types.length);
         Collections.addAll(list, types);
         return new ReservoirTypeRegistry(list);
      }
   }

   public int size() {
      return this.types.size();
   }

   public ReservoirType get(String id) {
      return id == null ? null : this.byId.get(id);
   }

   public List<ReservoirType> getTypes() {
      return this.types;
   }

   public ReservoirType choose(int dimensionId, BiomeGenBase biome, ReservoirGenesisRandom random) {
      if (random == null) {
         throw new IllegalArgumentException("random");
      } else {
         long totalWeight = 0L;

         for (ReservoirType type : this.types) {
            if (type.isValid(dimensionId, biome)) {
               if (Long.MAX_VALUE - totalWeight < type.getWeight()) {
                  throw new IllegalStateException("reservoir weight sum overflow");
               }

               totalWeight += type.getWeight();
            }
         }

         if (totalWeight == 0L) {
            return null;
         } else {
            long ticket = random.nextLong(totalWeight);

            for (ReservoirType typex : this.types) {
               if (typex.isValid(dimensionId, biome)) {
                  if (ticket < typex.getWeight()) {
                     return typex;
                  }

                  ticket -= typex.getWeight();
               }
            }

            throw new IllegalStateException("weighted reservoir selection fell through");
         }
      }
   }
}
