package flaxbeard.immersivepetroleum.common.diagnostics;

import cpw.mods.fml.common.registry.GameRegistry;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.tile.TileEntityWell;
import flaxbeard.immersivepetroleum.common.tile.TileEntityWellPipe;
import flaxbeard.immersivepetroleum.common.well.WellColumn;
import java.util.Arrays;
import java.util.List;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;

public final class WellInfrastructureProbe {
   public static final String PROPERTY = "immersivepetroleum.wellProbe";
   private static final int X = 220;
   private static final int Y = 5;
   private static final int Z = 220;

   private WellInfrastructureProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.wellProbe", "").trim();
      if (!mode.isEmpty()) {
         if (server == null) {
            throw new IllegalStateException("Well probe requires server");
         } else {
            WorldServer world = server.worldServerForDimension(0);
            if (world == null) {
               throw new IllegalStateException("Well probe requires overworld");
            } else {
               verifyRegistry();
               if ("write".equals(mode)) {
                  runWrite(world);
               } else if ("verify".equals(mode)) {
                  runVerifyAndMutate(world);
               } else {
                  if (!"verify-mutated".equals(mode)) {
                     throw new IllegalArgumentException("Unknown Well probe mode: " + mode);
                  }

                  runVerifyMutated(world);
               }

               try {
                  world.saveAllChunks(true, null);
               } catch (Exception var4) {
                  throw new IllegalStateException("Well probe save failed", var4);
               }

               ImmersivePetroleum.logger.info("WELL_INFRASTRUCTURE_PROBE_PASS mode={}", new Object[]{mode});
               server.initiateShutdown();
            }
         }
      }
   }

   private static void verifyRegistry() {
      if (GameRegistry.findBlock("immersivepetroleum", "well") != PetroleumBlocks.WELL) {
         throw new IllegalStateException("Well block registry mismatch");
      } else if (GameRegistry.findBlock("immersivepetroleum", "well_pipe") != PetroleumBlocks.WELL_PIPE) {
         throw new IllegalStateException("WellPipe block registry mismatch");
      } else if (GameRegistry.findItem("immersivepetroleum", "well") != null || GameRegistry.findItem("immersivepetroleum", "well_pipe") != null) {
         throw new IllegalStateException("Hidden Well infrastructure unexpectedly has ItemBlock");
      }
   }

   private static void runWrite(WorldServer world) {
      world.getChunkFromBlockCoords(220, 220);
      if (!world.setBlock(220, 5, 220, PetroleumBlocks.WELL, 0, 3)) {
         throw new IllegalStateException("Could not place Well block");
      } else {
         for (int y = 6; y <= 8; y++) {
            if (!world.setBlock(220, y, 220, PetroleumBlocks.WELL_PIPE, 0, 3)) {
               throw new IllegalStateException("Could not place WellPipe at y=" + y);
            }
         }

         TileEntityWell well = requireWell(world);
         List<WellColumn> taps = Arrays.asList(new WellColumn(100, 100), new WellColumn(100, 100), new WellColumn(101, 100));
         well.configureTopology(taps, 9);
         well.loadPipeItem();

         for (int yx = 6; yx <= 8; yx++) {
            well.addPhysicalPipeY(yx);
            well.usePipeUnit();
         }

         requireWellState(well, 3, 3, Arrays.asList(6, 7, 8));
         TileEntity top = world.getTileEntity(220, 8, 220);
         if (top instanceof TileEntityWellPipe && ((TileEntityWellPipe)top).getWell() == well) {
            ImmersivePetroleum.logger.info("WELL_WRITE_PASS length=3 units=3 taps=3 continuous=true");
         } else {
            throw new IllegalStateException("Top WellPipe did not resolve anchor Well");
         }
      }
   }

   private static void runVerifyAndMutate(WorldServer world) {
      TileEntityWell well = requireWell(world);
      requireWellState(well, 3, 3, Arrays.asList(6, 7, 8));
      requireTapTopology(well);
      TileEntity top = world.getTileEntity(220, 8, 220);
      if (!(top instanceof TileEntityWellPipe) || ((TileEntityWellPipe)top).getWell() != well) {
         throw new IllegalStateException("Reloaded top WellPipe lost valid connection");
      } else if (!world.setBlockToAir(220, 7, 220)) {
         throw new IllegalStateException("Could not break middle WellPipe");
      } else {
         requireWellState(well, 2, 3, Arrays.asList(6, 8));
         requireTapTopology(well);
         TileEntity reloadedTop = world.getTileEntity(220, 8, 220);
         if (!(reloadedTop instanceof TileEntityWellPipe)) {
            throw new IllegalStateException("Top WellPipe disappeared unexpectedly");
         } else if (((TileEntityWellPipe)reloadedTop).getWell() != null) {
            throw new IllegalStateException("Disconnected top WellPipe crossed a missing segment");
         } else {
            ImmersivePetroleum.logger.info("WELL_BREAK_PASS length=2 units=3 taps=3 disconnected=true");
         }
      }
   }

   private static void runVerifyMutated(WorldServer world) {
      TileEntityWell well = requireWell(world);
      requireWellState(well, 2, 3, Arrays.asList(6, 8));
      requireTapTopology(well);
      if (world.getBlock(220, 7, 220) == PetroleumBlocks.WELL_PIPE) {
         throw new IllegalStateException("Removed middle WellPipe reappeared after restart");
      } else {
         well.startSelfDestructSequence();

         for (int i = 0; i <= 6000; i++) {
            well.updateEntity();
         }

         if (world.getBlock(220, 5, 220) != Blocks.bedrock) {
            throw new IllegalStateException("Self-destruct did not restore bedrock anchor");
         } else {
            for (int y : new int[]{6, 8}) {
               if (world.getBlock(220, y, 220) != PetroleumBlocks.WELL_PIPE || world.getBlockMetadata(220, y, 220) != 1) {
                  throw new IllegalStateException("Self-destruct did not mark WellPipe broken at y=" + y);
               }
            }

            ImmersivePetroleum.logger.info("WELL_SELF_DESTRUCT_PASS timer=6001 broken=2 anchor=bedrock");
         }
      }
   }

   private static TileEntityWell requireWell(WorldServer world) {
      if (world.getBlock(220, 5, 220) != PetroleumBlocks.WELL) {
         throw new IllegalStateException("Well anchor block missing");
      } else {
         TileEntity tile = world.getTileEntity(220, 5, 220);
         if (!(tile instanceof TileEntityWell)) {
            throw new IllegalStateException("Well anchor TileEntity missing/wrong type");
         } else {
            TileEntityWell well = (TileEntityWell)tile;
            if (!well.isStateValid()) {
               throw new IllegalStateException("Well state quarantined: " + well.getStateError());
            } else {
               return well;
            }
         }
      }
   }

   private static void requireWellState(TileEntityWell well, int expectedLength, int expectedUnits, List<Integer> expectedYs) {
      if (well.getWellPipeLength() != expectedLength) {
         throw new IllegalStateException("Well pipe length mismatch: " + well.getWellPipeLength());
      } else if (well.getPipeUnits() != expectedUnits) {
         throw new IllegalStateException("Well buffered units mismatch: " + well.getPipeUnits());
      } else if (well.getAdditionalPipes() != 9 || well.getMaxPipeLength() != 393) {
         throw new IllegalStateException("Well topology distance mismatch");
      } else if (!well.getPhysicalPipeYs().equals(expectedYs)) {
         throw new IllegalStateException("Physical pipe list mismatch: " + well.getPhysicalPipeYs());
      } else if (well.isDrillingCompleted()) {
         throw new IllegalStateException("Well completed unexpectedly");
      }
   }

   private static void requireTapTopology(TileEntityWell well) {
      List<WellColumn> taps = well.getTappedColumns();
      if (taps.size() != 3) {
         throw new IllegalStateException("Tap count mismatch: " + taps.size());
      } else if (!new WellColumn(100, 100).equals(taps.get(0))
         || !new WellColumn(100, 100).equals(taps.get(1))
         || !new WellColumn(101, 100).equals(taps.get(2))) {
         throw new IllegalStateException("Tap topology/order mismatch: " + taps);
      }
   }
}
