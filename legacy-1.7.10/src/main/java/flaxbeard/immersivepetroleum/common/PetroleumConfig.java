package flaxbeard.immersivepetroleum.common;

import flaxbeard.immersivepetroleum.common.flarestack.FlarestackFuels;
import flaxbeard.immersivepetroleum.common.gasgenerator.GasGeneratorFuels;
import java.io.File;
import net.minecraftforge.common.config.Configuration;

public final class PetroleumConfig {
   public static boolean enablePumpjack = true;
   public static boolean enableDistillation = true;
   public static boolean enableDerrick = true;
   public static boolean enableOilTank = true;
   public static boolean enableSeismicSurvey = true;
   public static boolean enableHydrotreater = true;
   public static boolean enableCokerUnit = true;
   public static boolean enableGasGenerator = true;
   public static boolean enableAutoLubricator = true;
   public static boolean enableOilCan = true;
   public static boolean enableMotorboat = true;
   public static String[] motorboatFuels = new String[]{"gasoline,1", "naphtha,2", "benzol,2"};
   public static boolean enableFlarestack = true;
   public static boolean enableProjector = true;
   public static boolean enableMolotov = true;
   public static boolean enableGasolineBottle = true;
   public static int projectorRenderDistance = 64;
   public static int projectorChecksPerTick = 128;
   public static boolean asphaltSpeed = true;
   public static boolean enableMineTweaker = true;
   public static boolean enableNEI = true;
   public static int pumpjackConsumption = 1024;
   public static int pumpjackSpeed = 15;
   public static int derrickConsumption = 512;
   public static double distillationEnergyModifier = 1.0;
   public static double distillationTimeModifier = 1.0;
   public static double cokerEnergyModifier = 1.0;
   public static double cokerTimeModifier = 1.0;
   public static double hydrotreaterEnergyModifier = 1.0;
   public static double hydrotreaterTimeModifier = 1.0;
   public static int pipeColorNormal = 0xA5A5A5;
   public static int pipeColorPerforated = 0x54FF54;
   public static int pipeColorPerforatedFixed = 0xFF515A;
   public static boolean derrickConsoleOldSchool = false;
   public static int derrickTextColorNormal = 0xFF9900;
   public static int derrickTextColorError = 0xEF0000;

   private PetroleumConfig() {
   }

