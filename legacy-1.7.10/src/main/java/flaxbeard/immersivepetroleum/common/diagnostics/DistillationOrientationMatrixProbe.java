package flaxbeard.immersivepetroleum.common.diagnostics;

import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationMaterials;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStructure;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockDistillationTower;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;

final class DistillationOrientationMatrixProbe {
   private static final int BASE_X = 100640;
   private static final int BASE_Y = 72;
   private static final int BASE_Z = 100640;
   private static final int SPACING = 20;

   private DistillationOrientationMatrixProbe() {
   }

   static void run(WorldServer world) {
      ForgeDirection[] facings = new ForgeDirection[]{ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.WEST};
      int index = 0;

      for (ForgeDirection facing : facings) {
         for (boolean mirrored : new boolean[]{false, true}) {
            int masterX = 100640 + index % 4 * 20;
            int masterZ = 100640 + index / 4 * 20;
            verifyOne(world, masterX, 72, masterZ, facing, mirrored);
            index++;
         }
      }

      require(index == 8, "orientation case count mismatch");
   }

   private static void verifyOne(WorldServer world, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored) {
      placeTemplate(world, masterX, masterY, masterZ, facing, mirrored);
      DistillationStructure.WorldPos trigger = DistillationStructure.toWorld(masterX, masterY, masterZ, facing, mirrored, DistillationStructure.TRIGGER);
      require(
         MultiblockDistillationTower.INSTANCE.createStructure(world, trigger.x, trigger.y, trigger.z, 0, null),
         "formation failed facing=" + facing + " mirrored=" + mirrored
      );
      verifyFormed(world, masterX, masterY, masterZ, facing, mirrored);
      require(world.setBlockToAir(trigger.x, trigger.y, trigger.z), "trigger break failed facing=" + facing + " mirrored=" + mirrored);
      verifyDisassembled(world, masterX, masterY, masterZ, facing, mirrored, trigger);
   }

   private static void placeTemplate(WorldServer world, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored) {
      for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
         DistillationStructure.WorldPos pos = DistillationStructure.toWorld(masterX, masterY, masterZ, facing, mirrored, entry.getPos());
         require(
            IEParts.place(world, pos.x, pos.y, pos.z, DistillationMaterials.getBlock(entry.getComponent()), DistillationMaterials.getWorldMeta(entry.getComponent()), 3
            ),
            "template placement failed at " + pos
         );
      }
   }

   private static void verifyFormed(WorldServer world, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored) {
      TileEntityDistillationTower master = formedPart(world, masterX, masterY, masterZ, facing, mirrored, DistillationStructure.MASTER);
      require(master.isMasterPart(), "canonical master is not master facing=" + facing + " mirrored=" + mirrored);
      int count = 0;

      for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
         TileEntityDistillationTower part = formedPart(world, masterX, masterY, masterZ, facing, mirrored, entry.getPos());
         require(part.formed, "part not formed at " + entry.getPos());
         require(part.pos == entry.getCanonicalIndex(), "part index mismatch at " + entry.getPos());
         require(part.getFacing() == facing, "facing mismatch at " + entry.getPos());
         require(part.mirrored == mirrored, "mirror mismatch at " + entry.getPos());
         require(part.master() == master, "master resolution mismatch at " + entry.getPos());
         count++;
      }

      require(count == 137, "formed count mismatch");
      TileEntityDistillationTower energy = formedPart(world, masterX, masterY, masterZ, facing, mirrored, DistillationStructure.ENERGY_IN);
      require(energy.canConnectEnergy(ForgeDirection.UP), "energy UP missing");
      require(!energy.canConnectEnergy(facing), "energy accepted horizontal face");
      TileEntityDistillationTower input = formedPart(world, masterX, masterY, masterZ, facing, mirrored, DistillationStructure.FLUID_IN);
      ForgeDirection inputFace = DistillationStructure.relativeLeft(facing, mirrored);
      require(input.canFill(inputFace, FluidRegistry.getFluid("crudeoil")), "input face missing");
      require(!input.canFill(inputFace.getOpposite(), FluidRegistry.getFluid("crudeoil")), "input exposed wrong face");
      TileEntityDistillationTower output = formedPart(world, masterX, masterY, masterZ, facing, mirrored, DistillationStructure.FLUID_OUT);
      ForgeDirection outputFace = facing.getOpposite();
      require(output.canDrain(outputFace, null), "output face missing");
      require(!output.canDrain(facing, null), "output exposed wrong face");
   }

   private static TileEntityDistillationTower formedPart(
      WorldServer world, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored, DistillationStructure.LocalPos local
   ) {
      DistillationStructure.WorldPos pos = DistillationStructure.toWorld(masterX, masterY, masterZ, facing, mirrored, local);
      require(world.getBlock(pos.x, pos.y, pos.z) == PetroleumBlocks.DISTILLATION_TOWER_MULTIBLOCK, "formed block mismatch at " + pos);
      TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
      require(tile instanceof TileEntityDistillationTower, "formed TileEntity missing at " + pos);
      return (TileEntityDistillationTower)tile;
   }

   private static void verifyDisassembled(
      WorldServer world, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored, DistillationStructure.WorldPos trigger
   ) {
      int ghosts = 0;

      for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
         DistillationStructure.WorldPos pos = DistillationStructure.toWorld(masterX, masterY, masterZ, facing, mirrored, entry.getPos());
         if (pos.equals(trigger)) {
            require(world.getBlock(pos.x, pos.y, pos.z) == Blocks.air, "broken trigger restored unexpectedly");
         } else {
            require(world.getBlock(pos.x, pos.y, pos.z) == DistillationMaterials.getBlock(entry.getComponent()), "restored block mismatch at " + pos);
            require(world.getBlockMetadata(pos.x, pos.y, pos.z) == DistillationMaterials.getWorldMeta(entry.getComponent()), "restored metadata mismatch at " + pos);
         }

         if (world.getTileEntity(pos.x, pos.y, pos.z) instanceof TileEntityDistillationTower) {
            ghosts++;
         }
      }

      require(ghosts == 0, "ghost formed TileEntities after break: " + ghosts);
   }

   private static void require(boolean condition, String detail) {
      if (!condition) {
         throw new IllegalStateException("Distillation orientation matrix failed: " + detail);
      }
   }
}
