package flaxbeard.immersivepetroleum.common.diagnostics;

import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickMaterials;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickStructure;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockDerrick;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDerrick;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;

final class DerrickOrientationMatrixProbe {
   private static final int BASE_X = 101120;
   private static final int BASE_Y = 72;
   private static final int BASE_Z = 101120;
   private static final int SPACING = 20;

   private DerrickOrientationMatrixProbe() {
   }

   static void run(WorldServer world) {
      ForgeDirection[] facings = new ForgeDirection[]{ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.WEST};
      int index = 0;

      for (ForgeDirection facing : facings) {
         for (boolean mirrored : new boolean[]{false, true}) {
            int masterX = 101120 + index % 4 * 20;
            int masterZ = 101120 + index / 4 * 20;
            verifyOne(world, masterX, 72, masterZ, facing, mirrored);
            index++;
         }
      }

      require(index == 8, "orientation case count mismatch");
   }

   private static void verifyOne(WorldServer world, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored) {
      placeTemplate(world, masterX, masterY, masterZ, facing, mirrored);
      require(world.setBlock(masterX, masterY - 3, masterZ, Blocks.bedrock, 0, 3), "probe well anchor placement failed");
      world.setBlock(masterX, masterY - 1, masterZ, Blocks.stone, 0, 3);
      world.setBlock(masterX, masterY - 2, masterZ, Blocks.stone, 0, 3);
      DerrickStructure.WorldPos trigger = DerrickStructure.toWorld(masterX, masterY, masterZ, facing, mirrored, DerrickStructure.TRIGGER);
      require(
         MultiblockDerrick.INSTANCE.createStructure(world, trigger.x, trigger.y, trigger.z, 0, null),
         "formation failed facing=" + facing + " mirrored=" + mirrored
      );
      verifyFormed(world, masterX, masterY, masterZ, facing, mirrored);
      require(world.setBlockToAir(trigger.x, trigger.y, trigger.z), "trigger break failed facing=" + facing + " mirrored=" + mirrored);
      verifyDisassembled(world, masterX, masterY, masterZ, facing, mirrored, trigger);
   }

   private static void placeTemplate(WorldServer world, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored) {
      for (DerrickStructure.Entry entry : DerrickStructure.getEntries()) {
         DerrickStructure.WorldPos pos = DerrickStructure.toWorld(masterX, masterY, masterZ, facing, mirrored, entry.getPos());
         require(
            IEParts.place(world, pos.x, pos.y, pos.z, DerrickMaterials.getBlock(entry.getComponent()), DerrickMaterials.getWorldMeta(entry.getComponent()), 3),
            "template placement failed at " + pos
         );
      }
   }

   private static void verifyFormed(WorldServer world, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored) {
      TileEntityDerrick master = formedPart(world, masterX, masterY, masterZ, facing, mirrored, DerrickStructure.MASTER);
      require(master.isMasterPart(), "canonical master is not master facing=" + facing + " mirrored=" + mirrored);
      master.updateEntity();
      require(!master.isTransactionQuarantined(), "master quarantined during well discovery");
      int count = 0;

      for (DerrickStructure.Entry entry : DerrickStructure.getEntries()) {
         TileEntityDerrick part = formedPart(world, masterX, masterY, masterZ, facing, mirrored, entry.getPos());
         require(part.isFormed(), "part not formed at " + entry.getPos());
         require(part.getEntry() != null && part.getEntry().getCanonicalIndex() == entry.getCanonicalIndex(), "part index mismatch at " + entry.getPos());
         require(part.getFacing() == facing, "facing mismatch at " + entry.getPos());
         require(part.isMirrored() == mirrored, "mirror mismatch at " + entry.getPos());
         require(part.master() == master, "master resolution mismatch at " + entry.getPos());
         count++;
      }

      require(count == 59, "formed count mismatch");
      TileEntityDerrick energy = formedPart(world, masterX, masterY, masterZ, facing, mirrored, DerrickStructure.ENERGY_IN);
      require(energy.canConnectEnergy(ForgeDirection.UP), "energy UP missing");
      require(!energy.canConnectEnergy(facing), "energy accepted horizontal face");
      TileEntityDerrick input = formedPart(world, masterX, masterY, masterZ, facing, mirrored, DerrickStructure.FLUID_IN);
      ForgeDirection inputFace = facing.getOpposite();
      require(input.canFill(inputFace, FluidRegistry.getFluid("concrete")), "input face missing");
      require(!input.canFill(inputFace.getOpposite(), FluidRegistry.getFluid("concrete")), "input exposed wrong face");
      TileEntityDerrick output = formedPart(world, masterX, masterY, masterZ, facing, mirrored, DerrickStructure.FLUID_OUT);

      for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
         require(!output.canDrain(side, null), "pressure output exposed reservoir drain on " + side);
      }
   }

   private static TileEntityDerrick formedPart(
      WorldServer world, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored, DerrickStructure.LocalPos local
   ) {
      DerrickStructure.WorldPos pos = DerrickStructure.toWorld(masterX, masterY, masterZ, facing, mirrored, local);
      require(world.getBlock(pos.x, pos.y, pos.z) == PetroleumBlocks.DERRICK_MULTIBLOCK, "formed block mismatch at " + pos);
      TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
      require(tile instanceof TileEntityDerrick, "formed TileEntity missing at " + pos);
      return (TileEntityDerrick)tile;
   }

   private static void verifyDisassembled(
      WorldServer world, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored, DerrickStructure.WorldPos trigger
   ) {
      int ghosts = 0;

      for (DerrickStructure.Entry entry : DerrickStructure.getEntries()) {
         DerrickStructure.WorldPos pos = DerrickStructure.toWorld(masterX, masterY, masterZ, facing, mirrored, entry.getPos());
         if (pos.equals(trigger)) {
            require(world.getBlock(pos.x, pos.y, pos.z) == Blocks.air, "broken trigger restored unexpectedly");
         } else {
            require(world.getBlock(pos.x, pos.y, pos.z) == DerrickMaterials.getBlock(entry.getComponent()), "restored block mismatch at " + pos);
            require(world.getBlockMetadata(pos.x, pos.y, pos.z) == DerrickMaterials.getWorldMeta(entry.getComponent()), "restored metadata mismatch at " + pos);
         }

         if (world.getTileEntity(pos.x, pos.y, pos.z) instanceof TileEntityDerrick) {
            ghosts++;
         }
      }

      require(ghosts == 0, "ghost formed TileEntities after break: " + ghosts);
   }

   private static void require(boolean condition, String detail) {
      if (!condition) {
         throw new IllegalStateException("Derrick orientation matrix failed: " + detail);
      }
   }
}
