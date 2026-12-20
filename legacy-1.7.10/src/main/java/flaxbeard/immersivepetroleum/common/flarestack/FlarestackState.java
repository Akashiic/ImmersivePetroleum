package flaxbeard.immersivepetroleum.common.flarestack;

import net.minecraft.nbt.NBTTagCompound;

public final class FlarestackState {
   public static final int CAPACITY = 250;
   private int amount;
   private int drained;
   private String fluid = "";
   private NBTTagCompound fluidTag;
   private boolean inverted;
   private boolean active;
   private long revision;

   public int getAmount() {
      return this.amount;
   }

   public int getDrained() {
      return this.drained;
   }

   public String getFluid() {
      return this.fluid;
   }

   public NBTTagCompound getFluidTag() {
      return this.fluidTag == null ? null : (NBTTagCompound)this.fluidTag.copy();
   }

   public boolean isInverted() {
      return this.inverted;
   }

   public boolean isActive() {
      return this.active;
   }

   public long getRevision() {
      return this.revision;
   }

   public void invert() {
      this.inverted = !this.inverted;
      this.revision++;
   }

   public int fill(String name, NBTTagCompound tag, int offered, boolean execute) {
      if (offered > 0 && name != null && !name.isEmpty() && name.length() <= 128) {
         if (this.amount <= 0 || this.fluid.equals(name) && (this.fluidTag == null ? tag == null : this.fluidTag.equals(tag))) {
            int accepted = Math.min(offered, 250 - this.amount);
            if (execute && accepted > 0) {
               this.fluid = name;
               this.fluidTag = tag == null ? null : (NBTTagCompound)tag.copy();
               this.amount += accepted;
               this.revision++;
            }

            return accepted;
         } else {
            return 0;
         }
      } else {
         return 0;
      }
   }

   public int drain(int requested, boolean execute) {
      int moved = Math.max(0, Math.min(requested, this.amount));
      if (execute && moved > 0) {
         this.amount -= moved;
         if (this.amount == 0) {
            this.fluid = "";
            this.fluidTag = null;
         }

         this.revision++;
      }

      return moved;
   }

   public static int disposalForSignal(int strength, boolean inverted) {
      if (strength >= 0 && strength <= 15) {
         return (int)(250.0F * ((inverted ? 15 - strength : strength) / 15.0F));
      } else {
         throw new IllegalArgumentException("redstone strength");
      }
   }

   public int tick(int strength, boolean enabled) {
      int requested = disposalForSignal(strength, this.inverted);
      boolean last = this.active;
      this.active = false;
      int consumed = enabled ? this.drain(requested, true) : 0;
      if (consumed > 0) {
         this.drained = consumed;
         this.active = true;
         this.revision++;
      } else if (last) {
         this.revision++;
      }

      return consumed;
   }

   public NBTTagCompound write() {
      NBTTagCompound n = new NBTTagCompound();
      n.setInteger("schema", 1);
      n.setInteger("amount", this.amount);
      n.setInteger("drained", this.drained);
      n.setString("fluid", this.fluid);
      n.setBoolean("inverted", this.inverted);
      n.setBoolean("active", this.active);
      if (this.fluidTag != null) {
         n.setTag("fluidTag", this.fluidTag.copy());
      }

      return n;
   }

   public static FlarestackState read(NBTTagCompound n) {
      if (n != null && integer(n, "schema", 1, 1) == 1) {
         strictKeys(n, "schema", "amount", "drained", "fluid", "inverted", "active", "fluidTag");
         FlarestackState s = new FlarestackState();
         s.amount = integer(n, "amount", 0, 250);
         s.drained = integer(n, "drained", 0, 250);
         s.inverted = bool(n, "inverted");
         s.active = bool(n, "active");
         if (n.hasKey("fluid", 8) && n.getString("fluid").length() <= 128) {
            s.fluid = n.getString("fluid");
            if (s.amount == 0 != s.fluid.isEmpty()) {
               throw new IllegalArgumentException("fluid amount");
            } else {
               if (n.hasKey("fluidTag")) {
                  if (!n.hasKey("fluidTag", 10) || s.amount == 0) {
                     throw new IllegalArgumentException("fluid tag");
                  }

                  s.fluidTag = (NBTTagCompound)n.getCompoundTag("fluidTag").copy();
               }

               if (s.active && s.drained == 0) {
                  throw new IllegalArgumentException("active without disposal");
               } else {
                  return s;
               }
            }
         } else {
            throw new IllegalArgumentException("fluid");
         }
      } else {
         throw new IllegalArgumentException("schema");
      }
   }

   static void strictKeys(NBTTagCompound n, String... allowed) {
      for (Object raw : n.func_150296_c()) {
         String key = (String)raw;
         boolean found = false;

         for (String expected : allowed) {
            if (expected.equals(key)) {
               found = true;
               break;
            }
         }

         if (!found) {
            throw new IllegalArgumentException("unknown flarestack field " + key);
         }
      }
   }

   public static boolean bool(NBTTagCompound n, String key) {
      if (n.hasKey(key, 1) && n.getByte(key) >= 0 && n.getByte(key) <= 1) {
         return n.getBoolean(key);
      } else {
         throw new IllegalArgumentException(key);
      }
   }

   private static int integer(NBTTagCompound n, String key, int min, int max) {
      if (n.hasKey(key, 3) && n.getInteger(key) >= min && n.getInteger(key) <= max) {
         return n.getInteger(key);
      } else {
         throw new IllegalArgumentException(key);
      }
   }
}
