package flaxbeard.immersivepetroleum.common.reservoir;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirBiomeFilter;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirDimensionFilter;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirType;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirTypeRegistry;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.world.biome.BiomeGenBase;

/**
 * Reads reservoir types from {@code config/immersivepetroleum/reservoirs/*.json}, in the same shape as the
 * upstream 1.21.1 datapack files. Dimensions accept numeric ids or {@code minecraft:overworld|the_nether|the_end};
 * biomes accept biome names or {@code #TYPE} for a Forge BiomeDictionary type (the 1.7.10 stand-in for biome tags).
 * A missing folder is created with the upstream defaults; an invalid file is skipped and logged.
 */
public final class ReservoirConfigLoader {
   private static final Charset UTF8 = Charset.forName("UTF-8");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

   private ReservoirConfigLoader() {
   }

   public static ReservoirTypeRegistry load(File configDir) {
      File dir = new File(new File(configDir, "immersivepetroleum"), "reservoirs");
      if (!dir.isDirectory()) {
         writeDefaults(dir);
      }

      File[] files = dir.listFiles();
      List<ReservoirType> types = new ArrayList<>();
      if (files != null) {
         Arrays.sort(files);
         for (File file : files) {
            if (file.isFile() && file.getName().toLowerCase(Locale.ROOT).endsWith(".json")) {
               try {
                  types.add(parse(file));
               } catch (RuntimeException | IOException e) {
                  ImmersivePetroleum.logger.error("Skipping invalid reservoir file {}: {}", new Object[]{file.getName(), e.getMessage()});
               }
            }
         }
      }

      if (types.isEmpty()) {
         ImmersivePetroleum.logger.warn("No valid reservoir files in {}; using the built-in oil, aquifer and lava reservoirs", new Object[]{dir});
         return DefaultReservoirTypes.createRegistry();
      }

      try {
         ReservoirTypeRegistry registry = new ReservoirTypeRegistry(types);
         ImmersivePetroleum.logger.info("Loaded {} reservoir types from {}", new Object[]{registry.size(), dir});
         return registry;
      } catch (IllegalArgumentException e) {
         ImmersivePetroleum.logger.error("Reservoir files conflict ({}); using the built-in reservoirs", new Object[]{e.getMessage()});
         return DefaultReservoirTypes.createRegistry();
      }
   }

   static ReservoirType parse(File file) throws IOException {
      JsonObject json;
      try (Reader reader = new InputStreamReader(new FileInputStream(file), UTF8)) {
         json = new JsonParser().parse(reader).getAsJsonObject();
      }

      String fileName = file.getName().substring(0, file.getName().length() - 5).toLowerCase(Locale.ROOT);
      String name = json.has("name") ? json.get("name").getAsString() : fileName;
      String id = json.has("id") ? json.get("id").getAsString() : "immersivepetroleum:" + name.toLowerCase(Locale.ROOT);
      String fluid = json.get("fluid").getAsString().toLowerCase(Locale.ROOT);
      long minimum = json.get("fluidminimum").getAsLong();
      long capacity = json.get("fluidcapacity").getAsLong();
      long trace = json.has("fluidtrace") ? json.get("fluidtrace").getAsLong() : 0L;
      long equilibrium = json.has("equilibrium") ? json.get("equilibrium").getAsLong() : 0L;
      int weight = json.get("weight").getAsInt();
      return new ReservoirType(
         id, name, fluid, minimum, capacity, trace, equilibrium, weight, dimensions(json.getAsJsonObject("dimensions")), biomes(json.getAsJsonObject("biomes"))
      );
   }

   private static ReservoirDimensionFilter dimensions(JsonObject json) {
      if (json == null) {
         return ReservoirDimensionFilter.allowAll();
      }
      boolean blacklist = json.has("isBlacklist") && json.get("isBlacklist").getAsBoolean();
      JsonArray list = json.has("list") ? json.getAsJsonArray("list") : new JsonArray();
      int[] ids = new int[list.size()];
      for (int i = 0; i < ids.length; i++) {
         ids[i] = dimensionId(list.get(i).getAsString());
      }
      return new ReservoirDimensionFilter(blacklist ? ReservoirDimensionFilter.Mode.BLACKLIST : ReservoirDimensionFilter.Mode.WHITELIST, ids);
   }

