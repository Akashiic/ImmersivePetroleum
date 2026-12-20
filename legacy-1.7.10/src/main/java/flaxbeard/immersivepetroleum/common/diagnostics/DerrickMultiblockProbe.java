package flaxbeard.immersivepetroleum.common.diagnostics;

import blusunrize.immersiveengineering.api.MultiblockHandler;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityFluidPipe;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMetalBarrel;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirState;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.compat.materials.MaterialChainProbe;
import flaxbeard.immersivepetroleum.common.gui.ContainerDerrick;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickMaterials;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickStructure;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackMaterials;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackStructure;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockDerrick;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockPumpjack;
import flaxbeard.immersivepetroleum.common.network.DerrickGridServerProbe;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirResolver;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRuntime;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDerrick;
import flaxbeard.immersivepetroleum.common.tile.TileEntityPumpjack;
import flaxbeard.immersivepetroleum.common.tile.TileEntityWell;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;

public final class DerrickMultiblockProbe {
   public static final String PROPERTY = "immersivepetroleum.derrickMultiblockProbe";
   private static final int MX = 100079;
   private static final int MY = 80;
   private static final int MZ = 100000;
   private static final int WELL_Y = 77;
   private static final ForgeDirection FACING = ForgeDirection.NORTH;
   private static final boolean MIRRORED = false;
   private static final int CUSTOM_PIPE_COLOUR = 3648657;

