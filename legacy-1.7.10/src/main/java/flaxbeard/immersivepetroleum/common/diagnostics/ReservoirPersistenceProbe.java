package flaxbeard.immersivepetroleum.common.diagnostics;

import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirState;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRecord;
import flaxbeard.immersivepetroleum.common.storage.ReservoirRegionData;
import flaxbeard.immersivepetroleum.common.storage.ReservoirRegionKey;
import flaxbeard.immersivepetroleum.common.storage.ReservoirRegionStore;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;

public final class ReservoirPersistenceProbe {
   public static final String PROPERTY = "immersivepetroleum.persistenceProbe";
   private static final int ANCHOR_X = 123;
   private static final int ANCHOR_Z = -321;
   private static final long CAPACITY = 32500000L;
   private static final long INITIAL_AMOUNT = 12345678L;
   private static final long EXTRACTION = 12345L;
   private static final long MUTATED_AMOUNT = 12333333L;

   private ReservoirPersistenceProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.persistenceProbe", "").trim();
      if (!mode.isEmpty()) {
         if (server == null) {
            throw new IllegalStateException("Persistence probe requires server");
         } else {
            WorldServer world = server.worldServerForDimension(0);
            if (world == null) {
               throw new IllegalStateException("Persistence probe requires overworld");
            } else {
               ReservoirRegionKey key = ReservoirRegionKey.fromBlock(123, -321);
               if ("write".equals(mode)) {
                  runWrite(world, key);
               } else if ("verify".equals(mode)) {
                  runVerifyAndMutate(world, key);
               } else {
                  if (!"verify-mutated".equals(mode)) {
                     throw new IllegalArgumentException("Unknown persistence probe mode: " + mode);
                  }

                  runVerifyMutated(world, key);
               }

               world.perWorldStorage.saveAllData();
               ImmersivePetroleum.logger
                  .info("PERSISTENCE_PROBE_PASS mode={} file={}", new Object[]{mode, ReservoirRegionStore.resolveShardFile(world.getChunkSaveLocation(), key)});
               server.initiateShutdown();
            }
         }
      }
   }

   private static void runWrite(WorldServer world, ReservoirRegionKey key) {
      ReservoirRegionStore.OpenResult opened = ReservoirRegionStore.open(world, key, true);
      requireSuccess(opened, "write/open");
      ReservoirRegionData data = opened.getData();
      if (data.get(123, -321) != null) {
         throw new IllegalStateException("write probe expected a fresh reservoir anchor");
      } else {
         ReservoirRecord record = new ReservoirRecord(1, 123, -321, "immersivepetroleum:oil", new ReservoirState(32500000L, 12345678L));
         if (!data.addNew(record)) {
            throw new IllegalStateException("write probe could not add record");
         } else {
            world.perWorldStorage.saveAllData();
            ReservoirRegionStore.OpenResult reopened = ReservoirRegionStore.open(world, key, false);
            requireSuccess(reopened, "write/reopen-same-session");
            requireRecord(reopened.getData(), 12345678L);
         }
      }
   }

   private static void runVerifyAndMutate(WorldServer world, ReservoirRegionKey key) {
      ReservoirRegionStore.OpenResult opened = ReservoirRegionStore.open(world, key, false);
      requireSuccess(opened, "verify/open");
      ReservoirRecord record = requireRecord(opened.getData(), 12345678L);
      long extracted = record.extract(12345L, ReservoirState.Action.EXECUTE);
      if (extracted != 12345L || record.getAmount() != 12333333L) {
         throw new IllegalStateException("verify probe extraction conservation failed");
      } else if (!opened.getData().isDirty()) {
         throw new IllegalStateException("verify probe mutation did not dirty owning shard");
      }
   }

   private static void runVerifyMutated(WorldServer world, ReservoirRegionKey key) {
      ReservoirRegionStore.OpenResult opened = ReservoirRegionStore.open(world, key, false);
      requireSuccess(opened, "verify-mutated/open");
      requireRecord(opened.getData(), 12333333L);
   }

   private static ReservoirRecord requireRecord(ReservoirRegionData data, long expectedAmount) {
      ReservoirRecord record = data.get(123, -321);
      if (record == null) {
         throw new IllegalStateException("persistence probe record missing");
      } else if (record.getAlgorithmVersion() != 1) {
         throw new IllegalStateException("persistence probe algorithm version mismatch");
      } else if (!"immersivepetroleum:oil".equals(record.getTypeId())) {
         throw new IllegalStateException("persistence probe type mismatch: " + record.getTypeId());
      } else if (record.getCapacity() == 32500000L && record.getAmount() == expectedAmount) {
         return record;
      } else {
         throw new IllegalStateException(
            "persistence probe quantity mismatch capacity=" + record.getCapacity() + " amount=" + record.getAmount() + " expectedAmount=" + expectedAmount
         );
      }
   }

   private static void requireSuccess(ReservoirRegionStore.OpenResult result, String operation) {
      if (!result.isSuccess()) {
         throw new IllegalStateException(operation + " failed: " + result.getStatus() + " reason=" + result.getReason() + " file=" + result.getFile());
      }
   }
}