   static int dimensionId(String text) {
      String value = text.trim().toLowerCase(Locale.ROOT);
      if ("minecraft:overworld".equals(value) || "overworld".equals(value)) {
         return 0;
      } else if ("minecraft:the_nether".equals(value) || "the_nether".equals(value) || "nether".equals(value)) {
         return -1;
      } else if ("minecraft:the_end".equals(value) || "the_end".equals(value) || "end".equals(value)) {
         return 1;
      }
      try {
         return Integer.parseInt(value);
      } catch (NumberFormatException e) {
         throw new IllegalArgumentException("unknown dimension '" + text + "'");
      }
   }

   private static ReservoirBiomeFilter biomes(JsonObject json) {
      if (json == null) {
         return ReservoirBiomeFilter.allowAll();
      }
      boolean blacklist = json.has("isBlacklist") && json.get("isBlacklist").getAsBoolean();
      JsonArray list = json.has("list") ? json.getAsJsonArray("list") : new JsonArray();
      List<Integer> ids = new ArrayList<>();
      List<String> types = new ArrayList<>();
      for (JsonElement element : list) {
         String value = element.getAsString().trim();
         if (value.startsWith("#")) {
            types.add(value.substring(1).toUpperCase(Locale.ROOT));
         } else {
            ids.add(biomeId(value));
         }
      }
      int[] idArray = new int[ids.size()];
      for (int i = 0; i < idArray.length; i++) {
         idArray[i] = ids.get(i);
      }
      return new ReservoirBiomeFilter(
         blacklist ? ReservoirBiomeFilter.Mode.BLACKLIST : ReservoirBiomeFilter.Mode.WHITELIST, idArray, types.toArray(new String[types.size()])
      );
   }

   private static int biomeId(String value) {
      try {
         return Integer.parseInt(value);
      } catch (NumberFormatException ignored) {
      }
      String wanted = value.contains(":") ? value.substring(value.indexOf(':') + 1) : value;
      wanted = wanted.replace("_", "").replace(" ", "").toLowerCase(Locale.ROOT);
      for (BiomeGenBase biome : BiomeGenBase.getBiomeGenArray()) {
         if (biome != null && biome.biomeName != null && biome.biomeName.replace(" ", "").replace("_", "").toLowerCase(Locale.ROOT).equals(wanted)) {
            return biome.biomeID;
         }
      }
      throw new IllegalArgumentException("unknown biome '" + value + "'");
   }

   private static void writeDefaults(File dir) {
      if (!dir.mkdirs() && !dir.isDirectory()) {
         ImmersivePetroleum.logger.error("Could not create {}", new Object[]{dir});
         return;
      }
      for (ReservoirType type : DefaultReservoirTypes.createRegistry().getTypes()) {
         JsonObject json = new JsonObject();
         json.addProperty("name", type.getName());
         json.addProperty("fluid", type.getFluidId());
         json.addProperty("fluidminimum", type.getMinSize());
         json.addProperty("fluidcapacity", type.getMaxSize());
         json.addProperty("fluidtrace", type.getResidualPerTick());
         json.addProperty("equilibrium", type.getEquilibrium());
         json.addProperty("weight", type.getWeight());
         JsonObject dims = new JsonObject();
         dims.addProperty("isBlacklist", type.getDimensions().getMode() == ReservoirDimensionFilter.Mode.BLACKLIST);
         JsonArray dimList = new JsonArray();
         for (int dim : type.getDimensions().getDimensionIds()) {
            dimList.add(new com.google.gson.JsonPrimitive(dim == 0 ? "minecraft:overworld" : dim == -1 ? "minecraft:the_nether" : dim == 1 ? "minecraft:the_end" : String.valueOf(dim)));
         }
         dims.add("list", dimList);
         json.add("dimensions", dims);
         JsonObject biomes = new JsonObject();
         biomes.addProperty("isBlacklist", false);
         biomes.add("list", new JsonArray());
         json.add("biomes", biomes);
         File out = new File(dir, type.getName() + ".json");
         try (Writer writer = new OutputStreamWriter(new FileOutputStream(out), UTF8)) {
            GSON.toJson(json, writer);
         } catch (IOException e) {
            ImmersivePetroleum.logger.error("Could not write {}: {}", new Object[]{out, e.getMessage()});
         }
      }
   }
}
