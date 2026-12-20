package flaxbeard.immersivepetroleum.common.molotov;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

public final class MolotovTransactions {
   private static final Set<EntityPlayer> BUSY = Collections.newSetFromMap(new IdentityHashMap<>());

   private MolotovTransactions() {
   }

   public static boolean enter(EntityPlayer p) {
      return BUSY.add(p);
   }

   public static void leave(EntityPlayer p) {
      BUSY.remove(p);
   }

   public static boolean busy(EntityPlayer p) {
      return BUSY.contains(p);
   }

   public static boolean sameHeld(EntityPlayer p, int slot, ItemStack reference, ItemStack snapshot) {
      return p.inventory.currentItem == slot && p.inventory.mainInventory[slot] == reference && ItemStack.areItemStacksEqual(reference, snapshot);
   }

   public static void reserveOne(EntityPlayer p, int slot) {
      ItemStack held = p.inventory.mainInventory[slot];
      if (held.stackSize == 1) {
         p.inventory.mainInventory[slot] = null;
      } else {
         held.stackSize--;
      }

      p.inventory.markDirty();
   }
}
