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
      if (config.hasChanged()) {
         config.save();
      }
   }
}
