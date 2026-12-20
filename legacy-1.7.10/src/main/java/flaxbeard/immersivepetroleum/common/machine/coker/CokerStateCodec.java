package flaxbeard.immersivepetroleum.common.machine.coker;

import net.minecraft.nbt.NBTTagCompound;

public final class CokerStateCodec {
   private CokerStateCodec() {
   }

   public static NBTTagCompound write(CokerState state) {
      NBTTagCompound tag = new NBTTagCompound();
      tag.setInteger("version", 2);
      tag.setInteger("energy", state.energy);
      tag.setInteger("water", state.water);
      tag.setString("inputFluid", state.inputFluid);
      tag.setInteger("residue", state.residue);
      tag.setString("outputFluid", state.outputFluid);
      tag.setInteger("pendingFluid", state.pendingFluid);
      tag.setInteger("pendingItems", state.pendingItems);
      tag.setInteger("pendingItemChamber", state.pendingItemChamber);
      tag.setBoolean("quarantined", state.quarantined);
      tag.setString("reason", state.reason);

      for (int i = 0; i < 2; i++) {
         CokerState.Chamber c = state.chambers[i];
         NBTTagCompound chamber = new NBTTagCompound();
         chamber.setInteger("phase", c.phase.ordinal());
         chamber.setString("recipe", c.recipe == null ? "" : c.recipe.id);
         if (c.recipe != null) {
            chamber.setTag("contract", CokerRecipeCodec.write(c.recipe));
         }

         chamber.setInteger("input", c.input);
         chamber.setInteger("output", c.output);
         chamber.setInteger("timer", c.timer);
         chamber.setInteger("fluid", c.fluid);
         chamber.setInteger("batchUnits", c.batchUnits);
         tag.setTag("chamber" + i, chamber);
      }

      return tag;
   }

   public static CokerState read(NBTTagCompound tag) {
      if (tag == null) {
         throw new IllegalArgumentException("Coker state missing");
      } else {
         int version = integer(tag, "version", 1, 2);
         if (version == 1) {
            CokerRecipeCodec.knownKeys(
               tag,
               "version",
               "energy",
               "water",
               "residue",
               "pendingFluid",
               "pendingItems",
               "pendingItemChamber",
               "quarantined",
               "reason",
               "chamber0",
               "chamber1"
            );
         } else {
            CokerRecipeCodec.knownKeys(
               tag,
               "version",
               "energy",
               "water",
               "inputFluid",
               "residue",
               "outputFluid",
               "pendingFluid",
               "pendingItems",
               "pendingItemChamber",
               "quarantined",
               "reason",
               "chamber0",
               "chamber1"
            );
         }

         CokerState state = new CokerState();
         state.energy = integer(tag, "energy", 0, 24000);
         state.water = integer(tag, "water", 0, 16000);
         state.residue = integer(tag, "residue", 0, 16000);
         state.pendingFluid = integer(tag, "pendingFluid", 0, 250);
         require(state.residue + state.pendingFluid <= 16000, "reserved output buffer overflow");
         state.pendingItems = integer(tag, "pendingItems", 0, 64);
         state.pendingItemChamber = integer(tag, "pendingItemChamber", -1, 1);
         if (tag.hasKey("quarantined", 1) && tag.getByte("quarantined") >= 0 && tag.getByte("quarantined") <= 1) {
            state.quarantined = tag.getBoolean("quarantined");
            state.reason = CokerRecipeCodec.text(tag, "reason");
            if (state.pendingItems == 0 != (state.pendingItemChamber == -1)) {
               throw new IllegalArgumentException("Coker reservation owner");
            } else if (version != 1
               || (state.pendingItems == 0 || state.pendingItems == 2) && (state.quarantined || state.pendingItems <= 0 && state.pendingFluid <= 0)) {
               if (version == 2) {
                  state.inputFluid = fluid(tag, "inputFluid");
                  state.outputFluid = fluid(tag, "outputFluid");
                  if (!state.quarantined && (state.pendingItems > 0 || state.pendingFluid > 0)) {
                     state.quarantine("unsettled Coker publication restored from snapshot");
                  }
               }

               for (int i = 0; i < 2; i++) {
                  readChamber(tag, state, i, version);
               }

               return state;
            } else {
               throw new IllegalArgumentException("legacy Coker reservation");
            }
         } else {
            throw new IllegalArgumentException("Coker quarantine flag");
         }
      }
   }

