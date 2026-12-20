package flaxbeard.immersivepetroleum.common.motorboat;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayer;

final class MotorboatTransactions {
   private static final Set<EntityPlayer> ACTIVE = Collections.newSetFromMap(new IdentityHashMap<>());

   private MotorboatTransactions() {
   }

   static synchronized boolean begin(EntityPlayer player) {
      return player != null && ACTIVE.add(player);
   }

   static synchronized void end(EntityPlayer player) {
      ACTIVE.remove(player);
   }

   static synchronized boolean active(EntityPlayer player) {
      return ACTIVE.contains(player);
   }

   static synchronized void clear() {
      ACTIVE.clear();
   }
}
