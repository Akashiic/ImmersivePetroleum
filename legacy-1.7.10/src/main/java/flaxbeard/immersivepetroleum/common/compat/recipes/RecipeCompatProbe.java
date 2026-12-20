package flaxbeard.immersivepetroleum.common.compat.recipes;

import cpw.mods.fml.common.Loader;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.diagnostics.RecipeMachineProbe;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecipeSpec;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterRecipe;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import minetweaker.MineTweakerAPI;
import minetweaker.mc1710.MineTweakerRegistry;
import minetweaker.runtime.IScriptIterator;
import minetweaker.runtime.IScriptProvider;
import minetweaker.runtime.providers.ScriptProviderMemory;
import net.minecraft.server.MinecraftServer;

public final class RecipeCompatProbe {
   public static final String PROPERTY = "immersivepetroleum.recipeCompatProbe";

   private RecipeCompatProbe() {
   }

   public static void run(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.recipeCompatProbe", "");
      if (!mode.isEmpty()) {
         if (mode.startsWith("coker-")) {
            CokerScriptProbe.run(server, mode);
         } else if ("verify-machines".equals(mode)) {
            RecipeMachineProbe.finishWithoutScript(server.worldServerForDimension(0));
            server.initiateShutdown();
         } else if (!"server".equals(mode)) {
            throw new IllegalArgumentException("Unknown recipe probe mode " + mode);
         } else if (!Loader.isModLoaded("MineTweaker3")) {
            throw new IllegalStateException("recipe probe requires optional MineTweaker3 profile");
         } else {
            MineTweakerRegistry.getClasses(new ArrayList());
            byte[] original = MineTweakerAPI.tweaker.getScriptData();
            String d = "immersivepetroleum:probe/distillation_v1";
            String h = "immersivepetroleum:probe/hydro_v1";

            try {
               load(
                  "mods.immersivepetroleum.Distillation.addRecipe(\"immersivepetroleum:probe/distillation_v1\", [<liquid:water>*100], [<liquid:water>*40], [<minecraft:stone>], [1.0], 100, 5);\nmods.immersivepetroleum.Hydrotreater.addRecipe(\"immersivepetroleum:probe/hydro_v1\", <liquid:water>*100, null, <liquid:water>*40, <minecraft:stone>*2, 100, 5);\n"
               );
               DistillationRecipeSpec tower = PetroleumRecipeCompatibility.distillation().findForInput("water");
               HydrotreaterRecipe hydro = PetroleumRecipeCompatibility.hydrotreater().find("water");
               require(
                  tower != null
                     && "immersivepetroleum:probe/distillation_v1".equals(tower.getRecipeId())
                     && hydro != null
                     && "immersivepetroleum:probe/hydro_v1".equals(hydro.id),
                  "actual ZenScript add did not reach live catalogs"
               );
               require(
                  PetroleumRecipeView.snapshot(PetroleumRecipeView.Family.DISTILLATION).size() == 3
                     && PetroleumRecipeView.snapshot(PetroleumRecipeView.Family.HYDROTREATER).size() == 4,
                  "browser list did not refresh"
               );
               RecipeMachineProbe.write(server.worldServerForDimension(0));
               verifyReplacementUndo(server, "immersivepetroleum:probe/distillation_v1", "immersivepetroleum:probe/hydro_v1");
               load(
                  "mods.immersivepetroleum.Distillation.removeRecipe(\"immersivepetroleum:distillationtower/oil\");\nmods.immersivepetroleum.Hydrotreater.removeRecipe(\"immersivepetroleum:hydrotreater/sulfur_recovery\");\n"
               );
               require(
                  PetroleumRecipeCompatibility.distillation().findForInput("water") == null
                     && PetroleumRecipeCompatibility.hydrotreater().find("water") == null,
                  "native rollback retained new admissions"
               );
               require(
                  !PetroleumRecipeCompatibility.distillation().isActive("immersivepetroleum:distillationtower/oil")
                     && !PetroleumRecipeCompatibility.hydrotreater().isActive("immersivepetroleum:hydrotreater/sulfur_recovery"),
                  "actual ZenScript remove failed"
               );
               load("");
               require(
                  PetroleumRecipeCompatibility.distillation().isActive("immersivepetroleum:distillationtower/oil")
                     && PetroleumRecipeCompatibility.hydrotreater().isActive("immersivepetroleum:hydrotreater/sulfur_recovery"),
                  "native undo failed"
               );
               ImmersivePetroleum.logger.info("RECIPE_COMPAT_SCRIPT_PASS zenScriptCompiled=true added=2 removed=2 undo=true activeViews=true");
            } finally {
               MineTweakerAPI.tweaker.rollback();
               MineTweakerAPI.tweaker.setScriptProvider(new ScriptProviderMemory(original));
               MineTweakerAPI.tweaker.load();
            }

            if (server != null) {
               server.initiateShutdown();
            }
         }
      }
   }