   public static void load(File file) {
      Configuration config = new Configuration(file);
      config.load();
      enablePumpjack = config.get("machines", "enablePumpjack", true, "Allow Pumpjack operation. Disabling preserves blocks and saved state.").getBoolean(true);
      enableDistillation = config.get("machines", "enableDistillation", true, "Allow Distillation Tower operation. Disabling preserves blocks and saved state.")
         .getBoolean(true);
      enableDerrick = config.get("machines", "enableDerrick", true, "Allow Derrick formation and operation. Disabling preserves existing machines and wells.")
         .getBoolean(true);
      enableOilTank = config.get("machines", "enableOilTank", true, "Allow Oil Tank transfers. Disabling preserves registered blocks and stored fluid.")
         .getBoolean(true);
      enableSeismicSurvey = config.get("machines", "enableSeismicSurvey", true, "Allow seismic survey work. Disabling preserves queued work and reports.")
         .getBoolean(true);
      enableHydrotreater = config.get(
            "machines", "enableHydrotreater", true, "Allow Hydrotreater operation. Disabling preserves registered blocks and process state."
         )
         .getBoolean(true);
      enableCokerUnit = config.get("machines", "enableCokerUnit", true, "Allow Coker Unit operation. Disabling preserves registered blocks and chamber state.")
         .getBoolean(true);
      enableGasGenerator = config.get(
            "machines", "enableGasGenerator", true, "Allow Gas Generator operation. Disabling preserves fuel and paid generation state."
         )
         .getBoolean(true);
      GasGeneratorFuels.configure(
         config.get(
               "machines",
               "generatorFuels",
               new String[]{"naphtha,9,256", "gasoline,6,256", "benzol,6,256"},
               "Global Forge fluid name,mB per 20 tick fuel batch,RF per tick. Empty list disables fuels."
            )
            .getStringList()
      );
      enableAutoLubricator = config.get(
            "machines", "enableAutoLubricator", true, "Allow Auto Lubricator operation. Disabling preserves blocks and stored fluid."
         )
         .getBoolean(true);
      enableOilCan = config.get("machines", "enableOilCan", true, "Allow Oil Can use. Disabling preserves registered items and stored fluid.").getBoolean(true);
      enableMotorboat = config.get("machines", "enableMotorboat", true, "Allow Motorboat operation. Disabling preserves registered entities, cargo and fuel.")
         .getBoolean(true);
      motorboatFuels = config.get(
            "machines",
            "motorboatFuels",
            new String[]{"gasoline,1", "naphtha,2", "benzol,2"},
            "Global Forge fluid name,mB per powered tick. Empty list disables fuels."
         )
         .getStringList();
      enableFlarestack = config.get("machines", "enableFlarestack", true, "Allow Flarestack disposal. Disabling preserves registered blocks and stored fluid.")
         .getBoolean(true);
      FlarestackFuels.configure(
         config.get("machines", "flarestackFuels", FlarestackFuels.defaults(), "Global Forge fluid names accepted for disposal. Empty list disables all fuels.")
            .getStringList()
      );
      enableProjector = config.get("tools", "enableProjector", true, "Allow Projector use. Disabling preserves registered items and saved selections.")
         .getBoolean(true);
      enableMolotov = config.get("tools", "enableMolotov", true, "Allow Molotov ignition, launch and fire. Disabling preserves registered items.")
         .getBoolean(true);
      enableGasolineBottle = config.get(
            "tools", "enableGasolineBottle", true, "Allow Gasoline Bottle hand transfers. Disabling preserves registered items and fluid contents."
         )
         .getBoolean(true);
      projectorRenderDistance = config.getInt(
         "projectorRenderDistance", "client", 64, 8, 256, "Maximum distance in blocks at which a loaded projection is drawn."
      );
      projectorChecksPerTick = config.getInt(
         "projectorChecksPerTick", "client", 128, 1, 4096, "Maximum projected cells rechecked per client tick. Pending cells remain visibly pending."
      );
      asphaltSpeed = config.get("miscellaneous", "asphaltSpeed", true, "Apply a 20 percent movement attribute bonus on asphalt surfaces.").getBoolean(true);
      enableMineTweaker = config.get("compatibility", "enableMineTweaker", true, "Register the optional MineTweaker3 recipe API. Requires restart.")
         .getBoolean(true);
      enableNEI = config.get("compatibility", "enableNEI", true, "Register the optional client NEI recipe browser. Requires restart.").getBoolean(true);
      pumpjackConsumption = config.getInt("pumpjack_consumption", "machines", 1024, 0, 16000, "The Flux the Pumpjack requires each tick to pump.");
      pumpjackSpeed = config.getInt("pumpjack_speed", "machines", 15, 1, 1000, "The amount of mB of oil a Pumpjack extracts per tick.");
      derrickConsumption = config.getInt("derrick_consumption", "machines", 512, 0, 16000, "The Flux the Derrick requires each tick to operate.");
      distillationEnergyModifier = modifier(config, "distillationTower_energyModifier", "energy costs of every Distillation Tower recipe");
      distillationTimeModifier = modifier(config, "distillationTower_timeModifier", "time of every Distillation recipe. Recipes never get shorter than 1 tick");
      cokerEnergyModifier = modifier(config, "cokerUnit_energyModifier", "energy costs of every Coker Unit recipe");
      cokerTimeModifier = modifier(config, "cokerUnit_timeModifier", "time of every Coker recipe. Recipes never get shorter than 1 tick");
      hydrotreaterEnergyModifier = modifier(config, "hydrotreater_energyModifier", "energy costs of every High-Pressure Refinery Unit recipe");
      hydrotreaterTimeModifier = modifier(config, "hydrotreater_timeModifier", "time of every High-Pressure Refinery Unit recipe. Recipes never get shorter than 1 tick");
      pipeColorNormal = color(config, "normal_pipe_color", "A5A5A5", "Normal pipe color in the Derrick pipe editor (hex RGB).");
      pipeColorPerforated = color(config, "perforated_pipe_color", "54FF54", "Perforated pipe color in the Derrick pipe editor (hex RGB).");
      pipeColorPerforatedFixed = color(config, "fixed_perforated_pipe_color", "FF515A", "Fixed perforated pipe color in the Derrick pipe editor (hex RGB).");
      derrickConsoleOldSchool = config.getBoolean("old_school", "client", false, "Use the old text style on the Derrick console.");
      derrickTextColorNormal = color(config, "text_color_normal", "FF9900", "Derrick console normal text color (hex RGB).");
      derrickTextColorError = color(config, "text_color_error", "EF0000", "Derrick console error text color (hex RGB).");
      if (config.hasChanged()) {
         config.save();
      }
   }

   private static double modifier(Configuration config, String key, String what) {
      return config.get("machines", key, 1.0, "A modifier to apply to the " + what + ".", 0.0, 1000.0).getDouble(1.0);
   }

   private static int color(Configuration config, String key, String fallback, String comment) {
      String value = config.getString(key, "client", fallback, comment).trim();
      if (value.startsWith("#")) {
         value = value.substring(1);
      }
      try {
         return Integer.parseInt(value, 16) & 0xFFFFFF;
      } catch (NumberFormatException e) {
         return Integer.parseInt(fallback, 16);
      }
   }

   /** Recipe energy after the machine's energy modifier; at least the recipe's tick count, so RF per tick stays at least 1. */
   public static int scaleEnergy(double modifier, int energy, int scaledTicks) {
      long value = Math.round(energy * modifier);
      return (int)Math.max(scaledTicks, Math.min(Integer.MAX_VALUE, value));
   }

   /** Recipe time after the machine's time modifier, never below 1 tick. */
   public static int scaleTime(double modifier, int ticks) {
      long value = Math.round(ticks * modifier);
      return (int)Math.max(1L, Math.min(Integer.MAX_VALUE, value));
   }
}
