package flaxbeard.immersivepetroleum.common.reservoir;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirGenesisRandom;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirState;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirType;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirTypeRegistry;
import net.minecraft.world.biome.BiomeGenBase;

public final class ReservoirGenesis {
   private ReservoirGenesis() {
   }

   public static ReservoirGenesis.Result plan(
      long worldSeed, int dimensionId, BiomeGenBase anchorBiome, ReservoirComponentScanner.ScanResult scan, ReservoirTypeRegistry registry
   ) {
      if (scan == null) {
         throw new IllegalArgumentException("scan");
      } else if (registry == null) {
         throw new IllegalArgumentException("registry");
      } else if (scan.getStatus() == ReservoirComponentScanner.Status.OUTSIDE) {
         return ReservoirGenesis.Result.failure(ReservoirGenesis.ResultStatus.OUTSIDE);
      } else if (scan.getStatus() == ReservoirComponentScanner.Status.LIMIT_EXCEEDED) {
         return ReservoirGenesis.Result.failure(ReservoirGenesis.ResultStatus.LIMIT_EXCEEDED);
      } else if (!scan.isFound()) {
         throw new IllegalArgumentException("unsupported scan status");
      } else {
         ReservoirGenesisRandom random = ReservoirGenesisRandom.forReservoir(worldSeed, dimensionId, scan.getAnchorX(), scan.getAnchorZ(), 1);
         ReservoirType type = registry.choose(dimensionId, anchorBiome, random);
         if (type == null) {
            return ReservoirGenesis.Result.failure(ReservoirGenesis.ResultStatus.NO_ELIGIBLE_TYPE);
         } else {
            long capacity;
            if (type.getMinSize() == type.getMaxSize()) {
               capacity = type.getMinSize();
            } else {
               float delta = random.nextFloat();
               float interpolated = (float)type.getMinSize() + delta * ((float)type.getMaxSize() - (float)type.getMinSize());
               capacity = (long)interpolated;
               capacity = Math.max(type.getMinSize(), Math.min(type.getMaxSize(), capacity));
            }

            ReservoirRecord record = new ReservoirRecord(1, scan.getAnchorX(), scan.getAnchorZ(), type.getId(), new ReservoirState(capacity, capacity));
            return ReservoirGenesis.Result.planned(type, record);
         }
      }
   }

   public static final class Result {
      private final ReservoirGenesis.ResultStatus status;
      private final ReservoirType type;
      private final ReservoirRecord record;

      private Result(ReservoirGenesis.ResultStatus status, ReservoirType type, ReservoirRecord record) {
         this.status = status;
         this.type = type;
         this.record = record;
      }

      static ReservoirGenesis.Result planned(ReservoirType type, ReservoirRecord record) {
         return new ReservoirGenesis.Result(ReservoirGenesis.ResultStatus.PLANNED, type, record);
      }

      static ReservoirGenesis.Result failure(ReservoirGenesis.ResultStatus status) {
         return new ReservoirGenesis.Result(status, null, null);
      }

      public ReservoirGenesis.ResultStatus getStatus() {
         return this.status;
      }

      public boolean isPlanned() {
         return this.status == ReservoirGenesis.ResultStatus.PLANNED;
      }

      public ReservoirType getType() {
         return this.type;
      }

      public ReservoirRecord getRecord() {
         return this.record;
      }
   }

   public static enum ResultStatus {
      PLANNED,
      OUTSIDE,
      LIMIT_EXCEEDED,
      NO_ELIGIBLE_TYPE;
   }
}
