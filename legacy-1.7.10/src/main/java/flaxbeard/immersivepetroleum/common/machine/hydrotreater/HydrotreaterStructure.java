package flaxbeard.immersivepetroleum.common.machine.hydrotreater;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraftforge.common.util.ForgeDirection;

public final class HydrotreaterStructure {
   public static final String SOURCE_NBT_SHA256 = "62995ce6b508faedb3de8bc304d750f537d13af83c980144e8c50b16ae8e13d5";
   public static final int SIZE_X = 3;
   public static final int SIZE_Y = 3;
   public static final int SIZE_Z = 4;
   public static final HydrotreaterStructure.LocalPos MASTER = new HydrotreaterStructure.LocalPos(1, 0, 2);
   public static final HydrotreaterStructure.LocalPos TRIGGER = new HydrotreaterStructure.LocalPos(1, 1, 3);
   public static final HydrotreaterStructure.LocalPos FLUID_IN = new HydrotreaterStructure.LocalPos(1, 0, 3);
   public static final HydrotreaterStructure.LocalPos FLUID_OUT = new HydrotreaterStructure.LocalPos(0, 1, 2);
   public static final HydrotreaterStructure.LocalPos ENERGY_IN = new HydrotreaterStructure.LocalPos(2, 2, 3);
   public static final HydrotreaterStructure.LocalPos REDSTONE_IN = new HydrotreaterStructure.LocalPos(0, 1, 3);
   public static final HydrotreaterStructure.LocalPos FLUID_IN_SECONDARY = new HydrotreaterStructure.LocalPos(2, 2, 1);
   public static final HydrotreaterStructure.LocalPos ITEM_OUT = new HydrotreaterStructure.LocalPos(0, 0, 2);
   private static final List<HydrotreaterStructure.Entry> ENTRIES = buildEntries();
   private static final HydrotreaterStructure.Entry[] BY_INDEX = buildIndex();

   private HydrotreaterStructure() {
   }

   public static List<HydrotreaterStructure.Entry> getEntries() {
      return ENTRIES;
   }

   public static HydrotreaterStructure.Entry getEntryByIndex(int index) {
      return index >= 0 && index < BY_INDEX.length ? BY_INDEX[index] : null;
   }

   private static HydrotreaterStructure.Entry[] buildIndex() {
      HydrotreaterStructure.Entry[] index = new HydrotreaterStructure.Entry[36];

      for (HydrotreaterStructure.Entry entry : ENTRIES) {
         index[entry.getCanonicalIndex()] = entry;
      }

      return index;
   }

   public static HydrotreaterStructure.Entry getEntry(HydrotreaterStructure.LocalPos pos) {
      return pos != null && pos.isInside() ? getEntryByIndex(canonicalIndex(pos)) : null;
   }

   public static Map<HydrotreaterStructure.Component, Integer> countComponents() {
      EnumMap<HydrotreaterStructure.Component, Integer> counts = new EnumMap<>(HydrotreaterStructure.Component.class);

      for (HydrotreaterStructure.Component component : HydrotreaterStructure.Component.values()) {
         counts.put(component, 0);
      }

      for (HydrotreaterStructure.Entry entry : ENTRIES) {
         counts.put(entry.component, counts.get(entry.component) + 1);
      }

      return Collections.unmodifiableMap(counts);
   }

   public static int canonicalIndex(HydrotreaterStructure.LocalPos pos) {
      if (pos != null && pos.isInside()) {
         return pos.y * 12 + pos.z * 3 + pos.x;
      } else {
         throw new IllegalArgumentException("pos");
      }
   }

   public static HydrotreaterStructure.WorldPos toWorld(
      int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored, HydrotreaterStructure.LocalPos pos
   ) {
      if (pos != null && pos.isInside()) {
         requireHorizontal(facing);
         ForgeDirection left = relativeLeft(facing, mirrored);
         ForgeDirection back = facing.getOpposite();
         int lateral = pos.x - MASTER.x;
         int forward = pos.z - MASTER.z;
         int vertical = pos.y - MASTER.y;
         return new HydrotreaterStructure.WorldPos(
            masterX + left.offsetX * lateral + back.offsetX * forward, masterY + vertical, masterZ + left.offsetZ * lateral + back.offsetZ * forward
         );
      } else {
         throw new IllegalArgumentException("pos");
      }
   }

