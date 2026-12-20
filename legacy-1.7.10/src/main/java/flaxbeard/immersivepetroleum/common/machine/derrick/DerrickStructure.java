package flaxbeard.immersivepetroleum.common.machine.derrick;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraftforge.common.util.ForgeDirection;

public final class DerrickStructure {
   public static final String SOURCE_NBT_SHA256 = "0732e434cbee57714eb7e8c85df3740d14ac0ab394e4db90fa7fc9341514c961";
   public static final int SIZE_X = 5;
   public static final int SIZE_Y = 8;
   public static final int SIZE_Z = 5;
   public static final DerrickStructure.LocalPos MASTER = new DerrickStructure.LocalPos(2, 0, 2);
   public static final DerrickStructure.LocalPos TRIGGER = new DerrickStructure.LocalPos(2, 0, 4);
   public static final DerrickStructure.LocalPos FLUID_IN = new DerrickStructure.LocalPos(2, 0, 4);
   public static final DerrickStructure.LocalPos FLUID_OUT = new DerrickStructure.LocalPos(4, 0, 2);
   public static final DerrickStructure.LocalPos ENERGY_IN = new DerrickStructure.LocalPos(2, 1, 0);
   public static final DerrickStructure.LocalPos REDSTONE_IN = new DerrickStructure.LocalPos(0, 1, 1);
   private static final List<DerrickStructure.Entry> ENTRIES = buildEntries();
   private static final DerrickStructure.Entry[] BY_INDEX = buildIndex();

   private DerrickStructure() {
   }

   public static List<DerrickStructure.Entry> getEntries() {
      return ENTRIES;
   }

   public static DerrickStructure.Entry getEntryByIndex(int index) {
      return index >= 0 && index < BY_INDEX.length ? BY_INDEX[index] : null;
   }

   private static DerrickStructure.Entry[] buildIndex() {
      DerrickStructure.Entry[] index = new DerrickStructure.Entry[200];

      for (DerrickStructure.Entry entry : ENTRIES) {
         index[entry.getCanonicalIndex()] = entry;
      }

      return index;
   }

   public static DerrickStructure.Entry getEntry(DerrickStructure.LocalPos pos) {
      return pos != null && pos.isInside() ? getEntryByIndex(canonicalIndex(pos)) : null;
   }

   public static Map<DerrickStructure.Component, Integer> countComponents() {
      EnumMap<DerrickStructure.Component, Integer> counts = new EnumMap<>(DerrickStructure.Component.class);

      for (DerrickStructure.Component component : DerrickStructure.Component.values()) {
         counts.put(component, 0);
      }

      for (DerrickStructure.Entry entry : ENTRIES) {
         counts.put(entry.component, counts.get(entry.component) + 1);
      }

      return Collections.unmodifiableMap(counts);
   }

   public static int canonicalIndex(DerrickStructure.LocalPos pos) {
      if (pos != null && pos.isInside()) {
         return pos.y * 25 + pos.z * 5 + pos.x;
      } else {
         throw new IllegalArgumentException("pos");
      }
   }

   public static DerrickStructure.WorldPos toWorld(
      int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored, DerrickStructure.LocalPos pos
   ) {
      if (pos != null && pos.isInside()) {
         requireHorizontal(facing);
         ForgeDirection left = relativeLeft(facing, mirrored);
         ForgeDirection back = facing.getOpposite();
         int lateral = pos.x - MASTER.x;
         int forward = pos.z - MASTER.z;
         int vertical = pos.y - MASTER.y;
         return new DerrickStructure.WorldPos(
            masterX + left.offsetX * lateral + back.offsetX * forward, masterY + vertical, masterZ + left.offsetZ * lateral + back.offsetZ * forward
         );
      } else {
         throw new IllegalArgumentException("pos");
      }
   }

   public static DerrickStructure.WorldPos masterFromTrigger(int triggerX, int triggerY, int triggerZ, ForgeDirection facing, boolean mirrored) {
      requireHorizontal(facing);
      ForgeDirection left = relativeLeft(facing, mirrored);
      ForgeDirection back = facing.getOpposite();
      int lateral = TRIGGER.x - MASTER.x;
      int forward = TRIGGER.z - MASTER.z;
      int vertical = TRIGGER.y - MASTER.y;
      return new DerrickStructure.WorldPos(
         triggerX - left.offsetX * lateral - back.offsetX * forward, triggerY - vertical, triggerZ - left.offsetZ * lateral - back.offsetZ * forward
      );
   }

   public static ForgeDirection relativeLeft(ForgeDirection facing, boolean mirrored) {
      requireHorizontal(facing);
      ForgeDirection left;
      switch (facing) {
         case NORTH:
            left = ForgeDirection.EAST;
            break;
         case EAST:
            left = ForgeDirection.SOUTH;
            break;
         case SOUTH:
            left = ForgeDirection.WEST;
            break;
         case WEST:
            left = ForgeDirection.NORTH;
            break;
         default:
            throw new IllegalArgumentException("horizontal facing required");
      }

      return mirrored ? left.getOpposite() : left;
   }

   private static void requireHorizontal(ForgeDirection facing) {
      if (facing != ForgeDirection.NORTH && facing != ForgeDirection.SOUTH && facing != ForgeDirection.EAST && facing != ForgeDirection.WEST) {
         throw new IllegalArgumentException("horizontal facing required");
      }
   }

