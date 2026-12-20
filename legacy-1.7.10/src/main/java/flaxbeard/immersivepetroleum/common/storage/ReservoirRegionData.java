package flaxbeard.immersivepetroleum.common.storage;

import flaxbeard.immersivepetroleum.common.reservoir.ReservoirComponentScanner;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRecord;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldSavedData;

public final class ReservoirRegionData extends WorldSavedData {
   public static final int CURRENT_SCHEMA = 1;
   private final ReservoirRegionKey regionKey;
   private final Map<Long, ReservoirRecord> records = new TreeMap<>();
   private String invalidReason;
   private boolean initializedForUse;

   public ReservoirRegionData(String mapName) {
      super(mapName);
      this.regionKey = ReservoirRegionKey.parseStorageName(mapName);
      if (this.regionKey == null) {
         this.invalidReason = "invalid map name: " + mapName;
      }
   }

   static ReservoirRegionData createNew(ReservoirRegionKey key) {
      if (key == null) {
         throw new IllegalArgumentException("key");
      } else {
         ReservoirRegionData data = new ReservoirRegionData(key.storageName());
         if (data.regionKey == null) {
            throw new IllegalStateException("generated region name was invalid");
         } else {
            data.initializedForUse = true;
            data.invalidReason = null;
            return data;
         }
      }
   }

   public ReservoirRegionKey getRegionKey() {
      return this.regionKey;
   }

   public boolean isUsable() {
      return this.initializedForUse && this.invalidReason == null;
   }

   public String getInvalidReason() {
      return this.invalidReason;
   }

   public boolean isInitializedForUse() {
      return this.initializedForUse;
   }

   public int size() {
      this.requireUsable();
      return this.records.size();
   }

   public ReservoirRecord get(int anchorX, int anchorZ) {
      this.requireUsable();
      return this.records.get(ReservoirComponentScanner.pack(anchorX, anchorZ));
   }

   public Collection<ReservoirRecord> recordsView() {
      this.requireUsable();
      return Collections.unmodifiableCollection(this.records.values());
   }

   public boolean addNew(ReservoirRecord record) {
      this.requireUsable();
      if (record == null) {
         throw new IllegalArgumentException("record");
      } else {
         ReservoirRegionKey actual = ReservoirRegionKey.fromBlock(record.getAnchorX(), record.getAnchorZ());
         if (!this.regionKey.equals(actual)) {
            throw new IllegalArgumentException("record anchor belongs to " + actual + ", not " + this.regionKey);
         } else {
            long key = ReservoirComponentScanner.pack(record.getAnchorX(), record.getAnchorZ());
            if (this.records.containsKey(key)) {
               return false;
            } else {
               this.attach(record);
               this.records.put(key, record);
               this.markDirty();
               return true;
            }
         }
      }
   }

   public void readFromNBT(NBTTagCompound nbt) {
      this.initializedForUse = true;
      this.records.clear();
      if (this.regionKey != null) {
         this.invalidReason = null;

         try {
            int schema = nbt.getInteger("schema");
            if (schema != 1) {
               this.invalidate("unsupported region schema " + schema);
               return;
            }

            int savedX = nbt.getInteger("regionX");
            int savedZ = nbt.getInteger("regionZ");
            if (savedX != this.regionKey.getX() || savedZ != this.regionKey.getZ()) {
               this.invalidate("region identity mismatch: saved=" + savedX + "," + savedZ);
               return;
            }

            NBTTagList list = nbt.getTagList("reservoirs", 10);

            for (int i = 0; i < list.tagCount(); i++) {
               ReservoirRecord record = ReservoirRecordCodec.read(list.getCompoundTagAt(i));
               ReservoirRegionKey actual = ReservoirRegionKey.fromBlock(record.getAnchorX(), record.getAnchorZ());
               if (!this.regionKey.equals(actual)) {
                  this.invalidate("record anchor outside shard at index " + i);
                  return;
               }

               long key = ReservoirComponentScanner.pack(record.getAnchorX(), record.getAnchorZ());
               if (this.records.containsKey(key)) {
                  this.invalidate("duplicate reservoir anchor at index " + i);
                  return;
               }

               this.attach(record);
               this.records.put(key, record);
            }
         } catch (RuntimeException var11) {
            this.invalidate("record decode failure: " + var11.getClass().getSimpleName() + ": " + var11.getMessage());
         }
      }
   }

   public void writeToNBT(NBTTagCompound nbt) {
      this.requireUsable();
      nbt.setInteger("schema", 1);
      nbt.setInteger("regionX", this.regionKey.getX());
      nbt.setInteger("regionZ", this.regionKey.getZ());
      NBTTagList list = new NBTTagList();

      for (ReservoirRecord record : this.records.values()) {
         list.appendTag(ReservoirRecordCodec.write(record));
      }

      nbt.setTag("reservoirs", list);
   }

   private void attach(ReservoirRecord record) {
      record.attachDirtyCallback(new ReservoirRecord.DirtyCallback() {
         @Override
         public void markDirty() {
            ReservoirRegionData.this.markDirty();
         }
      });
   }

   private void invalidate(String reason) {
      this.records.clear();
      this.invalidReason = reason == null ? "unknown invalid state" : reason;
      this.setDirty(false);
   }

   private void requireUsable() {
      if (!this.isUsable()) {
         throw new IllegalStateException("Reservoir region is read-only invalid: " + this.invalidReason);
      }
   }
}
