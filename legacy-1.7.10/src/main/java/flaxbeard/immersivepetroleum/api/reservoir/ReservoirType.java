package flaxbeard.immersivepetroleum.api.reservoir;

import java.util.Locale;
import net.minecraft.world.biome.BiomeGenBase;

public final class ReservoirType {
   private final String id;
   private final String name;
   private final String fluidId;
   private final long minSize;
   private final long maxSize;
   private final long residualPerTick;
   private final long equilibrium;
   private final int weight;
   private final ReservoirDimensionFilter dimensions;
   private final ReservoirBiomeFilter biomes;

   public ReservoirType(
      String id,
      String name,
      String fluidId,
      long minSize,
      long maxSize,
      long residualPerTick,
      long equilibrium,
      int weight,
      ReservoirDimensionFilter dimensions,
      ReservoirBiomeFilter biomes
   ) {
      this.id = canonicalId(id, "id");
      this.name = requireText(name, "name");
      this.fluidId = canonicalId(fluidId, "fluidId");
      if (minSize < 0L || minSize > 4294967295L) {
         throw new IllegalArgumentException("minSize");
      } else if (maxSize < minSize || maxSize > 4294967295L) {
         throw new IllegalArgumentException("maxSize");
      } else if (residualPerTick < 0L || residualPerTick > 4294967295L) {
         throw new IllegalArgumentException("residualPerTick");
      } else if (equilibrium < 0L || equilibrium > maxSize) {
         throw new IllegalArgumentException("equilibrium");
      } else if (weight <= 0) {
         throw new IllegalArgumentException("weight");
      } else {
         this.minSize = minSize;
         this.maxSize = maxSize;
         this.residualPerTick = residualPerTick;
         this.equilibrium = equilibrium;
         this.weight = weight;
         this.dimensions = dimensions == null ? ReservoirDimensionFilter.allowAll() : dimensions;
         this.biomes = biomes == null ? ReservoirBiomeFilter.allowAll() : biomes;
      }
   }

   public String getId() {
      return this.id;
   }

   public String getName() {
      return this.name;
   }

   public String getFluidId() {
      return this.fluidId;
   }

   public long getMinSize() {
      return this.minSize;
   }

   public long getMaxSize() {
      return this.maxSize;
   }

   public long getResidualPerTick() {
      return this.residualPerTick;
   }

   public long getEquilibrium() {
      return this.equilibrium;
   }

   public int getWeight() {
      return this.weight;
   }

   public ReservoirDimensionFilter getDimensions() {
      return this.dimensions;
   }

   public ReservoirBiomeFilter getBiomes() {
      return this.biomes;
   }

   public boolean isValid(int dimensionId, BiomeGenBase biome) {
      return this.dimensions.isValid(dimensionId) && this.biomes.isValid(biome);
   }

   public static String canonicalId(String value, String fieldName) {
      String text = requireText(value, fieldName);
      if (!text.equals(text.toLowerCase(Locale.ROOT))) {
         throw new IllegalArgumentException(fieldName + " must be lowercase");
      } else {
         int colon = text.indexOf(58);
         if (colon > 0 && colon == text.lastIndexOf(58) && colon != text.length() - 1) {
            validatePart(text, 0, colon, true, fieldName);
            validatePart(text, colon + 1, text.length(), false, fieldName);
            return text;
         } else {
            throw new IllegalArgumentException(fieldName + " must be namespace:path");
         }
      }
   }

   private static void validatePart(String value, int start, int end, boolean namespace, String fieldName) {
      for (int i = start; i < end; i++) {
         char c = value.charAt(i);
         boolean valid = c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.' || !namespace && c == '/';
         if (!valid) {
            throw new IllegalArgumentException(fieldName + " contains invalid character: " + c);
         }
      }
   }

   private static String requireText(String value, String fieldName) {
      if (value == null) {
         throw new IllegalArgumentException(fieldName);
      } else {
         String text = value.trim();
         if (text.isEmpty()) {
            throw new IllegalArgumentException(fieldName);
         } else {
            return text;
         }
      }
   }

   @Override
   public String toString() {
      return this.id;
   }
}
