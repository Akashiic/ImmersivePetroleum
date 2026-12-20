package flaxbeard.immersivepetroleum.common.diagnostics;

import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirNoiseFieldV1;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirState;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirTypeRegistry;
import flaxbeard.immersivepetroleum.common.reservoir.DefaultReservoirTypes;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirComponentScanner;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirGenesis;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRecord;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirResolver;
import flaxbeard.immersivepetroleum.common.storage.ReservoirRegionKey;
import flaxbeard.immersivepetroleum.common.storage.ReservoirRegionStore;
import java.io.File;
import java.util.Collections;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;

public final class ReservoirGenesisProbe {
   public static final String PROPERTY = "immersivepetroleum.genesisProbe";
   private static final int SEARCH_ORIGIN = 100000;
   private static final int SEARCH_SIDE = 512;
   private static final long EXTRACTION = 1234L;

   private ReservoirGenesisProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.genesisProbe", "").trim();
      if (!mode.isEmpty()) {
         if (server == null) {
            throw new IllegalStateException("Genesis probe requires server");
         } else {
            WorldServer overworld = server.worldServerForDimension(0);
            if (overworld == null) {
               throw new IllegalStateException("Genesis probe requires overworld");
            } else {
               ReservoirGenesisProbe.Target target = findTarget(overworld);
               if ("write".equals(mode)) {
                  runWrite(server, overworld, target);
               } else if ("verify".equals(mode)) {
                  runVerify(overworld, target);
               } else {
                  if (!"verify-mutated".equals(mode)) {
                     throw new IllegalArgumentException("Unknown genesis probe mode: " + mode);
                  }

                  runVerifyMutated(overworld, target);
               }

               overworld.perWorldStorage.saveAllData();
               ImmersivePetroleum.logger
                  .info(
                     "GENESIS_PROBE_PASS mode={} target={},{} anchor={},{} type={} capacity={} amount={}",
                     new Object[]{
                        mode,
                        target.queryX,
                        target.queryZ,
                        target.anchorX,
                        target.anchorZ,
                        target.expectedTypeId,
                        target.expectedCapacity,
                        expectedAmount(mode, target.expectedCapacity)
                     }
                  );
               server.initiateShutdown();
            }
         }
      }
   }

   private static void runWrite(MinecraftServer server, WorldServer world, ReservoirGenesisProbe.Target target) {
      assertChunkUnloaded(world, target.queryX, target.queryZ, "before initial resolve");
      ReservoirResolver resolver = new ReservoirResolver(DefaultReservoirTypes.createRegistry());
      ReservoirResolver.Result created = resolver.resolveOrCreate(world, target.queryX, target.queryZ);
      requireStatus(created, ReservoirResolver.ResultStatus.CREATED, "initial resolve");
      requireMatches(created, target, target.expectedCapacity, target.queryStrength);
      assertChunkUnloaded(world, target.queryX, target.queryZ, "after initial resolve");
      ReservoirResolver.Result repeated = resolver.resolveOrCreate(world, target.queryX, target.queryZ);
      requireStatus(repeated, ReservoirResolver.ResultStatus.FOUND_EXISTING, "same-session repeat");
      requireMatches(repeated, target, target.expectedCapacity, target.queryStrength);
      if (repeated.getRecord() != created.getRecord()) {
         throw new IllegalStateException("same-session resolver did not reuse persisted record instance");
      } else {
         int[] sibling = findSibling(target);
         assertChunkUnloaded(world, sibling[0], sibling[1], "before sibling resolve");
         ReservoirResolver.Result siblingResult = resolver.resolveOrCreate(world, sibling[0], sibling[1]);
         requireStatus(siblingResult, ReservoirResolver.ResultStatus.FOUND_EXISTING, "same-component sibling resolve");
         requireMatches(siblingResult, target, target.expectedCapacity, target.siblingStrength);
         assertChunkUnloaded(world, sibling[0], sibling[1], "after sibling resolve");
         verifyEndHasNoEligibleTypeAndNoShard(server, target);
      }
   }

   private static void runVerify(WorldServer world, ReservoirGenesisProbe.Target target) {
      assertChunkUnloaded(world, target.queryX, target.queryZ, "before restart verify");
      ReservoirResolver resolver = new ReservoirResolver(DefaultReservoirTypes.createRegistry());
      ReservoirResolver.Result existing = resolver.resolveOrCreate(world, target.queryX, target.queryZ);
      requireStatus(existing, ReservoirResolver.ResultStatus.FOUND_EXISTING, "restart verify");
      requireMatches(existing, target, target.expectedCapacity, target.queryStrength);
      assertChunkUnloaded(world, target.queryX, target.queryZ, "after restart verify");
      long before = existing.getRecord().getAmount();
      long extracted = existing.getRecord().extract(1234L, ReservoirState.Action.EXECUTE);
      if (extracted == 1234L && existing.getRecord().getAmount() == before - 1234L) {
         ReservoirRegionKey key = ReservoirRegionKey.fromBlock(target.anchorX, target.anchorZ);
         ReservoirRegionStore.OpenResult opened = ReservoirRegionStore.open(world, key, false);
         if (!opened.isSuccess() || !opened.getData().isDirty()) {
            throw new IllegalStateException("genesis verify mutation did not dirty owning shard");
         }
      } else {
         throw new IllegalStateException("genesis verify extraction conservation failed");
      }
   }

   private static void runVerifyMutated(WorldServer world, ReservoirGenesisProbe.Target target) {
      ReservoirResolver resolver = new ReservoirResolver(DefaultReservoirTypes.createRegistry());
      ReservoirResolver.Result existing = resolver.resolveOrCreate(world, target.queryX, target.queryZ);
      requireStatus(existing, ReservoirResolver.ResultStatus.FOUND_EXISTING, "mutated restart verify");
      requireMatches(existing, target, target.expectedCapacity - 1234L, target.queryStrength);
      assertChunkUnloaded(world, target.queryX, target.queryZ, "after mutated restart verify");
      ReservoirTypeRegistry emptyRegistry = new ReservoirTypeRegistry(Collections.emptyList());
      ReservoirResolver orphanResolver = new ReservoirResolver(emptyRegistry);
      long beforeOrphanCheck = existing.getRecord().getAmount();
      ReservoirResolver.Result orphan = orphanResolver.resolveOrCreate(world, target.queryX, target.queryZ);
      requireStatus(orphan, ReservoirResolver.ResultStatus.ORPHANED_TYPE, "orphaned type protection");
      ReservoirRegionKey key = ReservoirRegionKey.fromBlock(target.anchorX, target.anchorZ);
      ReservoirRegionStore.OpenResult opened = ReservoirRegionStore.open(world, key, false);
      if (!opened.isSuccess()) {
         throw new IllegalStateException("orphan check could not reopen shard");
      } else {
         ReservoirRecord preserved = opened.getData().get(target.anchorX, target.anchorZ);
         if (preserved == null || preserved.getAmount() != beforeOrphanCheck) {
            throw new IllegalStateException("orphaned type check mutated persisted reservoir");
         }
      }
   }

   private static void verifyEndHasNoEligibleTypeAndNoShard(MinecraftServer server, ReservoirGenesisProbe.Target target) {
      WorldServer end = server.worldServerForDimension(1);
      if (end == null) {
         throw new IllegalStateException("Genesis probe requires The End");
      } else {
         ReservoirRegionKey key = ReservoirRegionKey.fromBlock(target.anchorX, target.anchorZ);
         File shard = ReservoirRegionStore.resolveShardFile(end.getChunkSaveLocation(), key);
         if (shard.exists()) {
            throw new IllegalStateException("End genesis test expected absent shard before resolve");
         } else {
            assertChunkUnloaded(end, target.queryX, target.queryZ, "before End resolve");
            ReservoirResolver.Result result = new ReservoirResolver(DefaultReservoirTypes.createRegistry()).resolveOrCreate(end, target.queryX, target.queryZ);
            requireStatus(result, ReservoirResolver.ResultStatus.NO_ELIGIBLE_TYPE, "End no-eligible-type resolve");
            assertChunkUnloaded(end, target.queryX, target.queryZ, "after End resolve");
            if (shard.exists()) {
               throw new IllegalStateException("NO_ELIGIBLE_TYPE created an End shard");
            }
         }
      }
   }

   private static ReservoirGenesisProbe.Target findTarget(WorldServer world) {
      ReservoirNoiseFieldV1 field = new ReservoirNoiseFieldV1(world.getSeed());
      ReservoirComponentScanner scanner = new ReservoirComponentScanner();
      ReservoirTypeRegistry registry = DefaultReservoirTypes.createRegistry();

      for (int dz = 0; dz < 512; dz++) {
         int z = 100000 + dz;

         for (int dx = 0; dx < 512; dx++) {
            int x = 100000 + dx;
            if (field.contains(x, z)) {
               int siblingX = x;
               int siblingZ = z;
               if ((x & 15) == 15 && field.contains(x + 1, z)) {
                  siblingX = x + 1;
               } else {
                  if ((z & 15) != 15 || !field.contains(x, z + 1)) {
                     continue;
                  }

                  siblingZ = z + 1;
               }

               if (!world.blockExists(x, 0, z) && !world.blockExists(siblingX, 0, siblingZ)) {
                  ReservoirComponentScanner.ScanResult scan = scanner.scan(field, x, z);
                  if (scan.isFound()) {
                     BiomeGenBase biome = world.getWorldChunkManager().getBiomeGenAt(scan.getAnchorX(), scan.getAnchorZ());
                     ReservoirGenesis.Result plan = ReservoirGenesis.plan(world.getSeed(), world.provider.dimensionId, biome, scan, registry);
                     if (plan.isPlanned()) {
                        return new ReservoirGenesisProbe.Target(
                           x,
                           z,
                           siblingX,
                           siblingZ,
                           scan.getAnchorX(),
                           scan.getAnchorZ(),
                           plan.getType().getId(),
                           plan.getRecord().getCapacity(),
                           field.sample(x, z),
                           field.sample(siblingX, siblingZ)
                        );
                     }
                  }
               }
            }
         }
      }

      throw new IllegalStateException("No unloaded cross-chunk reservoir target found in search window");
   }

   private static int[] findSibling(ReservoirGenesisProbe.Target target) {
      return new int[]{target.siblingX, target.siblingZ};
   }

   private static void requireMatches(ReservoirResolver.Result result, ReservoirGenesisProbe.Target target, long expectedAmount, double expectedFieldStrength) {
      if (!result.isSuccess()) {
         throw new IllegalStateException("Expected successful resolver result");
      } else {
         ReservoirRecord record = result.getRecord();
         if (record.getAnchorX() != target.anchorX || record.getAnchorZ() != target.anchorZ) {
            throw new IllegalStateException("canonical anchor mismatch");
         } else if (!target.expectedTypeId.equals(result.getType().getId()) || !target.expectedTypeId.equals(record.getTypeId())) {
            throw new IllegalStateException("reservoir type mismatch");
         } else if (record.getCapacity() != target.expectedCapacity || record.getAmount() != expectedAmount) {
            throw new IllegalStateException(
               "reservoir quantity mismatch capacity=" + record.getCapacity() + " amount=" + record.getAmount() + " expectedAmount=" + expectedAmount
            );
         } else if (Math.abs(result.getFieldStrength() - expectedFieldStrength) > 1.0E-12) {
            throw new IllegalStateException("field strength mismatch actual=" + result.getFieldStrength() + " expected=" + expectedFieldStrength);
         }
      }
   }

   private static void requireStatus(ReservoirResolver.Result result, ReservoirResolver.ResultStatus expected, String operation) {
      if (result.getStatus() != expected) {
         throw new IllegalStateException(operation + " expected=" + expected + " actual=" + result.getStatus() + " reason=" + result.getReason());
      }
   }

   private static void assertChunkUnloaded(WorldServer world, int x, int z, String phase) {
      if (world.blockExists(x, 0, z)) {
         throw new IllegalStateException(phase + " unexpectedly found loaded chunk " + (x >> 4) + "," + (z >> 4));
      }
   }

   private static long expectedAmount(String mode, long capacity) {
      return "write".equals(mode) ? capacity : capacity - 1234L;
   }

   private static final class Target {
      private final int queryX;
      private final int queryZ;
      private final int siblingX;
      private final int siblingZ;
      private final int anchorX;
      private final int anchorZ;
      private final String expectedTypeId;
      private final long expectedCapacity;
      private final double queryStrength;
      private final double siblingStrength;

      private Target(
         int queryX,
         int queryZ,
         int siblingX,
         int siblingZ,
         int anchorX,
         int anchorZ,
         String expectedTypeId,
         long expectedCapacity,
         double queryStrength,
         double siblingStrength
      ) {
         this.queryX = queryX;
         this.queryZ = queryZ;
         this.siblingX = siblingX;
         this.siblingZ = siblingZ;
         this.anchorX = anchorX;
         this.anchorZ = anchorZ;
         this.expectedTypeId = expectedTypeId;
         this.expectedCapacity = expectedCapacity;
         this.queryStrength = queryStrength;
         this.siblingStrength = siblingStrength;
      }
   }
}
