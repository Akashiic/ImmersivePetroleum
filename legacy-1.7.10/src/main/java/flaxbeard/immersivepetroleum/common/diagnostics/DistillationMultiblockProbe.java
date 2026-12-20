package flaxbeard.immersivepetroleum.common.diagnostics;

import blusunrize.immersiveengineering.api.MultiblockHandler;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityFluidPipe;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMetalBarrel;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationFluidState;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationMaterials;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStructure;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockDistillationTower;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class DistillationMultiblockProbe {
   public static final String PROPERTY = "immersivepetroleum.distillationMultiblockProbe";
   private static final int MX = 100400;
   private static final int MY = 80;
   private static final int MZ = 100400;
   private static final ForgeDirection FACING = ForgeDirection.NORTH;
   private static final boolean MIRRORED = false;
   private static final int CUSTOM_PIPE_COLOUR = 2386092;

   private DistillationMultiblockProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.distillationMultiblockProbe", "").trim();
      if (!mode.isEmpty()) {
         if (server == null) {
            throw new IllegalStateException("Distillation multiblock probe requires server");
         } else {
            WorldServer world = server.worldServerForDimension(0);
            if (world == null) {
               throw new IllegalStateException("Distillation multiblock probe requires overworld");
            } else if (!MultiblockHandler.getMultiblocks().contains(MultiblockDistillationTower.INSTANCE)) {
               throw new IllegalStateException("Distillation Tower multiblock is not registered with IE");
            } else if (Item.getItemFromBlock(PetroleumBlocks.DISTILLATION_TOWER_MULTIBLOCK) != null) {
               throw new IllegalStateException("formed Distillation Tower block unexpectedly has an ItemBlock");
            } else {
               if ("write".equals(mode)) {
                  runWrite(world);
               } else if ("verify-break".equals(mode)) {
                  runVerifyAndBreak(world);
               } else if ("verify-reform".equals(mode)) {
                  runVerifyAndReform(world);
               } else {
                  if (!"orientation-matrix".equals(mode)) {
                     throw new IllegalArgumentException("Unknown Distillation multiblock probe mode: " + mode);
                  }

                  DistillationOrientationMatrixProbe.run(world);
               }

               world.perWorldStorage.saveAllData();
               ImmersivePetroleum.logger.info("DISTILLATION_MULTIBLOCK_PROBE_PASS mode={} master={},{},{}", new Object[]{mode, 100400, 80, 100400});
               server.initiateShutdown();
            }
         }
      }
   }

   private static void runWrite(WorldServer world) {
      placeModernTemplate(world);
      customizeOriginalPipe(world);
      verifyCoveredPipeFormationRejected(world);
      DistillationStructure.WorldPos trigger = world(DistillationStructure.TRIGGER);
      require(MultiblockDistillationTower.INSTANCE.createStructure(world, trigger.x, trigger.y, trigger.z, 0, null), "formation failed");
      verifyFormed(world);
      setupOutputBarrel(world);
      processOneTickAndVerify(world);
      DistillationTileIntegrityProbe.verify(world, master(world));
      DistillationDeliveryProbe.verify(world, master(world));
      DistillationDeliveryAdversarialProbe.verify(world, master(world));
      DistillationDeliveryRestartProbe.write(world);
   }

   private static void runVerifyAndBreak(WorldServer world) {
      verifyFormed(world);
      DistillationDeliveryRestartProbe.verifyRestart(world);
      TileEntityDistillationTower master = master(world);
      DistillationFluidState fluids = master.getFluidState();
      require(master.energyStorage.getEnergyStored() == 3072, "master energy did not persist");
      require(fluids != null && fluids.getInputAmount() == 60, "remaining crudeoil did not persist");
      require(fluids.getOutputAmount() == 60, "internal output total did not persist");
      verifyFractionState(fluids);
      verifyOutputBarrel(world);
      verifyCapturedPipeNbt(world);
      DistillationStructure.WorldPos trigger = world(DistillationStructure.TRIGGER);
      require(world.setBlockToAir(trigger.x, trigger.y, trigger.z), "trigger break failed");
      verifyDisassembled(world, true);
      verifyRestoredPipeNbt(world);
   }

   private static void runVerifyAndReform(WorldServer world) {
      verifyDisassembled(world, true);
      DistillationDeliveryRestartProbe.verifyFinal(world);
      verifyRestoredPipeNbt(world);
      DistillationStructure.WorldPos trigger = world(DistillationStructure.TRIGGER);
      DistillationStructure.Entry triggerEntry = DistillationStructure.getEntry(DistillationStructure.TRIGGER);
      require(
         world.setBlock(
            trigger.x,
            trigger.y,
            trigger.z,
            DistillationMaterials.getBlock(triggerEntry.getComponent()),
            DistillationMaterials.getWorldMeta(triggerEntry.getComponent()),
            3
         ),
         "trigger restoration failed"
      );
      require(MultiblockDistillationTower.INSTANCE.createStructure(world, trigger.x, trigger.y, trigger.z, 0, null), "reformation failed");
      verifyFormed(world);
      verifyCapturedPipeNbt(world);
   }

   private static void placeModernTemplate(WorldServer world) {
      for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
         DistillationStructure.WorldPos pos = world(entry.getPos());
         require(
            world.setBlock(
               pos.x, pos.y, pos.z, DistillationMaterials.getBlock(entry.getComponent()), DistillationMaterials.getWorldMeta(entry.getComponent()), 3
            ),
            "failed to place template component " + entry.getPos()
         );
      }
   }

   private static void customizeOriginalPipe(WorldServer world) {
      DistillationStructure.WorldPos pos = world(DistillationStructure.FLUID_OUT);
      TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
      require(tile instanceof TileEntityFluidPipe, "custom original output pipe TileEntity missing");
      TileEntityFluidPipe pipe = (TileEntityFluidPipe)tile;
      pipe.sideConfig = new int[]{-1, 0, 0, 0, 0, 0};
      pipe.colour = 2386092;
      pipe.markDirty();
   }

   private static void verifyCoveredPipeFormationRejected(WorldServer world) {
      DistillationStructure.WorldPos pos = world(DistillationStructure.FLUID_OUT);
      TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
      require(tile instanceof TileEntityFluidPipe, "covered-pipe fixture TileEntity missing");
      TileEntityFluidPipe pipe = (TileEntityFluidPipe)tile;
      require(pipe.scaffoldCovering == null, "covered-pipe fixture already has a covering");
      pipe.scaffoldCovering = ((ItemStack)TileEntityFluidPipe.validScaffoldCoverings.get(0)).copy();
      pipe.markDirty();
      List<TileEntity> originalTiles = new ArrayList<>();
      List<NBTTagCompound> originalTags = new ArrayList<>();

      for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
         DistillationStructure.WorldPos at = world(entry.getPos());
         TileEntity original = world.getTileEntity(at.x, at.y, at.z);
         NBTTagCompound tag = null;
         if (original != null) {
            tag = new NBTTagCompound();
            original.writeToNBT(tag);
         }

         originalTiles.add(original);
         originalTags.add(tag);
      }

      int dropsBefore = countLiveDroppedItems(world);

      try {
         require(!DistillationMaterials.matches(world, pos, DistillationStructure.Component.FLUID_PIPE), "covered pipe passed material admission");
         DistillationStructure.WorldPos trigger = world(DistillationStructure.TRIGGER);
         require(
            !MultiblockDistillationTower.INSTANCE.createStructure(world, trigger.x, trigger.y, trigger.z, 0, null), "covered pipe was accepted for formation"
         );
         int index = 0;

         for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
            DistillationStructure.WorldPos at = world(entry.getPos());
            require(
               world.getBlock(at.x, at.y, at.z) == DistillationMaterials.getBlock(entry.getComponent())
                  && world.getBlockMetadata(at.x, at.y, at.z) == DistillationMaterials.getWorldMeta(entry.getComponent()),
               "covered-pipe rejection changed template at " + entry.getPos()
            );
            TileEntity unchanged = world.getTileEntity(at.x, at.y, at.z);
            require(unchanged == originalTiles.get(index), "covered-pipe rejection replaced original tile");
            if (unchanged != null) {
               NBTTagCompound after = new NBTTagCompound();
               unchanged.writeToNBT(after);
               require(originalTags.get(index).equals(after), "covered-pipe rejection changed original NBT");
            }

            index++;
         }

         require(countLiveDroppedItems(world) == dropsBefore, "covered-pipe rejection emitted item drops");
      } finally {
         if (world.getTileEntity(pos.x, pos.y, pos.z) == pipe) {
            pipe.scaffoldCovering = null;
            pipe.markDirty();
         }
      }

      require(DistillationMaterials.matches(world, pos, DistillationStructure.Component.FLUID_PIPE), "uncovered pipe rejected after diagnostic cleanup");
      verifyRestoredPipeNbt(world);
      ImmersivePetroleum.logger.info("DISTILLATION_COVERED_PIPE_REJECT_PASS unchanged=true extraDrops=0");
   }

   private static int countLiveDroppedItems(WorldServer world) {
      List<?> items = world.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(100384.0, 78.0, 100384.0, 100416.0, 98.0, 100416.0));
      int count = 0;

      for (Object item : items) {
         if (!((EntityItem)item).isDead) {
            count++;
         }
      }

      return count;
   }

   private static void verifyCapturedPipeNbt(WorldServer world) {
      DistillationStructure.WorldPos pos = world(DistillationStructure.FLUID_OUT);
      TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
      require(tile instanceof TileEntityDistillationTower, "formed custom-pipe part missing");
      NBTTagCompound original = ((TileEntityDistillationTower)tile).getOriginalTileNbtCopy();
      require(original != null, "formed custom-pipe part lost original NBT");
      int[] sideConfig = original.getIntArray("sideConfig");
      require(sideConfig.length == 6 && sideConfig[0] == -1, "captured pipe sideConfig mismatch");
      require(original.getInteger("colour") == 2386092, "captured pipe colour mismatch");
   }

   private static void verifyRestoredPipeNbt(WorldServer world) {
      DistillationStructure.WorldPos pos = world(DistillationStructure.FLUID_OUT);
      require(world.getBlock(pos.x, pos.y, pos.z) == IEContent.blockMetalDevice2, "restored output pipe block mismatch");
      require(world.getBlockMetadata(pos.x, pos.y, pos.z) == 5, "restored output pipe metadata mismatch");
      TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
      require(tile instanceof TileEntityFluidPipe, "restored output pipe TileEntity missing");
      TileEntityFluidPipe pipe = (TileEntityFluidPipe)tile;
      require(pipe.sideConfig.length == 6 && pipe.sideConfig[0] == -1, "restored output pipe sideConfig mismatch");
      require(pipe.colour == 2386092, "restored output pipe colour mismatch");
   }

   private static void verifyFormed(WorldServer world) {
      int count = 0;
      TileEntityDistillationTower master = master(world);

      for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
         DistillationStructure.WorldPos pos = world(entry.getPos());
         require(world.getBlock(pos.x, pos.y, pos.z) == PetroleumBlocks.DISTILLATION_TOWER_MULTIBLOCK, "formed block mismatch at " + entry.getPos());
         TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
         require(tile instanceof TileEntityDistillationTower, "formed TileEntity missing at " + entry.getPos());
         TileEntityDistillationTower part = (TileEntityDistillationTower)tile;
         require(part.formed, "part not formed at " + entry.getPos());
         require(part.pos == entry.getCanonicalIndex(), "part index mismatch at " + entry.getPos());
         require(part.getFacing() == FACING && !part.mirrored, "orientation mismatch at " + entry.getPos());
         require(part.master() == master, "master resolution mismatch at " + entry.getPos());
         count++;
      }

      require(count == 137, "formed part count mismatch");
   }

   private static void verifyPorts(WorldServer world) {
      TileEntityDistillationTower energy = part(world, DistillationStructure.ENERGY_IN);
      require(energy.canConnectEnergy(ForgeDirection.UP), "energy port does not accept UP");
      require(!energy.canConnectEnergy(ForgeDirection.NORTH), "energy port accepts wrong side");
      ForgeDirection inputFace = DistillationStructure.relativeLeft(FACING, false);
      TileEntityDistillationTower input = part(world, DistillationStructure.FLUID_IN);
      require(input.canFill(inputFace, FluidRegistry.getFluid("crudeoil")), "fluid input face missing");
      require(!input.canFill(inputFace.getOpposite(), FluidRegistry.getFluid("crudeoil")), "fluid input accepts wrong face");
      ForgeDirection outputFace = FACING.getOpposite();
      TileEntityDistillationTower output = part(world, DistillationStructure.FLUID_OUT);
      require(output.getTankInfo(outputFace).length == 1, "empty output tank view missing");
      require(output.getTankInfo(FACING).length == 0, "output tank exposed wrong face");
   }

   private static void setupOutputBarrel(WorldServer world) {
      DistillationStructure.WorldPos port = world(DistillationStructure.FLUID_OUT);
      ForgeDirection out = FACING.getOpposite();
      int x = port.x + out.offsetX;
      int y = port.y + out.offsetY;
      int z = port.z + out.offsetZ;
      require(world.setBlock(x, y, z, IEContent.blockMetalDevice2, 5, 3), "output fluid pipe placement failed");
      require(world.setBlock(x, y - 1, z, IEContent.blockMetalDevice2, 7, 3), "output barrel placement failed");
      TileEntity pipe = world.getTileEntity(x, y, z);
      require(pipe instanceof TileEntityFluidPipe, "output fluid pipe TileEntity missing");
      int connections = ((TileEntityFluidPipe)pipe).getConnectionByte() & 255;
      require(Integer.bitCount(connections) >= 2, "output fluid pipe did not connect tower + barrel: mask=" + connections);
      TileEntity barrel = world.getTileEntity(x, y - 1, z);
      require(barrel instanceof TileEntityMetalBarrel, "output barrel TileEntity missing");
      require(((TileEntityMetalBarrel)barrel).tank.getFluidAmount() == 0, "output barrel is not empty");
   }

   private static void processOneTickAndVerify(WorldServer world) {
      verifyPorts(world);
      TileEntityDistillationTower energyPart = part(world, DistillationStructure.ENERGY_IN);
      require(energyPart.receiveEnergy(ForgeDirection.UP, 4096, false) == 4096, "energy port did not accept 4096 RF");
      Fluid crude = FluidRegistry.getFluid("crudeoil");
      require(crude != null, "crudeoil is not registered");
      ForgeDirection inputFace = DistillationStructure.relativeLeft(FACING, false);
      TileEntityDistillationTower input = part(world, DistillationStructure.FLUID_IN);
      require(input.fill(inputFace, new FluidStack(crude, 120), true) == 120, "fluid input did not accept 120 mB crudeoil");
      TileEntityDistillationTower master = master(world);
      master.updateEntity();
      require(!master.isTransactionQuarantined(), "tower quarantined on valid process tick");
      require(master.active, "tower did not become active on completion tick");
      require(master.energyStorage.getEnergyStored() == 3072, "energy after one process tick mismatch");
      DistillationFluidState fluids = master.getFluidState();
      require(fluids != null && fluids.getInputAmount() == 60, "input debit mismatch");
      require(
         fluids.getOutputAmount() == 60,
         "internal output mismatch total=" + fluids.getOutputAmount() + " snapshot=" + fluids.getOutputsSnapshot() + " barrel=" + describeBarrel(world)
      );
      verifyFractionState(fluids);
      verifyOutputBarrel(world);
      DistillationStructure.WorldPos redstone = world(DistillationStructure.REDSTONE_IN);
      require(world.setBlock(redstone.x, redstone.y + 1, redstone.z, Blocks.redstone_block, 0, 3), "redstone-disable source placement failed");
      int energyBefore = master.energyStorage.getEnergyStored();
      int inputBefore = fluids.getInputAmount();
      int outputBefore = fluids.getOutputAmount();
      int barrelBefore = outputBarrel(world).tank.getFluidAmount();
      master.updateEntity();
      require(!master.active, "redstone-powered tower remained active");
      require(master.energyStorage.getEnergyStored() == energyBefore, "redstone disable consumed energy");
      require(fluids.getInputAmount() == inputBefore, "redstone disable consumed input");
      require(fluids.getOutputAmount() == outputBefore, "redstone disable changed output tank");
      require(outputBarrel(world).tank.getFluidAmount() == barrelBefore, "redstone disable pushed output");
      require(world.setBlockToAir(redstone.x, redstone.y + 1, redstone.z), "redstone cleanup failed");
   }

   private static void verifyFractionState(DistillationFluidState fluids) {
      require(fluids.getOutputAmount("naphtha") == 0, "naphtha should have auto-output completely");
      require(fluids.getOutputAmount("kerosene") == 20, "kerosene output mismatch");
      require(fluids.getOutputAmount("diesel_sulfur") == 30, "sulfur diesel output mismatch");
      require(fluids.getOutputAmount("lubricant") == 10, "lubricant output mismatch");
   }

   private static String describeBarrel(WorldServer world) {
      TileEntityMetalBarrel barrel = outputBarrel(world);
      if (barrel == null) {
         return "missing";
      } else {
         return barrel.tank.getFluid() == null ? "empty" : barrel.tank.getFluid().getFluid().getName() + ":" + barrel.tank.getFluidAmount();
      }
   }

   private static TileEntityMetalBarrel outputBarrel(WorldServer world) {
      DistillationStructure.WorldPos port = world(DistillationStructure.FLUID_OUT);
      ForgeDirection out = FACING.getOpposite();
      TileEntity tile = world.getTileEntity(port.x + out.offsetX, port.y + out.offsetY - 1, port.z + out.offsetZ);
      return tile instanceof TileEntityMetalBarrel ? (TileEntityMetalBarrel)tile : null;
   }

   private static void verifyOutputBarrel(WorldServer world) {
      TileEntityMetalBarrel barrel = outputBarrel(world);
      require(barrel != null, "output barrel missing");
      require(barrel.tank.getFluidAmount() == 15, "output barrel did not receive exactly 15 mB naphtha");
      require(barrel.tank.getFluid() != null && "naphtha".equals(barrel.tank.getFluid().getFluid().getName()), "output barrel fluid is not naphtha");
   }

   private static void verifyDisassembled(WorldServer world, boolean triggerMustBeAir) {
      int ghosts = 0;

      for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
         DistillationStructure.WorldPos pos = world(entry.getPos());
         if (entry.getPos().equals(DistillationStructure.TRIGGER) && triggerMustBeAir) {
            require(world.getBlock(pos.x, pos.y, pos.z) == Blocks.air, "broken trigger was restored unexpectedly");
         } else {
            Block actual = world.getBlock(pos.x, pos.y, pos.z);
            int actualMeta = world.getBlockMetadata(pos.x, pos.y, pos.z);
            require(
               actual == DistillationMaterials.getBlock(entry.getComponent()),
               "restored block mismatch at "
                  + entry.getPos()
                  + " world="
                  + pos
                  + " actual="
                  + Block.blockRegistry.getNameForObject(actual)
                  + " meta="
                  + actualMeta
            );
            require(
               actualMeta == DistillationMaterials.getWorldMeta(entry.getComponent()),
               "restored metadata mismatch at "
                  + entry.getPos()
                  + " world="
                  + pos
                  + " actual="
                  + Block.blockRegistry.getNameForObject(actual)
                  + " meta="
                  + actualMeta
            );
         }

         if (world.getTileEntity(pos.x, pos.y, pos.z) instanceof TileEntityDistillationTower) {
            ghosts++;
         }
      }

      require(ghosts == 0, "ghost Distillation Tower TileEntities remain: " + ghosts);
   }

   private static TileEntityDistillationTower master(WorldServer world) {
      TileEntity tile = world.getTileEntity(100400, 80, 100400);
      require(tile instanceof TileEntityDistillationTower, "Distillation Tower master TileEntity missing");
      TileEntityDistillationTower master = (TileEntityDistillationTower)tile;
      require(master.isMasterPart(), "canonical master does not have zero offset");
      require(master.pos == DistillationStructure.canonicalIndex(DistillationStructure.MASTER), "canonical master index mismatch");
      return master;
   }

   private static TileEntityDistillationTower part(WorldServer world, DistillationStructure.LocalPos local) {
      DistillationStructure.WorldPos pos = world(local);
      TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
      require(tile instanceof TileEntityDistillationTower, "Distillation part missing at " + local);
      return (TileEntityDistillationTower)tile;
   }

   private static DistillationStructure.WorldPos world(DistillationStructure.LocalPos local) {
      return DistillationStructure.toWorld(100400, 80, 100400, FACING, false, local);
   }

   private static void require(boolean condition, String detail) {
      if (!condition) {
         throw new IllegalStateException("Distillation multiblock probe failed: " + detail);
      }
   }
}
