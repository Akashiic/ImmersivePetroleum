package flaxbeard.immersivepetroleum.common.machine.oiltank;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraftforge.common.util.ForgeDirection;

public final class OilTankStructure {
   public static final String SOURCE_NBT_SHA256 = "efd4193321b7ce43f7f3259a4a7b7a70891d49fd19e43bad41eb6f2f51c2b548";
   public static final int SIZE_X = 5;
   public static final int SIZE_Y = 4;
   public static final int SIZE_Z = 6;
   public static final OilTankStructure.LocalPos MASTER = new OilTankStructure.LocalPos(2, 0, 3);
   public static final OilTankStructure.LocalPos TRIGGER = new OilTankStructure.LocalPos(2, 1, 5);
   public static final OilTankStructure.LocalPos REDSTONE_A = new OilTankStructure.LocalPos(2, 2, 5);
   public static final OilTankStructure.LocalPos REDSTONE_B = new OilTankStructure.LocalPos(2, 2, 2);
   private static final List<OilTankStructure.Entry> ENTRIES = buildEntries();
   private static final OilTankStructure.Entry[] BY_INDEX = buildIndex();

   private OilTankStructure() {
   }

   public static List<OilTankStructure.Entry> getEntries() {
      return ENTRIES;
   }

   public static OilTankStructure.Entry getEntryByIndex(int index) {
      return index >= 0 && index < BY_INDEX.length ? BY_INDEX[index] : null;
   }

   private static OilTankStructure.Entry[] buildIndex() {
      OilTankStructure.Entry[] index = new OilTankStructure.Entry[120];

      for (OilTankStructure.Entry entry : ENTRIES) {
         index[entry.getCanonicalIndex()] = entry;
      }

      return index;
   }

   public static OilTankStructure.Entry getEntry(OilTankStructure.LocalPos pos) {
      return pos != null && pos.isInside() ? getEntryByIndex(canonicalIndex(pos)) : null;
   }

   public static Map<OilTankStructure.Component, Integer> countComponents() {
      EnumMap<OilTankStructure.Component, Integer> counts = new EnumMap<>(OilTankStructure.Component.class);

      for (OilTankStructure.Component component : OilTankStructure.Component.values()) {
         counts.put(component, 0);
      }

      for (OilTankStructure.Entry entry : ENTRIES) {
         counts.put(entry.component, counts.get(entry.component) + 1);
      }

      return Collections.unmodifiableMap(counts);
   }

   public static int canonicalIndex(OilTankStructure.LocalPos pos) {
      if (pos != null && pos.isInside()) {
         return pos.y * 30 + pos.z * 5 + pos.x;
      } else {
         throw new IllegalArgumentException("pos");
      }
   }

   public static OilTankStructure.WorldPos toWorld(
      int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored, OilTankStructure.LocalPos pos
   ) {
      if (pos != null && pos.isInside()) {
         requireHorizontal(facing);
         ForgeDirection left = relativeLeft(facing, mirrored);
         ForgeDirection back = facing.getOpposite();
         int lateral = pos.x - MASTER.x;
         int forward = pos.z - MASTER.z;
         int vertical = pos.y - MASTER.y;
         return new OilTankStructure.WorldPos(
            masterX + left.offsetX * lateral + back.offsetX * forward, masterY + vertical, masterZ + left.offsetZ * lateral + back.offsetZ * forward
         );
      } else {
         throw new IllegalArgumentException("pos");
      }
   }

