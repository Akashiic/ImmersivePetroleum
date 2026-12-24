package flaxbeard.immersivepetroleum.common.well;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

public final class WellStateCodec {
   public static final int CURRENT_VERSION = 1;

   private WellStateCodec() {
   }

   public static NBTTagCompound write(WellState state) {
      if (state == null) {
         throw new IllegalArgumentException("state");
      } else {
         NBTTagCompound tag = new NBTTagCompound();
         tag.setInteger("schema", 1);
         tag.setInteger("pipeUnits", state.getPipeUnits());
         tag.setInteger("wellPipeLength", state.getWellPipeLength());
         tag.setInteger("additionalPipes", state.getAdditionalPipes());
         tag.setBoolean("drillingCompleted", state.isDrillingCompleted());
         tag.setBoolean("pastPhysicalPart", state.isPastPhysicalPart());
         tag.setBoolean("selfDestruct", state.isSelfDestruct());
         tag.setInteger("selfDestructTimer", state.getSelfDestructTimer());
         NBTTagList taps = new NBTTagList();

         for (WellColumn column : state.getTappedColumns()) {
            NBTTagCompound entry = new NBTTagCompound();
            entry.setInteger("x", column.getX());
            entry.setInteger("z", column.getZ());
            taps.appendTag(entry);
         }

         tag.setTag("tappedColumns", taps);
         int[] pipeYs = new int[state.getPhysicalPipeYs().size()];

         for (int i = 0; i < pipeYs.length; i++) {
            pipeYs[i] = state.getPhysicalPipeYs().get(i);
         }

         tag.setIntArray("physicalPipeYs", pipeYs);
         return tag;
      }
   }

   public static WellState read(NBTTagCompound tag) {
      if (tag == null) {
         throw new IllegalArgumentException("tag");
      } else {
         requireType(tag, "schema", 3);
         int schema = tag.getInteger("schema");
         if (schema != 1) {
            throw new WellStateCodec.UnsupportedWellDataVersionException(schema, 1);
         } else {
            requireNoUnexpectedFields(
               tag,
               "schema",
               "pipeUnits",
               "wellPipeLength",
               "additionalPipes",
               "drillingCompleted",
               "pastPhysicalPart",
               "selfDestruct",
               "selfDestructTimer",
               "tappedColumns",
               "physicalPipeYs"
            );
            requireType(tag, "pipeUnits", 3);
            requireType(tag, "wellPipeLength", 3);
            requireType(tag, "additionalPipes", 3);
            requireBoolean(tag, "drillingCompleted");
            requireBoolean(tag, "pastPhysicalPart");
            requireBoolean(tag, "selfDestruct");
            requireType(tag, "selfDestructTimer", 3);
            requireType(tag, "tappedColumns", 9);
            requireType(tag, "physicalPipeYs", 11);
            WellState state = new WellState();
            NBTTagList taps = (NBTTagList)tag.getTag("tappedColumns");
            if (taps.tagCount() > 0 && taps.func_150303_d() != 10) {
               throw new IllegalArgumentException("tappedColumns must contain compounds");
            } else if (taps.tagCount() > 4761) {
               throw new IllegalArgumentException("too many tapped columns in NBT");
            } else {
               for (int i = 0; i < taps.tagCount(); i++) {
                  NBTTagCompound entry = taps.getCompoundTagAt(i);
                  requireNoUnexpectedFields(entry, "x", "z");
                  requireType(entry, "x", 3);
                  requireType(entry, "z", 3);
                  state.addTappedColumn(new WellColumn(entry.getInteger("x"), entry.getInteger("z")));
               }

               int[] pipeYs = tag.getIntArray("physicalPipeYs");
               if (pipeYs.length > WellState.MAX_WORLD_Y - WellState.MIN_WORLD_Y + 1) {
                  throw new IllegalArgumentException("too many physical pipe Ys in NBT");
               } else {
                  Set<Integer> uniqueYs = new HashSet<>();

                  for (int y : pipeYs) {
                     if (!uniqueYs.add(y)) {
                        throw new IllegalArgumentException("duplicate physical pipe Y");
                     }

                     state.addPhysicalPipeY(y);
                  }

                  state.restorePersistedScalars(
                     tag.getInteger("pipeUnits"),
                     tag.getInteger("wellPipeLength"),
                     tag.getInteger("additionalPipes"),
                     tag.getBoolean("drillingCompleted"),
                     tag.getBoolean("pastPhysicalPart"),
                     tag.getBoolean("selfDestruct"),
                     tag.getInteger("selfDestructTimer")
                  );
                  return state;
               }
            }
         }
      }
   }

   private static void requireNoUnexpectedFields(NBTTagCompound tag, String... expected) {
      Set<String> actual = new HashSet<>();

      for (Object raw : tag.func_150296_c()) {
         actual.add((String)raw);
      }

      Set<String> allowed = new HashSet<>();

      for (String key : expected) {
         allowed.add(key);
      }

      actual.removeAll(allowed);
      if (!actual.isEmpty()) {
         throw new IllegalArgumentException("unexpected NBT fields: " + actual);
      }
   }

   private static void requireBoolean(NBTTagCompound tag, String key) {
      requireType(tag, key, 1);
      byte value = tag.getByte(key);
      if (value != 0 && value != 1) {
         throw new IllegalArgumentException("invalid boolean encoding for " + key);
      }
   }

   private static void requireType(NBTTagCompound tag, String key, int type) {
      if (!tag.hasKey(key, type)) {
         throw new IllegalArgumentException("missing or invalid NBT type for " + key);
      }
   }

   public static final class UnsupportedWellDataVersionException extends IllegalArgumentException {
      private final int found;
      private final int supported;

      UnsupportedWellDataVersionException(int found, int supported) {
         super("Unsupported well schema " + found + "; supported=" + supported);
         this.found = found;
         this.supported = supported;
      }

      public int getFound() {
         return this.found;
      }

      public int getSupported() {
         return this.supported;
      }
   }
}
