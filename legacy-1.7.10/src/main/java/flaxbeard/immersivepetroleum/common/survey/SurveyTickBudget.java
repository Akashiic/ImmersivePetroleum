package flaxbeard.immersivepetroleum.common.survey;

import java.util.WeakHashMap;
import net.minecraft.world.WorldServer;

public final class SurveyTickBudget {
   public static final int JOB_STEPS_PER_WORLD_TICK = 16;
   private static final WeakHashMap<WorldServer, SurveyTickBudget.Counter> COUNTERS = new WeakHashMap<>();

   private SurveyTickBudget() {
   }

   public static boolean tryAcquire(WorldServer world) {
      SurveyTickBudget.Counter counter = COUNTERS.get(world);
      if (counter == null) {
         counter = new SurveyTickBudget.Counter();
         COUNTERS.put(world, counter);
      }

      long tick = world.getTotalWorldTime();
      if (counter.tick != tick) {
         counter.tick = tick;
         counter.steps = 0;
      }

      if (counter.steps >= 16) {
         return false;
      } else {
         counter.steps++;
         return true;
      }
   }

   private static final class Counter {
      long tick = Long.MIN_VALUE;
      int steps;

      private Counter() {
      }
   }
}
