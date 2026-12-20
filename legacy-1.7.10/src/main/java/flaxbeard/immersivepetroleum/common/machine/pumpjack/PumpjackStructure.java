package flaxbeard.immersivepetroleum.common.machine.pumpjack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraftforge.common.util.ForgeDirection;

public final class PumpjackStructure {
   public static final int SIZE_X = 3;
   public static final int SIZE_Y = 4;
   public static final int SIZE_Z = 6;
   public static final PumpjackStructure.LocalPos MASTER = new PumpjackStructure.LocalPos(1, 0, 0);
   public static final PumpjackStructure.LocalPos TRIGGER = new PumpjackStructure.LocalPos(1, 1, 4);
   public static final PumpjackStructure.LocalPos ENERGY_IN = new PumpjackStructure.LocalPos(2, 1, 5);
   public static final PumpjackStructure.LocalPos REDSTONE_IN = new PumpjackStructure.LocalPos(0, 1, 5);
   public static final PumpjackStructure.LocalPos WEST_PORT = new PumpjackStructure.LocalPos(0, 0, 2);
   public static final PumpjackStructure.LocalPos EAST_PORT = new PumpjackStructure.LocalPos(2, 0, 2);
   private static final List<PumpjackStructure.Entry> ENTRIES = buildEntries();

   private PumpjackStructure() {
   }

   public static List<PumpjackStructure.Entry> getEntries() {
      return ENTRIES;
   }

   public static PumpjackStructure.Entry getEntry(PumpjackStructure.LocalPos pos) {
      if (pos == null) {
         return null;
      } else {
         for (PumpjackStructure.Entry entry : ENTRIES) {
            if (entry.pos.equals(pos)) {
               return entry;
            }
         }

         return null;
      }
   }

   public static PumpjackStructure.Entry getEntryByCanonicalIndex(int index) {
      for (PumpjackStructure.Entry entry : ENTRIES) {
         if (entry.getCanonicalIndex() == index) {
            return entry;
         }
      }

      return null;
   }

   public static Map<PumpjackStructure.Component, Integer> countComponents() {
      EnumMap<PumpjackStructure.Component, Integer> counts = new EnumMap<>(PumpjackStructure.Component.class);

      for (PumpjackStructure.Component component : PumpjackStructure.Component.values()) {
         counts.put(component, 0);
      }

      for (PumpjackStructure.Entry entry : ENTRIES) {
         counts.put(entry.component, counts.get(entry.component) + 1);
      }

      return Collections.unmodifiableMap(counts);
   }

   public static int canonicalIndex(PumpjackStructure.LocalPos pos) {
      if (pos != null && pos.isInside()) {
         return pos.y * 18 + pos.z * 3 + pos.x;
      } else {
         throw new IllegalArgumentException("pos");
      }
   }

   public static PumpjackStructure.WorldPos toWorld(
      int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored, PumpjackStructure.LocalPos pos
   ) {
      if (pos != null && pos.isInside()) {
         return toWorldOffset(masterX, masterY, masterZ, facing, mirrored, pos.x, pos.y, pos.z);
      } else {
         throw new IllegalArgumentException("pos");
      }
   }

   public static PumpjackStructure.WorldPos toWorldOffset(
      int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored, int localX, int localY, int localZ
   ) {
      requireHorizontal(facing);
      ForgeDirection right = lateralRight(facing, mirrored);
      int lateral = localX - MASTER.x;
      return new PumpjackStructure.WorldPos(
         masterX + right.offsetX * lateral + facing.offsetX * localZ, masterY + localY, masterZ + right.offsetZ * lateral + facing.offsetZ * localZ
      );
   }

   public static ForgeDirection lateralRight(ForgeDirection facing, boolean mirrored) {
      requireHorizontal(facing);
      ForgeDirection right = rightOf(facing);
      return mirrored ? right.getOpposite() : right;
   }

   public static PumpjackStructure.WorldPos masterFromTrigger(int triggerX, int triggerY, int triggerZ, ForgeDirection facing) {
      requireHorizontal(facing);
      return new PumpjackStructure.WorldPos(triggerX - facing.offsetX * TRIGGER.z, triggerY - TRIGGER.y, triggerZ - facing.offsetZ * TRIGGER.z);
   }

   private static ForgeDirection rightOf(ForgeDirection facing) {
      switch (facing) {
         case NORTH:
            return ForgeDirection.EAST;
         case EAST:
            return ForgeDirection.SOUTH;
         case SOUTH:
            return ForgeDirection.WEST;
         case WEST:
            return ForgeDirection.NORTH;
         default:
            throw new IllegalArgumentException("horizontal facing required");
      }
   }

   private static void requireHorizontal(ForgeDirection facing) {
      if (facing != ForgeDirection.NORTH && facing != ForgeDirection.SOUTH && facing != ForgeDirection.EAST && facing != ForgeDirection.WEST) {
         throw new IllegalArgumentException("horizontal facing required");
      }
   }

