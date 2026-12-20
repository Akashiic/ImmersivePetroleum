package flaxbeard.immersivepetroleum.common.gui;

import flaxbeard.immersivepetroleum.common.machine.coker.CokerRecipeSpec;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerState;

public final class CokerGuiFields {
   public static final int COUNT = 26;

   private CokerGuiFields() {
   }

   public static int value(CokerState state, int id) {
      if (id == 0) {
         return state.energy;
      } else if (id == 1) {
         return state.water;
      } else if (id == 2) {
         return state.residue;
      } else if (id == 13) {
         return state.quarantined ? 1 : 0;
      } else if (id >= 3 && id <= 12) {
         CokerState.Chamber c = state.chambers[(id - 3) / 5];
         switch ((id - 3) % 5) {
            case 0:
               return c.phase.ordinal();
            case 1:
               return c.input;
            case 2:
               return c.output;
            case 3:
               return c.timer & 65535;
            default:
               return c.fluid;
         }
      } else if (id == 14 || id == 15) {
         return state.chambers[id - 14].timer >>> 16;
      } else if (id >= 16 && id <= 19) {
         CokerRecipeSpec recipe = state.chambers[(id - 16) / 2].recipe;
         int duration = recipe == null ? 60 : recipe.processTicks;
         return id % 2 == 0 ? duration & 65535 : duration >>> 16;
      } else if (id != 20 && id != 21) {
         return 0;
      } else {
         CokerRecipeSpec recipe = state.chambers[id - 20].recipe;
         return recipe == null ? 64 : recipe.capacityUnits;
      }
   }

   public static int timer(int[] fields, int chamber) {
      return join(fields, 6 + chamber * 5, 14 + chamber);
   }

   public static int duration(int[] fields, int chamber) {
      return join(fields, 16 + chamber * 2, 17 + chamber * 2);
   }

   public static int join(int[] fields, int low, int high) {
      return fields[low] & 65535 | (fields[high] & 32767) << 16;
   }

   public static int width(int elapsed, int duration, int pixels) {
      return duration > 0 && elapsed > 0 && pixels > 0 ? (int)((long)Math.min(elapsed, duration) * pixels / duration) : 0;
   }
}
