package flaxbeard.immersivepetroleum.common.diagnostics;

import blusunrize.immersiveengineering.api.MultiblockHandler;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityFluidPipe;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMetalBarrel;
import com.mojang.authlib.GameProfile;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirState;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.items.ItemBlockAutoLubricator;
import flaxbeard.immersivepetroleum.common.lubrication.LubricationMachines;
import flaxbeard.immersivepetroleum.common.lubrication.PetroleumLubricationContent;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackMaterials;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackStructure;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockPumpjack;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirResolver;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRuntime;
import flaxbeard.immersivepetroleum.common.tile.TileEntityAutoLubricator;
import flaxbeard.immersivepetroleum.common.tile.TileEntityPumpjack;
import flaxbeard.immersivepetroleum.common.tile.TileEntityWell;
import flaxbeard.immersivepetroleum.common.tile.TileEntityWellPipe;
import flaxbeard.immersivepetroleum.common.well.WellColumn;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class PumpjackMultiblockProbe {
   public static final String PROPERTY = "immersivepetroleum.pumpjackMultiblockProbe";
   private static final int MX = 100079;
   private static final int MY = 200;
   private static final int MZ = 100000;
   private static final ForgeDirection FACING = ForgeDirection.NORTH;
   private static final boolean MIRRORED = false;
   private static final int CUSTOM_PIPE_COLOUR = 1267611;

   private PumpjackMultiblockProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.pumpjackMultiblockProbe", "").trim();
      if (!mode.isEmpty()) {
         if (server == null) {
            throw new IllegalStateException("Pumpjack multiblock probe requires server");
         } else {
            WorldServer world = server.worldServerForDimension(0);
            if (world == null) {
               throw new IllegalStateException("Pumpjack multiblock probe requires overworld");
            } else if (!MultiblockHandler.getMultiblocks().contains(MultiblockPumpjack.INSTANCE)) {
               throw new IllegalStateException("Pumpjack multiblock is not registered with IE");
            } else if (Item.getItemFromBlock(PetroleumBlocks.PUMPJACK_MULTIBLOCK) != null) {
               throw new IllegalStateException("formed Pumpjack block unexpectedly has an ItemBlock");
            } else {
               if ("write".equals(mode)) {
                  runWrite(world);
               } else if ("verify-break".equals(mode)) {
                  runVerifyAndBreak(world);
               } else if ("verify-reform".equals(mode)) {
                  runVerifyAndReform(world);
               } else {
                  if (!"orientation-matrix".equals(mode)) {
                     throw new IllegalArgumentException("Unknown Pumpjack multiblock probe mode: " + mode);
                  }

                  PumpjackOrientationMatrixProbe.run(world);
               }

               world.perWorldStorage.saveAllData();
               ImmersivePetroleum.logger.info("PUMPJACK_MULTIBLOCK_PROBE_PASS mode={} master={},{},{}", new Object[]{mode, 100079, 200, 100000});
               server.initiateShutdown();
            }
         }
      }
   }

   private static void runWrite(WorldServer world) {
      placeModernTemplate(world);
      customizeOriginalPipe(world);
      verifyCoveredPipeFormationRejected(world);
      PumpjackStructure.WorldPos trigger = world(PumpjackStructure.TRIGGER);
      require(MultiblockPumpjack.INSTANCE.createStructure(world, trigger.x, trigger.y, trigger.z, 0, null), "formation failed");
      verifyFormed(world);
      setupWell(world);
      setupOutputNetwork(world);
      pumpTwoTicksAndVerifyCache(world);
      verifyLubricatedProduction(world);
   }

   private static void runVerifyAndBreak(WorldServer world) {
      verifyFormed(world);
      TileEntityPumpjack master = master(world);
      require(master.energyStorage.getEnergyStored() == 2048, "master energy did not persist");
      TileEntityMetalBarrel barrel = outputBarrel(world);
      require(barrel != null && barrel.tank.getFluidAmount() == 180, "output barrel did not persist ordinary plus lubricated production");
      verifyCapturedPipeNbt(world);
      PumpjackStructure.WorldPos trigger = world(PumpjackStructure.TRIGGER);
      require(world.setBlockToAir(trigger.x, trigger.y, trigger.z), "trigger break failed");
      verifyDisassembled(world, true);
      verifyRestoredPipeNbt(world);
   }

   private static void runVerifyAndReform(WorldServer world) {
      verifyDisassembled(world, true);
      verifyRestoredPipeNbt(world);
      PumpjackStructure.WorldPos trigger = world(PumpjackStructure.TRIGGER);
      PumpjackStructure.Entry triggerEntry = PumpjackStructure.getEntry(PumpjackStructure.TRIGGER);
      require(
         world.setBlock(
            trigger.x, trigger.y, trigger.z, PumpjackMaterials.getBlock(triggerEntry.getComponent()), PumpjackMaterials.getMeta(triggerEntry.getComponent()), 3
         ),
         "trigger restoration failed"
      );
      require(MultiblockPumpjack.INSTANCE.createStructure(world, trigger.x, trigger.y, trigger.z, 0, null), "reformation failed");
      verifyFormed(world);
      verifyCapturedPipeNbt(world);
   }

   private static void placeModernTemplate(WorldServer world) {
      for (PumpjackStructure.Entry entry : PumpjackStructure.getEntries()) {
         PumpjackStructure.WorldPos pos = world(entry.getPos());
         require(
            world.setBlock(pos.x, pos.y, pos.z, PumpjackMaterials.getBlock(entry.getComponent()), PumpjackMaterials.getMeta(entry.getComponent()), 3),
            "failed to place template component " + entry.getPos()
         );
      }
   }

   private static void customizeOriginalPipe(WorldServer world) {
      PumpjackStructure.WorldPos pos = world(new PumpjackStructure.LocalPos(1, 0, 1));
      TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
      require(tile instanceof TileEntityFluidPipe, "custom original pipe TileEntity missing");
      TileEntityFluidPipe pipe = (TileEntityFluidPipe)tile;
      pipe.sideConfig = new int[]{-1, 0, 0, 0, 0, 0};
      pipe.colour = 1267611;
      pipe.markDirty();
   }

   private static void verifyCoveredPipeFormationRejected(WorldServer world) {
      PumpjackStructure.WorldPos pos = world(new PumpjackStructure.LocalPos(1, 0, 1));
      TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
      require(tile instanceof TileEntityFluidPipe, "covered-pipe fixture TileEntity missing");
      TileEntityFluidPipe pipe = (TileEntityFluidPipe)tile;
      require(pipe.scaffoldCovering == null, "covered-pipe fixture already has a covering");
      pipe.scaffoldCovering = ((ItemStack)TileEntityFluidPipe.validScaffoldCoverings.get(0)).copy();
      pipe.markDirty();
      List<TileEntity> originalTiles = new ArrayList<>();
      List<NBTTagCompound> originalTags = new ArrayList<>();

      for (PumpjackStructure.Entry entry : PumpjackStructure.getEntries()) {
         PumpjackStructure.WorldPos at = world(entry.getPos());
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
         require(!PumpjackMaterials.matches(world, pos, PumpjackStructure.Component.FLUID_PIPE), "covered pipe passed material admission");
         PumpjackStructure.WorldPos trigger = world(PumpjackStructure.TRIGGER);
         require(!MultiblockPumpjack.INSTANCE.createStructure(world, trigger.x, trigger.y, trigger.z, 0, null), "covered pipe was accepted for formation");
         int index = 0;

         for (PumpjackStructure.Entry entry : PumpjackStructure.getEntries()) {
            PumpjackStructure.WorldPos at = world(entry.getPos());
            require(
               world.getBlock(at.x, at.y, at.z) == PumpjackMaterials.getBlock(entry.getComponent())
                  && world.getBlockMetadata(at.x, at.y, at.z) == PumpjackMaterials.getMeta(entry.getComponent()),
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

      require(PumpjackMaterials.matches(world, pos, PumpjackStructure.Component.FLUID_PIPE), "uncovered pipe rejected after diagnostic cleanup");
      verifyRestoredPipeNbt(world);
      ImmersivePetroleum.logger.info("PUMPJACK_COVERED_PIPE_REJECT_PASS unchanged=true extraDrops=0");
   }

   private static int countLiveDroppedItems(WorldServer world) {
      List<?> items = world.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(100063.0, 198.0, 99984.0, 100095.0, 206.0, 100016.0));
      int count = 0;

      for (Object item : items) {
         if (!((EntityItem)item).isDead) {
            count++;
         }
      }

      return count;
   }

   private static void verifyCapturedPipeNbt(WorldServer world) {
      PumpjackStructure.WorldPos pos = world(new PumpjackStructure.LocalPos(1, 0, 1));
      TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
      require(tile instanceof TileEntityPumpjack, "formed custom-pipe part missing");
      NBTTagCompound original = ((TileEntityPumpjack)tile).getOriginalTileNbtCopy();
      require(original != null, "formed custom-pipe part lost original NBT");
      int[] sideConfig = original.getIntArray("sideConfig");
      require(sideConfig.length == 6 && sideConfig[0] == -1, "captured pipe sideConfig mismatch");
      require(original.getInteger("colour") == 1267611, "captured pipe colour mismatch");
   }

   private static void verifyRestoredPipeNbt(WorldServer world) {
      PumpjackStructure.WorldPos pos = world(new PumpjackStructure.LocalPos(1, 0, 1));
      require(world.getBlock(pos.x, pos.y, pos.z) == IEContent.blockMetalDevice2, "restored custom pipe block mismatch");
      require(world.getBlockMetadata(pos.x, pos.y, pos.z) == 5, "restored custom pipe metadata mismatch");
      TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
      require(tile instanceof TileEntityFluidPipe, "restored custom pipe TileEntity missing");
      TileEntityFluidPipe pipe = (TileEntityFluidPipe)tile;
      require(pipe.sideConfig.length == 6 && pipe.sideConfig[0] == -1, "restored pipe sideConfig mismatch");
      require(pipe.colour == 1267611, "restored pipe colour mismatch");
   }

   private static void verifyFormed(WorldServer world) {
      int count = 0;

      for (PumpjackStructure.Entry entry : PumpjackStructure.getEntries()) {
         PumpjackStructure.WorldPos pos = world(entry.getPos());
         require(world.getBlock(pos.x, pos.y, pos.z) == PetroleumBlocks.PUMPJACK_MULTIBLOCK, "formed block mismatch at " + entry.getPos());
         TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
         require(tile instanceof TileEntityPumpjack, "formed TileEntity missing at " + entry.getPos());
         TileEntityPumpjack part = (TileEntityPumpjack)tile;
         require(part.formed, "part not formed at " + entry.getPos());
         require(part.pos == entry.getCanonicalIndex(), "part index mismatch at " + entry.getPos());
         require(part.getFacing() == FACING && !part.mirrored, "orientation mismatch at " + entry.getPos());
         require(part.master() == master(world), "master resolution mismatch at " + entry.getPos());
         count++;
      }

      require(count == 32, "formed part count mismatch");
      PumpjackStructure.WorldPos energyPos = world(PumpjackStructure.ENERGY_IN);
      TileEntityPumpjack energy = (TileEntityPumpjack)world.getTileEntity(energyPos.x, energyPos.y, energyPos.z);
      require(energy.canConnectEnergy(ForgeDirection.UP), "energy port does not accept UP");
      require(!energy.canConnectEnergy(ForgeDirection.NORTH), "energy port accepts wrong side");
      ForgeDirection right = PumpjackStructure.lateralRight(FACING, false);
      TileEntityPumpjack west = part(world, PumpjackStructure.WEST_PORT);
      TileEntityPumpjack east = part(world, PumpjackStructure.EAST_PORT);
      require(west.getTankInfo(right.getOpposite()).length == 1, "west fake output face missing");
      require(east.getTankInfo(right).length == 1, "east fake output face missing");
      require(west.getTankInfo(right).length == 0, "west output exposed wrong face");
   }

   private static void setupWell(WorldServer world) {
      int wellY = 196;
      require(world.setBlock(100079, wellY, 100000, PetroleumBlocks.WELL, 0, 3), "Well placement failed");

      for (int y = wellY + 1; y < 200; y++) {
         require(world.setBlock(100079, y, 100000, PetroleumBlocks.WELL_PIPE, 0, 3), "WellPipe placement failed at y=" + y);
      }

      TileEntity tile = world.getTileEntity(100079, wellY, 100000);
      require(tile instanceof TileEntityWell, "Well TileEntity missing");
      TileEntityWell well = (TileEntityWell)tile;
      well.configureTopology(Collections.singletonList(new WellColumn(100079, 100000)), 0);

      for (int y = wellY + 1; y < 200; y++) {
         well.addPhysicalPipeY(y);
      }

      for (int i = 0; i < well.getMaxPipeLength(); i++) {
         if (well.getPipeUnits() <= 0) {
            well.loadPipeItem();
         }

         boolean completed = well.usePipeUnit();
         if (i == 2) {
            well.setPastPhysicalPart(true);
         }

         if (i + 1 < well.getMaxPipeLength()) {
            require(!completed, "Well completed early");
         }
      }

      require(well.isDrillingCompleted(), "Well drilling did not complete");
      require(well.getWellPipeLength() == 384, "Well virtual length mismatch");
      TileEntity top = world.getTileEntity(100079, 199, 100000);
      require(top instanceof TileEntityWellPipe && ((TileEntityWellPipe)top).getWell() == well, "top casing does not resolve completed Well");
   }

   private static void setupOutputNetwork(WorldServer world) {
      PumpjackStructure.WorldPos outside = PumpjackStructure.toWorldOffset(100079, 200, 100000, FACING, false, 3, 0, 2);
      require(world.setBlock(outside.x, outside.y, outside.z, IEContent.blockMetalDevice2, 5, 3), "external fluid pipe placement failed");
      require(world.setBlock(outside.x, outside.y - 1, outside.z, IEContent.blockMetalDevice2, 7, 3), "output barrel placement failed");
      TileEntity pipeTile = world.getTileEntity(outside.x, outside.y, outside.z);
      require(pipeTile instanceof TileEntityFluidPipe, "external fluid pipe TileEntity missing");
      int connections = ((TileEntityFluidPipe)pipeTile).getConnectionByte() & 255;
      require(Integer.bitCount(connections) >= 2, "external fluid pipe did not connect to formed port + barrel: mask=" + connections);
      TileEntityMetalBarrel barrel = outputBarrel(world);
      require(barrel != null && barrel.tank.getFluidAmount() == 0, "output barrel is not empty");
   }

   private static void pumpTwoTicksAndVerifyCache(WorldServer world) {
      ReservoirResolver.Result resolved = ReservoirRuntime.getResolver().resolveOrCreate(world, 100079, 100000);
      require(resolved.isSuccess(), "canonical oil reservoir resolve failed: " + resolved.getStatus());
      require("immersivepetroleum:oil".equals(resolved.getType().getId()), "canonical target is not oil: " + resolved.getType().getId());
      long half = resolved.getRecord().getCapacity() / 2L;
      long before = resolved.getRecord().getAmount();
      if (before > half) {
         long extracted = resolved.getRecord().extract(before - half, ReservoirState.Action.EXECUTE);
         require(extracted == before - half, "failed to remove reservoir pressure");
      }

      require(resolved.getRecord().getPressure(resolved.getFieldStrength()) == 0.0, "reservoir remains pressurized before Pumpjack tick");
      long amountBeforePump = resolved.getRecord().getAmount();
      PumpjackStructure.WorldPos energyPos = world(PumpjackStructure.ENERGY_IN);
      TileEntityPumpjack energyPart = (TileEntityPumpjack)world.getTileEntity(energyPos.x, energyPos.y, energyPos.z);
      int received = energyPart.receiveEnergy(ForgeDirection.UP, 4096, false);
      require(received == 4096, "energy port accepted " + received + " instead of 4096");
      TileEntityPumpjack master = master(world);
      require(master.energyStorage.getEnergyStored() == 4096, "master energy did not receive 4096");
      TileEntityMetalBarrel barrel = outputBarrel(world);
      require(barrel != null && barrel.tank.getFluidAmount() == 0, "barrel mutated before Pumpjack tick");
      master.updateEntity();
      require(master.active, "Pumpjack did not become active on first tick");
      require(master.getTapCacheBuildCount() == 1, "tap cache was not built exactly once after first tick");
      master.updateEntity();
      require(master.active, "Pumpjack did not remain active on second tick");
      require(!master.isTransactionQuarantined(), "Pumpjack quarantined during valid ticks");
      require(master.getTapCacheBuildCount() == 1, "tap cache rebuilt on steady-state tick");
      require(master.energyStorage.getEnergyStored() == 2048, "Pumpjack two-tick energy cost mismatch");
      require(resolved.getRecord().getAmount() == amountBeforePump - 30L, "Pumpjack two-tick reservoir debit mismatch");
      require(barrel.tank.getFluidAmount() == 30, "barrel did not receive exactly 30 mB");
      require(barrel.tank.getFluid() != null && "crudeoil".equals(barrel.tank.getFluid().getFluid().getName()), "barrel fluid is not crudeoil");
      PumpjackStructure.WorldPos redstone = world(PumpjackStructure.REDSTONE_IN);
      int energyBeforeDisable = master.energyStorage.getEnergyStored();
      long sourceBeforeDisable = resolved.getRecord().getAmount();
      int barrelBeforeDisable = barrel.tank.getFluidAmount();
      require(world.setBlock(redstone.x, redstone.y + 1, redstone.z, Blocks.redstone_block, 0, 3), "redstone-disable source placement failed");
      master.updateEntity();
      require(!master.active, "redstone-powered Pumpjack remained active");
      require(master.energyStorage.getEnergyStored() == energyBeforeDisable, "redstone disable consumed energy");
      require(resolved.getRecord().getAmount() == sourceBeforeDisable, "redstone disable consumed reservoir fluid");
      require(barrel.tank.getFluidAmount() == barrelBeforeDisable, "redstone disable produced fluid");
      require(world.setBlockToAir(redstone.x, redstone.y + 1, redstone.z), "redstone-disable cleanup failed");
      ImmersivePetroleum.logger.info("PUMPJACK_RUNTIME_PASS ticks=2 oil=30 rf=2048 cacheBuilds=1 redstoneBlocked=true");
   }

   private static TileEntityMetalBarrel outputBarrel(WorldServer world) {
      PumpjackStructure.WorldPos outside = PumpjackStructure.toWorldOffset(100079, 200, 100000, FACING, false, 3, 0, 2);
      TileEntity tile = world.getTileEntity(outside.x, outside.y - 1, outside.z);
      return tile instanceof TileEntityMetalBarrel ? (TileEntityMetalBarrel)tile : null;
   }

   private static void verifyLubricatedProduction(WorldServer world) {
      TileEntityPumpjack pump = master(world);
      LubricationMachines.Target target = LubricationMachines.resolve(world, 100079, 200, 100000);
      require(target != null, "formed Pumpjack lubrication target absent");
      LubricationMachines.Placement position = LubricationMachines.getPlacement(target);
      FakePlayer player = FakePlayerFactory.get(world, new GameProfile(UUID.fromString("a0fe4774-3bb2-46db-8b3e-ddc4f3f46bb5"), "[IPPumpOiler]"));
      player.capabilities.isCreativeMode = false;
      player.capabilities.allowEdit = true;
      player.inventory.currentItem = 0;
      player.setPosition(position.x + 0.5, position.y + 0.5, position.z + 0.5);
      player.rotationYaw = position.facing == ForgeDirection.SOUTH
         ? 0.0F
         : (position.facing == ForgeDirection.WEST ? 90.0F : (position.facing == ForgeDirection.NORTH ? 180.0F : 270.0F));
      ItemStack held = new ItemStack(PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR);
      player.inventory.setInventorySlotContents(0, held);
      require(
         ((ItemBlockAutoLubricator)held.getItem()).placePair(held, player, world, position.x, position.y, position.z, 1),
         "physical Pumpjack oiler placement failed"
      );
      TileEntityAutoLubricator base = (TileEntityAutoLubricator)world.getTileEntity(position.x, position.y, position.z);
      TileEntityAutoLubricator top = (TileEntityAutoLubricator)world.getTileEntity(position.x, position.y + 1, position.z);
      require(top.fill(ForgeDirection.UP, new FluidStack(FluidRegistry.getFluid("lubricant"), 1000), true) == 1000, "Pumpjack oiler top port rejected fuel");
      ReservoirResolver.Result reservoir = ReservoirRuntime.getResolver().resolveOrCreate(world, 100079, 100000);
      long sourceBefore = reservoir.getRecord().getAmount();
      TileEntityMetalBarrel barrel = outputBarrel(world);
      int outputBefore = barrel.tank.getFluidAmount();
      pump.energyStorage.receiveEnergy(10240, false);
      require(pump.energyStorage.getEnergyStored() == 12288, "Pumpjack oiler test power not available");

      for (int tick = 0; tick < 8; tick++) {
         pump.updateEntity();
         base.updateEntity();
      }

      require(
         pump.energyStorage.getEnergyStored() == 2048
            && reservoir.getRecord().getAmount() == sourceBefore - 150L
            && barrel.tank.getFluidAmount() == outputBefore + 150,
         "oiled Pumpjack RF/reservoir/output conservation"
      );
      require(base.getFluidAmount() == 994 && base.getPhase() == 0 && pump.getTapCacheBuildCount() == 1, "Pumpjack oiler cost/phase/cache drift");
      base.abortPlacement();
      top.abortPlacement();
      world.setBlockToAir(position.x, position.y + 1, position.z);
      world.setBlockToAir(position.x, position.y, position.z);
      ImmersivePetroleum.logger.info("PUMPJACK_LUBRICATION_RUNTIME_PASS normalTicks=8 actualMachineTicks=10 rf=10240 oil=150 lubricant=6 cacheBuilds=1");
   }

   private static void verifyDisassembled(WorldServer world, boolean triggerMustBeAir) {
      int formed = 0;

      for (PumpjackStructure.Entry entry : PumpjackStructure.getEntries()) {
         PumpjackStructure.WorldPos pos = world(entry.getPos());
         if (entry.getPos().equals(PumpjackStructure.TRIGGER) && triggerMustBeAir) {
            require(world.getBlock(pos.x, pos.y, pos.z) == Blocks.air, "broken trigger was restored unexpectedly");
         } else {
            require(
               world.getBlock(pos.x, pos.y, pos.z) == PumpjackMaterials.getBlock(entry.getComponent()), "restored block mismatch at " + entry.getPos()
            );
            require(
               world.getBlockMetadata(pos.x, pos.y, pos.z) == PumpjackMaterials.getMeta(entry.getComponent()), "restored metadata mismatch at " + entry.getPos()
            );
         }

         if (world.getTileEntity(pos.x, pos.y, pos.z) instanceof TileEntityPumpjack) {
            formed++;
         }
      }

      require(formed == 0, "ghost formed Pumpjack TileEntities remain: " + formed);
   }

   private static TileEntityPumpjack master(WorldServer world) {
      TileEntity tile = world.getTileEntity(100079, 200, 100000);
      require(tile instanceof TileEntityPumpjack, "Pumpjack master TileEntity missing");
      TileEntityPumpjack master = (TileEntityPumpjack)tile;
      require(master.isMasterPart(), "canonical master does not have zero offset");
      require(master.pos == PumpjackStructure.canonicalIndex(PumpjackStructure.MASTER), "canonical master index mismatch");
      return master;
   }

   private static TileEntityPumpjack part(WorldServer world, PumpjackStructure.LocalPos local) {
      PumpjackStructure.WorldPos pos = world(local);
      TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
      require(tile instanceof TileEntityPumpjack, "Pumpjack part missing at " + local);
      return (TileEntityPumpjack)tile;
   }

   private static PumpjackStructure.WorldPos world(PumpjackStructure.LocalPos local) {
      return PumpjackStructure.toWorld(100079, 200, 100000, FACING, false, local);
   }

   private static void require(boolean condition, String detail) {
      if (!condition) {
         throw new IllegalStateException("Pumpjack multiblock probe failed: " + detail);
      }
   }
}