   public static HydrotreaterStructure.WorldPos masterFromTrigger(int triggerX, int triggerY, int triggerZ, ForgeDirection facing, boolean mirrored) {
      requireHorizontal(facing);
      ForgeDirection left = relativeLeft(facing, mirrored);
      ForgeDirection back = facing.getOpposite();
      int lateral = TRIGGER.x - MASTER.x;
      int forward = TRIGGER.z - MASTER.z;
      int vertical = TRIGGER.y - MASTER.y;
      return new HydrotreaterStructure.WorldPos(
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

   private static List<HydrotreaterStructure.Entry> buildEntries() {
      List<HydrotreaterStructure.Entry> entries = new ArrayList<>(32);
      add(entries, HydrotreaterStructure.Component.STEEL_SCAFFOLDING, 0, 0, 0, 1, 0, 0, 2, 0, 0, 0, 0, 1, 1, 0, 1, 2, 0, 1, 0, 0, 2, 1, 0, 2);
      add(entries, HydrotreaterStructure.Component.STEEL_SCAFFOLDING, 2, 0, 2, 0, 0, 3);
      add(entries, HydrotreaterStructure.Component.IRON_SHEETMETAL, 0, 1, 0, 1, 1, 0, 2, 1, 0, 0, 1, 1, 1, 1, 1, 2, 1, 1, 0, 1, 2, 1, 1, 2);
      add(entries, HydrotreaterStructure.Component.IRON_SHEETMETAL, 2, 1, 2, 1, 2, 0, 2, 2, 0, 1, 2, 1, 2, 2, 1, 1, 2, 2, 2, 2, 2);
      add(entries, HydrotreaterStructure.Component.LIGHT_ENGINEERING, 2, 1, 3, 2, 2, 3);
      add(entries, HydrotreaterStructure.Component.HEAVY_ENGINEERING, 1, 0, 3, 2, 0, 3, 1, 1, 3, 1, 2, 3);
      add(entries, HydrotreaterStructure.Component.REDSTONE_ENGINEERING, 0, 1, 3);
      if (entries.size() != 32) {
         throw new IllegalStateException("Hydrotreater template must contain 32 blocks");
      } else {
         return Collections.unmodifiableList(entries);
      }
   }

   private static void add(List<HydrotreaterStructure.Entry> entries, HydrotreaterStructure.Component component, int... xyz) {
      if (xyz.length % 3 != 0) {
         throw new IllegalArgumentException("xyz triples required");
      } else {
         for (int i = 0; i < xyz.length; i += 3) {
            HydrotreaterStructure.Entry entry = new HydrotreaterStructure.Entry(new HydrotreaterStructure.LocalPos(xyz[i], xyz[i + 1], xyz[i + 2]), component);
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

   private static HydrotreaterStructure.Entry getEntryFrom(List<HydrotreaterStructure.Entry> entries, HydrotreaterStructure.LocalPos pos) {
      for (HydrotreaterStructure.Entry entry : entries) {
         if (entry.pos.equals(pos)) {
            return entry;
         }
      }

      return null;
   }

   public static enum Component {
      STEEL_SCAFFOLDING,
      IRON_SHEETMETAL,
      LIGHT_ENGINEERING,
      HEAVY_ENGINEERING,
      REDSTONE_ENGINEERING;
   }

   public static final class Entry {
      private final HydrotreaterStructure.LocalPos pos;
      private final HydrotreaterStructure.Component component;

      Entry(HydrotreaterStructure.LocalPos pos, HydrotreaterStructure.Component component) {
         this.pos = pos;
         this.component = component;
      }

      public HydrotreaterStructure.LocalPos getPos() {
         return this.pos;
      }

      public HydrotreaterStructure.Component getComponent() {
         return this.component;
      }

      public int getCanonicalIndex() {
         return HydrotreaterStructure.canonicalIndex(this.pos);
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
         return this.x >= 0 && this.x < 3 && this.y >= 0 && this.y < 3 && this.z >= 0 && this.z < 4;
      }

      @Override
      public boolean equals(Object other) {
         if (this == other) {
            return true;
         } else if (!(other instanceof HydrotreaterStructure.LocalPos)) {
            return false;
         } else {
            HydrotreaterStructure.LocalPos that = (HydrotreaterStructure.LocalPos)other;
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
         } else if (!(other instanceof HydrotreaterStructure.WorldPos)) {
            return false;
         } else {
            HydrotreaterStructure.WorldPos that = (HydrotreaterStructure.WorldPos)other;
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