   public static OilTankStructure.WorldPos masterFromTrigger(int triggerX, int triggerY, int triggerZ, ForgeDirection facing, boolean mirrored) {
      requireHorizontal(facing);
      ForgeDirection left = relativeLeft(facing, mirrored);
      ForgeDirection back = facing.getOpposite();
      int lateral = TRIGGER.x - MASTER.x;
      int forward = TRIGGER.z - MASTER.z;
      int vertical = TRIGGER.y - MASTER.y;
      return new OilTankStructure.WorldPos(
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

   private static List<OilTankStructure.Entry> buildEntries() {
      List<OilTankStructure.Entry> entries = new ArrayList<>(84);
      add(entries, OilTankStructure.Component.IRON_SHEETMETAL, 1, 0, 1, 2, 0, 1, 3, 0, 1, 0, 0, 2, 1, 0, 2, 2, 0, 2, 3, 0, 2, 4, 0, 2);
      add(entries, OilTankStructure.Component.IRON_SHEETMETAL, 0, 0, 3, 1, 0, 3, 2, 0, 3, 3, 0, 3, 4, 0, 3, 0, 0, 4, 1, 0, 4, 2, 0, 4);
      add(entries, OilTankStructure.Component.IRON_SHEETMETAL, 3, 0, 4, 4, 0, 4, 1, 0, 5, 2, 0, 5, 3, 0, 5, 0, 1, 1, 1, 1, 1, 2, 1, 1);
      add(entries, OilTankStructure.Component.IRON_SHEETMETAL, 3, 1, 1, 4, 1, 1, 0, 1, 2, 4, 1, 2, 0, 1, 3, 4, 1, 3, 0, 1, 4, 4, 1, 4);
      add(entries, OilTankStructure.Component.IRON_SHEETMETAL, 0, 1, 5, 1, 1, 5, 2, 1, 5, 3, 1, 5, 4, 1, 5, 0, 2, 1, 1, 2, 1, 2, 2, 1);
      add(entries, OilTankStructure.Component.IRON_SHEETMETAL, 3, 2, 1, 4, 2, 1, 0, 2, 2, 1, 2, 2, 2, 2, 2, 3, 2, 2, 4, 2, 2, 0, 2, 3);
      add(entries, OilTankStructure.Component.IRON_SHEETMETAL, 1, 2, 3, 2, 2, 3, 3, 2, 3, 4, 2, 3, 0, 2, 4, 1, 2, 4, 2, 2, 4, 3, 2, 4);
      add(entries, OilTankStructure.Component.IRON_SHEETMETAL, 4, 2, 4, 0, 2, 5, 1, 2, 5, 2, 2, 5, 3, 2, 5, 4, 2, 5);
      add(entries, OilTankStructure.Component.STEEL_FENCE, 0, 0, 1, 4, 0, 1, 0, 0, 5, 4, 0, 5, 0, 3, 1, 1, 3, 1, 4, 3, 1, 0, 3, 2);
      add(entries, OilTankStructure.Component.STEEL_FENCE, 4, 3, 2, 0, 3, 3, 4, 3, 3, 0, 3, 4, 4, 3, 4, 0, 3, 5, 1, 3, 5, 2, 3, 5);
      add(entries, OilTankStructure.Component.STEEL_FENCE, 3, 3, 5, 4, 3, 5);
      add(entries, OilTankStructure.Component.STEEL_SCAFFOLDING, 3, 1, 0, 3, 2, 0);
      add(entries, OilTankStructure.Component.STEEL_GRATING_SLAB_TOP, 2, 2, 0, 4, 2, 0);
      if (entries.size() != 84) {
         throw new IllegalStateException("OilTank template must contain 84 blocks");
      } else {
         return Collections.unmodifiableList(entries);
      }
   }

   private static void add(List<OilTankStructure.Entry> entries, OilTankStructure.Component component, int... xyz) {
      if (xyz.length % 3 != 0) {
         throw new IllegalArgumentException("xyz triples required");
      } else {
         for (int i = 0; i < xyz.length; i += 3) {
            OilTankStructure.Entry entry = new OilTankStructure.Entry(new OilTankStructure.LocalPos(xyz[i], xyz[i + 1], xyz[i + 2]), component);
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

   private static OilTankStructure.Entry getEntryFrom(List<OilTankStructure.Entry> entries, OilTankStructure.LocalPos pos) {
      for (OilTankStructure.Entry entry : entries) {
         if (entry.pos.equals(pos)) {
            return entry;
         }
      }

      return null;
   }

   public static enum Component {
      IRON_SHEETMETAL,
      STEEL_FENCE,
      STEEL_SCAFFOLDING,
      STEEL_GRATING_SLAB_TOP;
   }

   public static final class Entry {
      private final OilTankStructure.LocalPos pos;
      private final OilTankStructure.Component component;

      Entry(OilTankStructure.LocalPos pos, OilTankStructure.Component component) {
         this.pos = pos;
         this.component = component;
      }

      public OilTankStructure.LocalPos getPos() {
         return this.pos;
      }

      public OilTankStructure.Component getComponent() {
         return this.component;
      }

      public int getCanonicalIndex() {
         return OilTankStructure.canonicalIndex(this.pos);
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
         return this.x >= 0 && this.x < 5 && this.y >= 0 && this.y < 4 && this.z >= 0 && this.z < 6;
      }

      @Override
      public boolean equals(Object other) {
         if (this == other) {
            return true;
         } else if (!(other instanceof OilTankStructure.LocalPos)) {
            return false;
         } else {
            OilTankStructure.LocalPos that = (OilTankStructure.LocalPos)other;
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
         } else if (!(other instanceof OilTankStructure.WorldPos)) {
            return false;
         } else {
            OilTankStructure.WorldPos that = (OilTankStructure.WorldPos)other;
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