   private static void verifyReplacementUndo(MinecraftServer server, String d, String h) {
      load(replacementScript(d, h));
      RecipeMachineProbe.verifyAfterRecipeReplacement(server.worldServerForDimension(0));
      String oil = "immersivepetroleum:distillationtower/oil";
      String sulfur = "immersivepetroleum:hydrotreater/sulfur_recovery";
      DistillationRecipeSpec originalTower = PetroleumRecipeCompatibility.distillation().getById(oil);
      HydrotreaterRecipe originalHydro = PetroleumRecipeCompatibility.hydrotreater().get(sulfur);
      require(originalTower != null && originalHydro != null, "native baseline recipes missing");
      load(
         "mods.immersivepetroleum.Distillation.removeRecipe(\""
            + oil
            + "\");\nmods.immersivepetroleum.Hydrotreater.removeRecipe(\""
            + sulfur
            + "\");\n"
            + replacementScript(oil, sulfur)
      );
      require(
         PetroleumRecipeCompatibility.distillation().findForInput("water").getTotalFluidOutput() == 70
            && PetroleumRecipeCompatibility.hydrotreater().find("water").outputAmount == 70,
         "same-ID replacement script failed"
      );
      load("");
      require(
         PetroleumRecipeCompatibility.distillation().getById(oil) == originalTower
            && PetroleumRecipeCompatibility.distillation().findForInput("crudeoil") == originalTower
            && PetroleumRecipeCompatibility.hydrotreater().get(sulfur) == originalHydro
            && PetroleumRecipeCompatibility.hydrotreater().find("diesel_sulfur") == originalHydro,
         "undo restored a later contract instead of the removed definition"
      );
      require(
         PetroleumRecipeCompatibility.distillation().findForInput("water") == null && PetroleumRecipeCompatibility.hydrotreater().find("water") == null,
         "replacement admission leaked after undo"
      );
      ImmersivePetroleum.logger.info("RECIPE_REPLACEMENT_UNDO_PASS sameId=true exactRemovedDefinition=true oldSnapshotsRetained=true");
   }

   private static String replacementScript(String d, String h) {
      return "mods.immersivepetroleum.Distillation.addRecipe(\""
         + d
         + "\", [<liquid:water>*100], [<liquid:water>*70], [<minecraft:diamond>], [1.0], 200, 10);\nmods.immersivepetroleum.Hydrotreater.addRecipe(\""
         + h
         + "\", <liquid:water>*100, null, <liquid:water>*70, <minecraft:diamond>*3, 200, 10);\n";
   }

   static void load(String script) {
      MineTweakerAPI.tweaker.rollback();
      MineTweakerAPI.tweaker.setScriptProvider(new RecipeCompatProbe.Source(script));
      MineTweakerAPI.tweaker.load();
   }

   private static void require(boolean value, String message) {
      if (!value) {
         throw new IllegalStateException("RECIPE_COMPAT_SCRIPT_FAIL " + message);
      }
   }

   private static final class Source implements IScriptProvider {
      final byte[] bytes;

      Source(String script) {
         this.bytes = script.getBytes(StandardCharsets.UTF_8);
      }

      public Iterator<IScriptIterator> getScripts() {
         return Collections.<IScriptIterator>singletonList(new IScriptIterator() {
            boolean next = true;

            public String getGroupName() {
               return "IPRecipeProbe";
            }

            public boolean next() {
               boolean result = this.next;
               this.next = false;
               return result;
            }

            public String getName() {
               return "ip_recipe_probe.zs";
            }

            public InputStream open() {
               return new ByteArrayInputStream(Source.this.bytes);
            }
         }).iterator();
      }
   }
}