   private static List<PumpjackStructure.Entry> buildEntries() {
      List<PumpjackStructure.Entry> entries = new ArrayList<>(32);
      add(
         entries,
         PumpjackStructure.Component.STEEL_SCAFFOLDING,
         0,
         0,
         1,
         0,
         0,
         3,
         0,
         0,
         4,
         0,
         0,
         5,
         1,
         0,
         0,
         1,
         0,
         3,
         1,
         0,
         4,
         1,
         0,
         5,
         2,
         0,
         1,
         2,
         0,
         3,
         2,
         0,
         4
      );
      add(entries, PumpjackStructure.Component.LIGHT_ENGINEERING, 2, 0, 5);
      add(entries, PumpjackStructure.Component.FLUID_PIPE, 0, 0, 2, 1, 0, 1, 1, 0, 2, 2, 0, 2);
      add(entries, PumpjackStructure.Component.TREATED_FENCE, 0, 1, 2, 2, 1, 2, 0, 2, 2, 2, 2, 2, 0, 3, 2, 2, 3, 2);
      add(entries, PumpjackStructure.Component.REDSTONE_ENGINEERING, 0, 1, 5);
      add(entries, PumpjackStructure.Component.HEAVY_ENGINEERING, 1, 1, 4, 1, 2, 4);
      add(entries, PumpjackStructure.Component.LIGHT_ENGINEERING, 2, 1, 5);
      add(entries, PumpjackStructure.Component.STEEL_BLOCK, 1, 2, 0, 1, 3, 0);
      add(entries, PumpjackStructure.Component.STEEL_SHEETMETAL, 1, 3, 1, 1, 3, 2, 1, 3, 3, 1, 3, 4);
      if (entries.size() != 32) {
         throw new IllegalStateException("Pumpjack template must contain 32 blocks");
      } else {
         return Collections.unmodifiableList(entries);
      }
   }

   private static void add(List<PumpjackStructure.Entry> entries, PumpjackStructure.Component component, int... xyz) {
      if (xyz.length % 3 != 0) {
         throw new IllegalArgumentException("xyz triples required");
      } else {
         for (int i = 0; i < xyz.length; i += 3) {
            PumpjackStructure.Entry entry = new PumpjackStructure.Entry(new PumpjackStructure.LocalPos(xyz[i], xyz[i + 1], xyz[i + 2]), component);
            if (!entry.pos.isInside()) {
               throw new IllegalArgumentException("template position outside bounds");
            }

            if (getEntryFrom(entries, entry.pos) != null) {
               throw new IllegalStateException("duplicate template position " + entry.pos);
            }

            entries.add(entry);
         }
      }
   }

   private static PumpjackStructure.Entry getEntryFrom(List<PumpjackStructure.Entry> entries, PumpjackStructure.LocalPos pos) {
      for (PumpjackStructure.Entry entry : entries) {
         if (entry.pos.equals(pos)) {
            return entry;
         }
      }

      return null;
   }

   public static enum Component {
      STEEL_SCAFFOLDING,
      LIGHT_ENGINEERING,
      TREATED_FENCE,
      REDSTONE_ENGINEERING,
      HEAVY_ENGINEERING,
      STEEL_BLOCK,
      STEEL_SHEETMETAL,
      FLUID_PIPE;
   }

   public static final class Entry {
      private final PumpjackStructure.LocalPos pos;
      private final PumpjackStructure.Component component;

      Entry(PumpjackStructure.LocalPos pos, PumpjackStructure.Component component) {
         this.pos = pos;
         this.component = component;
      }

      public PumpjackStructure.LocalPos getPos() {
         return this.pos;
      }

      public PumpjackStructure.Component getComponent() {
         return this.component;
      }

      public int getCanonicalIndex() {
         return PumpjackStructure.canonicalIndex(this.pos);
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
         return this.x >= 0 && this.x < 3 && this.y >= 0 && this.y < 4 && this.z >= 0 && this.z < 6;
      }

      @Override
      public boolean equals(Object other) {
         if (this == other) {
            return true;
         } else if (!(other instanceof PumpjackStructure.LocalPos)) {
            return false;
         } else {
            PumpjackStructure.LocalPos that = (PumpjackStructure.LocalPos)other;
            return this.x == that.x && this.y == that.y && this.z == that.z;
         }
      }

      @Override
      public int hashCode() {
         int result = this.x;
         result = 31 * result + this.y;
         return 31 * result + this.z;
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
         } else if (!(other instanceof PumpjackStructure.WorldPos)) {
            return false;
         } else {
            PumpjackStructure.WorldPos that = (PumpjackStructure.WorldPos)other;
            return this.x == that.x && this.y == that.y && this.z == that.z;
         }
      }

      @Override
      public int hashCode() {
         int result = this.x;
         result = 31 * result + this.y;
         return 31 * result + this.z;
      }

      @Override
      public String toString() {
         return "WorldPos{" + this.x + "," + this.y + "," + this.z + "}";
      }
   }
}
