package flaxbeard.immersivepetroleum.common.machine.distillation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class DistillationTransactionEngine {
   private DistillationTransactionEngine() {
   }

   private static DistillationTransactionEngine.Result result(
      DistillationTransactionEngine.Status status,
      int energy,
      int tick,
      boolean started,
      boolean completed,
      boolean uncertain,
      List<DistillationTransactionEngine.ProducedItem> byproducts,
      String detail
   ) {
      List<DistillationTransactionEngine.ProducedItem> safe = byproducts == null
         ? Collections.emptyList()
         : Collections.unmodifiableList(new ArrayList<>(byproducts));
      return new DistillationTransactionEngine.Result(status, energy, tick, started, completed, uncertain, safe, detail);
   }

   private static DistillationTransactionEngine.Result idle(DistillationTransactionEngine.Status status, DistillationTransactionEngine.MachineState state) {
      int tick = state.getProcess() == null ? 0 : state.getProcess().getProcessTick();
      return result(status, 0, tick, false, false, false, null, null);
   }

   public static DistillationTransactionEngine.Result runTick(
      boolean enabled,
      DistillationRecipeBook recipes,
      DistillationTransactionEngine.EnergyAccount energy,
      DistillationTransactionEngine.MachineState state,
      DistillationTransactionEngine.ChanceSource chanceSource
   ) {
      if (recipes == null) {
         throw new IllegalArgumentException("recipes");
      } else if (energy == null) {
         throw new IllegalArgumentException("energy");
      } else if (state == null) {
         throw new IllegalArgumentException("state");
      } else if (chanceSource == null) {
         throw new IllegalArgumentException("chanceSource");
      } else if (!enabled) {
         return idle(DistillationTransactionEngine.Status.DISABLED, state);
      } else {
         boolean started = false;
         DistillationRecipeSpec recipe;
         if (state.process == null) {
            DistillationFluidState fluids = state.fluids;
            String inputFluid = fluids.getInputFluid();
            if (inputFluid == null || fluids.getInputAmount() <= 0) {
               return idle(DistillationTransactionEngine.Status.NO_INPUT, state);
            }

            recipe = recipes.findForInput(inputFluid);
            if (recipe == null) {
               return idle(DistillationTransactionEngine.Status.NO_RECIPE, state);
            }

            if (fluids.getInputAmount() < recipe.getInputAmount()) {
               return idle(DistillationTransactionEngine.Status.INSUFFICIENT_INPUT, state);
            }

            int stored = safeStored(energy);
            if (stored < 0) {
               return uncertainEnergy(DistillationTransactionEngine.Status.ENERGY_PROTOCOL_ERROR, state, 0, "energy getStored failed or returned negative");
            }

            if (stored <= 0 || stored < recipe.getEnergyPerTick()) {
               return idle(DistillationTransactionEngine.Status.NO_ENERGY, state);
            }

            state.process = new DistillationTransactionEngine.ProcessState(recipe, 0);
            started = true;
         } else {
            recipe = state.process.definition != null ? state.process.definition : recipes.getLegacyById(state.process.getRecipeId());
            if (recipe == null) {
               state.process = null;
               return result(DistillationTransactionEngine.Status.RECIPE_MISSING, 0, 0, false, false, false, null, "queued recipe no longer exists");
            }

            state.process.definition = recipe;
         }

         DistillationFluidState fluidsx = state.fluids;
         if (recipe.acceptsInput(fluidsx.getInputFluid()) && fluidsx.getInputAmount() >= recipe.getInputAmount()) {
            int energyPerTick = recipe.getEnergyPerTick();
            DistillationTransactionEngine.EnergyProbe probe = probeEnergy(energy, energyPerTick);
            if (probe.failure != null) {
               return result(probe.failure, 0, state.process.getProcessTick(), started, false, probe.uncertain, null, probe.detail);
            } else if (probe.amount < energyPerTick) {
               return result(DistillationTransactionEngine.Status.NO_ENERGY, 0, state.process.getProcessTick(), started, false, false, null, null);
            } else {
               DistillationTransactionEngine.RollResult preflightRoll = rollByproducts(recipe, chanceSource);
               if (preflightRoll.failure != null) {
                  return result(preflightRoll.failure, 0, state.process.getProcessTick(), started, false, false, null, preflightRoll.detail);
               } else if (!fluidsx.canAccept(recipe.getFluidOutputs())) {
                  return result(DistillationTransactionEngine.Status.OUTPUT_BLOCKED, 0, state.process.getProcessTick(), started, false, false, null, null);
               } else {
                  DistillationTransactionEngine.EnergyProbe commit = commitEnergy(energy, energyPerTick);
                  if (commit.failure != null) {
                     return result(commit.failure, commit.amount, state.process.getProcessTick(), started, false, commit.uncertain, null, commit.detail);
                  } else if (commit.amount != energyPerTick) {
                     DistillationTransactionEngine.EnergyRollback rollback = restoreEnergy(energy, commit.amount);
                     return !rollback.success
                        ? result(
                           DistillationTransactionEngine.Status.ENERGY_RESTORE_FAILED,
                           commit.amount,
                           state.process.getProcessTick(),
                           started,
                           false,
                           true,
                           null,
                           "partial commit rollback failed: " + rollback.detail
                        )
                        : result(
                           DistillationTransactionEngine.Status.ENERGY_COMMIT_FAILED,
                           0,
                           state.process.getProcessTick(),
                           started,
                           false,
                           false,
                           null,
                           "energy changed after preflight"
                        );
                  } else {
                     int nextTick = state.process.getProcessTick() + 1;
                     List<DistillationTransactionEngine.ProducedItem> produced = Collections.emptyList();
                     if (nextTick >= recipe.getProcessTime()) {
                        DistillationTransactionEngine.RollResult roll = rollByproducts(recipe, chanceSource);
                        if (roll.failure != null) {
                           DistillationTransactionEngine.EnergyRollback rollback = restoreEnergy(energy, commit.amount);
                           if (!rollback.success) {
                              return result(
                                 DistillationTransactionEngine.Status.ENERGY_RESTORE_FAILED,
                                 commit.amount,
                                 state.process.getProcessTick(),
                                 started,
                                 false,
                                 true,
                                 null,
                                 roll.detail + "; energy rollback failed: " + rollback.detail
                              );
                           }

                           return result(roll.failure, 0, state.process.getProcessTick(), started, false, false, null, roll.detail);
                        }

                        produced = roll.items;
                     }

                     state.process.processTick = nextTick;
                     if (nextTick < recipe.getProcessTime()) {
                        return result(DistillationTransactionEngine.Status.ACTIVE, commit.amount, nextTick, started, false, false, null, null);
                     } else {
                        String inputFluidx = fluidsx.getInputFluid();
                        int drained = fluidsx.drainInput(inputFluidx, recipe.getInputAmount(), false);
                        if (drained != recipe.getInputAmount()) {
                           if (drained > 0) {
                              fluidsx.fillInput(inputFluidx, drained, false);
                           }

                           DistillationTransactionEngine.EnergyRollback rollback = restoreEnergy(energy, commit.amount);
                           if (!rollback.success) {
                              return result(
                                 DistillationTransactionEngine.Status.ENERGY_RESTORE_FAILED,
                                 commit.amount,
                                 state.process.getProcessTick(),
                                 started,
                                 false,
                                 true,
                                 null,
                                 "input changed during completion; energy rollback failed: " + rollback.detail
                              );
                           } else {
                              state.process.processTick--;
                              return result(
                                 DistillationTransactionEngine.Status.INPUT_CHANGED,
                                 0,
                                 state.process.getProcessTick(),
                                 started,
                                 false,
                                 false,
                                 null,
                                 "input changed during completion"
                              );
                           }
                        } else {
                           fluidsx.addOutputs(recipe.getFluidOutputs());
                           state.process = null;
                           return result(DistillationTransactionEngine.Status.COMPLETED, commit.amount, nextTick, started, true, false, produced, null);
                        }
                     }
                  }
               }
            }
         } else {
            return result(
               DistillationTransactionEngine.Status.INPUT_CHANGED,
               0,
               state.process.getProcessTick(),
               started,
               false,
               false,
               null,
               "queued input no longer satisfies recipe"
            );
         }
      }
   }

   private static int safeStored(DistillationTransactionEngine.EnergyAccount energy) {
      try {
         return energy.getStored();
      } catch (RuntimeException var2) {
         return -1;
      }
   }

   private static DistillationTransactionEngine.EnergyProbe probeEnergy(DistillationTransactionEngine.EnergyAccount energy, int requested) {
      try {
         int value = energy.extract(requested, true);
         return value >= 0 && value <= requested
            ? DistillationTransactionEngine.EnergyProbe.success(value)
            : DistillationTransactionEngine.EnergyProbe.failure(
               DistillationTransactionEngine.Status.ENERGY_PROTOCOL_ERROR, true, "energy simulate returned impossible value " + value
            );
      } catch (RuntimeException var3) {
         return DistillationTransactionEngine.EnergyProbe.failure(
            DistillationTransactionEngine.Status.ENERGY_PROTOCOL_ERROR, true, "energy simulate threw " + var3.getClass().getSimpleName()
         );
      }
   }

   private static DistillationTransactionEngine.EnergyProbe commitEnergy(DistillationTransactionEngine.EnergyAccount energy, int requested) {
      try {
         int value = energy.extract(requested, false);
         return value >= 0 && value <= requested
            ? DistillationTransactionEngine.EnergyProbe.success(value)
            : DistillationTransactionEngine.EnergyProbe.failure(
               DistillationTransactionEngine.Status.ENERGY_PROTOCOL_ERROR, true, "energy execute returned impossible value " + value
            );
      } catch (RuntimeException var3) {
         return DistillationTransactionEngine.EnergyProbe.failure(
            DistillationTransactionEngine.Status.ENERGY_PROTOCOL_ERROR, true, "energy execute threw " + var3.getClass().getSimpleName()
         );
      }
   }

   private static DistillationTransactionEngine.EnergyRollback restoreEnergy(DistillationTransactionEngine.EnergyAccount energy, int amount) {
      if (amount <= 0) {
         return DistillationTransactionEngine.EnergyRollback.success();
      } else {
         try {
            energy.restore(amount);
            return DistillationTransactionEngine.EnergyRollback.success();
         } catch (RuntimeException var3) {
            return DistillationTransactionEngine.EnergyRollback.failure("restore threw " + var3.getClass().getSimpleName());
         }
      }
   }

   private static DistillationTransactionEngine.RollResult rollByproducts(
      DistillationRecipeSpec recipe, DistillationTransactionEngine.ChanceSource chanceSource
   ) {
      List<DistillationTransactionEngine.ProducedItem> produced = new ArrayList<>();

      for (DistillationRecipeSpec.Byproduct byproduct : recipe.getByproducts()) {
         double roll;
         try {
            roll = chanceSource.nextUnit();
         } catch (RuntimeException var8) {
            return DistillationTransactionEngine.RollResult.failure(
               DistillationTransactionEngine.Status.RNG_PROTOCOL_ERROR, "chance source threw " + var8.getClass().getSimpleName()
            );
         }

         if (Double.isNaN(roll) || Double.isInfinite(roll) || roll < 0.0 || roll >= 1.0) {
            return DistillationTransactionEngine.RollResult.failure(
               DistillationTransactionEngine.Status.RNG_PROTOCOL_ERROR, "chance source returned invalid value " + roll
            );
         }

         if (roll <= byproduct.getChance()) {
            produced.add(new DistillationTransactionEngine.ProducedItem(byproduct.getItemId(), byproduct.getCount()));
         }
      }

      return DistillationTransactionEngine.RollResult.success(produced);
   }

   private static DistillationTransactionEngine.Result uncertainEnergy(
      DistillationTransactionEngine.Status status, DistillationTransactionEngine.MachineState state, int consumed, String detail
   ) {
      int tick = state.getProcess() == null ? 0 : state.getProcess().getProcessTick();
      return result(status, consumed, tick, false, false, true, null, detail);
   }

   public interface ChanceSource {
      double nextUnit();
   }

   public interface EnergyAccount {
      int getStored();

      int extract(int var1, boolean var2);

      void restore(int var1);
   }

   private static final class EnergyProbe {
      final int amount;
      final DistillationTransactionEngine.Status failure;
      final boolean uncertain;
      final String detail;

      private EnergyProbe(int amount, DistillationTransactionEngine.Status failure, boolean uncertain, String detail) {
         this.amount = amount;
         this.failure = failure;
         this.uncertain = uncertain;
         this.detail = detail;
      }

      static DistillationTransactionEngine.EnergyProbe success(int amount) {
         return new DistillationTransactionEngine.EnergyProbe(amount, null, false, null);
      }

      static DistillationTransactionEngine.EnergyProbe failure(DistillationTransactionEngine.Status status, boolean uncertain, String detail) {
         return new DistillationTransactionEngine.EnergyProbe(0, status, uncertain, detail);
      }
   }

   private static final class EnergyRollback {
      final boolean success;
      final String detail;

      private EnergyRollback(boolean success, String detail) {
         this.success = success;
         this.detail = detail;
      }

      static DistillationTransactionEngine.EnergyRollback success() {
         return new DistillationTransactionEngine.EnergyRollback(true, null);
      }

      static DistillationTransactionEngine.EnergyRollback failure(String detail) {
         return new DistillationTransactionEngine.EnergyRollback(false, detail);
      }
   }

   public static final class MachineState {
      private final DistillationFluidState fluids;
      private DistillationTransactionEngine.ProcessState process;

      public MachineState(DistillationFluidState fluids) {
         if (fluids == null) {
            throw new IllegalArgumentException("fluids");
         } else {
            this.fluids = fluids;
         }
      }

      public DistillationFluidState getFluids() {
         return this.fluids;
      }

      public DistillationTransactionEngine.ProcessState getProcess() {
         return this.process;
      }

      public boolean hasProcess() {
         return this.process != null;
      }

      public void restoreProcess(DistillationTransactionEngine.ProcessState process) {
         this.process = process;
      }
   }

   public static final class ProcessState {
      private final String recipeId;
      private int processTick;
      private DistillationRecipeSpec definition;

      public ProcessState(String recipeId, int processTick) {
         if (recipeId == null || recipeId.isEmpty()) {
            throw new IllegalArgumentException("recipeId");
         } else if (processTick < 0) {
            throw new IllegalArgumentException("processTick");
         } else {
            this.recipeId = recipeId;
            this.processTick = processTick;
         }
      }

      public String getRecipeId() {
         return this.recipeId;
      }

      public int getProcessTick() {
         return this.processTick;
      }

      public DistillationRecipeSpec getDefinition() {
         return this.definition;
      }

      public ProcessState(DistillationRecipeSpec recipe, int processTick) {
         this(recipe.getRecipeId(), processTick);
         this.definition = recipe;
      }
   }

   public static final class ProducedItem {
      private final String itemId;
      private final int count;

      ProducedItem(String itemId, int count) {
         this.itemId = itemId;
         this.count = count;
      }

      public String getItemId() {
         return this.itemId;
      }

      public int getCount() {
         return this.count;
      }
   }

   public static final class Result {
      private final DistillationTransactionEngine.Status status;
      private final int energyConsumed;
      private final int processTick;
      private final boolean started;
      private final boolean completed;
      private final boolean uncertainMutation;
      private final List<DistillationTransactionEngine.ProducedItem> byproducts;
      private final String detail;

      private Result(
         DistillationTransactionEngine.Status status,
         int energyConsumed,
         int processTick,
         boolean started,
         boolean completed,
         boolean uncertainMutation,
         List<DistillationTransactionEngine.ProducedItem> byproducts,
         String detail
      ) {
         this.status = status;
         this.energyConsumed = energyConsumed;
         this.processTick = processTick;
         this.started = started;
         this.completed = completed;
         this.uncertainMutation = uncertainMutation;
         this.byproducts = byproducts;
         this.detail = detail;
      }

      public DistillationTransactionEngine.Status getStatus() {
         return this.status;
      }

      public int getEnergyConsumed() {
         return this.energyConsumed;
      }

      public int getProcessTick() {
         return this.processTick;
      }

      public boolean didStart() {
         return this.started;
      }

      public boolean didComplete() {
         return this.completed;
      }

      public boolean hasUncertainMutation() {
         return this.uncertainMutation;
      }

      public List<DistillationTransactionEngine.ProducedItem> getByproducts() {
         return this.byproducts;
      }

      public String getDetail() {
         return this.detail;
      }
   }

   private static final class RollResult {
      final List<DistillationTransactionEngine.ProducedItem> items;
      final DistillationTransactionEngine.Status failure;
      final String detail;

      private RollResult(List<DistillationTransactionEngine.ProducedItem> items, DistillationTransactionEngine.Status failure, String detail) {
         this.items = items;
         this.failure = failure;
         this.detail = detail;
      }

      static DistillationTransactionEngine.RollResult success(List<DistillationTransactionEngine.ProducedItem> items) {
         return new DistillationTransactionEngine.RollResult(items, null, null);
      }

      static DistillationTransactionEngine.RollResult failure(DistillationTransactionEngine.Status failure, String detail) {
         return new DistillationTransactionEngine.RollResult(Collections.emptyList(), failure, detail);
      }
   }

   public static enum Status {
      ACTIVE,
      COMPLETED,
      DISABLED,
      NO_INPUT,
      NO_RECIPE,
      INSUFFICIENT_INPUT,
      NO_ENERGY,
      OUTPUT_BLOCKED,
      RECIPE_MISSING,
      INPUT_CHANGED,
      ENERGY_COMMIT_FAILED,
      ENERGY_RESTORE_FAILED,
      ENERGY_PROTOCOL_ERROR,
      RNG_PROTOCOL_ERROR;
   }
}
