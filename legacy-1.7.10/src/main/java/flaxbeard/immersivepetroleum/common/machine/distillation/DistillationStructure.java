package flaxbeard.immersivepetroleum.common.machine.distillation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraftforge.common.util.ForgeDirection;

public final class DistillationStructure {
   public static final String SOURCE_NBT_SHA256 = "f1a33208203e6daeead34e16e306b34856fbd6c11613cb8f3ed4245d0e500442";
   public static final int SIZE_X = 4;
   public static final int SIZE_Y = 16;
   public static final int SIZE_Z = 4;
   public static final DistillationStructure.LocalPos MASTER = new DistillationStructure.LocalPos(2, 0, 2);
   public static final DistillationStructure.LocalPos TRIGGER = new DistillationStructure.LocalPos(0, 1, 3);
   public static final DistillationStructure.LocalPos FLUID_IN = new DistillationStructure.LocalPos(3, 0, 3);
   public static final DistillationStructure.LocalPos FLUID_OUT = new DistillationStructure.LocalPos(1, 0, 3);
   public static final DistillationStructure.LocalPos ITEM_OUT = new DistillationStructure.LocalPos(0, 0, 1);
   public static final DistillationStructure.LocalPos ENERGY_IN = new DistillationStructure.LocalPos(3, 1, 3);
   public static final DistillationStructure.LocalPos REDSTONE_IN = new DistillationStructure.LocalPos(0, 1, 3);
   private static final List<DistillationStructure.Entry> ENTRIES = buildEntries();

   private DistillationStructure() {
   }

   public static List<DistillationStructure.Entry> getEntries() {
      return ENTRIES;
   }

   public static DistillationStructure.Entry getEntry(DistillationStructure.LocalPos pos) {
      if (pos == null) {
         return null;
      } else {
         for (DistillationStructure.Entry entry : ENTRIES) {
            if (entry.pos.equals(pos)) {
               return entry;
            }
         }

         return null;
      }
   }

   public static Map<DistillationStructure.Component, Integer> countComponents() {
      EnumMap<DistillationStructure.Component, Integer> counts = new EnumMap<>(DistillationStructure.Component.class);

      for (DistillationStructure.Component component : DistillationStructure.Component.values()) {
         counts.put(component, 0);
      }

      for (DistillationStructure.Entry entry : ENTRIES) {
         counts.put(entry.component, counts.get(entry.component) + 1);
      }

      return Collections.unmodifiableMap(counts);
   }

   public static int canonicalIndex(DistillationStructure.LocalPos pos) {
      if (pos != null && pos.isInside()) {
         return pos.y * 16 + pos.z * 4 + pos.x;
      } else {
         throw new IllegalArgumentException("pos");
      }
   }

   public static DistillationStructure.WorldPos toWorld(
      int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored, DistillationStructure.LocalPos pos
   ) {
      if (pos != null && pos.isInside()) {
         requireHorizontal(facing);
         ForgeDirection left = relativeLeft(facing, mirrored);
         ForgeDirection back = facing.getOpposite();
         int lateral = pos.x - MASTER.x;
         int forward = pos.z - MASTER.z;
         int vertical = pos.y - MASTER.y;
         return new DistillationStructure.WorldPos(
            masterX + left.offsetX * lateral + back.offsetX * forward, masterY + vertical, masterZ + left.offsetZ * lateral + back.offsetZ * forward
         );
      } else {
         throw new IllegalArgumentException("pos");
      }
   }

