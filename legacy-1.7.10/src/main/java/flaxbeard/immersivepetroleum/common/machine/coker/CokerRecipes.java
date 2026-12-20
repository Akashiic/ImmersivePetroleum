package flaxbeard.immersivepetroleum.common.machine.coker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CokerRecipes {
   private final Map<String, CokerRecipeSpec> definitions = new LinkedHashMap<>();
   private final Map<String, CokerRecipeSpec> admission = new LinkedHashMap<>();
   private long revision;

   public static CokerRecipes modernDefaults() {
      CokerRecipes recipes = new CokerRecipes();
      recipes.register(CokerRecipeSpec.modernDefault().withConfiguredModifiers());
      return recipes;
   }

   public synchronized void register(CokerRecipeSpec recipe) {
      if (recipe == null) {
         throw new IllegalArgumentException("recipe");
      } else if (this.definitions.containsKey(recipe.id)) {
         throw new IllegalArgumentException("duplicate Coker recipe ID");
      } else if (this.admission.containsKey(key(recipe))) {
         throw new IllegalArgumentException("ambiguous Coker input and washing fluid");
      } else {
         this.definitions.put(recipe.id, recipe);
         this.admission.put(key(recipe), recipe);
         this.revision++;
      }
   }

   public synchronized boolean activate(CokerRecipeSpec recipe) {
      if (recipe == null) {
         throw new IllegalArgumentException("recipe");
      } else {
         CokerRecipeSpec old = this.definitions.get(recipe.id);
         if (old == null) {
            this.register(recipe);
            return true;
         } else if (this.isActive(old.id)) {
            if (!old.equals(recipe)) {
               throw new IllegalArgumentException("remove active Coker recipe before replacing it");
            } else {
               return false;
            }
         } else if (this.admission.containsKey(key(recipe))) {
            throw new IllegalArgumentException("ambiguous Coker input and washing fluid");
         } else {
            CokerRecipeSpec accepted = old.equals(recipe) ? old : recipe;
            this.definitions.put(recipe.id, accepted);
            this.admission.put(key(accepted), accepted);
            this.revision++;
            return true;
         }
      }
   }

   public synchronized boolean deactivate(String id) {
      CokerRecipeSpec recipe = this.definitions.get(id);
      if (recipe != null && this.admission.get(key(recipe)) == recipe) {
         this.admission.remove(key(recipe));
         this.revision++;
         return true;
      } else {
         return false;
      }
   }

   public synchronized CokerRecipeSpec get(String id) {
      return this.definitions.get(id);
   }

   public synchronized boolean isActive(String id) {
      CokerRecipeSpec recipe = this.definitions.get(id);
      return recipe != null && this.admission.get(key(recipe)) == recipe;
   }

   public synchronized CokerRecipeSpec find(String item, int metadata, String washingFluid) {
      return item != null && washingFluid != null ? this.admission.get(key(item, metadata, washingFluid)) : null;
   }

   public synchronized boolean acceptsItem(String item, int metadata) {
      for (CokerRecipeSpec recipe : this.admission.values()) {
         if (recipe.inputItem.equals(item) && recipe.inputMeta == metadata) {
            return true;
         }
      }

      return false;
   }

   public synchronized boolean acceptsWash(String fluid) {
      for (CokerRecipeSpec recipe : this.admission.values()) {
         if (recipe.washFluid.equals(fluid)) {
            return true;
         }
      }

      return false;
   }

   public synchronized List<CokerRecipeSpec> active() {
      List<CokerRecipeSpec> recipes = new ArrayList<>();

      for (CokerRecipeSpec recipe : this.definitions.values()) {
         if (this.isActive(recipe.id)) {
            recipes.add(recipe);
         }
      }

      return Collections.unmodifiableList(recipes);
   }

   public synchronized long revision() {
      return this.revision;
   }

   private static String key(CokerRecipeSpec recipe) {
      return key(recipe.inputItem, recipe.inputMeta, recipe.washFluid);
   }

   private static String key(String item, int metadata, String washingFluid) {
      return item + "@" + metadata + "#" + washingFluid;
   }
}
