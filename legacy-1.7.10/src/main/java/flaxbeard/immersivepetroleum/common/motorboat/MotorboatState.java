package flaxbeard.immersivepetroleum.common.motorboat;

import net.minecraft.nbt.NBTTagCompound;

public final class MotorboatState {
   public static final int SLOTS = 3;
   public static final int BASE_CAPACITY = 8000;
   public static final int MAX_CAPACITY = 16000;
   private final MotorboatUpgrade[] upgrades = new MotorboatUpgrade[3];
   private final NBTTagCompound[] upgradeTags = new NBTTagCompound[3];
   private String fuel;
   private NBTTagCompound fuelTag;
   private int amount;
   private boolean quarantined;
   private boolean publicationUncertain;
   private String reason = "";
   private NBTTagCompound preserved;

   public boolean isQuarantined() {
      return this.quarantined || this.preserved != null;
   }

   public boolean isPublicationUncertain() {
      return this.publicationUncertain;
   }

   public String reason() {
      return this.reason;
   }

   public void quarantine(String reason) {
      this.quarantined = true;
      this.reason = reason == null ? "unspecified" : reason;
   }

   public void uncertainPublication(String reason) {
      this.publicationUncertain = true;
      this.quarantine(reason);
   }

   public int amount() {
      return this.amount;
   }

   public String fuel() {
      return this.fuel;
   }

   public NBTTagCompound fuelTag() {
      return copy(this.fuelTag);
   }

   public int capacity() {
      return this.has(MotorboatUpgrade.TANK) ? 16000 : 8000;
   }

   public int excess() {
      return Math.max(0, this.amount - this.capacity());
   }

   public MotorboatUpgrade upgrade(int slot) {
      checkSlot(slot);
      return this.upgrades[slot];
   }

   public NBTTagCompound upgradeTag(int slot) {
      checkSlot(slot);
      return copy(this.upgradeTags[slot]);
   }

   public int upgradeMask() {
      int mask = 0;

      for (MotorboatUpgrade upgrade : this.upgrades) {
         if (upgrade != null) {
            mask |= upgrade.bit();
         }
      }

      return mask;
   }

   public boolean has(MotorboatUpgrade upgrade) {
      if (upgrade == null) {
         return false;
      } else {
         for (MotorboatUpgrade installed : this.upgrades) {
            if (installed == upgrade) {
               return true;
            }
         }

         return false;
      }
   }

   public boolean configure(MotorboatUpgrade[] replacement, NBTTagCompound[] tags) {
      if (!this.isQuarantined() && replacement != null && replacement.length == 3 && tags != null && tags.length == 3) {
         int mask = 0;

         for (int i = 0; i < 3; i++) {
            if (replacement[i] == null) {
               if (tags[i] != null) {
                  return false;
               }
            } else {
               int bit = replacement[i].bit();
               if ((mask & bit) != 0) {
                  return false;
               }

               mask |= bit;
            }
         }

         for (int ix = 0; ix < 3; ix++) {
            this.upgrades[ix] = replacement[ix];
            this.upgradeTags[ix] = copy(tags[ix]);
         }

         return true;
      } else {
         return false;
      }
   }

   public int fill(String name, NBTTagCompound tag, int offered, boolean simulate, MotorboatFuels fuels) {
      if (!this.isQuarantined() && offered > 0 && fuels.rate(name) > 0 && (this.amount <= 0 || name.equals(this.fuel) && equal(tag, this.fuelTag))) {
         int accepted = Math.min(offered, Math.max(0, this.capacity() - this.amount));
         if (!simulate && accepted > 0) {
            this.fuel = name;
            this.fuelTag = copy(tag);
            this.amount += accepted;
         }

         return accepted;
      } else {
         return 0;
      }
   }

   public int drain(int offered, boolean simulate) {
      if (!this.isQuarantined() && offered > 0) {
         int taken = Math.min(this.amount, offered);
         if (!simulate) {
            this.amount -= taken;
            if (this.amount == 0) {
               this.fuel = null;
               this.fuelTag = null;
            }
         }

         return taken;
      } else {
         return 0;
      }
   }

   public boolean emergency(MotorboatFuels fuels) {
      return this.has(MotorboatUpgrade.PADDLES) && (this.fuel == null || fuels.rate(this.fuel) == 0 || this.amount < fuels.rate(this.fuel));
   }

   public int consumeForInput(int controls, MotorboatFuels fuels) {
      if (!this.isQuarantined() && (controls & 12) != 0 && !this.emergency(fuels)) {
         int rate = fuels.rate(this.fuel);
         if (rate > 0 && this.amount >= rate) {
            int wanted = (controls & 4) != 0 && (controls & 16) != 0 && this.amount >= rate * 3 ? rate * 3 : rate;
            return this.drain(wanted, false);
         } else {
            return 0;
         }
      } else {
         return 0;
      }
   }

