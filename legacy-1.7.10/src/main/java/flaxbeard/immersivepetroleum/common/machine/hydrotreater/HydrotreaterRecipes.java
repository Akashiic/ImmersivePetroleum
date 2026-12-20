package flaxbeard.immersivepetroleum.common.machine.hydrotreater;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class HydrotreaterRecipes {
   private final Map<String, HydrotreaterRecipe> entries = new LinkedHashMap<>();
   private final Map<String, HydrotreaterRecipe> primary = new LinkedHashMap<>();
   private final Map<String, HydrotreaterRecipe> legacy = new LinkedHashMap<>();
   private long revision;

   public synchronized void register(HydrotreaterRecipe recipe) {
      if (recipe != null && !this.entries.containsKey(recipe.id) && !this.primary.containsKey(recipe.primary)) {
         this.entries.put(recipe.id, recipe);
         this.primary.put(recipe.primary, recipe);
         this.legacy.put(recipe.id, recipe);
         this.revision++;
      } else {
         throw new IllegalArgumentException("duplicate or ambiguous Hydrotreater recipe");
      }
   }

   public synchronized boolean deactivate(String id) {
      HydrotreaterRecipe recipe = this.entries.get(id);
      if (recipe != null && this.primary.get(recipe.primary) == recipe) {
         this.primary.remove(recipe.primary);
         this.revision++;
         return true;
      } else {
         return false;
      }
   }

   public synchronized boolean activate(HydrotreaterRecipe recipe) {
      if (recipe == null) {
         throw new IllegalArgumentException("recipe");
      } else {
         HydrotreaterRecipe old = this.entries.get(recipe.id);
         if (old == null) {
            this.register(recipe);
            return true;
         } else {
            boolean same = HydrotreaterRecipeCodec.write(old).equals(HydrotreaterRecipeCodec.write(recipe));
            if (this.isActive(old.id)) {
               if (!same) {
                  throw new IllegalArgumentException("deactivate the active recipe before replacing its contract");
               } else {
                  return false;
               }
            } else if (this.primary.containsKey(recipe.primary)) {
               throw new IllegalArgumentException("ambiguous hydrotreater input " + recipe.primary);
            } else {
               HydrotreaterRecipe accepted = same ? old : recipe;
               this.entries.put(accepted.id, accepted);
               this.primary.put(accepted.primary, accepted);
               this.revision++;
               return true;
            }
         }
      }
   }

   public synchronized HydrotreaterRecipe getLegacy(String id) {
      return this.legacy.get(id);
   }

   public synchronized List<HydrotreaterRecipe> legacyDefinitions() {
      return Collections.unmodifiableList(new ArrayList<>(this.legacy.values()));
   }

   public synchronized boolean isActive(String id) {
      HydrotreaterRecipe r = this.entries.get(id);
      return r != null && this.primary.get(r.primary) == r;
   }

   public synchronized long revision() {
      return this.revision;
   }

   public synchronized List<HydrotreaterRecipe> active() {
      return Collections.unmodifiableList(new ArrayList<>(this.primary.values()));
   }

   public synchronized HydrotreaterRecipe get(String id) {
      return this.entries.get(id);
   }

   public synchronized HydrotreaterRecipe find(String fluid) {
      return this.primary.get(fluid);
   }

   public synchronized boolean accepts(int tank, String fluid) {
      if (tank == 0) {
         return this.primary.containsKey(fluid);
      } else {
         if (tank == 1 && fluid != null) {
            for (HydrotreaterRecipe recipe : this.primary.values()) {
               if (fluid.equals(recipe.secondary)) {
                  return true;
               }
            }
         }

         return false;
      }
   }

   public synchronized List<HydrotreaterRecipe> all() {
      return Collections.unmodifiableList(new ArrayList<>(this.entries.values()));
   }

   public static HydrotreaterRecipes modernDefaults() {
      HydrotreaterRecipes book = new HydrotreaterRecipes();
      book.register(
         new HydrotreaterRecipe(
            "immersivepetroleum:hydrotreater/sulfur_recovery",
            "diesel_sulfur",
            1000,
            "water",
            500,
            "diesel",
            1000,
            "immersiveengineering:dust_sulfur",
            5,
            flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleEnergy(flaxbeard.immersivepetroleum.common.PetroleumConfig.hydrotreaterEnergyModifier, 8000, flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.hydrotreaterTimeModifier, 100)),
            flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.hydrotreaterTimeModifier, 100)
         )
      );
      book.register(
         new HydrotreaterRecipe(
            "immersivepetroleum:hydrotreater/lubricant_cracking",
            "lubricant",
            2000,
            "water",
            500,
            "diesel_sulfur",
            2000,
            "immersivepetroleum:paraffin_wax",
            2,
            flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleEnergy(flaxbeard.immersivepetroleum.common.PetroleumConfig.hydrotreaterEnergyModifier, 256000, flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.hydrotreaterTimeModifier, 400)),
            flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.hydrotreaterTimeModifier, 400)
         )
      );
      book.register(
         new HydrotreaterRecipe("immersivepetroleum:hydrotreater/naphtha_cracking", "naphtha", 1500, "water", 500, "petroleum_gas", 2000, null, 0, flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleEnergy(flaxbeard.immersivepetroleum.common.PetroleumConfig.hydrotreaterEnergyModifier, 192000, flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.hydrotreaterTimeModifier, 300)), flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.hydrotreaterTimeModifier, 300))
      );
      return book;
   }
}
