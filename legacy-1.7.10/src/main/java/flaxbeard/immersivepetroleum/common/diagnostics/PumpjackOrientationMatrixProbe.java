package flaxbeard.immersivepetroleum.common.diagnostics;

import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackMaterials;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackStructure;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockPumpjack;
import flaxbeard.immersivepetroleum.common.tile.TileEntityPumpjack;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;

final class PumpjackOrientationMatrixProbe {
   private static final int BASE_X = 100335;
   private static final int BASE_Y = 196;
   private static final int BASE_Z = 100256;
   private static final int SPACING = 24;

   private PumpjackOrientationMatrixProbe() {
   }

   static void run(WorldServer world) {
      ForgeDirection[] facings = new ForgeDirection[]{ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.WEST};
      int index = 0;

      for (ForgeDirection facing : facings) {
         for (boolean mirrored : new boolean[]{false, true}) {
            int masterX = 100335 + index % 4 * 24;
            int masterZ = 100256 + index / 4 * 24;
            verifyOne(world, masterX, 196, masterZ, facing, mirrored);
            index++;
         }
      }

      require(index == 8, "orientation case count mismatch");
      ImmersivePetroleum.logger.info("PUMPJACK_ORIENTATION_MATRIX_PASS cases=8 partsPerCase=32 disassembly=true");
   }

   private static void verifyOne(WorldServer world, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored) {
      placeTemplate(world, masterX, masterY, masterZ, facing, mirrored);
      PumpjackStructure.WorldPos trigger = PumpjackStructure.toWorld(masterX, masterY, masterZ, facing, mirrored, PumpjackStructure.TRIGGER);
      require(
         MultiblockPumpjack.INSTANCE.createStructure(world, trigger.x, trigger.y, trigger.z, 0, null),
         "formation failed facing=" + facing + " mirrored=" + mirrored
      );
      verifyFormed(world, masterX, masterY, masterZ, facing, mirrored);
      require(world.setBlockToAir(trigger.x, trigger.y, trigger.z), "trigger break failed facing=" + facing + " mirrored=" + mirrored);
      verifyDisassembled(world, masterX, masterY, masterZ, facing, mirrored, trigger);
   }

   private static void placeTemplate(WorldServer world, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored) {
      for (PumpjackStructure.Entry entry : PumpjackStructure.getEntries()) {
         PumpjackStructure.WorldPos pos = PumpjackStructure.toWorld(masterX, masterY, masterZ, facing, mirrored, entry.getPos());
         require(
            IEParts.place(world, pos.x, pos.y, pos.z, PumpjackMaterials.getBlock(entry.getComponent()), PumpjackMaterials.getMeta(entry.getComponent()), 3),
            "template placement failed at " + pos
         );
      }
   }

   private static void verifyFormed(WorldServer world, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored) {
      TileEntityPumpjack master = formedPart(world, masterX, masterY, masterZ, facing, mirrored, PumpjackStructure.MASTER);
      require(master.isMasterPart(), "canonical master is not master facing=" + facing + " mirrored=" + mirrored);
      int count = 0;

      for (PumpjackStructure.Entry entry : PumpjackStructure.getEntries()) {
         TileEntityPumpjack part = formedPart(world, masterX, masterY, masterZ, facing, mirrored, entry.getPos());
         require(part.formed, "part not formed at " + entry.getPos());
         require(part.pos == entry.getCanonicalIndex(), "part index mismatch at " + entry.getPos());
         require(part.getFacing() == facing, "facing mismatch at " + entry.getPos());
         require(part.mirrored == mirrored, "mirror mismatch at " + entry.getPos());
         require(part.master() == master, "master resolution mismatch at " + entry.getPos());
         count++;
      }

      require(count == 32, "formed count mismatch");
      TileEntityPumpjack energy = formedPart(world, masterX, masterY, masterZ, facing, mirrored, PumpjackStructure.ENERGY_IN);
      require(energy.canConnectEnergy(ForgeDirection.UP), "energy UP missing");
      require(!energy.canConnectEnergy(facing), "energy accepted horizontal face");
      ForgeDirection right = PumpjackStructure.lateralRight(facing, mirrored);
      TileEntityPumpjack west = formedPart(world, masterX, masterY, masterZ, facing, mirrored, PumpjackStructure.WEST_PORT);
      TileEntityPumpjack east = formedPart(world, masterX, masterY, masterZ, facing, mirrored, PumpjackStructure.EAST_PORT);
      require(west.getTankInfo(right.getOpposite()).length == 1, "west output face missing");
      require(west.getTankInfo(right).length == 0, "west output exposed inward face");
      require(east.getTankInfo(right).length == 1, "east output face missing");
      require(east.getTankInfo(right.getOpposite()).length == 0, "east output exposed inward face");
   }

   private static TileEntityPumpjack formedPart(
      WorldServer world, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored, PumpjackStructure.LocalPos local
   ) {
      PumpjackStructure.WorldPos pos = PumpjackStructure.toWorld(masterX, masterY, masterZ, facing, mirrored, local);
      require(world.getBlock(pos.x, pos.y, pos.z) == PetroleumBlocks.PUMPJACK_MULTIBLOCK, "formed block mismatch at " + pos);
      TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
      require(tile instanceof TileEntityPumpjack, "formed TileEntity missing at " + pos);
      return (TileEntityPumpjack)tile;
   }

   private static void verifyDisassembled(
      WorldServer world, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored, PumpjackStructure.WorldPos trigger
   ) {
      int ghosts = 0;

      for (PumpjackStructure.Entry entry : PumpjackStructure.getEntries()) {
         PumpjackStructure.WorldPos pos = PumpjackStructure.toWorld(masterX, masterY, masterZ, facing, mirrored, entry.getPos());
         if (pos.equals(trigger)) {
            require(world.getBlock(pos.x, pos.y, pos.z) == Blocks.air, "broken trigger restored unexpectedly");
         } else {
            require(world.getBlock(pos.x, pos.y, pos.z) == PumpjackMaterials.getBlock(entry.getComponent()), "restored block mismatch at " + pos);
            require(world.getBlockMetadata(pos.x, pos.y, pos.z) == PumpjackMaterials.getMeta(entry.getComponent()), "restored metadata mismatch at " + pos);
         }

         if (world.getTileEntity(pos.x, pos.y, pos.z) instanceof TileEntityPumpjack) {
            ghosts++;
         }
      }

      require(ghosts == 0, "ghost formed TileEntities after break: " + ghosts);
   }

   private static void require(boolean condition, String detail) {
      if (!condition) {
         throw new IllegalStateException("Pumpjack orientation matrix failed: " + detail);
      }
   }
}