   private DerrickMultiblockProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.derrickMultiblockProbe", "").trim();
      if (!mode.isEmpty()) {
         require(server != null, "server missing");
         WorldServer world = server.worldServerForDimension(0);
         require(world != null, "overworld missing");

         for (int chunkX = 6254; chunkX <= 6255; chunkX++) {
            for (int chunkZ = 6249; chunkZ <= 6250; chunkZ++) {
               world.getChunkFromChunkCoords(chunkX, chunkZ);
            }
         }

         require(MultiblockHandler.getMultiblocks().contains(MultiblockDerrick.INSTANCE), "Derrick not registered with IE");
         require(Item.getItemFromBlock(PetroleumBlocks.DERRICK_MULTIBLOCK) == null, "internal formed block has an ItemBlock");
         if ("write".equals(mode)) {
            runWrite(world);
         } else if ("verify-break".equals(mode)) {
            runVerifyAndBreak(world);
         } else if ("verify-reform".equals(mode)) {
            runVerifyAndReform(world);
         } else {
            if (!"orientation-matrix".equals(mode)) {
               throw new IllegalArgumentException("Unknown Derrick multiblock probe mode " + mode);
            }

            DerrickOrientationMatrixProbe.run(world);
         }

         world.perWorldStorage.saveAllData();
         ImmersivePetroleum.logger.info("DERRICK_MULTIBLOCK_PROBE_PASS mode={} master={},{},{}", new Object[]{mode, 100079, 80, 100000});
         server.initiateShutdown();
      }
   }

   private static void runWrite(WorldServer world) {
      verifySurvivalAcquisition(world);

      for (DerrickStructure.Entry entry : DerrickStructure.getEntries()) {
         DerrickStructure.WorldPos p = at(entry.getPos());
         require(
            world.setBlock(p.x, p.y, p.z, DerrickMaterials.getBlock(entry.getComponent()), DerrickMaterials.getWorldMeta(entry.getComponent()), 3),
            "template placement failed at " + p
         );
      }

      require(world.setBlock(100079, 77, 100000, Blocks.bedrock, 0, 3), "bedrock anchor placement failed");
      world.setBlock(100079, 79, 100000, Blocks.stone, 0, 3);
      world.setBlock(100079, 78, 100000, Blocks.stone, 0, 3);
      customizePipe(world);
      verifyIncompleteTemplateIsUntouched(world);
      verifyCoveredPipeFormationRejected(world);
      form(world);
      verifyFormed(world);
      verifyCapturedPipeNbt(world);
      TileEntityDerrick master = master(world);
      master.updateEntity();
      require(!master.isTransactionQuarantined(), "well discovery quarantined machine");
      require(well(world).getWellPipeLength() == 0, "fresh well already progressed");
      verifyGuiAdmissionAndTransfers(world);
      DerrickGridServerProbe.verify(world, master);
      master.setInventorySlotContents(0, pipeStack(64));
      TileEntityDerrick energy = part(world, DerrickStructure.ENERGY_IN);
      TileEntityDerrick input = part(world, DerrickStructure.FLUID_IN);
      require(energy.receiveEnergy(ForgeDirection.UP, 4096, false) == 4096, "energy input rejected 4096 RF");
      require(input.fill(FACING.getOpposite(), new FluidStack(FluidRegistry.getFluid("water"), 125), true) == 0, "physical phase accepted water");
      require(input.fill(FACING.getOpposite(), new FluidStack(FluidRegistry.getFluid("concrete"), 250), false) == 250, "concrete simulation rejected material");
      require(master.getTankAmount() == 0, "fill simulation mutated tank");
      ConcreteSurvivalProbe.verifyAndSupply(world, master);
      master.updateEntity();
      verifyFirstProgress(world);
      verifyRedstonePause(world);
   }

   private static void verifySurvivalAcquisition(WorldServer world) {
      Container dummy = new Container() {
         public boolean canInteractWith(EntityPlayer player) {
            return true;
         }
      };
      InventoryCrafting forward = new InventoryCrafting(dummy, 3, 3);
      forward.setInventorySlotContents(0, new ItemStack(IEContent.blockMetalDecoration, 1, 1));
      ItemStack slabs = CraftingManager.getInstance().findMatchingRecipe(forward, world);
      require(
         slabs != null
            && slabs.getItem() == Item.getItemFromBlock(PetroleumBlocks.STEEL_GRATING_SLAB)
            && slabs.getItemDamage() == 0
            && slabs.stackSize == 2,
         "Derrick grating slab survival recipe missing/drifted"
      );
      InventoryCrafting reverse = new InventoryCrafting(dummy, 3, 3);
      reverse.setInventorySlotContents(0, new ItemStack(PetroleumBlocks.STEEL_GRATING_SLAB, 1, 0));
      reverse.setInventorySlotContents(1, new ItemStack(PetroleumBlocks.STEEL_GRATING_SLAB, 1, 0));
      ItemStack scaffold = CraftingManager.getInstance().findMatchingRecipe(reverse, world);
      require(
         scaffold != null
            && scaffold.getItem() == Item.getItemFromBlock(IEContent.blockMetalDecoration)
            && scaffold.getItemDamage() == 1
            && scaffold.stackSize == 1,
         "Derrick grating slab reverse recipe missing/drifted"
      );
      require(DerrickStructure.getEntries().size() == 59, "Derrick structure part count drifted");
      ImmersivePetroleum.logger.info("DERRICK_SURVIVAL_ACQUISITION_PASS slabs=2 reverse=true structureParts=59");
   }

   private static void verifyCoveredPipeFormationRejected(WorldServer world) {
      DerrickStructure.WorldPos p = at(DerrickStructure.FLUID_OUT);
      TileEntity tile = world.getTileEntity(p.x, p.y, p.z);
      require(tile instanceof TileEntityFluidPipe, "covered-pipe fixture TileEntity missing");
      TileEntityFluidPipe pipe = (TileEntityFluidPipe)tile;
      require(pipe.scaffoldCovering == null, "covered-pipe fixture already has a covering");
      pipe.scaffoldCovering = DerrickMaterials.stackFor(DerrickStructure.Component.STEEL_SCAFFOLDING);
      pipe.markDirty();
      NBTTagCompound before = new NBTTagCompound();
      pipe.writeToNBT(before);
      int dropsBefore = countLiveDroppedItems(world);

      try {
         require(!DerrickMaterials.matches(world, p, DerrickStructure.Component.FLUID_PIPE), "covered fluid pipe passed the material admission check");
         DerrickStructure.WorldPos trigger = at(DerrickStructure.TRIGGER);
         require(
            !MultiblockDerrick.INSTANCE.createStructure(world, trigger.x, trigger.y, trigger.z, 0, null),
            "covered fluid pipe was accepted for multiblock formation"
         );
         require(world.getTileEntity(p.x, p.y, p.z) == pipe, "rejected formation replaced the covered pipe TileEntity");
         NBTTagCompound after = new NBTTagCompound();
         pipe.writeToNBT(after);
         require(before.equals(after), "rejected formation changed covering, colour or side-configuration NBT");

         for (DerrickStructure.Entry entry : DerrickStructure.getEntries()) {
            DerrickStructure.WorldPos component = at(entry.getPos());
            require(
               world.getBlock(component.x, component.y, component.z) == DerrickMaterials.getBlock(entry.getComponent())
                  && world.getBlockMetadata(component.x, component.y, component.z) == DerrickMaterials.getWorldMeta(entry.getComponent()),
               "covered-pipe rejection mutated template material " + entry.getPos()
            );
            require(
               !(world.getTileEntity(component.x, component.y, component.z) instanceof TileEntityDerrick),
               "covered-pipe rejection left a formed TileEntity " + entry.getPos()
            );
         }

         require(countLiveDroppedItems(world) == dropsBefore, "covered-pipe rejection emitted an item drop");
      } finally {
         if (world.getTileEntity(p.x, p.y, p.z) == pipe) {
            pipe.scaffoldCovering = null;
            pipe.markDirty();
         }
      }

      require(DerrickMaterials.matches(world, p, DerrickStructure.Component.FLUID_PIPE), "uncovered pipe no longer matches after fixture cleanup");
      verifyRestoredPipeNbt(world);
      ImmersivePetroleum.logger.info("DERRICK_COVERED_PIPE_REJECTION_PASS unchanged=true extraDrops=0");
   }

   private static int countLiveDroppedItems(WorldServer world) {
      List<?> items = world.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(100071.0, 72.0, 99992.0, 100087.0, 92.0, 100008.0));
      int count = 0;

      for (Object item : items) {
         if (!((EntityItem)item).isDead) {
            count++;
         }
      }

      return count;
   }

   private static void verifyIncompleteTemplateIsUntouched(WorldServer world) {
      DerrickStructure.LocalPos missingLocal = new DerrickStructure.LocalPos(2, 7, 2);
      DerrickStructure.Entry missing = DerrickStructure.getEntry(missingLocal);
      DerrickStructure.WorldPos p = at(missingLocal);
      require(world.setBlockToAir(p.x, p.y, p.z), "negative fixture removal failed");
      DerrickStructure.WorldPos trigger = at(DerrickStructure.TRIGGER);
      require(!MultiblockDerrick.INSTANCE.createStructure(world, trigger.x, trigger.y, trigger.z, 0, null), "incomplete structure was accepted");

      for (DerrickStructure.Entry entry : DerrickStructure.getEntries()) {
         if (!entry.getPos().equals(missingLocal)) {
            require(DerrickMaterials.matches(world, at(entry.getPos()), entry.getComponent()), "rejected formation changed " + entry.getPos());
         }
      }

      verifyRestoredPipeNbt(world);
      require(
         world.setBlock(p.x, p.y, p.z, DerrickMaterials.getBlock(missing.getComponent()), DerrickMaterials.getWorldMeta(missing.getComponent()), 3),
         "negative fixture restoration failed"
      );
   }

   private static void verifyFirstProgress(WorldServer world) {
      TileEntityDerrick master = master(world);
      require(!master.isTransactionQuarantined(), "first progress quarantined: " + master.getQuarantineReason());
      require(master.getEnergyStored() == 3584, "first progress energy mismatch");
      require(master.getPipeCount() == 63, "first progress pipe inventory mismatch");
      require(master.getTankAmount() == 125 && "concrete".equals(master.getTankFluidName()), "first progress concrete mismatch");
      TileEntityWell well = well(world);
      require(well.getWellPipeLength() == 1 && well.getPipeUnits() == 5, "first progress well budget mismatch");
      require(well.getPhysicalPipeYs().size() == 1, "first physical pipe record missing");
      require(world.getBlock(100079, 79, 100000) == PetroleumBlocks.WELL_PIPE, "first physical pipe block missing");
   }

   private static void verifyRedstonePause(WorldServer world) {
      DerrickStructure.WorldPos redstone = at(DerrickStructure.REDSTONE_IN);
      require(world.setBlock(redstone.x, redstone.y + 1, redstone.z, Blocks.redstone_block, 0, 3), "redstone source placement failed");
      master(world).updateEntity();
      require(!master(world).isActive(), "redstone-powered machine remains active");
      verifyFirstProgress(world);
      require(world.setBlockToAir(redstone.x, redstone.y + 1, redstone.z), "redstone cleanup failed");
   }

   private static void runVerifyAndBreak(WorldServer world) {
      MaterialChainProbe.verifyRestart(world, 100159, 80, 100064);
      verifyFormed(world);
      verifyFirstProgress(world);
      verifyCapturedPipeNbt(world);
      setupPressureOutput(world);
      finishPhysicalAndVirtualDrilling(world);
      verifyPressureOutputAndSpill(world);
      TileEntityDerrick master = master(world);
      require(master.getPipeCount() == 0, "completed default well did not consume exactly 64 pipe items");
      require(master.getTankAmount() == 0, "exact drilling supply left unexpected material");
      master.setInventorySlotContents(0, pipeStack(7));
      require(master.getPipeCount() == 7, "break fixture inventory rejected");
      int dropsBefore = countDroppedPipes(world);
      DerrickStructure.WorldPos trigger = at(DerrickStructure.TRIGGER);
      DerrickMultiblockProbe.InventoryDropCancellation cancellation = new DerrickMultiblockProbe.InventoryDropCancellation(world);
      MinecraftForge.EVENT_BUS.register(cancellation);

      try {
         require(
            !PetroleumBlocks.DERRICK_MULTIBLOCK.removedByPlayer(world, null, trigger.x, trigger.y, trigger.z, false),
            "player removal ignored canceled inventory publication"
         );
         require(cancellation.cancellations == 1, "inventory cancellation fixture was not exercised exactly once");
         require(master.getPipeCount() == 7, "canceled inventory publication lost reserved pipes");
         require(countDroppedPipes(world) == dropsBefore, "canceled inventory publication leaked drops");
         verifyFormed(world);
      } finally {
         MinecraftForge.EVENT_BUS.unregister(cancellation);
      }

      require(
         PetroleumBlocks.DERRICK_MULTIBLOCK.removedByPlayer(world, null, trigger.x, trigger.y, trigger.z, false),
         "trigger player break rejected after listener removal"
      );
      verifyDisassembled(world, true);
      verifyRestoredPipeNbt(world);
      require(countDroppedPipes(world) - dropsBefore == 7, "machine break did not return seven inventory pipes exactly once");
      master.disassemble();
      require(countDroppedPipes(world) - dropsBefore == 7, "repeat disassembly duplicated inventory drops");
      require(well(world).isDrillingCompleted(), "break destroyed completed well state");
      ImmersivePetroleum.logger.info("DERRICK_INVENTORY_BREAK_PASS canceled=true retained=7 delivered=7 duplicate=0");
   }

   private static void verifyGuiAdmissionAndTransfers(WorldServer world) {
      FakePlayer player = FakePlayerFactory.get(world, new GameProfile(UUID.fromString("158d27d7-0ca2-4f8f-b1b8-f12a4fb20441"), "[DerrickProbe]"));
      NBTTagList inventory = player.inventory.writeToNBT(new NBTTagList());
      double originalX = player.posX;
      double originalY = player.posY;
      double originalZ = player.posZ;
      TileEntityDerrick master = master(world);
      require(master.getPipeCount() == 0, "GUI fixture expected empty machine inventory");

      try {
         for (int slot = 0; slot < player.inventory.getSizeInventory(); slot++) {
            player.inventory.setInventorySlotContents(slot, null);
         }

         player.setPosition(100079.5, 80.5, 100000.5);
         Object opened = ImmersivePetroleum.proxy.getServerGuiElement(0, player, world, 100079, 80, 100000);
         require(opened instanceof ContainerDerrick, "nearby player could not open server container");
         ContainerDerrick container = (ContainerDerrick)opened;
         require(container.canInteractWith(player), "nearby container interaction rejected");
         require(ImmersivePetroleum.proxy.getServerGuiElement(999, player, world, 100079, 80, 100000) == null, "unknown GUI id accepted");
         player.inventory.setInventorySlotContents(9, pipeStack(4));
         player.setPosition(100088.0, 80.5, 100000.5);
         require(!container.canInteractWith(player), "out-of-range container interaction accepted");
         require(ImmersivePetroleum.proxy.getServerGuiElement(0, player, world, 100079, 80, 100000) == null, "out-of-range server GUI request accepted");
         require(
            container.transferStackInSlot(player, 1) == null && master.getPipeCount() == 0 && player.inventory.getStackInSlot(9).stackSize == 4,
            "out-of-range shift-click mutated inventory"
         );
         player.setPosition(100079.5, 80.5, 100000.5);
         require(container.transferStackInSlot(player, 1) != null, "valid player-to-machine shift-click rejected");
         require(master.getPipeCount() == 4 && countPlayerPipes(player) == 0, "pipe insertion conservation mismatch");
         require(container.transferStackInSlot(player, 0) != null, "valid machine-to-player shift-click rejected");
         require(master.getPipeCount() == 0 && countPlayerPipes(player) == 4, "pipe extraction conservation mismatch");
         player.inventory.setInventorySlotContents(9, new ItemStack(Blocks.stone, 3));
         require(
            container.transferStackInSlot(player, 1) == null && master.getPipeCount() == 0 && player.inventory.getStackInSlot(9).stackSize == 3,
            "non-pipe item entered machine slot"
         );
         ImmersivePetroleum.logger.info("DERRICK_GUI_SERVER_PASS distanceGuard=true shiftClickConserved=4 invalidItemRejected=true");
      } finally {
         player.inventory.readFromNBT(inventory);
         player.setPosition(originalX, originalY, originalZ);
      }
   }

   private static int countPlayerPipes(FakePlayer player) {
      int amount = 0;

      for (int slot = 0; slot < player.inventory.getSizeInventory(); slot++) {
         ItemStack stack = player.inventory.getStackInSlot(slot);
         if (stack != null && stack.getItem() == Item.getItemFromBlock(IEContent.blockMetalDevice2) && stack.getItemDamage() == 5) {
            amount += stack.stackSize;
         }
      }

      return amount;
   }

   private static void finishPhysicalAndVirtualDrilling(WorldServer world) {
      TileEntityDerrick master = master(world);
      TileEntityDerrick energy = part(world, DerrickStructure.ENERGY_IN);
      TileEntityDerrick input = part(world, DerrickStructure.FLUID_IN);
      TileEntityWell well = well(world);
      int virtualSupplied = 0;
      int tick = 0;

      while (!well.isDrillingCompleted() && tick++ < 5000) {
         require(energy.receiveEnergy(ForgeDirection.UP, 512, false) == 512, "replenishment energy rejected");
         if (well.getWellPipeLength() >= 2 && master.getTankAmount() == 0) {
            int accepted = input.fill(FACING.getOpposite(), new FluidStack(FluidRegistry.getFluid("water"), 125), true);
            require(accepted == 125, "virtual phase rejected 125 mB water at progress " + well.getWellPipeLength());
            virtualSupplied += accepted;
         }

         master.updateEntity();
         require(!master.isTransactionQuarantined(), "drilling quarantined: " + master.getQuarantineReason());
      }

      require(well.isDrillingCompleted(), "physical+virtual operation did not finish in bounded 5000 ticks");
      require(well.getWellPipeLength() == 384, "default well target drifted");
      require(well.getPhysicalPipeYs().size() == 2, "physical drill did not place exactly two pipe blocks");
      require(world.getBlock(100079, 78, 100000) == PetroleumBlocks.WELL_PIPE, "second physical pipe block missing");
      require(virtualSupplied == 47750, "virtual water conservation mismatch");
      ImmersivePetroleum.logger
         .info("DERRICK_DRILLING_RUNTIME_PASS physical=2 virtual=382 pipes=64 concrete=250 water={} updates={}", new Object[]{virtualSupplied, tick});
   }

   private static void runVerifyAndReform(WorldServer world) {
      verifyDisassembled(world, true);
      verifyRestoredPipeNbt(world);
      require(well(world).isDrillingCompleted(), "completed Well did not survive restart");
      DerrickStructure.Entry triggerEntry = DerrickStructure.getEntry(DerrickStructure.TRIGGER);
      DerrickStructure.WorldPos trigger = at(DerrickStructure.TRIGGER);
      require(
         world.setBlock(
            trigger.x,
            trigger.y,
            trigger.z,
            DerrickMaterials.getBlock(triggerEntry.getComponent()),
            DerrickMaterials.getWorldMeta(triggerEntry.getComponent()),
            3
         ),
         "trigger restoration rejected"
      );
      form(world);
      verifyFormed(world);
      verifyCapturedPipeNbt(world);
      TileEntityDerrick master = master(world);
      master.updateEntity();
      require(!master.isTransactionQuarantined(), "reformed machine quarantined");
      require(well(world).isDrillingCompleted(), "reformed machine reset completed Well");
      verifyRecoveryCapsule(world);
      form(world);
      verifyFormed(world);
      verifyCorruptWellInput(world);
      master(world).disassemble();
      verifyDisassembled(world, false);
      form(world);
      verifyFormed(world);
      master = master(world);
      master.updateEntity();
      require(!master.isTransactionQuarantined(), "fresh machine after recovery quarantined");
      verifyPressureProtocolQuarantine(world);
      master.disassemble();
      verifyDisassembled(world, false);
      verifyRestoredPipeNbt(world);
      master.disassemble();
      verifyDisassembled(world, false);
      verifyPumpjackHandoff(world);
   }

   private static void verifyCorruptWellInput(WorldServer world) {
      TileEntityWell original = well(world);
      NBTTagCompound saved = new NBTTagCompound();
      original.writeToNBT(saved);
      TileEntityDerrick master = master(world);
      TileEntityDerrick input = part(world, DerrickStructure.FLUID_IN);
      int amountBefore = master.getTankAmount();
      world.setTileEntity(100079, 77, 100000, new TileEntity());

      try {
         require(
            world.getBlock(100079, 77, 100000) == PetroleumBlocks.WELL && !(world.getTileEntity(100079, 77, 100000) instanceof TileEntityWell),
            "corrupt Well fixture not installed"
         );
         require(!input.canFill(FACING.getOpposite(), FluidRegistry.WATER), "corrupt Well canFill accepted");
         require(input.fill(FACING.getOpposite(), new FluidStack(FluidRegistry.WATER, 125), true) == 0, "corrupt Well input accepted fluid");
         require(master.isTransactionQuarantined() && master.getTankAmount() == amountBefore, "corrupt Well input did not quarantine without changing fluid");
      } finally {
         TileEntityWell restored = new TileEntityWell();
         restored.readFromNBT(saved);
         world.setTileEntity(100079, 77, 100000, restored);
         restored.markDirty();
      }

      require(well(world).isDrillingCompleted(), "corrupt Well fixture did not restore completed state");
      ImmersivePetroleum.logger.info("DERRICK_CORRUPT_WELL_INPUT_PASS accepted=0 quarantined=true wellRestored=true");
   }

   private static void verifyRecoveryCapsule(WorldServer world) {
      TileEntityDerrick master = master(world);
      NBTTagCompound futureSave = new NBTTagCompound();
      master.writeToNBT(futureSave);
      NBTTagCompound futurePayload = (NBTTagCompound)futureSave.getCompoundTag("machineState").copy();
      futurePayload.setInteger("schema", 999);
      futurePayload.setString("futureOpaqueField", "Derrick-runtime-probe-preserve-exactly");
      futureSave.setTag("machineState", futurePayload.copy());
      master.readFromNBT(futureSave);
      require(master.isTransactionQuarantined(), "unknown future schema was not quarantined");
      NBTTagCompound roundTrip = new NBTTagCompound();
      master.writeToNBT(roundTrip);
      require(futurePayload.equals(roundTrip.getCompoundTag("machineState")), "future raw machine payload changed on save");
      int before = countRecoveryCapsules(world, futurePayload);
      DerrickStructure.WorldPos trigger = at(DerrickStructure.TRIGGER);
      DerrickMultiblockProbe.RecoveryDropCancellation cancellation = new DerrickMultiblockProbe.RecoveryDropCancellation(world);
      MinecraftForge.EVENT_BUS.register(cancellation);

      try {
         require(
            !PetroleumBlocks.DERRICK_MULTIBLOCK.removedByPlayer(world, null, trigger.x, trigger.y, trigger.z, false),
            "dummy removal ignored canceled master recovery capsule"
         );
         require(cancellation.cancellations == 1, "recovery cancellation fixture did not exercise master publication");
         verifyFormed(world);
         require(countRecoveryCapsules(world, futurePayload) == before, "canceled capsule leaked into world");
      } finally {
         MinecraftForge.EVENT_BUS.unregister(cancellation);
      }

      master.disassemble();
      verifyDisassembled(world, false);
      verifyRestoredPipeNbt(world);
      require(countRecoveryCapsules(world, futurePayload) == before + 1, "raw master payload not preserved in exactly one capsule");
      master.disassemble();
      require(countRecoveryCapsules(world, futurePayload) == before + 1, "repeat disassembly duplicated recovery capsule");
      require(well(world).isDrillingCompleted(), "recovery disassembly reset completed Well");
      ImmersivePetroleum.logger.info("DERRICK_RECOVERY_CAPSULE_PASS futureSchema=999 rawPreserved=true canceled=true capsules=1 duplicate=0");
   }

   private static int countRecoveryCapsules(WorldServer world, NBTTagCompound expectedPayload) {
      List<?> entities = world.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(100071.0, 72.0, 99992.0, 100087.0, 92.0, 100008.0));
      int count = 0;

      for (Object candidate : entities) {
         EntityItem entity = (EntityItem)candidate;
         ItemStack stack = entity.getEntityItem();
         if (!entity.isDead && stack != null && stack.getItem() == PetroleumItems.DERRICK_RECOVERY && stack.hasTagCompound()) {
            NBTTagCompound snapshot = stack.getTagCompound().getCompoundTag("immersivepetroleumDerrickRecovery");
            if (expectedPayload.equals(snapshot.getCompoundTag("machineState"))) {
               count += stack.stackSize;
            }
         }
      }

      return count;
   }

   private static DerrickStructure.WorldPos pressureDestination() {
      DerrickStructure.WorldPos port = at(DerrickStructure.FLUID_OUT);
      ForgeDirection outward = DerrickStructure.relativeLeft(FACING, false);
      return new DerrickStructure.WorldPos(port.x + outward.offsetX, port.y, port.z + outward.offsetZ);
   }

   private static void setupPressureOutput(WorldServer world) {
      DerrickStructure.WorldPos p = pressureDestination();
      require(world.setBlock(p.x, p.y, p.z, IEContent.blockMetalDevice2, 5, 3), "pressure output pipe placement rejected");
      require(world.setBlock(p.x, p.y - 1, p.z, IEContent.blockMetalDevice2, 7, 3), "pressure barrel placement rejected");
      require(pressureBarrel(world).tank.getFluidAmount() == 0, "pressure barrel initially not empty");
   }

   private static TileEntityMetalBarrel pressureBarrel(WorldServer world) {
      DerrickStructure.WorldPos p = pressureDestination();
      TileEntity tile = world.getTileEntity(p.x, p.y - 1, p.z);
      require(tile instanceof TileEntityMetalBarrel, "pressure barrel TileEntity missing");
      return (TileEntityMetalBarrel)tile;
   }

   private static ReservoirResolver.Result oil(WorldServer world) {
      ReservoirResolver.Result resolved = ReservoirRuntime.getResolver().resolveOrCreate(world, 100079, 100000);
      require(resolved.isSuccess(), "canonical reservoir resolve failed: " + resolved.getStatus());
      require("immersivepetroleum:oil".equals(resolved.getType().getId()), "canonical reservoir is not oil");
      require(!resolved.getRecord().isInfinite(), "canonical oil unexpectedly infinite");
      return resolved;
   }

   private static void verifyPressureOutputAndSpill(WorldServer world) {
      ReservoirResolver.Result oil = oil(world);
      TileEntityDerrick master = master(world);
      TileEntityMetalBarrel barrel = pressureBarrel(world);
      require(oil.getRecord().getPressure(oil.getFieldStrength()) > 0.0, "fresh oil has no pressure");
      long before = oil.getRecord().getAmount();
      int barrelBefore = barrel.tank.getFluidAmount();
      int energyBefore = master.getEnergyStored();
      int pressureFlow = oil.getRecord().getPressureLimitedFlow(oil.getFieldStrength());
      DerrickStructure.WorldPos destination = pressureDestination();
      TileEntity network = world.getTileEntity(destination.x, destination.y, destination.z);
      require(network instanceof TileEntityFluidPipe, "pressure fixture network is not the expected IE fluid pipe");
      int perAttempt = ((IFluidHandler)network)
         .fill(DerrickStructure.relativeLeft(FACING, false).getOpposite(), new FluidStack(FluidRegistry.getFluid("crudeoil"), pressureFlow), false);
      require(perAttempt == Math.min(50, pressureFlow), "IE pipe unpressurized admission limit drifted: " + perAttempt);
      require(barrel.tank.getFluidAmount() == barrelBefore, "IE network simulation mutated the barrel");
      master.updateEntity();
      long sourceDebit = before - oil.getRecord().getAmount();
      long delivered = barrel.tank.getFluidAmount() - barrelBefore;
      require(sourceDebit == pressureFlow && sourceDebit > 0L, "completed Derrick pressure debit mismatch");
      long expectedDelivered = Math.min(sourceDebit, perAttempt * 10L);
      require(delivered == expectedDelivered, "pressure source/network output conservation mismatch");
      long connectedSpill = sourceDebit - delivered;
      require(barrel.tank.getFluid() != null && "crudeoil".equals(barrel.tank.getFluid().getFluid().getName()), "pressure barrel received wrong fluid");
      require(master.isSpilling() == connectedSpill > 0L && !master.isTransactionQuarantined(), "bounded output spill flag or quarantine mismatch");
      require(master.getEnergyStored() == energyBefore, "pressure phase consumed drilling energy");
      DerrickStructure.WorldPos p = pressureDestination();
      require(world.setBlockToAir(p.x, p.y, p.z), "pressure output disconnection rejected");
      before = oil.getRecord().getAmount();
      barrelBefore = barrel.tank.getFluidAmount();
      master.updateEntity();
      long spilled = before - oil.getRecord().getAmount();
      require(spilled > 0L && master.isSpilling(), "unconnected pressure output did not report measured spill");
      require(barrel.tank.getFluidAmount() == barrelBefore, "disconnected pressure output still delivered fluid");
      require(!master.isTransactionQuarantined(), "normal pressure spill quarantined machine");
      require(world.setBlock(p.x, p.y, p.z, IEContent.blockMetalDevice2, 5, 3), "pressure pipe reconnection rejected");
      ImmersivePetroleum.logger
         .info(
            "DERRICK_PRESSURE_RUNTIME_PASS delivered={} connectedSpill={} disconnectedSpill={} energyConsumed=0",
            new Object[]{delivered, connectedSpill, spilled}
         );
   }

   private static void verifyPressureProtocolQuarantine(WorldServer world) {
      ReservoirResolver.Result oil = oil(world);
      TileEntityDerrick master = master(world);
      DerrickStructure.WorldPos p = pressureDestination();
      require(world.setBlock(p.x, p.y, p.z, Blocks.chest, 0, 3), "protocol fixture placement rejected");
      world.setTileEntity(p.x, p.y, p.z, new DerrickMultiblockProbe.InvalidPressureOutput());

      try {
         require(world.getTileEntity(p.x, p.y, p.z) instanceof DerrickMultiblockProbe.InvalidPressureOutput, "protocol fixture TileEntity rejected");
         long before = oil.getRecord().getAmount();
         master.updateEntity();
         require(master.isTransactionQuarantined(), "impossible external fill acknowledgement did not quarantine");
         long after = oil.getRecord().getAmount();
         require(after < before, "protocol fixture did not exercise a committed pressure withdrawal");
         master.updateEntity();
         require(oil.getRecord().getAmount() == after, "quarantined Derrick continued reservoir withdrawal");
         ImmersivePetroleum.logger.info("DERRICK_PRESSURE_QUARANTINE_PASS observedWithdrawal={} subsequentWithdrawal=0", new Object[]{before - after});
      } finally {
         world.removeTileEntity(p.x, p.y, p.z);
         world.setBlockToAir(p.x, p.y, p.z);
      }
   }

   private static void verifyPumpjackHandoff(WorldServer world) {
      TileEntityWell completedWell = well(world);
      require(completedWell.isDrillingCompleted(), "Pumpjack handoff received incomplete Well");
      ReservoirResolver.Result oil = oil(world);
      long half = oil.getRecord().getCapacity() / 2L;
      long before = oil.getRecord().getAmount();
      if (before > half) {
         require(oil.getRecord().extract(before - half, ReservoirState.Action.EXECUTE) == before - half, "handoff pressure preparation rejected");
      }

      require(oil.getRecord().getPressure(oil.getFieldStrength()) == 0.0, "handoff reservoir still pressurized");

      for (PumpjackStructure.Entry entry : PumpjackStructure.getEntries()) {
         PumpjackStructure.WorldPos p = PumpjackStructure.toWorld(100079, 80, 100000, FACING, false, entry.getPos());
         world.setBlock(p.x, p.y, p.z, PumpjackMaterials.getBlock(entry.getComponent()), PumpjackMaterials.getMeta(entry.getComponent()), 3);
         require(world.getBlock(p.x, p.y, p.z) == PumpjackMaterials.getBlock(entry.getComponent()), "Pumpjack handoff template failed at " + p);
      }

      PumpjackStructure.WorldPos trigger = PumpjackStructure.toWorld(100079, 80, 100000, FACING, false, PumpjackStructure.TRIGGER);
      require(MultiblockPumpjack.INSTANCE.createStructure(world, trigger.x, trigger.y, trigger.z, 0, null), "Pumpjack handoff formation rejected");
      TileEntity tile = world.getTileEntity(100079, 80, 100000);
      require(tile instanceof TileEntityPumpjack, "Pumpjack handoff master missing");
      TileEntityPumpjack pumpjack = (TileEntityPumpjack)tile;
      PumpjackStructure.WorldPos output = PumpjackStructure.toWorldOffset(100079, 80, 100000, FACING, false, 3, 0, 2);
      world.setBlock(output.x, output.y, output.z, IEContent.blockMetalDevice2, 5, 3);
      world.setBlock(output.x, output.y - 1, output.z, IEContent.blockMetalDevice2, 7, 3);
      tile = world.getTileEntity(output.x, output.y - 1, output.z);
      require(tile instanceof TileEntityMetalBarrel, "Pumpjack handoff output barrel missing");
      TileEntityMetalBarrel barrel = (TileEntityMetalBarrel)tile;
      require(barrel.tank.getFluidAmount() == 0, "Pumpjack handoff barrel not empty");
      PumpjackStructure.WorldPos energyPos = PumpjackStructure.toWorld(100079, 80, 100000, FACING, false, PumpjackStructure.ENERGY_IN);
      tile = world.getTileEntity(energyPos.x, energyPos.y, energyPos.z);
      require(tile instanceof TileEntityPumpjack, "Pumpjack handoff energy port missing");
      require(((TileEntityPumpjack)tile).receiveEnergy(ForgeDirection.UP, 4096, false) == 4096, "Pumpjack handoff energy rejected");
      before = oil.getRecord().getAmount();
      pumpjack.updateEntity();
      pumpjack.updateEntity();
      require(pumpjack.active && !pumpjack.isTransactionQuarantined(), "Pumpjack did not use the Derrick-completed Well");
      require(pumpjack.energyStorage.getEnergyStored() == 2048, "Pumpjack handoff energy debit mismatch");
      require(oil.getRecord().getAmount() == before - 30L && barrel.tank.getFluidAmount() == 30, "Pumpjack handoff source/output conservation mismatch");
      require(well(world) == completedWell, "Pumpjack replaced the completed Well");
      ImmersivePetroleum.logger.info("DERRICK_PUMPJACK_HANDOFF_PASS reusedWell=true pumped=30 energy=2048 pressurePreparedByApi=true");
   }

   private static void customizePipe(WorldServer world) {
      DerrickStructure.WorldPos p = at(DerrickStructure.FLUID_OUT);
      TileEntity tile = world.getTileEntity(p.x, p.y, p.z);
      require(tile instanceof TileEntityFluidPipe, "original pipe TileEntity missing");
      TileEntityFluidPipe pipe = (TileEntityFluidPipe)tile;
      pipe.sideConfig = new int[]{-1, 0, 0, 0, 0, 0};
      pipe.colour = 3648657;
      pipe.markDirty();
   }

   private static void verifyCapturedPipeNbt(WorldServer world) {
      NBTTagCompound original = part(world, DerrickStructure.FLUID_OUT).getOriginalTileNbtCopy();
      require(original != null, "captured pipe NBT missing");
      int[] sideConfig = original.getIntArray("sideConfig");
      require(sideConfig.length == 6 && sideConfig[0] == -1, "captured pipe side configuration mismatch");
      require(original.getInteger("colour") == 3648657, "captured pipe colour mismatch");
   }

   private static void verifyRestoredPipeNbt(WorldServer world) {
      DerrickStructure.WorldPos p = at(DerrickStructure.FLUID_OUT);
      TileEntity tile = world.getTileEntity(p.x, p.y, p.z);
      require(tile instanceof TileEntityFluidPipe, "restored pipe TileEntity missing");
      TileEntityFluidPipe pipe = (TileEntityFluidPipe)tile;
      require(pipe.sideConfig.length == 6 && pipe.sideConfig[0] == -1, "restored pipe side configuration mismatch");
      require(pipe.colour == 3648657, "restored pipe colour mismatch");
   }

   private static void form(WorldServer world) {
      DerrickStructure.WorldPos trigger = at(DerrickStructure.TRIGGER);
      require(MultiblockDerrick.INSTANCE.createStructure(world, trigger.x, trigger.y, trigger.z, 0, null), "complete template formation rejected");
   }

   private static void verifyFormed(WorldServer world) {
      TileEntityDerrick master = master(world);
      int count = 0;

      for (DerrickStructure.Entry entry : DerrickStructure.getEntries()) {
         DerrickStructure.WorldPos p = at(entry.getPos());
         require(world.getBlock(p.x, p.y, p.z) == PetroleumBlocks.DERRICK_MULTIBLOCK, "formed block mismatch " + p);
         TileEntityDerrick part = part(world, entry.getPos());
         require(part.isFormed() && part.getEntry() != null && part.getEntry().getCanonicalIndex() == entry.getCanonicalIndex(), "formed index mismatch " + p);
         require(part.getFacing() == FACING && !part.isMirrored(), "formed orientation mismatch " + p);
         require(part.master() == master, "master ownership mismatch " + p);
         count++;
      }

      require(count == 59, "formed part count mismatch");
   }

   private static void verifyDisassembled(WorldServer world, boolean triggerMissing) {
      for (DerrickStructure.Entry entry : DerrickStructure.getEntries()) {
         DerrickStructure.WorldPos p = at(entry.getPos());
         if (triggerMissing && entry.getPos().equals(DerrickStructure.TRIGGER)) {
            require(world.isAirBlock(p.x, p.y, p.z), "broken trigger unexpectedly restored");
         } else {
            require(DerrickMaterials.matches(world, p, entry.getComponent()), "restored material mismatch " + p);
         }

         require(!(world.getTileEntity(p.x, p.y, p.z) instanceof TileEntityDerrick), "ghost Derrick tile at " + p);
      }
   }

   private static int countDroppedPipes(WorldServer world) {
      List<?> entities = world.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(100071.0, 72.0, 99992.0, 100087.0, 92.0, 100008.0));
      int count = 0;

      for (Object candidate : entities) {
         EntityItem entity = (EntityItem)candidate;
         ItemStack stack = entity.getEntityItem();
         if (!entity.isDead && stack != null && stack.getItem() == Item.getItemFromBlock(IEContent.blockMetalDevice2) && stack.getItemDamage() == 5) {
            count += stack.stackSize;
         }
      }

      return count;
   }

   private static ItemStack pipeStack(int amount) {
      return new ItemStack(IEContent.blockMetalDevice2, amount, 5);
   }

   private static TileEntityWell well(WorldServer world) {
      TileEntity tile = world.getTileEntity(100079, 77, 100000);
      require(tile instanceof TileEntityWell, "runtime Well missing at 77");
      TileEntityWell well = (TileEntityWell)tile;
      require(well.isStateValid(), "Well state invalid: " + well.getStateError());
      return well;
   }

   private static TileEntityDerrick master(WorldServer world) {
      TileEntityDerrick master = part(world, DerrickStructure.MASTER);
      require(master.isMasterPart(), "canonical master has invalid offset");
      return master;
   }

   private static TileEntityDerrick part(WorldServer world, DerrickStructure.LocalPos local) {
      DerrickStructure.WorldPos p = at(local);
      TileEntity tile = world.getTileEntity(p.x, p.y, p.z);
      require(tile instanceof TileEntityDerrick, "Derrick TileEntity missing " + p);
      return (TileEntityDerrick)tile;
   }

   private static DerrickStructure.WorldPos at(DerrickStructure.LocalPos local) {
      return DerrickStructure.toWorld(100079, 80, 100000, FACING, false, local);
   }

   private static void require(boolean condition, String detail) {
      if (!condition) {
         throw new IllegalStateException("Derrick multiblock probe failed: " + detail);
      }
   }

   private static final class InvalidPressureOutput extends TileEntity implements IFluidHandler {
      private InvalidPressureOutput() {
      }

      public int fill(ForgeDirection side, FluidStack offered, boolean execute) {
         return offered == null ? 0 : offered.amount + (execute ? 1 : 0);
      }

      public FluidStack drain(ForgeDirection side, FluidStack offered, boolean execute) {
         return null;
      }

      public FluidStack drain(ForgeDirection side, int amount, boolean execute) {
         return null;
      }

      public boolean canFill(ForgeDirection side, Fluid fluid) {
         return true;
      }

      public boolean canDrain(ForgeDirection side, Fluid fluid) {
         return false;
      }

      public FluidTankInfo[] getTankInfo(ForgeDirection side) {
         return new FluidTankInfo[0];
      }
   }

   public static final class InventoryDropCancellation {
      private final WorldServer world;
      private int cancellations;

      private InventoryDropCancellation(WorldServer world) {
         this.world = world;
      }

      @SubscribeEvent
      public void onEntityJoin(EntityJoinWorldEvent event) {
         if (event.world == this.world && event.entity instanceof EntityItem) {
            EntityItem entity = (EntityItem)event.entity;
            ItemStack stack = entity.getEntityItem();
            if (!(Math.abs(entity.posX - 100079.0) > 8.0)
               && !(Math.abs(entity.posY - 80.0) > 8.0)
               && !(Math.abs(entity.posZ - 100000.0) > 8.0)) {
               if (stack != null
                  && stack.stackSize == 7
                  && stack.getItem() == Item.getItemFromBlock(IEContent.blockMetalDevice2)
                  && stack.getItemDamage() == 5) {
                  this.cancellations++;
                  event.setCanceled(true);
               }
            }
         }
      }
   }

   public static final class RecoveryDropCancellation {
      private final WorldServer world;
      private int cancellations;

      private RecoveryDropCancellation(WorldServer world) {
         this.world = world;
      }

      @SubscribeEvent
      public void onEntityJoin(EntityJoinWorldEvent event) {
         if (event.world == this.world && event.entity instanceof EntityItem) {
            EntityItem entity = (EntityItem)event.entity;
            if (!(Math.abs(entity.posX - 100079.0) > 8.0)
               && !(Math.abs(entity.posY - 80.0) > 8.0)
               && !(Math.abs(entity.posZ - 100000.0) > 8.0)) {
               ItemStack stack = entity.getEntityItem();
               if (stack != null && stack.getItem() == PetroleumItems.DERRICK_RECOVERY) {
                  this.cancellations++;
                  event.setCanceled(true);
               }
            }
         }
      }
   }
}
