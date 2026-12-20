package flaxbeard.immersivepetroleum.common.reservoir;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirNoiseFieldV1;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirType;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirTypeRegistry;
import flaxbeard.immersivepetroleum.common.storage.ReservoirRegionData;
import flaxbeard.immersivepetroleum.common.storage.ReservoirRegionKey;
import flaxbeard.immersivepetroleum.common.storage.ReservoirRegionStore;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;

public final class ReservoirResolver {
   private final ReservoirTypeRegistry registry;
   private final ReservoirComponentScanner scanner;
   private boolean hasCachedField;
   private long cachedFieldSeed;
   private ReservoirNoiseFieldV1 cachedField;

   public ReservoirResolver(ReservoirTypeRegistry registry) {
      this(registry, 65536);
   }

   public ReservoirResolver(ReservoirTypeRegistry registry, int maxScanColumns) {
      if (registry == null) {
         throw new IllegalArgumentException("registry");
      } else {
         this.registry = registry;
         this.scanner = new ReservoirComponentScanner(maxScanColumns);
      }
   }

   public ReservoirTypeRegistry getRegistry() {
      return this.registry;
   }

   public void clearFieldCache() {
      this.hasCachedField = false;
      this.cachedField = null;
   }

   public ReservoirResolver.Result resolveOrCreate(World world, int blockX, int blockZ) {
      if (world != null && !world.isRemote && world instanceof WorldServer) {
         WorldServer serverWorld = (WorldServer)world;
         ReservoirNoiseFieldV1 field = this.fieldForSeed(serverWorld.getSeed());
         ReservoirComponentScanner.ScanResult scan = this.scanner.scan(field, blockX, blockZ);
         return this.resolveCompletedScan(serverWorld, scan);
      } else {
         return ReservoirResolver.Result.failure(ReservoirResolver.ResultStatus.INVALID_CONTEXT, "server WorldServer required");
      }
   }

   ReservoirResolver.Result resolveCompletedScan(WorldServer serverWorld, ReservoirComponentScanner.ScanResult scan) {
      if (serverWorld != null && !serverWorld.isRemote && scan != null) {
         if (scan.getStatus() == ReservoirComponentScanner.Status.OUTSIDE) {
            return ReservoirResolver.Result.failure(ReservoirResolver.ResultStatus.OUTSIDE, null);
         } else if (scan.getStatus() == ReservoirComponentScanner.Status.LIMIT_EXCEEDED) {
            return ReservoirResolver.Result.failure(ReservoirResolver.ResultStatus.LIMIT_EXCEEDED, "component scan hard limit reached");
         } else {
            int anchorX = scan.getAnchorX();
            int anchorZ = scan.getAnchorZ();
            double fieldStrength = scan.getStartStrength();
            ReservoirRegionKey regionKey = ReservoirRegionKey.fromBlock(anchorX, anchorZ);
            ReservoirRegionStore.OpenResult opened = ReservoirRegionStore.open(serverWorld, regionKey, false);
            if (opened.isSuccess()) {
               ReservoirRecord existing = opened.getData().get(anchorX, anchorZ);
               if (existing != null) {
                  return this.resolveExisting(existing, fieldStrength);
               }
            } else if (opened.getStatus() != ReservoirRegionStore.Status.ABSENT) {
               return ReservoirResolver.Result.failure(ReservoirResolver.ResultStatus.STORAGE_ERROR, opened.getStatus() + ": " + opened.getReason());
            }

            BiomeGenBase biome;
            try {
               biome = serverWorld.getWorldChunkManager().getBiomeGenAt(anchorX, anchorZ);
            } catch (RuntimeException var15) {
               return ReservoirResolver.Result.failure(
                  ReservoirResolver.ResultStatus.BIOME_LOOKUP_ERROR, var15.getClass().getSimpleName() + ": " + var15.getMessage()
               );
            }

            ReservoirGenesis.Result genesis = ReservoirGenesis.plan(
               serverWorld.getSeed(), serverWorld.provider.dimensionId, biome, scan, this.registry
            );
            if (!genesis.isPlanned()) {
               return genesis.getStatus() == ReservoirGenesis.ResultStatus.NO_ELIGIBLE_TYPE
                  ? ReservoirResolver.Result.failure(ReservoirResolver.ResultStatus.NO_ELIGIBLE_TYPE, null)
                  : ReservoirResolver.Result.failure(ReservoirResolver.ResultStatus.GENESIS_ERROR, genesis.getStatus().name());
            } else {
               ReservoirRegionData target;
               if (opened.isSuccess()) {
                  target = opened.getData();
               } else {
                  opened = ReservoirRegionStore.open(serverWorld, regionKey, true);
                  if (!opened.isSuccess()) {
                     return ReservoirResolver.Result.failure(ReservoirResolver.ResultStatus.STORAGE_ERROR, opened.getStatus() + ": " + opened.getReason());
                  }

                  target = opened.getData();
               }

               ReservoirRecord raced = target.get(anchorX, anchorZ);
               if (raced != null) {
                  return this.resolveExisting(raced, fieldStrength);
               } else {
                  ReservoirRecord created = genesis.getRecord();
                  if (!target.addNew(created)) {
                     ReservoirRecord afterConflict = target.get(anchorX, anchorZ);
                     return afterConflict != null
                        ? this.resolveExisting(afterConflict, fieldStrength)
                        : ReservoirResolver.Result.failure(ReservoirResolver.ResultStatus.STORAGE_ERROR, "record insertion conflict");
                  } else {
                     return ReservoirResolver.Result.success(ReservoirResolver.ResultStatus.CREATED, created, genesis.getType(), fieldStrength);
                  }
               }
            }
         }
      } else {
         return ReservoirResolver.Result.failure(ReservoirResolver.ResultStatus.INVALID_CONTEXT, "server scan required");
      }
   }