   public NBTTagCompound write() {
      if (this.preserved != null) {
         return copy(this.preserved);
      } else {
         NBTTagCompound out = new NBTTagCompound();
         out.setInteger("schema", 1);
         out.setInteger("amount", this.amount);
         if (this.fuel != null) {
            out.setString("fuel", this.fuel);
         }

         if (this.fuelTag != null) {
            out.setTag("fluidTag", this.fuelTag.copy());
         }

         out.setBoolean("quarantined", this.quarantined);
         out.setBoolean("publicationUncertain", this.publicationUncertain);
         out.setString("reason", this.reason);
         NBTTagCompound inventory = new NBTTagCompound();

         for (int i = 0; i < 3; i++) {
            if (this.upgrades[i] != null) {
               NBTTagCompound slot = new NBTTagCompound();
               slot.setString("upgrade", this.upgrades[i].id);
               if (this.upgradeTags[i] != null) {
                  slot.setTag("tag", this.upgradeTags[i].copy());
               }

               inventory.setTag(Integer.toString(i), slot);
            }
         }

         out.setTag("upgrades", inventory);
         return out;
      }
   }

   public static MotorboatState read(NBTTagCompound tag) {
      MotorboatState state = new MotorboatState();

      try {
         if (tag == null) {
            throw new IllegalArgumentException("missing motorboat state");
         }

         keys(tag, "schema", "amount", "fuel", "fluidTag", "quarantined", "publicationUncertain", "reason", "upgrades");
         type(tag, "schema", 3);
         if (tag.getInteger("schema") != 1) {
            throw new IllegalArgumentException("unknown motorboat schema");
         }

         type(tag, "amount", 3);
         state.amount = tag.getInteger("amount");
         if (state.amount < 0 || state.amount > 16000) {
            throw new IllegalArgumentException("fuel amount");
         }

         if (state.amount > 0) {
            type(tag, "fuel", 8);
            state.fuel = tag.getString("fuel");
            if (!MotorboatFuels.validName(state.fuel)) {
               throw new IllegalArgumentException("fuel identity");
            }
         } else if (tag.hasKey("fuel") || tag.hasKey("fluidTag")) {
            throw new IllegalArgumentException("empty fuel identity");
         }

         if (tag.hasKey("fluidTag")) {
            type(tag, "fluidTag", 10);
            state.fuelTag = copy(tag.getCompoundTag("fluidTag"));
         }

         bool(tag, "quarantined");
         bool(tag, "publicationUncertain");
         type(tag, "reason", 8);
         state.quarantined = tag.getBoolean("quarantined");
         state.publicationUncertain = tag.getBoolean("publicationUncertain");
         state.reason = tag.getString("reason");
         if (state.publicationUncertain && !state.quarantined) {
            throw new IllegalArgumentException("uncertain publication must be quarantined");
         }

         type(tag, "upgrades", 10);
         NBTTagCompound inventory = tag.getCompoundTag("upgrades");
         int mask = 0;

         for (Object raw : inventory.func_150296_c()) {
            String key = (String)raw;
            if (!key.equals("0") && !key.equals("1") && !key.equals("2")) {
               throw new IllegalArgumentException("upgrade slot");
            }

            type(inventory, key, 10);
            int i = Integer.parseInt(key);
            NBTTagCompound slot = inventory.getCompoundTag(key);
            type(slot, "upgrade", 8);
            keys(slot, "upgrade", "tag");
            MotorboatUpgrade upgrade = MotorboatUpgrade.byId(slot.getString("upgrade"));
            if (upgrade == null || (mask & upgrade.bit()) != 0) {
               throw new IllegalArgumentException("unknown/duplicate upgrade");
            }

            mask |= upgrade.bit();
            state.upgrades[i] = upgrade;
            if (slot.hasKey("tag")) {
               type(slot, "tag", 10);
               state.upgradeTags[i] = copy(slot.getCompoundTag("tag"));
            }
         }
      } catch (RuntimeException var10) {
         state.preserved = tag == null ? new NBTTagCompound() : copy(tag);
         state.quarantine("invalid persisted motorboat: " + var10.getMessage());
         state.publicationUncertain = true;
      }

      return state;
   }

   public MotorboatState copy() {
      return read(this.write());
   }

   private static void checkSlot(int slot) {
      if (slot < 0 || slot >= 3) {
         throw new IllegalArgumentException("upgrade slot");
      }
   }

   private static NBTTagCompound copy(NBTTagCompound tag) {
      return tag == null ? null : (NBTTagCompound)tag.copy();
   }

   private static boolean equal(NBTTagCompound a, NBTTagCompound b) {
      return a == null ? b == null : a.equals(b);
   }

   private static void type(NBTTagCompound tag, String key, int type) {
      if (!tag.hasKey(key, type)) {
         throw new IllegalArgumentException(key + " type");
      }
   }

   private static void bool(NBTTagCompound tag, String key) {
      type(tag, key, 1);
      if (tag.getByte(key) < 0 || tag.getByte(key) > 1) {
         throw new IllegalArgumentException(key + " boolean");
      }
   }

   private static void keys(NBTTagCompound tag, String... allowed) {
      for (Object raw : tag.func_150296_c()) {
         boolean known = false;

         for (String key : allowed) {
            if (key.equals(raw)) {
               known = true;
               break;
            }
         }

         if (!known) {
            throw new IllegalArgumentException("unknown state field " + raw);
         }
      }
   }
}
