package flaxbeard.immersivepetroleum.common.storage;

import java.io.File;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

public final class ReservoirRegionStore {
   private ReservoirRegionStore() {
   }

   public static ReservoirRegionStore.OpenResult open(World world, ReservoirRegionKey key, boolean createIfMissing) {
      if (world == null) {
         return ReservoirRegionStore.OpenResult.failure(ReservoirRegionStore.Status.INVALID_CONTEXT, "world is null", null);
      } else if (key == null) {
         return ReservoirRegionStore.OpenResult.failure(ReservoirRegionStore.Status.INVALID_CONTEXT, "region key is null", null);
      } else if (!world.isRemote && world instanceof WorldServer) {
         WorldServer serverWorld = (WorldServer)world;
         String storageName = key.storageName();
         File expectedFile = resolveShardFile(serverWorld.getChunkSaveLocation(), key);
         boolean existedBeforeLoad = expectedFile.isFile();
         ReservoirRegionData data = (ReservoirRegionData)world.perWorldStorage.loadData(ReservoirRegionData.class, storageName);
         if (data != null) {
            if (existedBeforeLoad && !data.isInitializedForUse()) {
               return ReservoirRegionStore.OpenResult.failure(
                  ReservoirRegionStore.Status.UNREADABLE, "shard file exists but returned data was never initialized", expectedFile
               );
            } else {
               return !data.isUsable()
                  ? ReservoirRegionStore.OpenResult.failure(ReservoirRegionStore.Status.INVALID_DATA, data.getInvalidReason(), expectedFile)
                  : ReservoirRegionStore.OpenResult.success(ReservoirRegionStore.Status.FOUND, data, expectedFile);
            }
         } else if (existedBeforeLoad) {
            return ReservoirRegionStore.OpenResult.failure(
               ReservoirRegionStore.Status.UNREADABLE, "shard file exists but MapStorage could not load it", expectedFile
            );
         } else if (!createIfMissing) {
            return ReservoirRegionStore.OpenResult.failure(ReservoirRegionStore.Status.ABSENT, "shard does not exist", expectedFile);
         } else {
            ReservoirRegionData created = ReservoirRegionData.createNew(key);
            if (!created.isUsable()) {
               return ReservoirRegionStore.OpenResult.failure(ReservoirRegionStore.Status.INVALID_DATA, created.getInvalidReason(), expectedFile);
            } else {
               world.perWorldStorage.setData(storageName, created);
               created.markDirty();
               return ReservoirRegionStore.OpenResult.success(ReservoirRegionStore.Status.CREATED, created, expectedFile);
            }
         }
      } else {
         return ReservoirRegionStore.OpenResult.failure(ReservoirRegionStore.Status.INVALID_CONTEXT, "server WorldServer required", null);
      }
   }

   public static File resolveShardFile(File dimensionChunkRoot, ReservoirRegionKey key) {
      if (dimensionChunkRoot == null) {
         throw new IllegalArgumentException("dimensionChunkRoot");
      } else if (key == null) {
         throw new IllegalArgumentException("key");
      } else {
         File dataDir = new File(dimensionChunkRoot, "data");
         return new File(dataDir, key.storageName() + ".dat");
      }
   }

   public static final class OpenResult {
      private final ReservoirRegionStore.Status status;
      private final ReservoirRegionData data;
      private final String reason;
      private final File file;

      private OpenResult(ReservoirRegionStore.Status status, ReservoirRegionData data, String reason, File file) {
         this.status = status;
         this.data = data;
         this.reason = reason;
         this.file = file;
      }

      static ReservoirRegionStore.OpenResult success(ReservoirRegionStore.Status status, ReservoirRegionData data, File file) {
         return new ReservoirRegionStore.OpenResult(status, data, null, file);
      }

      static ReservoirRegionStore.OpenResult failure(ReservoirRegionStore.Status status, String reason, File file) {
         return new ReservoirRegionStore.OpenResult(status, null, reason, file);
      }

      public ReservoirRegionStore.Status getStatus() {
         return this.status;
      }

      public boolean isSuccess() {
         return this.data != null;
      }

      public ReservoirRegionData getData() {
         return this.data;
      }

      public String getReason() {
         return this.reason;
      }

      public File getFile() {
         return this.file;
      }
   }

   public static enum Status {
      FOUND,
      CREATED,
      ABSENT,
      UNREADABLE,
      INVALID_DATA,
      INVALID_CONTEXT;
   }
}