   private ReservoirResolver.Result resolveExisting(ReservoirRecord record, double fieldStrength) {
      if (record.getAlgorithmVersion() != 1) {
         return ReservoirResolver.Result.failure(ReservoirResolver.ResultStatus.UNSUPPORTED_ALGORITHM, "record algorithm=" + record.getAlgorithmVersion());
      } else {
         ReservoirType type = this.registry.get(record.getTypeId());
         return type == null
            ? ReservoirResolver.Result.failure(ReservoirResolver.ResultStatus.ORPHANED_TYPE, record.getTypeId())
            : ReservoirResolver.Result.success(ReservoirResolver.ResultStatus.FOUND_EXISTING, record, type, fieldStrength);
      }
   }

   private ReservoirNoiseFieldV1 fieldForSeed(long seed) {
      if (!this.hasCachedField || this.cachedFieldSeed != seed || this.cachedField == null) {
         this.cachedFieldSeed = seed;
         this.cachedField = new ReservoirNoiseFieldV1(seed);
         this.hasCachedField = true;
      }

      return this.cachedField;
   }

   public static final class Result {
      private final ReservoirResolver.ResultStatus status;
      private final ReservoirRecord record;
      private final ReservoirType type;
      private final String reason;
      private final double fieldStrength;

      private Result(ReservoirResolver.ResultStatus status, ReservoirRecord record, ReservoirType type, String reason, double fieldStrength) {
         this.status = status;
         this.record = record;
         this.type = type;
         this.reason = reason;
         this.fieldStrength = fieldStrength;
      }

      static ReservoirResolver.Result success(ReservoirResolver.ResultStatus status, ReservoirRecord record, ReservoirType type, double fieldStrength) {
         return new ReservoirResolver.Result(status, record, type, null, fieldStrength);
      }

      static ReservoirResolver.Result failure(ReservoirResolver.ResultStatus status, String reason) {
         return new ReservoirResolver.Result(status, null, null, reason, -1.0);
      }

      public ReservoirResolver.ResultStatus getStatus() {
         return this.status;
      }

      public boolean isSuccess() {
         return this.record != null && this.type != null;
      }

      public ReservoirRecord getRecord() {
         return this.record;
      }

      public ReservoirType getType() {
         return this.type;
      }

      public String getReason() {
         return this.reason;
      }

      public double getFieldStrength() {
         return this.fieldStrength;
      }
   }

   public static enum ResultStatus {
      FOUND_EXISTING,
      CREATED,
      OUTSIDE,
      NO_ELIGIBLE_TYPE,
      LIMIT_EXCEEDED,
      STORAGE_ERROR,
      BIOME_LOOKUP_ERROR,
      UNSUPPORTED_ALGORITHM,
      ORPHANED_TYPE,
      GENESIS_ERROR,
      INVALID_CONTEXT;
   }
}
