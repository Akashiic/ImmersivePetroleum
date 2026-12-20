package flaxbeard.immersivepetroleum.common.compat.recipes;

import cpw.mods.fml.common.registry.GameRegistry;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerRecipeSpec;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecipeSpec;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterRecipe;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

public final class PetroleumRecipeView {
   public final PetroleumRecipeView.Family family;
   public final String id;
   public final int energyPerTick;
   public final int ticks;
   public final List<PetroleumRecipeView.FluidPart> inputs;
   public final List<PetroleumRecipeView.FluidPart> outputs;
   public final List<PetroleumRecipeView.ItemPart> ingredients;
   public final List<PetroleumRecipeView.ItemPart> products;

   public PetroleumRecipeView(
      PetroleumRecipeView.Family family,
      String id,
      int energyPerTick,
      int ticks,
      List<PetroleumRecipeView.FluidPart> in,
      List<PetroleumRecipeView.FluidPart> out,
      List<PetroleumRecipeView.ItemPart> ingredients,
      List<PetroleumRecipeView.ItemPart> products
   ) {
      this.family = family;
      this.id = id;
      this.energyPerTick = energyPerTick;
      this.ticks = ticks;
      this.inputs = Collections.unmodifiableList(new ArrayList<>(in));
      this.outputs = Collections.unmodifiableList(new ArrayList<>(out));
      this.ingredients = Collections.unmodifiableList(new ArrayList<>(ingredients));
      this.products = Collections.unmodifiableList(new ArrayList<>(products));
   }

   public static List<PetroleumRecipeView> snapshot(PetroleumRecipeView.Family family) {
      List<PetroleumRecipeView> result = new ArrayList<>();
      if (family == PetroleumRecipeView.Family.DISTILLATION) {
         for (DistillationRecipeSpec r : PetroleumRecipeCompatibility.distillation().getRecipes()) {
            List<PetroleumRecipeView.FluidPart> outputs = new ArrayList<>();
            List<PetroleumRecipeView.ItemPart> products = new ArrayList<>();

            for (DistillationRecipeSpec.FluidOutput f : r.getFluidOutputs()) {
               outputs.add(new PetroleumRecipeView.FluidPart(f.getFluidName(), f.getAmount()));
            }

            for (DistillationRecipeSpec.Byproduct i : r.getByproducts()) {
               products.add(new PetroleumRecipeView.ItemPart(i.getItemId(), i.getCount(), i.getChance()));
            }

            result.add(
               new PetroleumRecipeView(
                  family,
                  r.getRecipeId(),
                  r.getEnergyPerTick(),
                  r.getProcessTime(),
                  Arrays.asList(new PetroleumRecipeView.FluidPart(r.getAcceptedInputFluids(), r.getInputAmount())),
                  outputs,
                  Collections.emptyList(),
                  products
               )
            );
         }
      } else if (family == PetroleumRecipeView.Family.HYDROTREATER) {
         for (HydrotreaterRecipe r : PetroleumRecipeCompatibility.hydrotreater().active()) {
            List<PetroleumRecipeView.FluidPart> inputs = new ArrayList<>();
            inputs.add(new PetroleumRecipeView.FluidPart(r.primary, r.primaryAmount));
            if (r.secondary != null) {
               inputs.add(new PetroleumRecipeView.FluidPart(r.secondary, r.secondaryAmount));
            }

            result.add(
               new PetroleumRecipeView(
                  family,
                  r.id,
                  r.energyPerTick(),
                  r.ticks,
                  inputs,
                  Arrays.asList(new PetroleumRecipeView.FluidPart(r.output, r.outputAmount)),
                  Collections.emptyList(),
                  r.item == null ? Collections.emptyList() : Arrays.asList(new PetroleumRecipeView.ItemPart(r.item, r.itemCount, 1.0))
               )
            );
         }
      } else {
         for (CokerRecipeSpec r : PetroleumRecipeCompatibility.coker().active()) {
            result.add(
               new PetroleumRecipeView(
                  family,
                  r.id,
                  r.energyPerTick,
                  r.processTicks,
                  Arrays.asList(new PetroleumRecipeView.FluidPart(r.washFluid, r.washAmount)),
                  Arrays.asList(new PetroleumRecipeView.FluidPart(r.residueFluid, r.residueAmount)),
                  Arrays.asList(new PetroleumRecipeView.ItemPart(r.inputItem, r.inputMeta, r.inputCount, 1.0)),
                  Arrays.asList(new PetroleumRecipeView.ItemPart(r.outputItem, r.outputMeta, r.outputCount, 1.0))
               )
            );
         }
      }

      return Collections.unmodifiableList(result);
   }

   public static ItemStack item(PetroleumRecipeView.ItemPart part) {
      ItemStack stack = null;
      if ("immersiveengineering:dust_sulfur".equals(part.id)) {
         for (ItemStack candidate : OreDictionary.getOres("dustSulfur")) {
            if (candidate != null && candidate.getItem() != null) {
               stack = candidate.copy();
               break;
            }
         }

         if (stack == null && PetroleumItems.SULFUR_DUST != null) {
            stack = new ItemStack(PetroleumItems.SULFUR_DUST);
         }
      } else {
         int colon = part.id.indexOf(58);
         if (colon > 0) {
            stack = GameRegistry.findItemStack(part.id.substring(0, colon), part.id.substring(colon + 1), part.amount);
         }
      }

      if (stack != null) {
         stack.stackSize = part.amount;
         if (!"immersiveengineering:dust_sulfur".equals(part.id)) {
            stack.setItemDamage(part.metadata);
         }
      }

      return stack;
   }

   public static enum Family {
      DISTILLATION,
      HYDROTREATER,
      COKER;
   }

   public static final class FluidPart {
      public final List<String> alternatives;
      public final int amount;

      public FluidPart(List<String> alternatives, int amount) {
         this.alternatives = Collections.unmodifiableList(new ArrayList<>(alternatives));
         this.amount = amount;
      }

      public FluidPart(String name, int amount) {
         this(Arrays.asList(name), amount);
      }
   }

   public static final class ItemPart {
      public final String id;
      public final int amount;
      public final int metadata;
      public final double chance;

      public ItemPart(String id, int amount, double chance) {
         this(id, 0, amount, chance);
      }

      public ItemPart(String id, int metadata, int amount, double chance) {
         this.id = id;
         this.metadata = metadata;
         this.amount = amount;
         this.chance = chance;
      }
   }
}
