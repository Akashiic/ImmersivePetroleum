package flaxbeard.immersivepetroleum.common.survey;

import java.util.UUID;
import net.minecraft.nbt.NBTTagCompound;

public final class SurveyReport {
   public static final String KEY = "immersivepetroleumSurvey";
   public static final int RADIUS = 32;
   public static final int SIZE = 65;
   public static final int CELLS = 4225;
   private final int x;
   private final int z;
   private final int dimension;
   private final UUID id;
   private final byte[] map;
   private final byte[] deposits;
   private final String fluid;
   private final long amount;
   private final long capacity;
   private final int expected;
   private final boolean infinite;

   private SurveyReport(
      int x, int z, int dimension, UUID id, byte[] map, byte[] deposits, String fluid, long amount, long capacity, int expected, boolean infinite
   ) {
      if (id != null && x >= -29999968 && x <= 29999968 && z >= -29999968 && z <= 29999968) {
         if (map != null) {
            if (map.length != 4225 || deposits == null || deposits.length != 4225) {
               throw new IllegalArgumentException("map size");
            }

            for (byte present : deposits) {
               if (present != 0 && present != 1) {
                  throw new IllegalArgumentException("deposit bit");
               }
            }

            if (fluid != null) {
               throw new IllegalArgumentException("mixed report kinds");
            }
         } else if (fluid == null
            || !fluid.matches("[a-z0-9_.:-]{1,128}")
            || capacity < 0L
            || capacity > 4294967295L
            || amount < 0L
            || amount > capacity
            || expected < 0
            || expected > 2500) {
            throw new IllegalArgumentException("reservoir report");
         }

         this.x = x;
         this.z = z;
         this.dimension = dimension;
         this.id = id;
         this.map = map == null ? null : (byte[])map.clone();
         this.deposits = deposits == null ? null : (byte[])deposits.clone();
         this.fluid = fluid;
         this.amount = amount;
         this.capacity = capacity;
         this.expected = expected;
         this.infinite = infinite;
      } else {
         throw new IllegalArgumentException("survey origin/id");
      }
   }

   public static SurveyReport map(int x, int z, int dimension, UUID id, byte[] map, byte[] deposits) {
      return new SurveyReport(x, z, dimension, id, map, deposits, null, 0L, 0L, 0, false);
   }

   public static SurveyReport reservoir(int x, int z, int dimension, UUID id, String fluid, long amount, long capacity, int expected, boolean infinite) {
      return new SurveyReport(x, z, dimension, id, null, null, fluid, amount, capacity, expected, infinite);
   }

   public boolean isMap() {
      return this.map != null;
   }

   public int getX() {
      return this.x;
   }

   public int getZ() {
      return this.z;
   }

   public int getDimension() {
      return this.dimension;
   }

   public UUID getId() {
      return this.id;
   }

   public int intensity(int cell) {
      return this.map[cell] & 0xFF;
   }

   public boolean hasDeposit(int cell) {
      return this.deposits[cell] == 1;
   }

   public String getFluid() {
      return this.fluid;
   }

   public long getAmount() {
      return this.amount;
   }

   public long getCapacity() {
      return this.capacity;
   }

   public int getExpected() {
      return this.expected;
   }

   public boolean isInfinite() {
      return this.infinite;
   }

   public int getPercentage() {
      return this.capacity == 0L ? 0 : (int)(100L * this.amount / this.capacity);
   }

   public NBTTagCompound write() {
      NBTTagCompound tag = new NBTTagCompound();
      tag.setInteger("schema", 1);
      tag.setByte("kind", (byte)(this.isMap() ? 0 : 1));
      tag.setInteger("x", this.x);
      tag.setInteger("z", this.z);
      tag.setInteger("dimension", this.dimension);
      tag.setLong("idMost", this.id.getMostSignificantBits());
      tag.setLong("idLeast", this.id.getLeastSignificantBits());
      if (this.isMap()) {
         tag.setByteArray("map", (byte[])this.map.clone());
         tag.setByteArray("deposits", (byte[])this.deposits.clone());
      } else {
         tag.setString("fluid", this.fluid);
         tag.setLong("amount", this.amount);
         tag.setLong("capacity", this.capacity);
         tag.setInteger("expected", this.expected);
         tag.setBoolean("infinite", this.infinite);
      }

      return tag;
   }

   public static SurveyReport read(NBTTagCompound tag) {
      require(tag, "schema", 3);
      require(tag, "kind", 1);
      require(tag, "x", 3);
      require(tag, "z", 3);
      require(tag, "dimension", 3);
      require(tag, "idMost", 4);
      require(tag, "idLeast", 4);
      if (tag.getInteger("schema") != 1) {
         throw new IllegalArgumentException("unsupported survey schema");
      } else {
         int kind = tag.getByte("kind");
         UUID id = new UUID(tag.getLong("idMost"), tag.getLong("idLeast"));
         if (kind == 0) {
            require(tag, "map", 7);
            require(tag, "deposits", 7);
            if (!tag.hasKey("fluid") && !tag.hasKey("amount")) {
               return map(
                  tag.getInteger("x"), tag.getInteger("z"), tag.getInteger("dimension"), id, tag.getByteArray("map"), tag.getByteArray("deposits")
               );
            } else {
               throw new IllegalArgumentException("mixed survey");
            }
         } else if (kind == 1 && !tag.hasKey("map") && !tag.hasKey("deposits")) {
            require(tag, "fluid", 8);
            require(tag, "amount", 4);
            require(tag, "capacity", 4);
            require(tag, "expected", 3);
            requireBoolean(tag, "infinite");
            return reservoir(
               tag.getInteger("x"),
               tag.getInteger("z"),
               tag.getInteger("dimension"),
               id,
               tag.getString("fluid"),
               tag.getLong("amount"),
               tag.getLong("capacity"),
               tag.getInteger("expected"),
               tag.getBoolean("infinite")
            );
         } else {
            throw new IllegalArgumentException("survey kind");
         }
      }
   }

   public static void require(NBTTagCompound tag, String key, int type) {
      if (tag == null || !tag.hasKey(key, type)) {
         throw new IllegalArgumentException("invalid " + key);
      }
   }

   public static void requireBoolean(NBTTagCompound tag, String key) {
      require(tag, key, 1);
      if (tag.getByte(key) != 0 && tag.getByte(key) != 1) {
         throw new IllegalArgumentException("invalid " + key);
      }
   }
}
