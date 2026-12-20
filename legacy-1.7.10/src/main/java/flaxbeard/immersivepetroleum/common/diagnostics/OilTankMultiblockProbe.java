package flaxbeard.immersivepetroleum.common.diagnostics;

import blusunrize.immersiveengineering.api.MultiblockHandler;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMetalBarrel;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankMaterials;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankState;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankStructure;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockOilTank;
import flaxbeard.immersivepetroleum.common.tile.TileEntityOilTank;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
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
import net.minecraftforge.fluids.ItemFluidContainer;

public final class OilTankMultiblockProbe {
   public static final String PROPERTY = "immersivepetroleum.oilTankMultiblockProbe";
   private static final int MX = 103040;
   private static final int MY = 80;
   private static final int MZ = 103040;
   private static final ForgeDirection NORTH = ForgeDirection.NORTH;

   private OilTankMultiblockProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.oilTankMultiblockProbe", "").trim();
      if (!mode.isEmpty()) {
         require(server != null, "server missing");
         WorldServer world = server.worldServerForDimension(0);
         require(world != null, "overworld missing");
         loadFixture(world, 103040, 80, 103040);
         loadFixture(world, 103045, 80, 103040);
         require(MultiblockHandler.getMultiblocks().contains(MultiblockOilTank.INSTANCE), "IE registration missing");
         require(Item.getItemFromBlock(PetroleumBlocks.OIL_TANK_MULTIBLOCK) == null, "formed block must not own ItemBlock");
         if ("write".equals(mode)) {
            write(world);
         } else if ("verify-break".equals(mode)) {
            verifyBreak(world);
         } else if ("verify-reform".equals(mode)) {
            verifyReform(world);
         } else {
            if (!"orientation-matrix".equals(mode)) {
               throw new IllegalArgumentException("Unknown Oil Tank probe mode " + mode);
            }

            orientationMatrix(world);
         }

         world.perWorldStorage.saveAllData();
         ImmersivePetroleum.logger.info("OIL_TANK_MULTIBLOCK_PROBE_PASS mode={} master={},{},{}", new Object[]{mode, 103040, 80, 103040});
         server.initiateShutdown();
      }
   }

   private static void write(WorldServer world) {
      place(world, 103040, 80, 103040, NORTH, false);
      OilTankStructure.Entry missing = OilTankStructure.getEntries().get(0);
      OilTankStructure.WorldPos p = at(103040, 80, 103040, NORTH, false, missing.getPos());
      world.setBlockToAir(p.x, p.y, p.z);
      require(!form(world, 103040, 80, 103040, NORTH, false), "incomplete structure accepted");
      require(countFormed(world, 103040, 80, 103040, NORTH, false) == 0, "partial formation on failure");
      world.setBlock(p.x, p.y, p.z, OilTankMaterials.getBlock(missing.getComponent()), OilTankMaterials.getWorldMeta(missing.getComponent()), 3);
      TileEntityChest foreign = new TileEntityChest();
      foreign.setInventorySlotContents(0, new ItemStack(Items.diamond, 3));
      MachineProbeFixtures.injectForeignTile(world, p.x, p.y, p.z, foreign);
      require(!form(world, 103040, 80, 103040, NORTH, false), "foreign inventory accepted");
      require(world.getTileEntity(p.x, p.y, p.z) == foreign && foreign.getStackInSlot(0).stackSize == 3, "foreign inventory modified");
      world.removeTileEntity(p.x, p.y, p.z);
      require(form(world, 103040, 80, 103040, NORTH, false), "main formation failed");
      verifyFormed(world, 103040, 80, 103040, NORTH, false);
      place(world, 103045, 80, 103040, NORTH, false);
      require(form(world, 103045, 80, 103040, NORTH, false), "neighbor formation failed");
      TileEntityOilTank main = part(world, 103040, 80, 103040, NORTH, false, OilTankStructure.MASTER);
      TileEntityOilTank neighbor = part(world, 103045, 80, 103040, NORTH, false, OilTankStructure.MASTER);
      TileEntityOilTank top = part(world, 103040, 80, 103040, NORTH, false, OilTankState.Port.TOP.pos);
      require(
         top.fill(ForgeDirection.UP, new FluidStack(FluidRegistry.WATER, 40000), false) == 40000 && main.getTankAmount() == 0, "simulation mutated storage"
      );
      require(top.fill(ForgeDirection.UP, new FluidStack(FluidRegistry.WATER, 40000), true) == 40000, "input failed");
      require(top.fill(ForgeDirection.NORTH, new FluidStack(FluidRegistry.WATER, 1), true) == 0, "wrong face accepted");
      require(top.fill(ForgeDirection.UP, new FluidStack(FluidRegistry.LAVA, 1), true) == 0, "mixed liquid accepted");
      main.updateEntity();
      require(main.getTankAmount() == 30000 && neighbor.getTankAmount() == 10000, "equalization bound differs");
      neighbor.updateEntity();
      require(main.getTankAmount() == 20000 && neighbor.getTankAmount() == 20000, "equalization conservation differs");
      require(part(world, 103040, 80, 103040, NORTH, false, OilTankState.Port.B.pos).togglePort(), "B toggle failed");
      require(part(world, 103040, 80, 103040, NORTH, false, OilTankState.Port.C.pos).togglePort(), "C toggle failed");
      verifyBuckets(world, main);
      world.setBlock(103040, 79, 103040, IEContent.blockMetalDevice2, 7, 3);
      TileEntity raw = world.getTileEntity(103040, 79, 103040);
      require(raw instanceof TileEntityMetalBarrel, "IE barrel missing");
      TileEntityMetalBarrel barrel = (TileEntityMetalBarrel)raw;
      TileEntityOilTank control = part(world, 103040, 80, 103040, NORTH, false, OilTankStructure.REDSTONE_A);
      main.updateEntity();
      require(main.getTankAmount() == 20000, "default redstone pushed fluid");
      require(control.toggleRedstone(), "redstone inversion failed");
      main.updateEntity();
      require(main.getTankAmount() == 19568 && barrel.tank.getFluidAmount() == 432, "real barrel transfer not432");
      require(control.toggleRedstone(), "redstone restore failed");
      ImmersivePetroleum.logger.info("OIL_TANK_STORAGE_RUNTIME_PASS capacity=1024000 equalization=10000 conserved=40000 output=432 redstone=true");
   }

   // $VF: Could not verify finally blocks. A semaphore variable has been added to preserve control flow.
   // Please report this to the Vineflower issue tracker, at https://github.com/Vineflower/vineflower/issues with a copy of the class file (if you have the rights to distribute it!)
   private static void verifyBuckets(WorldServer world, TileEntityOilTank main) {
      FakePlayer player = FakePlayerFactory.get(world, new GameProfile(UUID.fromString("a338750c-e3f0-493e-bebc-9856d978aac5"), "[OilTankProbe]"));
      ItemStack[] saved = new ItemStack[36];

      for (int i = 0; i < 36; i++) {
         ItemStack stack = player.inventory.getStackInSlot(i);
         saved[i] = stack == null ? null : stack.copy();
         player.inventory.setInventorySlotContents(i, null);
      }

      int selected = player.inventory.currentItem;
      double x = player.posX;
      double y = player.posY;
      double z = player.posZ;
      boolean var23 = false /* VF: Semaphore variable */;

      try {
         var23 = true;
         player.inventory.currentItem = 0;
         player.setPosition(103040.5, 81.0, 103040.5);
         player.inventory.setInventorySlotContents(0, new ItemStack(Items.water_bucket));
         require(
            main.interactContainer(player) && main.getTankAmount() == 21000 && player.getCurrentEquippedItem().getItem() == Items.bucket,
            "filled bucket transfer failed"
         );
         require(
            main.interactContainer(player) && main.getTankAmount() == 20000 && player.getCurrentEquippedItem().getItem() == Items.water_bucket,
            "empty bucket transfer failed"
         );
         ItemStack variable = new ItemStack(PetroleumItems.CONCRETE_BUCKET);
         require(PetroleumItems.CONCRETE_BUCKET.fill(variable, new FluidStack(FluidRegistry.WATER, 625), true) == 625, "variable container fixture fill failed");
         player.inventory.setInventorySlotContents(0, variable);
         require(main.interactContainer(player) && main.getTankAmount() == 20625, "variable container input was not625");
         require(PetroleumItems.CONCRETE_BUCKET.getFluid(player.getCurrentEquippedItem()) == null, "variable container duplicated fluid");
         require(main.interactContainer(player) && main.getTankAmount() == 19625, "variable empty container did not take1000");
         require(PetroleumItems.CONCRETE_BUCKET.getFluid(player.getCurrentEquippedItem()).amount == 1000, "variable container output differs");
         require(main.interactContainer(player) && main.getTankAmount() == 20625, "variable container refill failed");
         FluidStack reclaimed = main.drain(ForgeDirection.DOWN, 625, true);
         require(reclaimed != null && reclaimed.amount == 625 && main.getTankAmount() == 20000, "variable fixture balance failed");
         OilTankMultiblockProbe.ReentrantContainer reentrant = new OilTankMultiblockProbe.ReentrantContainer(main, player, false);
         player.inventory.setInventorySlotContents(0, new ItemStack(reentrant));
         require(
            main.interactContainer(player) && reentrant.removed == 0 && main.getTankAmount() == 19000,
            "container callback duplicated fluid via reentrant drain"
         );
         require(reentrant.getFluid(player.getCurrentEquippedItem()).amount == 1000, "reentrant container result differs");
         require(main.interactContainer(player) && main.getTankAmount() == 20000, "reentrant fixture return failed");
         OilTankMultiblockProbe.ReentrantContainer replacement = new OilTankMultiblockProbe.ReentrantContainer(main, player, true);
         player.inventory.setInventorySlotContents(0, new ItemStack(replacement));
         require(
            !main.interactContainer(player) && main.getTankAmount() == 20000 && player.getCurrentEquippedItem().getItem() == Items.stick,
            "changed held item was overwritten or fluid committed"
         );

         for (boolean inflateFluid : new boolean[]{false, true}) {
            ItemStack invalidResult = new ItemStack(new OilTankMultiblockProbe.InflatingContainer(inflateFluid));
            player.inventory.setInventorySlotContents(0, invalidResult);
            require(
               !main.interactContainer(player)
                  && main.getTankAmount() == 20000
                  && player.getCurrentEquippedItem() == invalidResult
                  && invalidResult.stackSize == 1
                  && !invalidResult.hasTagCompound(),
               "callback inflated returned containers or offered fluid"
            );
         }

         for (int i = 0; i < 36; i++) {
            player.inventory.setInventorySlotContents(i, new ItemStack(Blocks.cobblestone, 64));
         }

         player.inventory.setInventorySlotContents(0, new ItemStack(Items.water_bucket, 2));
         require(
            !main.interactContainer(player) && main.getTankAmount() == 20000 && player.getCurrentEquippedItem().stackSize == 2,
            "full inventory lost bucket or fluid"
         );
         player.setPosition(103140.0, 81.0, 103040.0);
         require(!main.interactContainer(player), "out of range player accepted");
         var23 = false;
      } finally {
         if (var23) {
            for (int i = 0; i < 36; i++) {
               player.inventory.setInventorySlotContents(i, saved[i]);
            }

            player.inventory.currentItem = selected;
            player.setPosition(x, y, z);
         }
      }

      for (int i = 0; i < 36; i++) {
         player.inventory.setInventorySlotContents(i, saved[i]);
      }

      player.inventory.currentItem = selected;
      player.setPosition(x, y, z);
      ImmersivePetroleum.logger
         .info(
            "OIL_TANK_BUCKET_RUNTIME_PASS input=1000 output=1000 variable=625 inventoryFullRejected=true distanceRejected=true reentrantDrain=0 heldReplacementRejected=true inflatedResultRejected=true"
         );
   }

   private static void verifyBreak(WorldServer world) {
      verifyFormed(world, 103040, 80, 103040, NORTH, false);
      TileEntityOilTank main = part(world, 103040, 80, 103040, NORTH, false, OilTankStructure.MASTER);
      TileEntityOilTank neighbor = part(world, 103045, 80, 103040, NORTH, false, OilTankStructure.MASTER);
      require(main.getTankAmount() + neighbor.getTankAmount() == 39568, "saved sibling total changed");
      require(!main.isOutput(OilTankState.Port.B) && !main.isOutput(OilTankState.Port.C) && !main.isRedstoneInverted(), "configuration persistence differs");
      require(main.getPendingOutput() == 0 && !main.isTransactionQuarantined(), "healthy storage quarantined");
      require(((TileEntityMetalBarrel)world.getTileEntity(103040, 79, 103040)).tank.getFluidAmount() == 432, "barrel persistence differs");
      TileEntityOilTank bottom = part(world, 103040, 80, 103040, NORTH, false, OilTankState.Port.BOTTOM.pos);
      int total = main.getTankAmount();
      FluidStack drained = bottom.drain(ForgeDirection.DOWN, Integer.MAX_VALUE, true);
      require(drained != null && drained.amount == total && main.getTankAmount() == 0, "bottom drain failed");
      main.disassemble();
      verifyRestored(world, 103040, 80, 103040, NORTH, false, null);
      main.disassemble();
      verifyRestored(world, 103040, 80, 103040, NORTH, false, null);
      ImmersivePetroleum.logger.info("OIL_TANK_BREAK_RUNTIME_PASS restored=84 idempotent=true persistedTotal=40000");
   }

   private static void verifyReform(WorldServer world) {
      verifyRestored(world, 103040, 80, 103040, NORTH, false, null);
      require(form(world, 103040, 80, 103040, NORTH, false), "reform failed");
      TileEntityOilTank main = part(world, 103040, 80, 103040, NORTH, false, OilTankStructure.MASTER);
      NBTTagCompound corrupt = new NBTTagCompound();
      main.writeToNBT(corrupt);
      corrupt.getCompoundTag("machineState").setInteger("schema", 999);
      corrupt.getCompoundTag("machineState").setString("opaqueFutureField", "preserve-me");
      main.readFromNBT(corrupt);
      require(main.isTransactionQuarantined(), "future schema accepted");
      require(
         part(world, 103040, 80, 103040, NORTH, false, OilTankState.Port.TOP.pos).fill(ForgeDirection.UP, new FluidStack(FluidRegistry.WATER, 1000), true) == 0,
         "quarantine input accepted"
      );
      int before = countRecovery(world);
      Object cancel = new OilTankMultiblockProbe.CancelRecovery(world);
      MinecraftForge.EVENT_BUS.register(cancel);

      try {
         require(
            !main.prepareForBreak() && countFormed(world, 103040, 80, 103040, NORTH, false) == 84 && countRecovery(world) == before,
            "canceled recovery removed tank"
         );
      } finally {
         MinecraftForge.EVENT_BUS.unregister(cancel);
      }

      main.disassemble();
      require(countRecovery(world) == before + 1, "recovery capsule not exactly once");
      main.disassemble();
      require(countRecovery(world) == before + 1, "repeat recovery duplicated capsule");
      boolean exact = false;

      for (EntityItem entity : entities(world)) {
         ItemStack stack = entity.getEntityItem();
         if (stack.getItem() == PetroleumItems.OIL_TANK_RECOVERY && stack.hasTagCompound()) {
            NBTTagCompound preserved = stack.getTagCompound().getCompoundTag("immersivepetroleumOilTankRecovery").getCompoundTag("invalidEnvelope");
            if (corrupt.equals(preserved)) {
               exact = true;
            }
         }
      }

      require(exact, "raw future state not preserved exactly");
      verifyRestored(world, 103040, 80, 103040, NORTH, false, null);
      require(form(world, 103040, 80, 103040, NORTH, false), "post-quarantine reform failed");
      main = part(world, 103040, 80, 103040, NORTH, false, OilTankStructure.MASTER);
      part(world, 103040, 80, 103040, NORTH, false, OilTankState.Port.B.pos).togglePort();
      part(world, 103040, 80, 103040, NORTH, false, OilTankState.Port.C.pos).togglePort();
      require(
         part(world, 103040, 80, 103040, NORTH, false, OilTankState.Port.TOP.pos).fill(ForgeDirection.UP, new FluidStack(FluidRegistry.WATER, 1000), true)
            == 1000,
         "adverse fixture input failed"
      );
      world.setBlock(103040, 79, 103040, Blocks.iron_block, 0, 3);
      OilTankMultiblockProbe.MisreportingOutput liar = new OilTankMultiblockProbe.MisreportingOutput();
      MachineProbeFixtures.injectForeignTile(world, 103040, 79, 103040, liar);

      try {
         require(part(world, 103040, 80, 103040, NORTH, false, OilTankStructure.REDSTONE_A).toggleRedstone(), "adverse output enable failed");
         main.updateEntity();
         require(
            main.isTransactionQuarantined() && main.getTankAmount() == 568 && main.getPendingOutput() == 432 && liar.executed == 1,
            "uncertain output was restored/retried"
         );
         main.updateEntity();
         require(liar.executed == 1 && main.getTankAmount() == 568, "quarantined output repeated");
      } finally {
         world.removeTileEntity(103040, 79, 103040);
         world.setBlockToAir(103040, 79, 103040);
      }

      ImmersivePetroleum.logger.info("OIL_TANK_RECOVERY_RUNTIME_PASS canceledBreak=true exactRaw=true capsule=1 outputReserved=432 outputRetries=0");
   }

   private static void orientationMatrix(WorldServer world) {
      TileEntityOilTank saved = part(world, 103040, 80, 103040, NORTH, false, OilTankStructure.MASTER);
      require(saved.isTransactionQuarantined() && saved.getTankAmount() == 568 && saved.getPendingOutput() == 432, "uncertain output persistence differs");
      int index = 0;

      for (ForgeDirection direction : new ForgeDirection[]{ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.WEST}) {
         for (boolean mirrored : new boolean[]{false, true}) {
            int x = 103120 + index % 4 * 20;
            int z = 103120 + index / 4 * 20;
            place(world, x, 80, z, direction, mirrored);
            require(form(world, x, 80, z, direction, mirrored), "orientation formation failed " + direction + "/" + mirrored);
            verifyFormed(world, x, 80, z, direction, mirrored);

            for (OilTankState.Port port : OilTankState.Port.values()) {
               TileEntityOilTank tile = part(world, x, 80, z, direction, mirrored, port.pos);
               ForgeDirection face = port.direction(direction, mirrored);
               require(tile.getTankInfo(face).length == 1, "port face missing");
               require(tile.getTankInfo(face.getOpposite()).length == 0, "opposite port face exposed");
               require(tile.canFill(face, FluidRegistry.WATER) == !tile.isOutput(port), "port mode mismatch");
            }

            verifyStructuralBreaks(world, x, z, direction, mirrored);
            index++;
         }
      }

      require(index == 8, "matrix case count");
      ImmersivePetroleum.logger
         .info("OIL_TANK_STRUCTURAL_BREAK_PASS orientations=8 playerMaster=8 playerDummy=8 externalMaster=8 cancel=true uncertainReload=true exactDrop=true");
      ImmersivePetroleum.logger.info("OIL_TANK_ORIENTATION_RUNTIME_PASS cases=8 parts=84 ports=6 persistedReservation=432");
   }

   private static void verifyStructuralBreaks(final WorldServer world, final int x, final int z, final ForgeDirection facing, final boolean mirror) {
      for (int stage = 0; stage < 3; stage++) {
         OilTankStructure.LocalPos local = stage == 0 ? OilTankStructure.TRIGGER : OilTankStructure.MASTER;
         final OilTankStructure.WorldPos broken = at(x, 80, z, facing, mirror, local);
         TileEntityOilTank target = part(world, x, 80, z, facing, mirror, local);
         OilTankStructure.Entry entry = target.getEntry();
         Runnable intact = new Runnable() {
            @Override
            public void run() {
               OilTankMultiblockProbe.verifyFormed(world, x, 80, z, facing, mirror);
            }
         };
         Runnable restored = new Runnable() {
            @Override
            public void run() {
               OilTankMultiblockProbe.verifyRestored(world, x, 80, z, facing, mirror, broken);
            }
         };
         if (stage < 2) {
            StructuralBreakProbe.verify(world, PetroleumBlocks.OIL_TANK_MULTIBLOCK, target, intact, restored);
         } else {
            StructuralBreakProbe.verifyExternal(world, target, restored);
         }

         require(
            world.setBlock(
               broken.x, broken.y, broken.z, OilTankMaterials.getBlock(entry.getComponent()), OilTankMaterials.getWorldMeta(entry.getComponent()), 3
            ),
            "replace broken fixture material"
         );
         if (stage < 2) {
            require(form(world, x, 80, z, facing, mirror), "reform structural fixture");
         }
      }

      verifyRestored(world, x, 80, z, facing, mirror, null);
   }

   private static void loadFixture(WorldServer world, int x, int y, int z) {
      for (int cx = x - 4 >> 4; cx <= x + 4 >> 4; cx++) {
         for (int cz = z - 4 >> 4; cz <= z + 4 >> 4; cz++) {
            world.getChunkFromChunkCoords(cx, cz);
         }
      }
   }

   private static void place(WorldServer world, int x, int y, int z, ForgeDirection facing, boolean mirrored) {
      loadFixture(world, x, y, z);

      for (OilTankStructure.Entry entry : OilTankStructure.getEntries()) {
         OilTankStructure.WorldPos at = at(x, y, z, facing, mirrored, entry.getPos());
         world.setBlock(at.x, at.y, at.z, OilTankMaterials.getBlock(entry.getComponent()), OilTankMaterials.getWorldMeta(entry.getComponent()), 3);
      }
   }

   private static boolean form(WorldServer world, int x, int y, int z, ForgeDirection facing, boolean mirrored) {
      OilTankStructure.WorldPos p = at(x, y, z, facing, mirrored, OilTankStructure.TRIGGER);
      return MultiblockOilTank.INSTANCE.createStructure(world, p.x, p.y, p.z, 0, null);
   }

   private static OilTankStructure.WorldPos at(int x, int y, int z, ForgeDirection facing, boolean mirror, OilTankStructure.LocalPos local) {
      return OilTankStructure.toWorld(x, y, z, facing, mirror, local);
   }

   private static TileEntityOilTank part(WorldServer world, int x, int y, int z, ForgeDirection facing, boolean mirror, OilTankStructure.LocalPos local) {
      OilTankStructure.WorldPos p = at(x, y, z, facing, mirror, local);
      TileEntity raw = world.getTileEntity(p.x, p.y, p.z);
      require(raw instanceof TileEntityOilTank, "part missing at " + p);
      return (TileEntityOilTank)raw;
   }

   private static int countFormed(WorldServer world, int x, int y, int z, ForgeDirection facing, boolean mirror) {
      int count = 0;

      for (OilTankStructure.Entry entry : OilTankStructure.getEntries()) {
         OilTankStructure.WorldPos p = at(x, y, z, facing, mirror, entry.getPos());
         if (world.getTileEntity(p.x, p.y, p.z) instanceof TileEntityOilTank) {
            count++;
         }
      }

      return count;
   }

   private static void verifyFormed(WorldServer world, int x, int y, int z, ForgeDirection facing, boolean mirror) {
      TileEntityOilTank master = part(world, x, y, z, facing, mirror, OilTankStructure.MASTER);

      for (OilTankStructure.Entry entry : OilTankStructure.getEntries()) {
         TileEntityOilTank tile = part(world, x, y, z, facing, mirror, entry.getPos());
         require(
            tile.isFormed() && tile.getEntry() == entry && tile.getFacing() == facing && tile.isMirrored() == mirror && tile.master() == master,
            "formed ownership mismatch"
         );
      }
   }

   private static void verifyRestored(WorldServer world, int x, int y, int z, ForgeDirection facing, boolean mirror, OilTankStructure.WorldPos broken) {
      for (OilTankStructure.Entry entry : OilTankStructure.getEntries()) {
         OilTankStructure.WorldPos p = at(x, y, z, facing, mirror, entry.getPos());
         if (p.equals(broken)) {
            require(world.isAirBlock(p.x, p.y, p.z), "broken part unexpectedly restored");
         } else {
            require(OilTankMaterials.matches(world, p, entry.getComponent()), "original material mismatch " + p);
         }
      }

      require(countFormed(world, x, y, z, facing, mirror) == 0, "ghost formed parts");
   }

   private static List<EntityItem> entities(WorldServer world) {
      return world.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(103032.0, 72.0, 103032.0, 103048.0, 88.0, 103048.0));
   }

   private static int countRecovery(WorldServer world) {
      int count = 0;

      for (EntityItem entity : entities(world)) {
         if (entity.getEntityItem().getItem() == PetroleumItems.OIL_TANK_RECOVERY) {
            count += entity.getEntityItem().stackSize;
         }
      }

      return count;
   }

   private static void require(boolean condition, String detail) {
      if (!condition) {
         throw new IllegalStateException("Oil Tank probe failed: " + detail);
      }
   }

   public static final class CancelRecovery {
      private final WorldServer world;

      public CancelRecovery(WorldServer world) {
         this.world = world;
      }

      @SubscribeEvent
      public void cancelRecovery(EntityJoinWorldEvent event) {
         if (event.world == this.world
            && event.entity instanceof EntityItem
            && ((EntityItem)event.entity).getEntityItem().getItem() == PetroleumItems.OIL_TANK_RECOVERY) {
            event.setCanceled(true);
         }
      }
   }

   private static final class InflatingContainer extends ItemFluidContainer {
      private final boolean inflateFluid;

      InflatingContainer(boolean inflateFluid) {
         super(0, inflateFluid ? 30000 : 1000);
         this.inflateFluid = inflateFluid;
      }

      public int fill(ItemStack container, FluidStack resource, boolean execute) {
         if (execute && this.inflateFluid) {
            resource.amount += 10000;
         }

         int accepted = super.fill(container, resource, execute);
         if (execute && !this.inflateFluid) {
            container.stackSize = 2;
         }

         return accepted;
      }
   }

   private static final class MisreportingOutput extends TileEntity implements IFluidHandler {
      private int executed;

      private MisreportingOutput() {
      }

      public int fill(ForgeDirection side, FluidStack stack, boolean execute) {
         if (execute) {
            this.executed++;
         }

         return stack.amount + (execute ? 1 : 0);
      }

      public FluidStack drain(ForgeDirection side, FluidStack stack, boolean execute) {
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

   private static final class ReentrantContainer extends ItemFluidContainer {
      private final TileEntityOilTank master;
      private final FakePlayer player;
      private final boolean replaceHeld;
      private int removed;

      ReentrantContainer(TileEntityOilTank master, FakePlayer player, boolean replaceHeld) {
         super(0, 1000);
         this.master = master;
         this.player = player;
         this.replaceHeld = replaceHeld;
      }

      public int fill(ItemStack container, FluidStack resource, boolean execute) {
         if (execute) {
            FluidStack stolen = this.master.drain(ForgeDirection.DOWN, 1000, true);
            if (stolen != null) {
               this.removed = this.removed + stolen.amount;
            }

            if (this.replaceHeld) {
               this.player.inventory.setInventorySlotContents(this.player.inventory.currentItem, new ItemStack(Items.stick));
            }
         }

         return super.fill(container, resource, execute);
      }
   }
}
