package flaxbeard.immersivepetroleum.api.reservoir;

import java.util.Arrays;
import java.util.Locale;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

public final class ReservoirBiomeFilter {
   private static final ReservoirBiomeFilter ALLOW_ALL = new ReservoirBiomeFilter(ReservoirBiomeFilter.Mode.WHITELIST, new int[0], new String[0]);
   private final ReservoirBiomeFilter.Mode mode;
   private final int[] biomeIds;
   private final String[] dictionaryTypes;

   public ReservoirBiomeFilter(ReservoirBiomeFilter.Mode mode, int[] biomeIds, String[] dictionaryTypes) {
      if (mode == null) {
         throw new IllegalArgumentException("mode");
      } else {
         this.mode = mode;
         this.biomeIds = normalizeIds(biomeIds);
         this.dictionaryTypes = normalizeTypes(dictionaryTypes);
      }
   }

   public static ReservoirBiomeFilter allowAll() {
      return ALLOW_ALL;
   }

   public ReservoirBiomeFilter.Mode getMode() {
      return this.mode;
   }

   public int[] getBiomeIds() {
      return (int[])this.biomeIds.clone();
   }

   public String[] getDictionaryTypes() {
      return (String[])this.dictionaryTypes.clone();
   }

   public boolean isValid(BiomeGenBase biome) {
      if (this.biomeIds.length == 0 && this.dictionaryTypes.length == 0) {
         return true;
      } else if (biome == null) {
         return false;
      } else {
         boolean matched = Arrays.binarySearch(this.biomeIds, biome.biomeID) >= 0 || this.matchesType(biome);
         return this.mode == ReservoirBiomeFilter.Mode.BLACKLIST ? !matched : matched;
      }
   }

   private boolean matchesType(BiomeGenBase biome) {
      if (this.dictionaryTypes.length == 0) {
         return false;
      } else {
         Type[] types = BiomeDictionary.getTypesForBiome(biome);

         for (Type type : types) {
            if (type != null && Arrays.binarySearch(this.dictionaryTypes, type.name()) >= 0) {
               return true;
            }
         }

         return false;
      }
   }

   private static int[] normalizeIds(int[] input) {
      if (input != null && input.length != 0) {
         int[] sorted = (int[])input.clone();
         Arrays.sort(sorted);
         int unique = 1;

         for (int i = 1; i < sorted.length; i++) {
            if (sorted[i] != sorted[unique - 1]) {
               sorted[unique++] = sorted[i];
            }
         }

         return unique == sorted.length ? sorted : Arrays.copyOf(sorted, unique);
      } else {
         return new int[0];
      }
   }

   private static String[] normalizeTypes(String[] input) {
      if (input != null && input.length != 0) {
         String[] normalized = new String[input.length];

         for (int i = 0; i < input.length; i++) {
            String value = input[i] == null ? "" : input[i].trim().toUpperCase(Locale.ROOT);
            if (value.startsWith("#")) {
               value = value.substring(1);
            }

            if (value.isEmpty() || value.indexOf(32) >= 0) {
               throw new IllegalArgumentException("dictionaryTypes[" + i + "]");
            }

            normalized[i] = value;
         }

         Arrays.sort((Object[])normalized);
         int unique = 1;

         for (int i = 1; i < normalized.length; i++) {
            if (!normalized[i].equals(normalized[unique - 1])) {
               normalized[unique++] = normalized[i];
            }
         }

         return unique == normalized.length ? normalized : Arrays.copyOf(normalized, unique);
      } else {
         return new String[0];
      }
   }

   public static enum Mode {
      WHITELIST,
      BLACKLIST;
   }
}