   private static void readChamber(NBTTagCompound root, CokerState state, int id, int version) {
      if (!root.hasKey("chamber" + id, 10)) {
         throw new IllegalArgumentException("Coker chamber type");
      } else {
         NBTTagCompound tag = root.getCompoundTag("chamber" + id);
         if (version == 1) {
            CokerRecipeCodec.knownKeys(tag, "phase", "recipe", "input", "output", "timer", "fluid");
         } else {
            CokerRecipeCodec.knownKeys(tag, "phase", "recipe", "contract", "input", "output", "timer", "fluid", "batchUnits");
         }

         CokerState.Chamber c = state.chambers[id];
         c.phase = CokerState.Phase.values()[integer(tag, "phase", 0, 4)];
         String recipeId = CokerRecipeCodec.text(tag, "recipe");
         if (!recipeId.isEmpty()) {
            if (version == 1) {
               if (!"immersivepetroleum:coking/petcoke".equals(recipeId)) {
                  throw new IllegalArgumentException("unknown legacy Coker recipe");
               }

               c.recipe = CokerRecipeSpec.modernDefault();
            } else {
               if (!tag.hasKey("contract", 10)) {
                  throw new IllegalArgumentException("Coker contract missing/type");
               }

               c.recipe = CokerRecipeCodec.read(tag.getCompoundTag("contract"));
               if (!recipeId.equals(c.recipe.id)) {
                  throw new IllegalArgumentException("Coker contract identity mismatch");
               }
            }
         } else if (tag.hasKey("contract")) {
            throw new IllegalArgumentException("orphan Coker contract");
         }

         c.input = integer(tag, "input", 0, 64);
         c.output = integer(tag, "output", 0, 64);
         c.fluid = integer(tag, "fluid", 0, 8000);
         c.timer = integer(tag, "timer", 0, c.recipe == null ? 0 : Math.max(4, c.recipe.processTicks - 1));
         c.batchUnits = version == 1 ? (c.phase.ordinal() >= 3 ? c.output : 0) : integer(tag, "batchUnits", 0, 64);
         if (version == 1 && c.phase == CokerState.Phase.DUMPING) {
            c.batchUnits = Math.max(c.output + (state.pendingItemChamber == id ? 1 : 0), (c.fluid + 125 - 1) / 125);
         }

         int capacity = c.recipe == null ? 64 : c.recipe.capacityUnits;
         if (c.total() > capacity || c.batchUnits > capacity) {
            throw new IllegalArgumentException("Coker chamber capacity");
         } else if (c.recipe == null) {
            if (c.phase != CokerState.Phase.STANDBY || c.total() != 0 || c.timer != 0 || c.fluid != 0 || c.batchUnits != 0 || state.pendingItemChamber == id) {
               throw new IllegalArgumentException("Coker ownerless chamber state");
            }
         } else if (state.pendingItemChamber != id || state.pendingItems == c.recipe.outputCount && c.phase == CokerState.Phase.DUMPING) {
            switch (c.phase) {
               case STANDBY:
                  require(c.total() == 0 && c.timer == 0 && c.fluid == 0 && c.batchUnits == 0, "standby");
                  break;
               case PROCESSING:
                  require(c.batchUnits == 0 && c.timer < c.recipe.processTicks, "processing clock");
                  if (!state.quarantined) {
                     require((c.input > 0 || c.timer == 0) && c.fluid <= c.output * c.recipe.residueAmount, "processing material balance");
                  }
                  break;
               case DRAIN_RESIDUE:
                  require(c.input == 0 && c.timer == 0 && c.batchUnits == 0, "residue phase");
                  if (!state.quarantined) {
                     require(c.output > 0 && c.fluid <= c.output * c.recipe.residueAmount, "residue material balance");
                  }
                  break;
               case FLOODING:
                  require(c.input == 0 && c.timer <= 1 && c.batchUnits > 0, "flooding phase");
                  require(c.fluid <= c.batchUnits * c.recipe.washAmount, "flooding fluid bound");
                  if (!state.quarantined) {
                     require(c.batchUnits == c.output && c.output > 0, "flooding batch");
                  }
                  break;
               case DUMPING:
                  require(c.input == 0 && c.timer <= 4 && c.batchUnits > 0, "dumping phase");
                  require(c.output + (state.pendingItemChamber == id ? 1 : 0) <= c.batchUnits, "dumping batch ownership");
                  require(c.fluid <= c.batchUnits * c.recipe.washAmount, "dumping fluid bound");
                  if (!state.quarantined) {
                     require(c.output > 0 || c.fluid > 0, "completed chamber not cleared");
                  }

                  if (version == 1 && !state.quarantined) {
                     require(c.output > 0 && c.fluid <= c.output * 125, "legacy dumping balance");
                  }
                  break;
               default:
                  throw new IllegalArgumentException("Coker phase");
            }
         } else {
            throw new IllegalArgumentException("Coker pending item contract");
         }
      }
   }

   private static void require(boolean condition, String detail) {
      if (!condition) {
         throw new IllegalArgumentException("Coker " + detail);
      }
   }

   private static int integer(NBTTagCompound tag, String key, int min, int max) {
      int value = CokerRecipeCodec.integer(tag, key);
      if (value >= min && value <= max) {
         return value;
      } else {
         throw new IllegalArgumentException("Coker " + key + " range");
      }
   }

   private static String fluid(NBTTagCompound tag, String key) {
      String value = CokerRecipeCodec.text(tag, key);
      if (!value.matches("[a-z0-9_.:/-]+")) {
         throw new IllegalArgumentException("Coker fluid identity");
      } else {
         return value;
      }
   }
}
