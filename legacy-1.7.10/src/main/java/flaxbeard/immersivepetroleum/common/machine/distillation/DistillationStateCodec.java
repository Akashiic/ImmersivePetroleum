package flaxbeard.immersivepetroleum.common.machine.distillation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

public final class DistillationStateCodec {
   public static final int CURRENT_VERSION = 2;

   private DistillationStateCodec() {
   }

   public static NBTTagCompound write(DistillationTransactionEngine.MachineState state) {
      if (state == null) {
         throw new IllegalArgumentException("state");
      } else {
         NBTTagCompound tag = new NBTTagCompound();
         tag.setInteger("schema", state.getProcess() != null && state.getProcess().getDefinition() == null ? 1 : 2);
         DistillationFluidState fluids = state.getFluids();
         if (fluids.getInputFluid() != null && fluids.getInputAmount() > 0) {
            NBTTagCompound input = new NBTTagCompound();
            input.setString("fluid", fluids.getInputFluid());
            input.setInteger("amount", fluids.getInputAmount());
            tag.setTag("input", input);
         }

         NBTTagList outputs = new NBTTagList();

         for (Entry<String, Integer> output : fluids.getOutputsSnapshot().entrySet()) {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setString("fluid", output.getKey());
            entry.setInteger("amount", output.getValue());
            outputs.appendTag(entry);
         }

         tag.setTag("outputs", outputs);
         DistillationTransactionEngine.ProcessState process = state.getProcess();
         if (process != null) {
            NBTTagCompound processTag = new NBTTagCompound();
            processTag.setString("recipe", process.getRecipeId());
            processTag.setInteger("tick", process.getProcessTick());
            if (process.getDefinition() != null) {
               processTag.setTag("contract", DistillationRecipeCodec.write(process.getDefinition()));
            }

            tag.setTag("process", processTag);
         }

         return tag;
      }
   }

   public static DistillationTransactionEngine.MachineState read(NBTTagCompound tag, DistillationRecipeBook recipes) {
      if (tag == null) {
         throw new IllegalArgumentException("tag");
      } else if (recipes == null) {
         throw new IllegalArgumentException("recipes");
      } else if (!tag.hasKey("schema", 3)) {
         throw new DistillationStateCodec.InvalidStateException("schema type");
      } else {
         int schema = tag.getInteger("schema");
         if (schema != 1 && schema != 2) {
            throw new DistillationStateCodec.UnsupportedVersionException(schema, 2);
         } else {
            keys(tag, "schema", "input", "outputs", "process");
            type(tag, "outputs", 9);
            DistillationFluidState fluids = new DistillationFluidState();
            if (tag.hasKey("input")) {
               type(tag, "input", 10);
               NBTTagCompound input = tag.getCompoundTag("input");
               keys(input, "fluid", "amount");
               String fluid = fluid(input);
               type(input, "amount", 3);
               int amount = input.getInteger("amount");
               if (amount <= 0 || fluids.fillInput(fluid, amount, false) != amount) {
                  throw new DistillationStateCodec.InvalidStateException("invalid input tank");
               }
            }

            NBTTagList outputs = (NBTTagList)tag.getTag("outputs");
            if (outputs.func_150303_d() != 10 && (outputs.tagCount() != 0 || outputs.func_150303_d() != 0)) {
               throw new DistillationStateCodec.InvalidStateException("output list element type");
            } else if (outputs.tagCount() > fluids.getOutputCapacity()) {
               throw new DistillationStateCodec.InvalidStateException("too many output records");
            } else {
               List<DistillationRecipeSpec.FluidOutput> additions = new ArrayList<>();
               Set<String> seen = new HashSet<>();
               long total = 0L;

               for (int i = 0; i < outputs.tagCount(); i++) {
                  NBTTagCompound entry = outputs.getCompoundTagAt(i);
                  keys(entry, "fluid", "amount");
                  String fluid = fluid(entry);
                  type(entry, "amount", 3);
                  int amount = entry.getInteger("amount");
                  if (amount <= 0 || !seen.add(fluid)) {
                     throw new DistillationStateCodec.InvalidStateException("invalid or duplicate output record");
                  }

                  total += amount;
                  if (total > fluids.getOutputCapacity()) {
                     throw new DistillationStateCodec.InvalidStateException("invalid output tank: capacity exceeded");
                  }

                  additions.add(new DistillationRecipeSpec.FluidOutput(fluid, amount));
               }

               try {
                  fluids.addOutputs(additions);
               } catch (RuntimeException var14) {
                  throw new DistillationStateCodec.InvalidStateException("invalid output tank: " + var14.getMessage());
               }

               DistillationTransactionEngine.MachineState state = new DistillationTransactionEngine.MachineState(fluids);
               if (tag.hasKey("process")) {
                  type(tag, "process", 10);
                  NBTTagCompound process = tag.getCompoundTag("process");
                  keys(process, "recipe", "tick", "contract");
                  type(process, "recipe", 8);
                  type(process, "tick", 3);
                  if (schema == 1 && process.hasKey("contract")) {
                     throw new DistillationStateCodec.InvalidStateException("legacy envelope contains a snapshot");
                  }

                  String recipeId = process.getString("recipe");
                  int tick = process.getInteger("tick");
                  DistillationRecipeSpec recipe;
                  if (schema >= 2) {
                     if (!process.hasKey("contract", 10)) {
                        throw new DistillationStateCodec.InvalidStateException("missing queued contract");
                     }

                     recipe = DistillationRecipeCodec.read(process.getCompoundTag("contract"));
                     if (!recipe.getRecipeId().equals(recipeId)) {
                        throw new DistillationStateCodec.InvalidStateException("queued contract id mismatch");
                     }
                  } else {
                     recipe = recipes.getLegacyById(recipeId);
                  }

                  if (recipe == null) {
                     throw new DistillationStateCodec.InvalidStateException("orphaned recipe " + recipeId);
                  }

                  if (tick < 0 || tick >= recipe.getProcessTime()) {
                     throw new DistillationStateCodec.InvalidStateException("invalid process tick " + tick + " for " + recipeId);
                  }

                  state.restoreProcess(new DistillationTransactionEngine.ProcessState(recipe, tick));
               }

               return state;
            }
         }
      }
   }

   private static void type(NBTTagCompound tag, String name, int expected) {
      if (!tag.hasKey(name, expected)) {
         throw new DistillationStateCodec.InvalidStateException(name + " type");
      }
   }

   private static String fluid(NBTTagCompound tag) {
      type(tag, "fluid", 8);
      String value = tag.getString("fluid");
      if (!value.matches("[a-z0-9_.-]+")) {
         throw new DistillationStateCodec.InvalidStateException("noncanonical fluid identity");
      } else {
         return value;
      }
   }

   private static void keys(NBTTagCompound tag, String... allowed) {
      for (Object name : tag.func_150296_c()) {
         boolean found = false;

         for (String expected : allowed) {
            if (expected.equals(name)) {
               found = true;
               break;
            }
         }

         if (!found) {
            throw new DistillationStateCodec.InvalidStateException("unknown state field " + name);
         }
      }
   }

   public static final class InvalidStateException extends IllegalArgumentException {
      InvalidStateException(String message) {
         super(message);
      }
   }

   public static final class UnsupportedVersionException extends IllegalArgumentException {
      private final int found;
      private final int supported;

      UnsupportedVersionException(int found, int supported) {
         super("Unsupported distillation state schema " + found + "; supported=" + supported);
         this.found = found;
         this.supported = supported;
      }

      public int getFound() {
         return this.found;
      }

      public int getSupported() {
         return this.supported;
      }
   }
}