   public static DistillationStructure.WorldPos masterFromTrigger(int triggerX, int triggerY, int triggerZ, ForgeDirection facing, boolean mirrored) {
      requireHorizontal(facing);
      ForgeDirection left = relativeLeft(facing, mirrored);
      ForgeDirection back = facing.getOpposite();
      int lateral = TRIGGER.x - MASTER.x;
      int forward = TRIGGER.z - MASTER.z;
      int vertical = TRIGGER.y - MASTER.y;
      return new DistillationStructure.WorldPos(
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

   private static List<DistillationStructure.Entry> buildEntries() {
      List<DistillationStructure.Entry> entries = new ArrayList<>(137);
      add(entries, DistillationStructure.Component.STEEL_SCAFFOLDING, 0, 0, 0, 1, 0, 0, 2, 0, 0, 3, 0, 0, 0, 0, 1, 1, 0, 1, 2, 0, 1, 3, 0, 1);
      add(entries, DistillationStructure.Component.STEEL_SCAFFOLDING, 0, 0, 2, 1, 0, 2, 2, 0, 2, 0, 0, 3, 2, 0, 3, 2, 1, 0, 2, 2, 0, 2, 3, 0);
      add(entries, DistillationStructure.Component.STEEL_SCAFFOLDING, 2, 4, 0, 2, 5, 0, 2, 6, 0, 2, 7, 0, 2, 8, 0, 2, 9, 0, 2, 10, 0, 2, 11, 0);
      add(entries, DistillationStructure.Component.STEEL_SCAFFOLDING, 2, 12, 0);
      add(entries, DistillationStructure.Component.HEAVY_ENGINEERING, 3, 0, 2, 3, 0, 3, 3, 1, 2, 3, 1, 3);
      add(entries, DistillationStructure.Component.REDSTONE_ENGINEERING, 0, 1, 3);
      add(entries, DistillationStructure.Component.IRON_SHEETMETAL, 1, 1, 1, 2, 1, 1, 1, 1, 2, 2, 1, 2, 1, 2, 1, 2, 2, 1, 1, 2, 2, 2, 2, 2);
      add(entries, DistillationStructure.Component.IRON_SHEETMETAL, 1, 3, 1, 2, 3, 1, 1, 3, 2, 2, 3, 2, 1, 4, 1, 2, 4, 1, 1, 4, 2, 2, 4, 2);
      add(entries, DistillationStructure.Component.IRON_SHEETMETAL, 1, 5, 1, 2, 5, 1, 1, 5, 2, 2, 5, 2, 1, 6, 1, 2, 6, 1, 1, 6, 2, 2, 6, 2);
      add(entries, DistillationStructure.Component.IRON_SHEETMETAL, 1, 7, 1, 2, 7, 1, 1, 7, 2, 2, 7, 2, 1, 8, 1, 2, 8, 1, 1, 8, 2, 2, 8, 2);
      add(entries, DistillationStructure.Component.IRON_SHEETMETAL, 1, 9, 1, 2, 9, 1, 1, 9, 2, 2, 9, 2, 1, 10, 1, 2, 10, 1, 1, 10, 2, 2, 10, 2);
      add(entries, DistillationStructure.Component.IRON_SHEETMETAL, 1, 11, 1, 2, 11, 1, 1, 11, 2, 2, 11, 2, 1, 12, 1, 2, 12, 1, 1, 12, 2, 2, 12, 2);
      add(entries, DistillationStructure.Component.IRON_SHEETMETAL, 1, 13, 1, 2, 13, 1, 1, 13, 2, 2, 13, 2, 1, 14, 1, 2, 14, 1, 1, 14, 2, 2, 14, 2);
      add(entries, DistillationStructure.Component.IRON_SHEETMETAL, 1, 15, 1, 2, 15, 1, 1, 15, 2, 2, 15, 2);
      add(entries, DistillationStructure.Component.STEEL_GRATING_SLAB_TOP, 0, 4, 0, 1, 4, 0, 3, 4, 0, 0, 4, 1, 3, 4, 1, 0, 4, 2, 3, 4, 2, 0, 4, 3);
      add(entries, DistillationStructure.Component.STEEL_GRATING_SLAB_TOP, 2, 4, 3, 3, 4, 3, 0, 8, 0, 1, 8, 0, 3, 8, 0, 0, 8, 1, 3, 8, 1, 0, 8, 2);
      add(entries, DistillationStructure.Component.STEEL_GRATING_SLAB_TOP, 3, 8, 2, 0, 8, 3, 2, 8, 3, 3, 8, 3, 0, 12, 0, 1, 12, 0, 3, 12, 0, 0, 12, 1);
      add(entries, DistillationStructure.Component.STEEL_GRATING_SLAB_TOP, 3, 12, 1, 0, 12, 2, 3, 12, 2, 0, 12, 3, 2, 12, 3, 3, 12, 3);
      add(entries, DistillationStructure.Component.FLUID_PIPE, 1, 0, 3, 1, 1, 3, 3, 2, 2, 1, 2, 3, 1, 3, 3, 1, 4, 3, 1, 5, 3, 1, 6, 3);
      add(entries, DistillationStructure.Component.FLUID_PIPE, 1, 7, 3, 1, 8, 3, 1, 9, 3, 1, 10, 3, 1, 11, 3, 1, 12, 3, 1, 13, 3, 1, 14, 3);
      add(entries, DistillationStructure.Component.FLUID_PIPE, 1, 15, 3);
      if (entries.size() != 137) {
         throw new IllegalStateException("Distillation template must contain 137 blocks");
      } else {
         return Collections.unmodifiableList(entries);
      }
   }

   private static void add(List<DistillationStructure.Entry> entries, DistillationStructure.Component component, int... xyz) {
      if (xyz.length % 3 != 0) {
         throw new IllegalArgumentException("xyz triples required");
      } else {
         for (int i = 0; i < xyz.length; i += 3) {
            DistillationStructure.Entry entry = new DistillationStructure.Entry(new DistillationStructure.LocalPos(xyz[i], xyz[i + 1], xyz[i + 2]), component);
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

   private static DistillationStructure.Entry getEntryFrom(List<DistillationStructure.Entry> entries, DistillationStructure.LocalPos pos) {
      for (DistillationStructure.Entry entry : entries) {
         if (entry.pos.equals(pos)) {
            return entry;
         }
      }

      return null;
   }

   public static enum Component {
      STEEL_SCAFFOLDING,
      HEAVY_ENGINEERING,
      REDSTONE_ENGINEERING,
      IRON_SHEETMETAL,
      STEEL_GRATING_SLAB_TOP,
      FLUID_PIPE;
   }

   public static final class Entry {
      private final DistillationStructure.LocalPos pos;
      private final DistillationStructure.Component component;

      Entry(DistillationStructure.LocalPos pos, DistillationStructure.Component component) {
         this.pos = pos;
         this.component = component;
      }

      public DistillationStructure.LocalPos getPos() {
         return this.pos;
      }

      public DistillationStructure.Component getComponent() {
         return this.component;
      }

      public int getCanonicalIndex() {
         return DistillationStructure.canonicalIndex(this.pos);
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
         return this.x >= 0 && this.x < 4 && this.y >= 0 && this.y < 16 && this.z >= 0 && this.z < 4;
      }

      @Override
      public boolean equals(Object other) {
         if (this == other) {
            return true;
         } else if (!(other instanceof DistillationStructure.LocalPos)) {
            return false;
         } else {
            DistillationStructure.LocalPos that = (DistillationStructure.LocalPos)other;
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
         } else if (!(other instanceof DistillationStructure.WorldPos)) {
            return false;
         } else {
            DistillationStructure.WorldPos that = (DistillationStructure.WorldPos)other;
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
