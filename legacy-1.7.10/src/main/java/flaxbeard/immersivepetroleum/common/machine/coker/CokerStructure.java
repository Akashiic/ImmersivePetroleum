package flaxbeard.immersivepetroleum.common.machine.coker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraftforge.common.util.ForgeDirection;

public final class CokerStructure {
   public static final String SOURCE_NBT_SHA256 = "2804ac412f5a5bc1987b8ea5a6bf4a868823b0dd45acbfa36e33ff1401e16aa5";
   public static final int SIZE_X = 9;
   public static final int SIZE_Y = 23;
   public static final int SIZE_Z = 5;
   public static final CokerStructure.LocalPos MASTER = new CokerStructure.LocalPos(4, 0, 2);
   public static final CokerStructure.LocalPos TRIGGER = new CokerStructure.LocalPos(4, 1, 4);
   public static final CokerStructure.LocalPos FLUID_IN = new CokerStructure.LocalPos(2, 0, 4);
   public static final CokerStructure.LocalPos FLUID_OUT = new CokerStructure.LocalPos(5, 0, 4);
   public static final CokerStructure.LocalPos ENERGY_IN = new CokerStructure.LocalPos(6, 1, 4);
   public static final CokerStructure.LocalPos REDSTONE_IN = new CokerStructure.LocalPos(6, 1, 4);
   public static final CokerStructure.LocalPos ENERGY_IN_SECONDARY = new CokerStructure.LocalPos(7, 1, 4);
   public static final CokerStructure.LocalPos ITEM_OUT_A = new CokerStructure.LocalPos(2, 0, 2);
   public static final CokerStructure.LocalPos ITEM_OUT_B = new CokerStructure.LocalPos(6, 0, 2);
   public static final CokerStructure.LocalPos ITEM_IN = new CokerStructure.LocalPos(3, 0, 4);
   private static final List<CokerStructure.Entry> ENTRIES = buildEntries();
   private static final CokerStructure.Entry[] BY_INDEX = buildIndex();

   private CokerStructure() {
   }

   public static List<CokerStructure.Entry> getEntries() {
      return ENTRIES;
   }

   public static CokerStructure.Entry getEntryByIndex(int index) {
      return index >= 0 && index < BY_INDEX.length ? BY_INDEX[index] : null;
   }

   private static CokerStructure.Entry[] buildIndex() {
      CokerStructure.Entry[] index = new CokerStructure.Entry[1035];

      for (CokerStructure.Entry entry : ENTRIES) {
         index[entry.getCanonicalIndex()] = entry;
      }

      return index;
   }

   public static CokerStructure.Entry getEntry(CokerStructure.LocalPos pos) {
      return pos != null && pos.isInside() ? getEntryByIndex(canonicalIndex(pos)) : null;
   }

   public static Map<CokerStructure.Component, Integer> countComponents() {
      EnumMap<CokerStructure.Component, Integer> counts = new EnumMap<>(CokerStructure.Component.class);

      for (CokerStructure.Component component : CokerStructure.Component.values()) {
         counts.put(component, 0);
      }

      for (CokerStructure.Entry entry : ENTRIES) {
         counts.put(entry.component, counts.get(entry.component) + 1);
      }

      return Collections.unmodifiableMap(counts);
   }

   public static int canonicalIndex(CokerStructure.LocalPos pos) {
      if (pos != null && pos.isInside()) {
         return pos.y * 45 + pos.z * 9 + pos.x;
      } else {
         throw new IllegalArgumentException("pos");
      }
   }

   public static CokerStructure.WorldPos toWorld(int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored, CokerStructure.LocalPos pos) {
      if (pos != null && pos.isInside()) {
         requireHorizontal(facing);
         ForgeDirection left = relativeLeft(facing, mirrored);
         ForgeDirection back = facing.getOpposite();
         int lateral = pos.x - MASTER.x;
         int forward = pos.z - MASTER.z;
         int vertical = pos.y - MASTER.y;
         return new CokerStructure.WorldPos(
            masterX + left.offsetX * lateral + back.offsetX * forward, masterY + vertical, masterZ + left.offsetZ * lateral + back.offsetZ * forward
         );
      } else {
         throw new IllegalArgumentException("pos");
      }
   }