   private static List<DerrickStructure.Entry> buildEntries() {
      List<DerrickStructure.Entry> entries = new ArrayList<>(59);
      add(entries, DerrickStructure.Component.STEEL_SCAFFOLDING, 0, 0, 0, 4, 0, 0, 0, 0, 1, 1, 0, 1, 2, 0, 1, 3, 0, 1, 4, 0, 1, 0, 0, 2);
      add(entries, DerrickStructure.Component.STEEL_SCAFFOLDING, 1, 0, 2, 0, 0, 3, 1, 0, 3, 3, 0, 3, 4, 0, 3, 0, 0, 4, 1, 0, 4, 3, 0, 4);
      add(entries, DerrickStructure.Component.STEEL_SCAFFOLDING, 4, 0, 4, 0, 1, 2, 0, 2, 2);
      add(entries, DerrickStructure.Component.STEEL_FENCE, 1, 1, 1, 3, 1, 1, 1, 1, 3, 3, 1, 3, 1, 2, 1, 3, 2, 1, 1, 2, 3, 3, 2, 3);
      add(entries, DerrickStructure.Component.STEEL_FENCE, 1, 3, 1, 2, 3, 1, 3, 3, 1, 1, 3, 2, 3, 3, 2, 1, 3, 3, 2, 3, 3, 3, 3, 3);
      add(entries, DerrickStructure.Component.FLUID_PIPE, 3, 0, 2, 4, 0, 2, 2, 0, 3, 2, 2, 2, 2, 3, 2, 2, 4, 2, 2, 5, 2, 2, 6, 2);
      add(entries, DerrickStructure.Component.FLUID_PIPE, 2, 7, 2);
      add(entries, DerrickStructure.Component.LIGHT_ENGINEERING, 1, 0, 0, 2, 0, 0, 3, 0, 0, 2, 0, 4, 1, 1, 0, 2, 1, 0, 3, 1, 0, 1, 1, 2);
      add(entries, DerrickStructure.Component.STEEL_GRATING_SLAB_TOP, 2, 2, 1, 1, 2, 2, 3, 2, 2, 2, 2, 3);
      add(entries, DerrickStructure.Component.HEAVY_ENGINEERING, 2, 0, 2, 2, 1, 2);
      add(entries, DerrickStructure.Component.REDSTONE_ENGINEERING, 0, 1, 1);
      if (entries.size() != 59) {
         throw new IllegalStateException("Derrick template must contain 59 blocks");
      } else {
         return Collections.unmodifiableList(entries);
      }
   }

   private static void add(List<DerrickStructure.Entry> entries, DerrickStructure.Component component, int... xyz) {
      if (xyz.length % 3 != 0) {
         throw new IllegalArgumentException("xyz triples required");
      } else {
         for (int i = 0; i < xyz.length; i += 3) {
            DerrickStructure.Entry entry = new DerrickStructure.Entry(new DerrickStructure.LocalPos(xyz[i], xyz[i + 1], xyz[i + 2]), component);
            if (!entry.pos.isInside()) {
               throw new IllegalArgumentException("template position outside bounds");
            }

            if (getEntryFrom(entries, entry.pos) != null) {
               throw new IllegalStateException("duplicate position " + entry.pos);
            }

            entries.add(entry);
         }
      }
   }

   private static DerrickStructure.Entry getEntryFrom(List<DerrickStructure.Entry> entries, DerrickStructure.LocalPos pos) {
      for (DerrickStructure.Entry entry : entries) {
         if (entry.pos.equals(pos)) {
            return entry;
         }
      }

      return null;
   }

   public static enum Component {
      STEEL_SCAFFOLDING,
      STEEL_FENCE,
      FLUID_PIPE,
      LIGHT_ENGINEERING,
      STEEL_GRATING_SLAB_TOP,
      HEAVY_ENGINEERING,
      REDSTONE_ENGINEERING;
   }

   public static final class Entry {
      private final DerrickStructure.LocalPos pos;
      private final DerrickStructure.Component component;

      Entry(DerrickStructure.LocalPos pos, DerrickStructure.Component component) {
         this.pos = pos;
         this.component = component;
      }

      public DerrickStructure.LocalPos getPos() {
         return this.pos;
      }

      public DerrickStructure.Component getComponent() {
         return this.component;
      }

      public int getCanonicalIndex() {
         return DerrickStructure.canonicalIndex(this.pos);
      }
   }

   public static final class LocalPos {
      public final int x;
      public final int y;
      public final int z;

      public LocalPos(int x, int y, int z) {
         this.x = x;
         this.y = y;
         this.z = z;
      }

      boolean isInside() {
         return this.x >= 0 && this.x < 5 && this.y >= 0 && this.y < 8 && this.z >= 0 && this.z < 5;
      }

      @Override
      public boolean equals(Object other) {
         if (this == other) {
            return true;
         } else if (!(other instanceof DerrickStructure.LocalPos)) {
            return false;
         } else {
            DerrickStructure.LocalPos that = (DerrickStructure.LocalPos)other;
            return this.x == that.x && this.y == that.y && this.z == that.z;
         }
      }

      @Override
      public int hashCode() {
         return (this.x * 31 + this.y) * 31 + this.z;
      }

      @Override
      public String toString() {
         return "LocalPos{" + this.x + "," + this.y + "," + this.z + "}";
      }
   }

   public static final class WorldPos {
      public final int x;
      public final int y;
      public final int z;

      public WorldPos(int x, int y, int z) {
         this.x = x;
         this.y = y;
         this.z = z;
      }

      @Override
      public boolean equals(Object other) {
         if (this == other) {
            return true;
         } else if (!(other instanceof DerrickStructure.WorldPos)) {
            return false;
         } else {
            DerrickStructure.WorldPos that = (DerrickStructure.WorldPos)other;
            return this.x == that.x && this.y == that.y && this.z == that.z;
         }
      }

      @Override
      public int hashCode() {
         return (this.x * 31 + this.y) * 31 + this.z;
      }

      @Override
      public String toString() {
         return "WorldPos{" + this.x + "," + this.y + "," + this.z + "}";
      }
   }
}
