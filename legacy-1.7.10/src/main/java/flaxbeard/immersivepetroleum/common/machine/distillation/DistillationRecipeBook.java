package flaxbeard.immersivepetroleum.common.machine.distillation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class DistillationRecipeBook {
   private final Map<String, DistillationRecipeSpec> byId = new LinkedHashMap<>();
   private final Map<String, DistillationRecipeSpec> byInput = new LinkedHashMap<>();
   private final Map<String, DistillationRecipeSpec> legacyById = new LinkedHashMap<>();
   private long revision;

   public synchronized void register(DistillationRecipeSpec recipe) {
      if (recipe == null) {
         throw new IllegalArgumentException("recipe");
      } else if (this.byId.containsKey(recipe.getRecipeId())) {
         throw new IllegalArgumentException("duplicate recipe id " + recipe.getRecipeId());
      } else {
         for (String input : recipe.getAcceptedInputFluids()) {
            if (this.byInput.containsKey(input)) {
               throw new IllegalArgumentException("ambiguous distillation input " + input);
            }
         }

         this.byId.put(recipe.getRecipeId(), recipe);
         this.legacyById.put(recipe.getRecipeId(), recipe);

         for (String inputx : recipe.getAcceptedInputFluids()) {
            this.byInput.put(inputx, recipe);
         }

         this.revision++;
      }
   }

   public synchronized boolean deactivate(String id) {
      DistillationRecipeSpec recipe = this.getById(id);
      if (recipe == null) {
         return false;
      } else {
         boolean changed = false;

         for (String input : recipe.getAcceptedInputFluids()) {
            if (this.byInput.get(input) == recipe) {
               this.byInput.remove(input);
               changed = true;
            }
         }

         if (changed) {
            this.revision++;
         }

         return changed;
      }
   }

   public synchronized boolean activate(DistillationRecipeSpec recipe) {
      if (recipe == null) {
         throw new IllegalArgumentException("recipe");
      } else {
         DistillationRecipeSpec existing = this.byId.get(recipe.getRecipeId());
         if (existing == null) {
            this.register(recipe);
            return true;
         } else {
            boolean same = DistillationRecipeCodec.write(existing).equals(DistillationRecipeCodec.write(recipe));
            if (this.isActive(existing.getRecipeId())) {
               if (!same) {
                  throw new IllegalArgumentException("deactivate the active recipe before replacing its contract");
               } else {
                  return false;
               }
            } else {
               for (String input : recipe.getAcceptedInputFluids()) {
                  if (this.byInput.containsKey(input)) {
                     throw new IllegalArgumentException("ambiguous distillation input " + input);
                  }
               }

               DistillationRecipeSpec accepted = same ? existing : recipe;
               this.byId.put(accepted.getRecipeId(), accepted);

               for (String inputx : accepted.getAcceptedInputFluids()) {
                  this.byInput.put(inputx, accepted);
               }

               this.revision++;
               return true;
            }
         }
      }
   }

   public synchronized DistillationRecipeSpec getLegacyById(String id) {
      return id == null ? null : this.legacyById.get(id.toLowerCase(Locale.ENGLISH));
   }

   public synchronized boolean isActive(String id) {
      DistillationRecipeSpec r = this.getById(id);
      return r != null && this.byInput.get(r.getAcceptedInputFluids().get(0)) == r;
   }

   public synchronized long revision() {
      return this.revision;
   }

   public synchronized DistillationRecipeSpec getById(String recipeId) {
      return recipeId == null ? null : this.byId.get(recipeId.toLowerCase(Locale.ENGLISH));
   }

   public synchronized DistillationRecipeSpec findForInput(String fluidName) {
      return fluidName == null ? null : this.byInput.get(fluidName.toLowerCase(Locale.ENGLISH));
   }

   public synchronized List<DistillationRecipeSpec> getRecipes() {
      List<DistillationRecipeSpec> active = new ArrayList<>();

      for (DistillationRecipeSpec recipe : this.byId.values()) {
         if (this.isActive(recipe.getRecipeId())) {
            active.add(recipe);
         }
      }

      return Collections.unmodifiableList(active);
   }

   public static DistillationRecipeBook modernDefaults() {
      DistillationRecipeBook book = new DistillationRecipeBook();
      book.register(
         new DistillationRecipeSpec(
            "immersivepetroleum:distillationtower/oil",
            Arrays.asList("crudeoil", "oil"),
            60,
            Arrays.asList(
               new DistillationRecipeSpec.FluidOutput("naphtha", 15),
               new DistillationRecipeSpec.FluidOutput("kerosene", 20),
               new DistillationRecipeSpec.FluidOutput("diesel_sulfur", 30),
               new DistillationRecipeSpec.FluidOutput("lubricant", 10)
            ),
            Arrays.asList(new DistillationRecipeSpec.Byproduct("immersivepetroleum:bitumen", 1, 0.07)),
            flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleEnergy(flaxbeard.immersivepetroleum.common.PetroleumConfig.distillationEnergyModifier, 1024, flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.distillationTimeModifier, 1)),
            flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.distillationTimeModifier, 1)
         )
      );
      book.register(
         new DistillationRecipeSpec(
            "immersivepetroleum:distillationtower/kerosene",
            Arrays.asList("kerosene"),
            10,
            Arrays.asList(new DistillationRecipeSpec.FluidOutput("benzol", 5), new DistillationRecipeSpec.FluidOutput("diesel_sulfur", 5)),
            Collections.emptyList(),
            flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleEnergy(flaxbeard.immersivepetroleum.common.PetroleumConfig.distillationEnergyModifier, 1024, flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.distillationTimeModifier, 1)),
            flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.distillationTimeModifier, 1)
         )
      );
      return book;
   }
}
