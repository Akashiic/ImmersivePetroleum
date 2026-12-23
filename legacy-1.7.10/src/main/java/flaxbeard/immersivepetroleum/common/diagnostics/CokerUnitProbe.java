package flaxbeard.immersivepetroleum.common.diagnostics;

import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import blusunrize.immersiveengineering.api.MultiblockHandler;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityFluidPipe;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMetalBarrel;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.gui.ContainerCokerUnit;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerMaterials;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerStructure;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockCokerUnit;
import flaxbeard.immersivepetroleum.common.tile.TileEntityCokerUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.inventory.Container;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class CokerUnitProbe {
   public static final String PROPERTY = "immersivepetroleum.cokerUnitProbe";
   private static final int X = 101600;
   private static final int Y = 80;
   private static final int Z = 100000;
   private static final ForgeDirection NORTH = ForgeDirection.NORTH;

   private CokerUnitProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.cokerUnitProbe", "").trim();
      if (!mode.isEmpty()) {
         require(server != null, "server missing");
         WorldServer world = server.worldServerForDimension(0);
         require(world != null, "world missing");
         loadFixture(world, 101600, 100000);
         require(MultiblockHandler.getMultiblocks().contains(MultiblockCokerUnit.INSTANCE), "multiblock not registered");
         require(Item.getItemFromBlock(PetroleumBlocks.COKER_UNIT_MULTIBLOCK) == null, "internal block is placeable");
         if ("write".equals(mode)) {
            write(world);
         } else if ("verify-cycle".equals(mode)) {
            cycle(world);
         } else if ("verify-break".equals(mode)) {
            breakAndRestore(world);
         } else {
            if (!"orientation-matrix".equals(mode)) {
               throw new IllegalArgumentException("Coker probe mode " + mode);
            }

            matrix(world);
         }

         world.perWorldStorage.saveAllData();
         ImmersivePetroleum.logger.info("COKER_UNIT_PROBE_PASS mode={} master=101600,80,100000", new Object[]{mode});
         server.initiateShutdown();
      }
   }

   private static void loadFixture(WorldServer w, int mx, int mz) {
      for (int cx = mx - 8 >> 4; cx <= mx + 8 >> 4; cx++) {
         for (int cz = mz - 8 >> 4; cz <= mz + 8 >> 4; cz++) {
            w.getChunkFromChunkCoords(cx, cz);
         }
      }
   }

   private static CokerStructure.WorldPos at(int mx, int mz, ForgeDirection d, boolean mirror, CokerStructure.LocalPos p) {
      return CokerStructure.toWorld(mx, 80, mz, d, mirror, p);
   }

   private static void place(WorldServer w, int mx, int mz, ForgeDirection d, boolean mirror) {
      for (CokerStructure.Entry e : CokerStructure.getEntries()) {
         CokerStructure.WorldPos p = at(mx, mz, d, mirror, e.getPos());
         require(
            IEParts.place(w, p.x, p.y, p.z, CokerMaterials.getBlock(e.getComponent()), CokerMaterials.getWorldMeta(e.getComponent()), 3),
            "template placement " + p
         );
         require(CokerMaterials.matches(w, p, e.getComponent()), "material mapping " + e.getComponent() + " " + p);
      }
   }

   private static TileEntityCokerUnit master(WorldServer w, int mx, int mz) {
      TileEntity t = w.getTileEntity(mx, 80, mz);
      require(t instanceof TileEntityCokerUnit, "master missing");
      return (TileEntityCokerUnit)t;
   }

   private static TileEntityCokerUnit part(WorldServer w, CokerStructure.LocalPos p) {
      CokerStructure.WorldPos at = at(101600, 100000, NORTH, false, p);
      TileEntity t = w.getTileEntity(at.x, at.y, at.z);
      require(t instanceof TileEntityCokerUnit, "port missing");
      return (TileEntityCokerUnit)t;
   }

   private static void form(WorldServer w, int mx, int mz, ForgeDirection d, boolean mirror) {
      CokerStructure.WorldPos t = at(mx, mz, d, mirror, CokerStructure.TRIGGER);
      require(MultiblockCokerUnit.INSTANCE.isBlockTrigger(w.getBlock(t.x, t.y, t.z), w.getBlockMetadata(t.x, t.y, t.z)), "trigger wrong");
      require(MultiblockCokerUnit.INSTANCE.createStructure(w, t.x, t.y, t.z, d.ordinal(), null), "formation rejected");
      verifyFormed(w, mx, mz, d, mirror);
   }

   private static void verifyFormed(WorldServer w, int mx, int mz, ForgeDirection d, boolean mirror) {
      for (CokerStructure.Entry e : CokerStructure.getEntries()) {
         CokerStructure.WorldPos p = at(mx, mz, d, mirror, e.getPos());
         TileEntity t = w.getTileEntity(p.x, p.y, p.z);
         require(t instanceof TileEntityCokerUnit, "formed tile missing " + p);
         TileEntityCokerUnit c = (TileEntityCokerUnit)t;
         require(
            c.isFormed() && c.getEntry() == e && c.getFacing() == d && c.isMirrored() == mirror && c.master() == master(w, mx, mz), "ownership mismatch " + p
         );
      }
   }

   private static void write(WorldServer w) {
      place(w, 101600, 100000, NORTH, false);
      CokerStructure.WorldPos pipe = at(101600, 100000, NORTH, false, CokerStructure.MASTER);
      TileEntityFluidPipe original = (TileEntityFluidPipe)w.getTileEntity(pipe.x, pipe.y, pipe.z);
      MachineProbeFixtures.changePipe(original, 5864335);
      original.scaffoldCovering = new ItemStack(
         CokerMaterials.getBlock(CokerStructure.Component.STEEL_SCAFFOLDING), 1, CokerMaterials.getWorldMeta(CokerStructure.Component.STEEL_SCAFFOLDING)
      );
      List<NBTTagCompound> before = snapshots(w, 101600, 100000, NORTH, false);
      int items = countAll(w, 101600, 100000);
      CokerStructure.WorldPos trigger = at(101600, 100000, NORTH, false, CokerStructure.TRIGGER);
      require(!MultiblockCokerUnit.INSTANCE.createStructure(w, trigger.x, trigger.y, trigger.z, NORTH.ordinal(), null), "covered pipe accepted");
      require(before.equals(snapshots(w, 101600, 100000, NORTH, false)) && items == countAll(w, 101600, 100000), "covered rejection mutated template/drops");
      original.scaffoldCovering = null;
      original.markDirty();
      ImmersivePetroleum.logger.info("COKER_COVERED_PIPE_REJECT_PASS unchanged=true extraDrops=0");
      form(w, 101600, 100000, NORTH, false);
      TileEntityCokerUnit m = master(w, 101600, 100000);
      require(m.getOriginalTileNbtCopy() != null && m.getOriginalTileNbtCopy().getIntArray("sideConfig")[0] == 0, "pipe original NBT missing");
      verifyGui(w, m);
      TileEntityCokerUnit input = part(w, CokerStructure.FLUID_IN);
      TileEntityCokerUnit energy = part(w, CokerStructure.ENERGY_IN);
      CokerContainerServerProbe.verify(w, m, input, energy);
      require(input.fill(ForgeDirection.NORTH, new FluidStack(FluidRegistry.WATER, 1), true) == 0, "wrong input face");
      require(input.fill(ForgeDirection.SOUTH, new FluidStack(FluidRegistry.WATER, 16000), true) == 16000, "water admission");
      require(energy.receiveEnergy(ForgeDirection.UP, 1000, false) == 0, "wrong RF face");
      int supplied = 0;

      for (int tick = 0; tick < 140; tick++) {
         if (m.getStackInSlot(0) == null && supplied < 256) {
            m.setInventorySlotContents(0, new ItemStack(PetroleumItems.BITUMEN, 64));
            supplied += 64;
         }

         energy.receiveEnergy(ForgeDirection.SOUTH, 24000, false);
         m.updateEntity();
         require(!m.isTransactionQuarantined(), m.getQuarantineReason());
      }

      require(supplied == 256 && m.getStackInSlot(0) == null, "all input not admitted");

      for (int i = 0; i < 2; i++) {
         require(m.getGuiValue(3 + i * 5) == 1, "chamber not processing");
         require(m.getGuiValue(4 + i * 5) + m.getGuiValue(5 + i * 5) == 64, "chamber budget");
      }

      require(m.getInputFluidAmount() == 16000, "water consumed before flooding");
      ImmersivePetroleum.logger.info("COKER_DUAL_CHAMBER_WRITE_PASS inputItems=256 chamberA=64 chamberB=64 water=16000");
   }

   private static void verifyGui(WorldServer w, TileEntityCokerUnit m) {
      FakePlayer player = FakePlayerFactory.get(w, new GameProfile(UUID.fromString("fa4a6003-20e3-4c9c-b1b4-11350405991e"), "[IPCokerProbe]"));
      player.setPosition(101600.5, 80.5, 100000.5);
      ContainerCokerUnit c = new ContainerCokerUnit(player.inventory, m);
      Container old = player.openContainer;
      player.openContainer = c;

      try {
         require(c.canInteractWith(player), "GUI range denied");
         player.inventory.setInventorySlotContents(0, new ItemStack(PetroleumItems.BITUMEN, 7));
         require(c.transferStackInSlot(player, 32) != null && m.getStackInSlot(0).stackSize == 7, "GUI shift input");
         require(c.transferStackInSlot(player, 0) != null && m.getStackInSlot(0) == null, "GUI shift output");
         player.setPosition(101640.0, 80.0, 100000.0);
         require(!c.canInteractWith(player) && c.transferStackInSlot(player, 32) == null, "GUI range bypass");
      } finally {
         c.onContainerClosed(player);
         player.openContainer = old;
         player.inventory.setInventorySlotContents(0, null);
      }

      ImmersivePetroleum.logger.info("COKER_GUI_SERVER_PASS slots=5 range=true shift=true");
   }

   private static void cycle(WorldServer w) {
      verifyFormed(w, 101600, 100000, NORTH, false);
      TileEntityCokerUnit m = master(w, 101600, 100000);
      require(m.getInputFluidAmount() == 16000, "persisted water");
      require(m.getGuiValue(3) == 1 && m.getGuiValue(8) == 1, "persisted phase");
      CokerUnitProbe.CancelOnePetcoke rejection = new CokerUnitProbe.CancelOnePetcoke(w, m);
      MinecraftForge.EVENT_BUS.register(rejection);

      try {
         for (int tick = 0; tick < 10000 && (m.getGuiValue(3) != 0 || m.getGuiValue(8) != 0); tick++) {
            part(w, CokerStructure.ENERGY_IN_SECONDARY).receiveEnergy(ForgeDirection.SOUTH, 24000, false);
            m.updateEntity();
            require(!m.isTransactionQuarantined(), m.getQuarantineReason());
         }
      } finally {
         MinecraftForge.EVENT_BUS.unregister(rejection);
      }

      require(m.getGuiValue(3) == 0 && m.getGuiValue(8) == 0, "cycle did not complete");
      require(rejection.cancelled == 1, "cancelled output not exercised");
      require(m.getInputFluidAmount() == 0 && m.getOutputFluidAmount() == 3456, "fluid conservation");
      require(count(w, 101600, 100000, PetroleumItems.PETCOKE) == 256, "petcoke output conservation");
      TileEntityCokerUnit out = part(w, CokerStructure.FLUID_OUT);
      FluidStack simulated = out.drain(ForgeDirection.SOUTH, 100, false);
      require(
         simulated != null && simulated.amount == 100 && "diesel_sulfur".equals(simulated.getFluid().getName()) && m.getOutputFluidAmount() == 3456,
         "drain simulation mutated"
      );
      require(out.drain(ForgeDirection.NORTH, 1, true) == null, "wrong output face accepted");
      CokerStructure.WorldPos port = at(101600, 100000, NORTH, false, CokerStructure.FLUID_OUT);
      int px = port.x;
      int pz = port.z + 1;
      require(w.setBlock(px, 80, pz, IEContent.blockFluidPipe, 0, 3), "output pipe placement");
      require(w.setBlock(px, 79, pz, IEContent.blockMetalBarrel, 0, 3), "barrel placement");
      TileEntityMetalBarrel barrel = (TileEntityMetalBarrel)w.getTileEntity(px, 79, pz);
      m.updateEntity();
      require(barrel.tank.getFluidAmount() == 50 && m.getOutputFluidAmount() == 3406, "IE output transaction conservation");
      require(w.setBlockToAir(px, 80, pz), "output disconnection");
      ImmersivePetroleum.logger.info("COKER_FLUID_OUTPUT_PASS offered=250 pipeAccepted=50 barrel=50 retained=3406");
      traceItemChunks(w, "cycle-before-clock");
      prepareEntitySaveClock(w);
      traceItemChunks(w, "cycle-save-ready");
      ImmersivePetroleum.logger.info("COKER_DUAL_CYCLE_PASS input=256 petcoke=256 water=16000 residue=3456 cancelledDrop=1 restart=true");
   }

   private static void breakAndRestore(WorldServer w) {
      verifyFormed(w, 101600, 100000, NORTH, false);
      TileEntityCokerUnit m = master(w, 101600, 100000);
      require(m.getGuiValue(3) == 0 && m.getGuiValue(8) == 0 && m.getOutputFluidAmount() == 3406, "completed restart mismatch");
      traceItemChunks(w, "restart");
      require(count(w, 101600, 100000, PetroleumItems.PETCOKE) == 256, "item persistence mismatch");
      m.setInventorySlotContents(0, new ItemStack(PetroleumItems.BITUMEN, 7));
      CokerStructure.WorldPos trigger = at(101600, 100000, NORTH, false, CokerStructure.TRIGGER);
      CokerUnitProbe.CancelItem cancel = new CokerUnitProbe.CancelItem(w, PetroleumItems.BITUMEN);
      MinecraftForge.EVENT_BUS.register(cancel);

      try {
         require(
            !PetroleumBlocks.COKER_UNIT_MULTIBLOCK.removedByPlayer(w, null, trigger.x, trigger.y, trigger.z, false), "cancelled inventory spawn allowed break"
         );
         require(count(w, 101600, 100000, PetroleumItems.BITUMEN) == 0, "rejected drop appeared");
         verifyFormed(w, 101600, 100000, NORTH, false);
      } finally {
         MinecraftForge.EVENT_BUS.unregister(cancel);
      }

      require(PetroleumBlocks.COKER_UNIT_MULTIBLOCK.removedByPlayer(w, null, trigger.x, trigger.y, trigger.z, false), "inventory drop retry failed");
      require(count(w, 101600, 100000, PetroleumItems.BITUMEN) == 7, "inventory drop not conserved");
      require(count(w, 101600, 100000, PetroleumItems.COKER_RECOVERY) == 1, "recovery snapshot missing/duplicated");

      for (CokerStructure.Entry e : CokerStructure.getEntries()) {
         CokerStructure.WorldPos p = at(101600, 100000, NORTH, false, e.getPos());
         if (!p.equals(trigger)) {
            require(CokerMaterials.matches(w, p, e.getComponent()), "original not restored " + p);
         }
      }

      TileEntityFluidPipe pipe = (TileEntityFluidPipe)w.getTileEntity(101600, 80, 100000);
      require(MachineProbeFixtures.pipeData(pipe).getIntArray("sideConfig")[0] == 0 && MachineProbeFixtures.pipeData(pipe).getInteger("colour") == 5864335, "pipe state not restored");
      IEParts.place(w, trigger.x,
         trigger.y,
         trigger.z,
         CokerMaterials.getBlock(CokerStructure.Component.CONCRETE),
         CokerMaterials.getWorldMeta(CokerStructure.Component.CONCRETE),
         3
      );
      form(w, 101600, 100000, NORTH, false);
      require(master(w, 101600, 100000).getOutputFluidAmount() == 0, "reform duplicated previous residue");
      ImmersivePetroleum.logger.info("COKER_BREAK_REFORM_PASS inventory=7 capsule=1 originalPipeNbt=true cancelledSpawn=true");
   }

   private static void matrix(WorldServer w) {
      int ordinal = 0;

      for (ForgeDirection d : new ForgeDirection[]{ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.WEST}) {
         for (boolean mirror : new boolean[]{false, true}) {
            int mx = 101664 + ordinal++ % 4 * 32;
            int mz = 100064 + ordinal / 4 * 32;
            loadFixture(w, mx, mz);
            place(w, mx, mz, d, mirror);
            form(w, mx, mz, d, mirror);
            verifyStructuralBreaks(w, mx, mz, d, mirror);
         }
      }

      TileEntityCokerUnit m = master(w, 101600, 100000);
      NBTTagCompound raw = new NBTTagCompound();
      m.writeToNBT(raw);
      raw.setInteger("cokerSchema", 999);
      raw.setString("opaqueFuture", "preserve");
      m.readFromNBT(raw);
      NBTTagCompound resaved = new NBTTagCompound();
      m.writeToNBT(resaved);
      require(raw.equals(resaved), "future payload lost");
      CokerStructure.WorldPos trigger = at(101600, 100000, NORTH, false, CokerStructure.TRIGGER);
      CokerUnitProbe.CancelItem cancel = new CokerUnitProbe.CancelItem(w, PetroleumItems.COKER_RECOVERY);
      MinecraftForge.EVENT_BUS.register(cancel);

      try {
         require(
            !PetroleumBlocks.COKER_UNIT_MULTIBLOCK.removedByPlayer(w, null, trigger.x, trigger.y, trigger.z, false), "cancelled recovery allowed dummy break"
         );
         verifyFormed(w, 101600, 100000, NORTH, false);
      } finally {
         MinecraftForge.EVENT_BUS.unregister(cancel);
      }

      int var20 = count(w, 101600, 100000, PetroleumItems.COKER_RECOVERY);
      m.disassemble();
      require(count(w, 101600, 100000, PetroleumItems.COKER_RECOVERY) == var20 + 1, "future recovery capsule count");
      m.disassemble();
      require(count(w, 101600, 100000, PetroleumItems.COKER_RECOVERY) == var20 + 1, "repeat capsule duplication");
      boolean found = false;

      for (Object o : w.getEntitiesWithinAABB(EntityItem.class, bounds(101600, 100000))) {
         ItemStack s = ((EntityItem)o).getEntityItem();
         if (s.getItem() == PetroleumItems.COKER_RECOVERY
            && s.hasTagCompound()
            && raw.equals(s.getTagCompound().getCompoundTag("immersivepetroleumCokerRecovery"))) {
            found = true;
         }
      }

      require(found, "future raw capsule changed");
      ImmersivePetroleum.logger
         .info("COKER_STRUCTURAL_BREAK_PASS orientations=8 playerMaster=8 playerDummy=8 externalMaster=8 cancel=true uncertainReload=true exactDrop=true");
      ImmersivePetroleum.logger.info("COKER_ORIENTATION_RECOVERY_PASS orientations=8 parts=612 futureRaw=true cancellation=true");
   }

   private static void verifyStructuralBreaks(final WorldServer w, final int mx, final int mz, final ForgeDirection d, final boolean mirror) {
      for (int stage = 0; stage < 3; stage++) {
         CokerStructure.LocalPos local = stage == 0 ? CokerStructure.TRIGGER : CokerStructure.MASTER;
         final CokerStructure.WorldPos broken = at(mx, mz, d, mirror, local);
         TileEntityCokerUnit target = (TileEntityCokerUnit)w.getTileEntity(broken.x, broken.y, broken.z);
         CokerStructure.Entry entry = target.getEntry();
         NBTTagCompound original = target.getOriginalTileNbtCopy();
         Runnable intact = new Runnable() {
            @Override
            public void run() {
               CokerUnitProbe.verifyFormed(w, mx, mz, d, mirror);
            }
         };
         Runnable restored = new Runnable() {
            @Override
            public void run() {
               for (CokerStructure.Entry e : CokerStructure.getEntries()) {
                  CokerStructure.WorldPos p = CokerUnitProbe.at(mx, mz, d, mirror, e.getPos());
                  CokerUnitProbe.require(
                     p.equals(broken) ? w.isAirBlock(p.x, p.y, p.z) : CokerMaterials.matches(w, p, e.getComponent()), "matrix restoration " + p
                  );
               }
            }
         };
         if (stage < 2) {
            StructuralBreakProbe.verify(w, PetroleumBlocks.COKER_UNIT_MULTIBLOCK, target, intact, restored);
         } else {
            StructuralBreakProbe.verifyExternal(w, target, restored);
         }

         require(
            IEParts.place(w, broken.x, broken.y, broken.z, CokerMaterials.getBlock(entry.getComponent()), CokerMaterials.getWorldMeta(entry.getComponent()), 3),
            "replace broken fixture material"
         );
         if (original != null) {
            TileEntity raw = w.getTileEntity(broken.x, broken.y, broken.z);
            require(raw != null, "restored pipe missing");
            raw.readFromNBT(original);
            raw.markDirty();
         }

         if (stage < 2) {
            form(w, mx, mz, d, mirror);
         }
      }

      for (CokerStructure.Entry e : CokerStructure.getEntries()) {
         CokerStructure.WorldPos p = at(mx, mz, d, mirror, e.getPos());
         require(CokerMaterials.matches(w, p, e.getComponent()), "matrix restoration");
      }
   }

   private static List<NBTTagCompound> snapshots(WorldServer w, int mx, int mz, ForgeDirection d, boolean mirror) {
      List<NBTTagCompound> result = new ArrayList<>();

      for (CokerStructure.Entry e : CokerStructure.getEntries()) {
         CokerStructure.WorldPos p = at(mx, mz, d, mirror, e.getPos());
         NBTTagCompound n = new NBTTagCompound();
         n.setInteger("block", Item.getIdFromItem(Item.getItemFromBlock(w.getBlock(p.x, p.y, p.z))));
         n.setInteger("meta", w.getBlockMetadata(p.x, p.y, p.z));
         TileEntity t = w.getTileEntity(p.x, p.y, p.z);
         if (t != null) {
            NBTTagCompound original = new NBTTagCompound();
            t.writeToNBT(original);
            n.setTag("tile", original);
         }

         result.add(n);
      }

      return result;
   }

   private static void prepareEntitySaveClock(WorldServer world) {
      long before = world.getTotalWorldTime();
      require(before < Long.MAX_VALUE, "fixture clock overflow");
      world.getWorldInfo().incrementTotalWorldTime(before + 1L);

      for (CokerStructure.LocalPos output : new CokerStructure.LocalPos[]{CokerStructure.ITEM_OUT_A, CokerStructure.ITEM_OUT_B}) {
         CokerStructure.WorldPos pos = at(101600, 100000, NORTH, false, output);
         require(world.getChunkFromBlockCoords(pos.x, pos.z).needsSaving(true), "native output chunk not eligible for save");
      }

      require(count(world, 101600, 100000, PetroleumItems.PETCOKE) == 256, "clock preparation changed output");
      ImmersivePetroleum.logger.info("COKER_ENTITY_SAVE_CLOCK_PASS before={} after={} items=256", new Object[]{before, world.getTotalWorldTime()});
   }

   private static void traceItemChunks(WorldServer world, String stage) {
      for (CokerStructure.LocalPos output : new CokerStructure.LocalPos[]{CokerStructure.ITEM_OUT_A, CokerStructure.ITEM_OUT_B}) {
         CokerStructure.WorldPos pos = at(101600, 100000, NORTH, false, output);
         Chunk chunk = world.getChunkFromBlockCoords(pos.x, pos.z);
         AxisAlignedBB area = AxisAlignedBB.getBoundingBox(
            chunk.xPosition * 16, 0.0, chunk.zPosition * 16, chunk.xPosition * 16 + 16, 256.0, chunk.zPosition * 16 + 16
         );
         int entities = 0;
         int items = 0;

         for (Object raw : world.getEntitiesWithinAABB(EntityItem.class, area)) {
            ItemStack stack = ((EntityItem)raw).getEntityItem();
            if (stack != null && stack.getItem() == PetroleumItems.PETCOKE) {
               entities++;
               items += stack.stackSize;
            }
         }

         ImmersivePetroleum.logger
            .info(
               "COKER_ITEM_CHUNK stage={} chunk={},{} items={} entities={} modified={} hasEntities={} needsSave={} time={} lastSave={}",
               new Object[]{
                  stage,
                  chunk.xPosition,
                  chunk.zPosition,
                  items,
                  entities,
                  chunk.isModified,
                  chunk.hasEntities,
                  chunk.needsSaving(true),
                  world.getTotalWorldTime(),
                  chunk.lastSaveTime
               }
            );
      }
   }

   private static AxisAlignedBB bounds(int mx, int mz) {
      return AxisAlignedBB.getBoundingBox(mx - 10, 76.0, mz - 10, mx + 11, 104.0, mz + 11);
   }

   private static int countAll(WorldServer w, int mx, int mz) {
      return w.getEntitiesWithinAABB(EntityItem.class, bounds(mx, mz)).size();
   }

   private static int count(WorldServer w, int mx, int mz, Item item) {
      int count = 0;

      for (Object raw : w.getEntitiesWithinAABB(EntityItem.class, bounds(mx, mz))) {
         ItemStack s = ((EntityItem)raw).getEntityItem();
         if (s != null && s.getItem() == item) {
            count += s.stackSize;
         }
      }

      return count;
   }

   private static void require(boolean check, String message) {
      if (!check) {
         throw new IllegalStateException("Coker Unit probe: " + message);
      }
   }

   public static final class CancelItem {
      final WorldServer world;
      final Item item;

      CancelItem(WorldServer w, Item i) {
         this.world = w;
         this.item = i;
      }

      @SubscribeEvent
      public void join(EntityJoinWorldEvent e) {
         if (e.world == this.world && e.entity instanceof EntityItem && ((EntityItem)e.entity).getEntityItem().getItem() == this.item) {
            e.setCanceled(true);
         }
      }
   }

   public static final class CancelOnePetcoke {
      final WorldServer world;
      final TileEntityCokerUnit master;
      int cancelled;

      CancelOnePetcoke(WorldServer world, TileEntityCokerUnit master) {
         this.world = world;
         this.master = master;
      }

      @SubscribeEvent
      public void join(EntityJoinWorldEvent event) {
         if (this.cancelled == 0 && event.world == this.world && event.entity instanceof EntityItem) {
            ItemStack s = ((EntityItem)event.entity).getEntityItem();
            if (s.getItem() == PetroleumItems.PETCOKE) {
               this.cancelled++;
               event.setCanceled(true);
               this.master.setInventorySlotContents(0, new ItemStack(PetroleumItems.BITUMEN, 64));
               CokerUnitProbe.require(this.master.getStackInSlot(0) == null, "publication reentry exposed inventory");
               this.master.updateEntity();
            }
         }
      }
   }
}