   public static CokerStructure.WorldPos masterFromTrigger(int triggerX, int triggerY, int triggerZ, ForgeDirection facing, boolean mirrored) {
      requireHorizontal(facing);
      ForgeDirection left = relativeLeft(facing, mirrored);
      ForgeDirection back = facing.getOpposite();
      int lateral = TRIGGER.x - MASTER.x;
      int forward = TRIGGER.z - MASTER.z;
      int vertical = TRIGGER.y - MASTER.y;
      return new CokerStructure.WorldPos(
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

   private static List<CokerStructure.Entry> buildEntries() {
      List<CokerStructure.Entry> entries = new ArrayList<>(612);
      add(entries, CokerStructure.Component.STEEL_SCAFFOLDING, 1, 0, 0, 2, 0, 0, 3, 0, 0, 5, 0, 0, 6, 0, 0, 7, 0, 0, 0, 0, 1, 8, 0, 1);
      add(entries, CokerStructure.Component.STEEL_SCAFFOLDING, 0, 0, 2, 8, 0, 2, 0, 0, 3, 8, 0, 3, 8, 5, 2, 8, 6, 2, 8, 7, 2, 8, 8, 2);
      add(entries, CokerStructure.Component.STEEL_SCAFFOLDING, 8, 9, 2, 8, 10, 2, 8, 11, 2, 8, 12, 2, 8, 13, 2, 7, 15, 2, 7, 16, 2, 7, 17, 2);
      add(entries, CokerStructure.Component.STEEL_SCAFFOLDING, 7, 18, 2, 7, 19, 2, 7, 20, 2, 7, 21, 2, 7, 22, 2);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 2, 2, 2, 6, 2, 2, 1, 3, 1, 2, 3, 1, 3, 3, 1, 5, 3, 1, 6, 3, 1, 7, 3, 1);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 1, 3, 2, 2, 3, 2, 3, 3, 2, 5, 3, 2, 6, 3, 2, 7, 3, 2, 1, 3, 3, 2, 3, 3);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 3, 3, 3, 5, 3, 3, 6, 3, 3, 7, 3, 3, 1, 4, 1, 2, 4, 1, 3, 4, 1, 5, 4, 1);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 6, 4, 1, 7, 4, 1, 1, 4, 2, 3, 4, 2, 5, 4, 2, 7, 4, 2, 1, 4, 3, 2, 4, 3);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 3, 4, 3, 5, 4, 3, 6, 4, 3, 7, 4, 3, 1, 5, 1, 2, 5, 1, 3, 5, 1, 5, 5, 1);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 6, 5, 1, 7, 5, 1, 1, 5, 2, 3, 5, 2, 5, 5, 2, 7, 5, 2, 1, 5, 3, 2, 5, 3);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 3, 5, 3, 5, 5, 3, 6, 5, 3, 7, 5, 3, 1, 6, 1, 2, 6, 1, 3, 6, 1, 5, 6, 1);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 6, 6, 1, 7, 6, 1, 1, 6, 2, 3, 6, 2, 5, 6, 2, 7, 6, 2, 1, 6, 3, 2, 6, 3);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 3, 6, 3, 5, 6, 3, 6, 6, 3, 7, 6, 3, 1, 7, 1, 2, 7, 1, 3, 7, 1, 5, 7, 1);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 6, 7, 1, 7, 7, 1, 1, 7, 2, 3, 7, 2, 5, 7, 2, 7, 7, 2, 1, 7, 3, 2, 7, 3);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 3, 7, 3, 5, 7, 3, 6, 7, 3, 7, 7, 3, 1, 8, 1, 2, 8, 1, 3, 8, 1, 5, 8, 1);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 6, 8, 1, 7, 8, 1, 1, 8, 2, 3, 8, 2, 5, 8, 2, 7, 8, 2, 1, 8, 3, 2, 8, 3);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 3, 8, 3, 5, 8, 3, 6, 8, 3, 7, 8, 3, 1, 9, 1, 2, 9, 1, 3, 9, 1, 5, 9, 1);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 6, 9, 1, 7, 9, 1, 1, 9, 2, 3, 9, 2, 5, 9, 2, 7, 9, 2, 1, 9, 3, 2, 9, 3);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 3, 9, 3, 5, 9, 3, 6, 9, 3, 7, 9, 3, 1, 10, 1, 2, 10, 1, 3, 10, 1, 5, 10, 1);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 6, 10, 1, 7, 10, 1, 1, 10, 2, 3, 10, 2, 5, 10, 2, 7, 10, 2, 1, 10, 3, 2, 10, 3);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 3, 10, 3, 5, 10, 3, 6, 10, 3, 7, 10, 3, 1, 11, 1, 2, 11, 1, 3, 11, 1, 5, 11, 1);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 6, 11, 1, 7, 11, 1, 1, 11, 2, 3, 11, 2, 5, 11, 2, 7, 11, 2, 1, 11, 3, 2, 11, 3);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 3, 11, 3, 5, 11, 3, 6, 11, 3, 7, 11, 3, 1, 12, 1, 2, 12, 1, 3, 12, 1, 5, 12, 1);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 6, 12, 1, 7, 12, 1, 1, 12, 2, 3, 12, 2, 5, 12, 2, 7, 12, 2, 1, 12, 3, 2, 12, 3);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 3, 12, 3, 5, 12, 3, 6, 12, 3, 7, 12, 3, 1, 13, 1, 2, 13, 1, 3, 13, 1, 5, 13, 1);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 6, 13, 1, 7, 13, 1, 1, 13, 2, 2, 13, 2, 3, 13, 2, 5, 13, 2, 6, 13, 2, 7, 13, 2);
      add(entries, CokerStructure.Component.IRON_SHEETMETAL, 1, 13, 3, 2, 13, 3, 3, 13, 3, 5, 13, 3, 6, 13, 3, 7, 13, 3);
      add(entries, CokerStructure.Component.LIGHT_ENGINEERING, 2, 0, 2, 6, 0, 2, 2, 0, 4, 3, 0, 4, 5, 0, 4, 2, 14, 2, 6, 14, 2);
      add(entries, CokerStructure.Component.HEAVY_ENGINEERING, 6, 0, 4, 7, 0, 4, 6, 1, 4, 7, 1, 4);
      add(entries, CokerStructure.Component.REDSTONE_ENGINEERING, 1, 1, 4);
      add(entries, CokerStructure.Component.STEEL_FENCE, 1, 1, 0, 2, 1, 0, 3, 1, 0, 5, 1, 0, 6, 1, 0, 7, 1, 0, 0, 1, 1, 8, 1, 1);
      add(entries, CokerStructure.Component.STEEL_FENCE, 0, 1, 2, 8, 1, 2, 0, 1, 3, 8, 1, 3, 6, 2, 4, 0, 4, 0, 4, 4, 0, 8, 4, 0);
      add(entries, CokerStructure.Component.STEEL_FENCE, 4, 4, 2, 0, 4, 4, 4, 4, 4, 8, 4, 4, 0, 5, 0, 4, 5, 0, 8, 5, 0, 4, 5, 2);
      add(entries, CokerStructure.Component.STEEL_FENCE, 0, 5, 4, 4, 5, 4, 8, 5, 4, 0, 6, 0, 1, 6, 0, 2, 6, 0, 3, 6, 0, 4, 6, 0);
      add(entries, CokerStructure.Component.STEEL_FENCE, 5, 6, 0, 6, 6, 0, 7, 6, 0, 8, 6, 0, 0, 6, 1, 8, 6, 1, 0, 6, 2, 4, 6, 2);
      add(entries, CokerStructure.Component.STEEL_FENCE, 0, 6, 3, 8, 6, 3, 0, 6, 4, 1, 6, 4, 3, 6, 4, 4, 6, 4, 5, 6, 4, 6, 6, 4);
      add(entries, CokerStructure.Component.STEEL_FENCE, 7, 6, 4, 8, 6, 4, 0, 7, 0, 4, 7, 0, 8, 7, 0, 4, 7, 2, 0, 7, 4, 4, 7, 4);
      add(entries, CokerStructure.Component.STEEL_FENCE, 8, 7, 4, 0, 9, 0, 4, 9, 0, 8, 9, 0, 4, 9, 2, 0, 9, 4, 4, 9, 4, 8, 9, 4);
      add(entries, CokerStructure.Component.STEEL_FENCE, 0, 10, 0, 4, 10, 0, 8, 10, 0, 4, 10, 2, 0, 10, 4, 4, 10, 4, 8, 10, 4, 0, 11, 0);
      add(entries, CokerStructure.Component.STEEL_FENCE, 1, 11, 0, 2, 11, 0, 3, 11, 0, 4, 11, 0, 5, 11, 0, 6, 11, 0, 7, 11, 0, 8, 11, 0);
      add(entries, CokerStructure.Component.STEEL_FENCE, 0, 11, 1, 8, 11, 1, 4, 11, 2, 0, 11, 3, 8, 11, 3, 0, 11, 4, 1, 11, 4, 2, 11, 4);
      add(entries, CokerStructure.Component.STEEL_FENCE, 3, 11, 4, 4, 11, 4, 5, 11, 4, 6, 11, 4, 7, 11, 4, 8, 11, 4, 0, 12, 0, 4, 12, 0);
      add(entries, CokerStructure.Component.STEEL_FENCE, 8, 12, 0, 4, 12, 2, 0, 12, 4, 4, 12, 4, 8, 12, 4, 0, 14, 0, 1, 14, 0, 2, 14, 0);
      add(entries, CokerStructure.Component.STEEL_FENCE, 3, 14, 0, 4, 14, 0, 5, 14, 0, 6, 14, 0, 7, 14, 0, 8, 14, 0, 0, 14, 1, 1, 14, 1);
      add(entries, CokerStructure.Component.STEEL_FENCE, 3, 14, 1, 5, 14, 1, 7, 14, 1, 8, 14, 1, 0, 14, 3, 1, 14, 3, 3, 14, 3, 5, 14, 3);
      add(entries, CokerStructure.Component.STEEL_FENCE, 7, 14, 3, 8, 14, 3, 0, 14, 4, 1, 14, 4, 2, 14, 4, 3, 14, 4, 4, 14, 4, 5, 14, 4);
      add(entries, CokerStructure.Component.STEEL_FENCE, 6, 14, 4, 7, 14, 4, 8, 14, 4, 1, 15, 1, 3, 15, 1, 5, 15, 1, 7, 15, 1, 1, 15, 3);
      add(entries, CokerStructure.Component.STEEL_FENCE, 3, 15, 3, 5, 15, 3, 7, 15, 3, 1, 16, 1, 3, 16, 1, 5, 16, 1, 7, 16, 1, 1, 16, 3);
      add(entries, CokerStructure.Component.STEEL_FENCE, 3, 16, 3, 5, 16, 3, 7, 16, 3, 1, 18, 1, 2, 18, 1, 3, 18, 1, 4, 18, 1, 5, 18, 1);
      add(entries, CokerStructure.Component.STEEL_FENCE, 6, 18, 1, 7, 18, 1, 1, 18, 2, 1, 18, 3, 2, 18, 3, 3, 18, 3, 4, 18, 3, 5, 18, 3);
      add(entries, CokerStructure.Component.STEEL_FENCE, 6, 18, 3, 7, 18, 3, 1, 19, 1, 3, 19, 1, 5, 19, 1, 7, 19, 1, 1, 19, 3, 3, 19, 3);
      add(entries, CokerStructure.Component.STEEL_FENCE, 5, 19, 3, 7, 19, 3, 1, 20, 1, 3, 20, 1, 5, 20, 1, 7, 20, 1, 1, 20, 3, 3, 20, 3);
      add(entries, CokerStructure.Component.STEEL_FENCE, 5, 20, 3, 7, 20, 3, 1, 22, 1, 2, 22, 1, 3, 22, 1, 4, 22, 1, 5, 22, 1, 6, 22, 1);
      add(entries, CokerStructure.Component.STEEL_FENCE, 7, 22, 1, 1, 22, 2, 1, 22, 3, 2, 22, 3, 3, 22, 3, 4, 22, 3, 5, 22, 3, 6, 22, 3);
      add(entries, CokerStructure.Component.STEEL_FENCE, 7, 22, 3);
      add(entries, CokerStructure.Component.STEEL_GRATING_SLAB_TOP, 0, 8, 0, 1, 8, 0, 2, 8, 0, 3, 8, 0, 4, 8, 0, 5, 8, 0, 6, 8, 0, 7, 8, 0);
      add(entries, CokerStructure.Component.STEEL_GRATING_SLAB_TOP, 8, 8, 0, 0, 8, 1, 4, 8, 1, 8, 8, 1, 4, 8, 2, 4, 8, 3, 8, 8, 3, 3, 8, 4);
      add(entries, CokerStructure.Component.STEEL_GRATING_SLAB_TOP, 4, 8, 4, 5, 8, 4, 6, 8, 4, 7, 8, 4, 8, 8, 4, 0, 13, 0, 1, 13, 0, 2, 13, 0);
      add(entries, CokerStructure.Component.STEEL_GRATING_SLAB_TOP, 3, 13, 0, 4, 13, 0, 5, 13, 0, 6, 13, 0, 7, 13, 0, 8, 13, 0, 0, 13, 1, 4, 13, 1);
      add(entries, CokerStructure.Component.STEEL_GRATING_SLAB_TOP, 8, 13, 1, 4, 13, 2, 0, 13, 3, 4, 13, 3, 8, 13, 3, 0, 13, 4, 1, 13, 4, 2, 13, 4);
      add(entries, CokerStructure.Component.STEEL_GRATING_SLAB_TOP, 3, 13, 4, 4, 13, 4, 5, 13, 4, 6, 13, 4, 7, 13, 4, 8, 13, 4, 1, 17, 1, 2, 17, 1);
      add(entries, CokerStructure.Component.STEEL_GRATING_SLAB_TOP, 3, 17, 1, 4, 17, 1, 5, 17, 1, 6, 17, 1, 7, 17, 1, 1, 17, 2, 3, 17, 2, 4, 17, 2);
      add(entries, CokerStructure.Component.STEEL_GRATING_SLAB_TOP, 5, 17, 2, 1, 17, 3, 2, 17, 3, 3, 17, 3, 4, 17, 3, 5, 17, 3, 6, 17, 3, 7, 17, 3);
      add(entries, CokerStructure.Component.STEEL_GRATING_SLAB_TOP, 1, 21, 1, 2, 21, 1, 3, 21, 1, 4, 21, 1, 5, 21, 1, 6, 21, 1, 7, 21, 1, 1, 21, 2);
      add(entries, CokerStructure.Component.STEEL_GRATING_SLAB_TOP, 3, 21, 2, 4, 21, 2, 5, 21, 2, 1, 21, 3, 2, 21, 3, 3, 21, 3, 4, 21, 3, 5, 21, 3);
      add(entries, CokerStructure.Component.STEEL_GRATING_SLAB_TOP, 6, 21, 3, 7, 21, 3);
      add(entries, CokerStructure.Component.FLUID_PIPE, 3, 0, 1, 3, 0, 2, 4, 0, 2, 4, 1, 2, 2, 1, 4, 5, 1, 4, 3, 2, 2, 4, 2, 2);
      add(entries, CokerStructure.Component.FLUID_PIPE, 5, 2, 2, 2, 2, 3, 3, 2, 3, 4, 2, 3, 5, 2, 3, 6, 2, 3, 2, 2, 4, 5, 2, 4);
      add(entries, CokerStructure.Component.FLUID_PIPE, 2, 4, 4, 2, 5, 4, 2, 6, 4, 2, 7, 4, 0, 8, 2, 0, 8, 3, 0, 8, 4, 1, 8, 4);
      add(entries, CokerStructure.Component.FLUID_PIPE, 2, 8, 4, 0, 9, 2, 0, 10, 2, 0, 11, 2, 0, 12, 2, 0, 13, 2, 0, 14, 2, 1, 14, 2);
      add(entries, CokerStructure.Component.FLUID_PIPE, 3, 14, 2, 4, 14, 2, 5, 14, 2, 2, 15, 2, 6, 15, 2, 2, 16, 2, 6, 16, 2, 2, 17, 2);
      add(entries, CokerStructure.Component.FLUID_PIPE, 6, 17, 2, 2, 18, 2, 6, 18, 2, 2, 19, 2, 6, 19, 2, 2, 20, 2, 6, 20, 2, 2, 21, 2);
      add(entries, CokerStructure.Component.FLUID_PIPE, 6, 21, 2, 2, 22, 2, 6, 22, 2);
      add(entries, CokerStructure.Component.CONCRETE_TILE, 0, 3, 0, 1, 3, 0, 2, 3, 0, 3, 3, 0, 4, 3, 0, 5, 3, 0, 6, 3, 0, 7, 3, 0);
      add(entries, CokerStructure.Component.CONCRETE_TILE, 8, 3, 0, 0, 3, 1, 4, 3, 1, 8, 3, 1, 0, 3, 2, 4, 3, 2, 8, 3, 2, 0, 3, 3);
      add(entries, CokerStructure.Component.CONCRETE_TILE, 4, 3, 3, 8, 3, 3, 0, 3, 4, 1, 3, 4, 2, 3, 4, 3, 3, 4, 4, 3, 4, 5, 3, 4);
      add(entries, CokerStructure.Component.CONCRETE_TILE, 6, 3, 4, 7, 3, 4, 8, 3, 4);
      add(entries, CokerStructure.Component.CONCRETE, 0, 0, 0, 4, 0, 0, 8, 0, 0, 0, 0, 4, 4, 0, 4, 8, 0, 4, 0, 1, 0, 4, 1, 0);
      add(entries, CokerStructure.Component.CONCRETE, 8, 1, 0, 0, 1, 4, 4, 1, 4, 8, 1, 4, 0, 2, 0, 4, 2, 0, 8, 2, 0, 0, 2, 4);
      add(entries, CokerStructure.Component.CONCRETE, 4, 2, 4, 8, 2, 4);
      add(entries, CokerStructure.Component.STEEL_SLAB_BOTTOM, 1, 0, 1, 2, 0, 1, 4, 0, 1, 5, 0, 1, 6, 0, 1, 7, 0, 1, 1, 0, 2, 5, 0, 2);
      add(entries, CokerStructure.Component.STEEL_SLAB_BOTTOM, 7, 0, 2, 1, 0, 3, 2, 0, 3, 3, 0, 3, 4, 0, 3, 5, 0, 3, 6, 0, 3, 7, 0, 3);
      add(entries, CokerStructure.Component.STEEL_BLOCK, 1, 0, 4);
      add(entries, CokerStructure.Component.TREATED_WOOD, 3, 1, 4);
      if (entries.size() != 612) {
         throw new IllegalStateException("Coker Unit template must contain 612 blocks");
      } else {
         return Collections.unmodifiableList(entries);
      }
   }

   private static void add(List<CokerStructure.Entry> entries, CokerStructure.Component component, int... xyz) {
      if (xyz.length % 3 != 0) {
         throw new IllegalArgumentException("xyz triples required");
      } else {
         for (int i = 0; i < xyz.length; i += 3) {
            CokerStructure.Entry entry = new CokerStructure.Entry(new CokerStructure.LocalPos(xyz[i], xyz[i + 1], xyz[i + 2]), component);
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

   private static CokerStructure.Entry getEntryFrom(List<CokerStructure.Entry> entries, CokerStructure.LocalPos pos) {
      for (CokerStructure.Entry entry : entries) {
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
      REDSTONE_ENGINEERING,
      STEEL_FENCE,
      STEEL_GRATING_SLAB_TOP,
      FLUID_PIPE,
      CONCRETE_TILE,
      CONCRETE,
      STEEL_SLAB_BOTTOM,
      STEEL_BLOCK,
      TREATED_WOOD;
   }

   public static final class Entry {
      private final CokerStructure.LocalPos pos;
      private final CokerStructure.Component component;

      Entry(CokerStructure.LocalPos pos, CokerStructure.Component component) {
         this.pos = pos;
         this.component = component;
      }

      public CokerStructure.LocalPos getPos() {
         return this.pos;
      }

      public CokerStructure.Component getComponent() {
         return this.component;
      }

      public int getCanonicalIndex() {
         return CokerStructure.canonicalIndex(this.pos);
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
         return this.x >= 0 && this.x < 9 && this.y >= 0 && this.y < 23 && this.z >= 0 && this.z < 5;
      }

      @Override
      public boolean equals(Object other) {
         if (this == other) {
            return true;
         } else if (!(other instanceof CokerStructure.LocalPos)) {
            return false;
         } else {
            CokerStructure.LocalPos that = (CokerStructure.LocalPos)other;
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
         } else if (!(other instanceof CokerStructure.WorldPos)) {
            return false;
         } else {
            CokerStructure.WorldPos that = (CokerStructure.WorldPos)other;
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
