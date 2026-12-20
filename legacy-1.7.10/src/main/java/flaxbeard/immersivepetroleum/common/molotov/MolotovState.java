package flaxbeard.immersivepetroleum.common.molotov;

import net.minecraft.nbt.NBTTagCompound;

public final class MolotovState {
   public static final int IGNITION_TICKS = 20;
   public static final int LIFETIME_TICKS = 300;
   private int remaining = 300;
   private NBTTagCompound invalid;

   public int remaining() {
      return this.invalid == null ? this.remaining : 0;
   }

   public boolean isQuarantined() {
      return this.invalid != null;
   }

   public boolean tick(boolean creative) {
      if (this.invalid != null) {
         return false;
      } else {
         if (!creative && this.remaining > 0) {
            this.remaining--;
         }

         return this.remaining == 0;
      }
   }

   public NBTTagCompound write() {
      if (this.invalid != null) {
         return (NBTTagCompound)this.invalid.copy();
      } else {
         NBTTagCompound n = new NBTTagCompound();
         n.setInteger("schema", 1);
         n.setInteger("remaining", this.remaining);
         return n;
      }
   }

   public static MolotovState read(NBTTagCompound n) {
      MolotovState state = new MolotovState();
      if (n != null
         && only(n, "schema", "remaining")
         && n.hasKey("schema", 3)
         && n.getInteger("schema") == 1
         && n.hasKey("remaining", 3)
         && n.getInteger("remaining") >= 0
         && n.getInteger("remaining") <= 300) {
         state.remaining = n.getInteger("remaining");
      } else {
         state.invalid = n == null ? new NBTTagCompound() : (NBTTagCompound)n.copy();
      }

      return state;
   }

   private static boolean only(NBTTagCompound n, String... allowed) {
      for (Object raw : n.func_150296_c()) {
         boolean known = false;
         String key = String.valueOf(raw);

         for (String expected : allowed) {
            if (expected.equals(key)) {
               known = true;
               break;
            }
         }

         if (!known) {
            return false;
         }
      }

      return true;
   }
}
