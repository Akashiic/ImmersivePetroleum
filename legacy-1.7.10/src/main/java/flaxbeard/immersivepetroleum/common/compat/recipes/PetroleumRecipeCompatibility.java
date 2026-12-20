package flaxbeard.immersivepetroleum.common.compat.recipes;

import cpw.mods.fml.common.Loader;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerRecipes;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecipeBook;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterRecipes;
import net.minecraft.server.MinecraftServer;

public final class PetroleumRecipeCompatibility {
   private static final DistillationRecipeBook DISTILLATION = DistillationRecipeBook.modernDefaults();
   private static final HydrotreaterRecipes HYDROTREATER = HydrotreaterRecipes.modernDefaults();
   private static final CokerRecipes COKER = CokerRecipes.modernDefaults();
   private static boolean initialized;

   private PetroleumRecipeCompatibility() {
   }

   public static DistillationRecipeBook distillation() {
      return DISTILLATION;
   }

   public static HydrotreaterRecipes hydrotreater() {
      return HYDROTREATER;
   }

   public static CokerRecipes coker() {
      return COKER;
   }

   public static synchronized void register() {
      if (!initialized) {
         if (PetroleumConfig.enableMineTweaker && Loader.isModLoaded("MineTweaker3")) {
            try {
               Class.forName("flaxbeard.immersivepetroleum.common.compat.recipes.PetroleumMineTweaker").getMethod("register").invoke(null);
            } catch (ReflectiveOperationException var1) {
               throw new IllegalStateException("Installed MineTweaker3 recipe adapter could not register", var1);
            }
         }

         initialized = true;
      }
   }

   public static void runProbeIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.recipeCompatProbe", "");
      if (!mode.isEmpty()) {
         if (PetroleumConfig.enableMineTweaker && Loader.isModLoaded("MineTweaker3")) {
            try {
               Class.forName("flaxbeard.immersivepetroleum.common.compat.recipes.RecipeCompatProbe")
                  .getMethod("run", MinecraftServer.class)
                  .invoke(null, server);
            } catch (ReflectiveOperationException var3) {
               throw new IllegalStateException("Recipe compatibility diagnostic failed", var3);
            }
         } else {
            throw new IllegalStateException("Recipe diagnostic requires the enabled optional MineTweaker3 profile");
         }
      }
   }

   public static long revision() {
      return DISTILLATION.revision() + HYDROTREATER.revision() + COKER.revision();
   }
}
