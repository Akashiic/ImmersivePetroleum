package flaxbeard.immersivepetroleum.common.diagnostics;

import blusunrize.immersiveengineering.common.blocks.devices.ISideConfig;
import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import blusunrize.immersiveengineering.api.MultiblockHandler;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMetalBarrel;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.gui.ContainerHydrotreater;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterMaterials;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterRecipe;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterRecipes;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterStructure;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockHydrotreater;
import flaxbeard.immersivepetroleum.common.tile.TileEntityHydrotreater;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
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

public final class HydrotreaterMultiblockProbe {
   public static final String PROPERTY = "immersivepetroleum.hydrotreaterMultiblockProbe";
   private static final int MX = 104064;
   private static final int MY = 80;
   private static final int MZ = 104064;
   private static final ForgeDirection NORTH = ForgeDirection.NORTH;

   private HydrotreaterMultiblockProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.hydrotreaterMultiblockProbe", "").trim();
      if (!mode.isEmpty()) {
         require(server != null, "server missing");
         WorldServer world = server.worldServerForDimension(0);
         require(world != null, "world missing");
         load(world, 104064, 104064);
         require(MultiblockHandler.getMultiblocks().contains(MultiblockHydrotreater.INSTANCE), "IE registration missing");
         require(Item.getItemFromBlock(PetroleumBlocks.HYDROTREATER_MULTIBLOCK) == null, "internal ItemBlock exists");
         if ("write".equals(mode)) {
            write(world);
         } else if ("verify-break".equals(mode)) {
            verifyBreak(world);
         } else if ("verify-reform".equals(mode)) {
            verifyReform(world);
         } else {
            if (!"orientation-matrix".equals(mode)) {
               throw new IllegalArgumentException("Unknown Hydrotreater probe mode " + mode);
            }

            matrix(world);
         }

         world.perWorldStorage.saveAllData();
         ImmersivePetroleum.logger.info("HYDROTREATER_MULTIBLOCK_PROBE_PASS mode={} master={},{},{}", new Object[]{mode, 104064, 80, 104064});
         server.initiateShutdown();
      }
   }

   private static void write(WorldServer world) {
      place(world, 104064, 80, 104064, NORTH, false);
      HydrotreaterStructure.Entry missing = HydrotreaterStructure.getEntries().get(0);
      HydrotreaterStructure.WorldPos p = at(104064, 80, 104064, NORTH, false, missing.getPos());
      world.setBlockToAir(p.x, p.y, p.z);
      require(!form(world, 104064, 80, 104064, NORTH, false), "incomplete accepted");
      IEParts.place(world, p.x, p.y, p.z, HydrotreaterMaterials.getBlock(missing.getComponent()), HydrotreaterMaterials.getWorldMeta(missing.getComponent()), 3);
      TileEntityChest foreign = new TileEntityChest();
      foreign.setInventorySlotContents(0, new ItemStack(Blocks.diamond_block, 2));
      MachineProbeFixtures.injectForeignTile(world, p.x, p.y, p.z, foreign);
      require(
         !form(world, 104064, 80, 104064, NORTH, false) && world.getTileEntity(p.x, p.y, p.z) == foreign && foreign.getStackInSlot(0).stackSize == 2,
         "foreign inventory formation mutation"
      );
      world.removeTileEntity(p.x, p.y, p.z);
      require(form(world, 104064, 80, 104064, NORTH, false), "formation failed");
      verifyFormed(world, 104064, 80, 104064, NORTH, false);
      TileEntityHydrotreater master = part(world, 104064, 80, 104064, NORTH, false, HydrotreaterStructure.MASTER);
      verifyStaleReferences(world, master);
      supply(world, 104064, 80, 104064, NORTH, false, HydrotreaterRecipes.modernDefaults().find("diesel_sulfur"));
      TileEntityHydrotreater energy = part(world, 104064, 80, 104064, NORTH, false, HydrotreaterStructure.ENERGY_IN);
      require(energy.receiveEnergy(ForgeDirection.NORTH, 100, false) == 0, "energy wrong face accepted");
      require(energy.receiveEnergy(ForgeDirection.UP, 8000, true) == 8000 && master.getEnergyStored() == 0, "simulated RF changed state");
      require(energy.receiveEnergy(ForgeDirection.UP, 8000, false) == 8000, "RF admission failed");
      world.setBlock(104063, 82, 104064, IEContent.blockMetalBarrel, 0, 3);
      TileEntity barrelRaw = world.getTileEntity(104063, 82, 104064);
      require(barrelRaw instanceof TileEntityMetalBarrel, "IE output barrel missing");
      TileEntityMetalBarrel barrel = (TileEntityMetalBarrel)barrelRaw;
      barrel.sideConfig[0] = ISideConfig.INPUT;
      barrel.markDirty();
      require(barrel.canFill(ForgeDirection.DOWN, FluidRegistry.getFluid("diesel")), "barrel bottom not configured as input");
      world.setBlock(104062, 80, 104064, Blocks.chest, 0, 3);

      for (int i = 0; i < 50; i++) {
         master.updateEntity();
      }

      require(
         master.getProgress() == 50 && master.getEnergyStored() == 4000 && master.getTankAmount(0) == 1000 && master.getTankAmount(1) == 500,
         "half process accounting differs"
      );
      world.setBlock(104062, 81, 104065, Blocks.redstone_block, 0, 3);
      verifyGui(world, master);
      ImmersivePetroleum.logger.info("HYDROTREATER_PROCESS_WRITE_PASS progress=50 RF=4000 primary=1000 secondary=500 redstoneStopsAdmission=true");
   }

   private static void verifyStaleReferences(WorldServer world, TileEntityHydrotreater master) {
      NBTTagCompound before = new NBTTagCompound();
      master.writeToNBT(before);
      TileEntityHydrotreater staleMaster = detached(world, master);
      TileEntityHydrotreater staleInput = detached(world, part(world, 104064, 80, 104064, NORTH, false, HydrotreaterStructure.FLUID_IN));
      TileEntityHydrotreater staleEnergy = detached(world, part(world, 104064, 80, 104064, NORTH, false, HydrotreaterStructure.ENERGY_IN));
      TileEntityHydrotreater staleOutput = detached(world, part(world, 104064, 80, 104064, NORTH, false, HydrotreaterStructure.FLUID_OUT));
      require(staleMaster.master() == null && staleInput.master() == null && staleEnergy.master() == null, "orphan resolved live master");
      require(staleInput.fill(ForgeDirection.SOUTH, new FluidStack(FluidRegistry.getFluid("diesel_sulfur"), 1000), true) == 0, "stale input admitted fluid");
      require(staleEnergy.receiveEnergy(ForgeDirection.UP, 8000, false) == 0 && !staleEnergy.canConnectEnergy(ForgeDirection.UP), "stale energy admitted RF");
      require(staleOutput.drain(ForgeDirection.UP, 1000, true) == null, "stale output drained");
      staleMaster.updateEntity();
      NBTTagCompound after = new NBTTagCompound();
      master.writeToNBT(after);
      require(before.equals(after), "orphan changed live master");
      TileEntityHydrotreater invalid = new TileEntityHydrotreater();
      invalid.readFromNBT(before);
      invalid.invalidate();
      invalid.setWorldObj(world);
      require(invalid.isInvalid() && invalid.master() == null, "invalid tile resolved master");
      ImmersivePetroleum.logger.info("HYDROTREATER_STALE_PORTS_PASS master=true input=true energy=true output=true invalid=true unchanged=true");
   }

   private static TileEntityHydrotreater detached(WorldServer world, TileEntityHydrotreater original) {
      NBTTagCompound saved = new NBTTagCompound();
      original.writeToNBT(saved);
      TileEntityHydrotreater stale = new TileEntityHydrotreater();
      stale.readFromNBT(saved);
      stale.setWorldObj(world);
      return stale;
   }

   private static void verifyGui(WorldServer world, TileEntityHydrotreater master) {
      FakePlayer player = FakePlayerFactory.get(world, new GameProfile(UUID.fromString("4ab096cc-aef5-4e17-94f8-b60ca42f1a9a"), "[HydroProbe]"));
      double x = player.posX;
      double y = player.posY;
      double z = player.posZ;

      try {
         player.setPosition(104064.5, 81.0, 104064.5);
         ContainerHydrotreater gui = new ContainerHydrotreater(player, master);
         require(gui.canInteractWith(player), "server GUI rejected nearby owner");
         gui.detectAndSendChanges();
         require(gui.energy == 4000 && gui.amounts[0] == 1000 && gui.amounts[1] == 500 && gui.progress == 50, "GUI data mismatch");
         require(gui.inventorySlots.isEmpty() && gui.transferStackInSlot(player, 0) == null, "read-only GUI has machine inventory");
         player.setPosition(104164.0, 80.0, 104064.0);
         require(!gui.canInteractWith(player), "GUI distance bypass");
         require(!master.isUseableByPlayer(null), "null GUI player accepted");
      } finally {
         player.setPosition(x, y, z);
      }

      ImmersivePetroleum.logger.info("HYDROTREATER_GUI_SERVER_PASS nearby=true distanceRejected=true readOnly=true");
   }

   private static void verifyBreak(WorldServer world) {
      verifyFormed(world, 104064, 80, 104064, NORTH, false);
      TileEntityHydrotreater master = part(world, 104064, 80, 104064, NORTH, false, HydrotreaterStructure.MASTER);
      require(
         master.getProgress() > 0 && master.getProgress() < 100 && master.getEnergyStored() + 80 * master.getProgress() == 8000,
         "persisted process energy/progress drift"
      );
      int ticks = 0;

      while (master.getTankAmount(0) > 0 && ticks++ < 100) {
         master.updateEntity();
      }

      require(ticks <= 100 && !master.isTransactionQuarantined(), "continuation failed");
      require(
         master.getTankAmount(0) == 0 && master.getTankAmount(1) == 0 && master.getEnergyStored() == 0 && master.getProgress() == 0,
         "completed accounting mismatch"
      );
      TileEntity raw = world.getTileEntity(104063, 82, 104064);
      require(raw instanceof TileEntityMetalBarrel, "barrel missing after restart");
      TileEntityMetalBarrel barrel = (TileEntityMetalBarrel)raw;
      require(barrel.tank.getFluidAmount() == 1000 && "diesel".equals(barrel.tank.getFluid().getFluid().getName()), "real IE barrel output differs");
      TileEntityChest chest = (TileEntityChest)world.getTileEntity(104062, 80, 104064);
      int count = 0;

      for (int i = 0; i < chest.getSizeInventory(); i++) {
         if (chest.getStackInSlot(i) != null) {
            count += chest.getStackInSlot(i).stackSize;
         }
      }

      require(count == 5 && master.getPendingItemCount() == 0 && master.getReservedItemCount() == 0, "sulfur item output differs");
      master.disassemble();
      verifyRestored(world, 104064, 80, 104064, NORTH, false, null);
      master.disassemble();
      ImmersivePetroleum.logger.info("HYDROTREATER_PROCESS_RESTART_PASS RF=8000 consumed=1000+500 diesel=1000 sulfur=5 queuedRedstoneFinish=true restored=32");
   }

   private static void verifyReform(WorldServer world) {
      verifyRestored(world, 104064, 80, 104064, NORTH, false, null);
      require(form(world, 104064, 80, 104064, NORTH, false), "reform failed");
      TileEntityHydrotreater master = part(world, 104064, 80, 104064, NORTH, false, HydrotreaterStructure.MASTER);
      NBTTagCompound corrupt = new NBTTagCompound();
      master.writeToNBT(corrupt);
      corrupt.getCompoundTag("machineState").setInteger("schema", 999);
      corrupt.getCompoundTag("machineState").setString("opaque", "preserve");
      master.readFromNBT(corrupt);
      require(master.isTransactionQuarantined(), "future schema accepted");
      require(
         part(world, 104064, 80, 104064, NORTH, false, HydrotreaterStructure.ENERGY_IN).receiveEnergy(ForgeDirection.UP, 8000, false) == 0,
         "quarantine accepted RF"
      );
      int before = countRecovery(world);
      Object cancel = new HydrotreaterMultiblockProbe.CancelRecovery(world);
      MinecraftForge.EVENT_BUS.register(cancel);

      try {
         require(!master.prepareForBreak(), "canceled capsule allowed break");
         verifyFormed(world, 104064, 80, 104064, NORTH, false);
      } finally {
         MinecraftForge.EVENT_BUS.unregister(cancel);
      }

      master.disassemble();
      require(countRecovery(world) == before + 1, "capsule not exactly once");
      master.disassemble();
      require(countRecovery(world) == before + 1, "capsule duplicated");
      boolean exact = false;

      for (EntityItem entity : entities(world)) {
         if (entity.getEntityItem().getItem() == PetroleumItems.HYDROTREATER_RECOVERY) {
            NBTTagCompound raw = entity.getEntityItem().getTagCompound().getCompoundTag("immersivepetroleumHydrotreaterRecovery").getCompoundTag("invalidEnvelope");
            if (raw.equals(corrupt)) {
               exact = true;
            }
         }
      }

      require(exact, "raw future envelope changed");
      require(form(world, 104064, 80, 104064, NORTH, false), "post-recovery reform failed");
      master = part(world, 104064, 80, 104064, NORTH, false, HydrotreaterStructure.MASTER);
      world.setBlockToAir(104062, 81, 104065);
      supply(world, 104064, 80, 104064, NORTH, false, HydrotreaterRecipes.modernDefaults().find("diesel_sulfur"));
      part(world, 104064, 80, 104064, NORTH, false, HydrotreaterStructure.ENERGY_IN).receiveEnergy(ForgeDirection.UP, 8000, false);
      world.setBlock(104063, 82, 104064, Blocks.iron_block, 0, 3);
      HydrotreaterMultiblockProbe.MisreportingOutput liar = new HydrotreaterMultiblockProbe.MisreportingOutput();
      MachineProbeFixtures.injectForeignTile(world, 104063, 82, 104064, liar);

      try {
         for (int i = 0; i < 100; i++) {
            master.updateEntity();
         }

         require(
            master.isTransactionQuarantined() && master.getReservedFluidAmount() == 1000 && master.getTankAmount(2) == 0 && liar.executed == 1,
            "untrusted output restored or repeated"
         );
         master.updateEntity();
         require(liar.executed == 1, "quarantine output repeated");
      } finally {
         world.removeTileEntity(104063, 82, 104064);
         world.setBlockToAir(104063, 82, 104064);
      }

      ImmersivePetroleum.logger.info("HYDROTREATER_RECOVERY_RUNTIME_PASS rawExact=true capsule=1 canceledBreak=true outputReserved=1000 retries=0");
   }

   private static void matrix(WorldServer world) {
      TileEntityHydrotreater saved = part(world, 104064, 80, 104064, NORTH, false, HydrotreaterStructure.MASTER);
      require(saved.isTransactionQuarantined() && saved.getReservedFluidAmount() == 1000, "uncertain reservation restart mismatch");
      int index = 0;

      for (ForgeDirection facing : new ForgeDirection[]{NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.WEST}) {
         for (boolean mirror : new boolean[]{false, true}) {
            int x = 104144 + index % 4 * 20;
            int z = 104144 + index / 4 * 20;
            place(world, x, 80, z, facing, mirror);
            require(form(world, x, 80, z, facing, mirror), "orientation formation failed");
            verifyFormed(world, x, 80, z, facing, mirror);
            require(
               part(world, x, 80, z, facing, mirror, HydrotreaterStructure.FLUID_IN).canFill(facing.getOpposite(), FluidRegistry.getFluid("diesel_sulfur")),
               "primary orientation missing"
            );
            require(
               part(world, x, 80, z, facing, mirror, HydrotreaterStructure.FLUID_IN_SECONDARY).canFill(ForgeDirection.UP, FluidRegistry.WATER),
               "secondary orientation missing"
            );
            require(
               part(world, x, 80, z, facing, mirror, HydrotreaterStructure.FLUID_OUT).getTankInfo(ForgeDirection.UP).length == 1, "output orientation missing"
            );
            require(part(world, x, 80, z, facing, mirror, HydrotreaterStructure.ENERGY_IN).canConnectEnergy(ForgeDirection.UP), "energy orientation missing");
            verifyStructuralBreaks(world, x, z, facing, mirror);
            index++;
         }
      }

      int recipeIndex = 0;

      for (HydrotreaterRecipe recipe : HydrotreaterRecipes.modernDefaults().all()) {
         int x = 104224 + recipeIndex * 12;
         int z = 104224;
         place(world, x, 80, z, NORTH, false);
         require(form(world, x, 80, z, NORTH, false), "recipe formation failed");
         supply(world, x, 80, z, NORTH, false, recipe);
         TileEntityHydrotreater master = part(world, x, 80, z, NORTH, false, HydrotreaterStructure.MASTER);
         TileEntityHydrotreater energy = part(world, x, 80, z, NORTH, false, HydrotreaterStructure.ENERGY_IN);
         int received = 0;

         for (int tick = 0; tick < recipe.ticks; tick++) {
            received += energy.receiveEnergy(ForgeDirection.UP, recipe.energyPerTick(), false);
            master.updateEntity();
         }

         require(
            received == recipe.energy && master.getEnergyStored() == 0 && master.getTankAmount(0) == 0 && master.getTankAmount(1) == 0,
            "recipe energy/input mismatch " + recipe.id
         );
         require(
            master.getTankAmount(2) == recipe.outputAmount && recipe.output.equals(master.getTankFluidName(2)) && !master.isTransactionQuarantined(),
            "recipe output mismatch " + recipe.id
         );
         part(world, x, 80, z, NORTH, false, HydrotreaterStructure.FLUID_OUT).drain(ForgeDirection.UP, Integer.MAX_VALUE, true);
         master.disassemble();
         recipeIndex++;
      }

      require(index == 8 && recipeIndex == 3, "matrix counts");
      ImmersivePetroleum.logger
         .info(
            "HYDROTREATER_STRUCTURAL_BREAK_PASS orientations=8 playerMaster=8 playerDummy=8 externalMaster=8 cancel=true uncertainReload=true exactDrop=true"
         );
      ImmersivePetroleum.logger.info("HYDROTREATER_ORIENTATION_RUNTIME_PASS cases=8 parts=32 recipes=3 reservationRestart=1000");
   }

   private static void supply(WorldServer world, int x, int y, int z, ForgeDirection facing, boolean mirror, HydrotreaterRecipe recipe) {
      TileEntityHydrotreater a = part(world, x, y, z, facing, mirror, HydrotreaterStructure.FLUID_IN);
      TileEntityHydrotreater b = part(world, x, y, z, facing, mirror, HydrotreaterStructure.FLUID_IN_SECONDARY);
      require(
         a.fill(facing.getOpposite(), new FluidStack(FluidRegistry.getFluid(recipe.primary), recipe.primaryAmount), true) == recipe.primaryAmount,
         "primary admission failed"
      );
      if (recipe.secondary != null) {
         require(
            b.fill(ForgeDirection.UP, new FluidStack(FluidRegistry.getFluid(recipe.secondary), recipe.secondaryAmount), true) == recipe.secondaryAmount,
            "secondary admission failed"
         );
      }
   }

   private static void verifyStructuralBreaks(final WorldServer world, final int x, final int z, final ForgeDirection facing, final boolean mirror) {
      for (int stage = 0; stage < 3; stage++) {
         HydrotreaterStructure.LocalPos local = stage == 0 ? HydrotreaterStructure.TRIGGER : HydrotreaterStructure.MASTER;
         final HydrotreaterStructure.WorldPos broken = at(x, 80, z, facing, mirror, local);
         TileEntityHydrotreater target = part(world, x, 80, z, facing, mirror, local);
         HydrotreaterStructure.Entry entry = target.getEntry();
         Runnable intact = new Runnable() {
            @Override
            public void run() {
               HydrotreaterMultiblockProbe.verifyFormed(world, x, 80, z, facing, mirror);
            }
         };
         Runnable restored = new Runnable() {
            @Override
            public void run() {
               HydrotreaterMultiblockProbe.verifyRestored(world, x, 80, z, facing, mirror, broken);
            }
         };
         if (stage < 2) {
            StructuralBreakProbe.verify(world, PetroleumBlocks.HYDROTREATER_MULTIBLOCK, target, intact, restored);
         } else {
            StructuralBreakProbe.verifyExternal(world, target, restored);
         }

         require(
            IEParts.place(world, broken.x, broken.y, broken.z, HydrotreaterMaterials.getBlock(entry.getComponent()), HydrotreaterMaterials.getWorldMeta(entry.getComponent()), 3
            ),
            "replace broken fixture material"
         );
         if (stage < 2) {
            require(form(world, x, 80, z, facing, mirror), "reform structural fixture");
         }
      }

      verifyRestored(world, x, 80, z, facing, mirror, null);
   }

   private static void load(WorldServer world, int x, int z) {
      for (int cx = x - 4 >> 4; cx <= x + 4 >> 4; cx++) {
         for (int cz = z - 4 >> 4; cz <= z + 4 >> 4; cz++) {
            world.getChunkFromChunkCoords(cx, cz);
         }
      }
   }

   private static void place(WorldServer world, int x, int y, int z, ForgeDirection facing, boolean mirror) {
      load(world, x, z);

      for (HydrotreaterStructure.Entry entry : HydrotreaterStructure.getEntries()) {
         HydrotreaterStructure.WorldPos p = at(x, y, z, facing, mirror, entry.getPos());
         IEParts.place(world, p.x, p.y, p.z, HydrotreaterMaterials.getBlock(entry.getComponent()), HydrotreaterMaterials.getWorldMeta(entry.getComponent()), 3);
      }
   }

   private static HydrotreaterStructure.WorldPos at(int x, int y, int z, ForgeDirection facing, boolean mirror, HydrotreaterStructure.LocalPos local) {
      return HydrotreaterStructure.toWorld(x, y, z, facing, mirror, local);
   }

   private static boolean form(WorldServer world, int x, int y, int z, ForgeDirection facing, boolean mirror) {
      HydrotreaterStructure.WorldPos p = at(x, y, z, facing, mirror, HydrotreaterStructure.TRIGGER);
      return MultiblockHydrotreater.INSTANCE.createStructure(world, p.x, p.y, p.z, 0, null);
   }

   private static TileEntityHydrotreater part(
      WorldServer world, int x, int y, int z, ForgeDirection facing, boolean mirror, HydrotreaterStructure.LocalPos local
   ) {
      HydrotreaterStructure.WorldPos p = at(x, y, z, facing, mirror, local);
      TileEntity raw = world.getTileEntity(p.x, p.y, p.z);
      require(raw instanceof TileEntityHydrotreater, "part missing " + p);
      return (TileEntityHydrotreater)raw;
   }

   private static void verifyFormed(WorldServer world, int x, int y, int z, ForgeDirection facing, boolean mirror) {
      TileEntityHydrotreater m = part(world, x, y, z, facing, mirror, HydrotreaterStructure.MASTER);

      for (HydrotreaterStructure.Entry entry : HydrotreaterStructure.getEntries()) {
         TileEntityHydrotreater tile = part(world, x, y, z, facing, mirror, entry.getPos());
         require(
            tile.isFormed() && tile.getEntry() == entry && tile.getFacing() == facing && tile.isMirrored() == mirror && tile.master() == m,
            "formed ownership differs"
         );
      }
   }

   private static void verifyRestored(WorldServer world, int x, int y, int z, ForgeDirection facing, boolean mirror, HydrotreaterStructure.WorldPos broken) {
      for (HydrotreaterStructure.Entry entry : HydrotreaterStructure.getEntries()) {
         HydrotreaterStructure.WorldPos p = at(x, y, z, facing, mirror, entry.getPos());
         require(
            p.equals(broken) ? world.isAirBlock(p.x, p.y, p.z) : HydrotreaterMaterials.matches(world, p, entry.getComponent()),
            "original restoration differs " + p
         );
      }
   }

   private static List<EntityItem> entities(WorldServer world) {
      return world.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(104056.0, 72.0, 104056.0, 104072.0, 88.0, 104072.0));
   }

   private static int countRecovery(WorldServer world) {
      int n = 0;

      for (EntityItem e : entities(world)) {
         if (e.getEntityItem().getItem() == PetroleumItems.HYDROTREATER_RECOVERY) {
            n += e.getEntityItem().stackSize;
         }
      }

      return n;
   }

   private static void require(boolean value, String reason) {
      if (!value) {
         throw new IllegalStateException("Hydrotreater probe failed: " + reason);
      }
   }

   public static final class CancelRecovery {
      private final WorldServer world;

      public CancelRecovery(WorldServer world) {
         this.world = world;
      }

      @SubscribeEvent
      public void cancel(EntityJoinWorldEvent event) {
         if (event.world == this.world
            && event.entity instanceof EntityItem
            && ((EntityItem)event.entity).getEntityItem().getItem() == PetroleumItems.HYDROTREATER_RECOVERY) {
            event.setCanceled(true);
         }
      }
   }

   private static final class MisreportingOutput extends TileEntity implements IFluidHandler {
      int executed;

      private MisreportingOutput() {
      }

      public int fill(ForgeDirection side, FluidStack resource, boolean execute) {
         if (execute) {
            this.executed++;
         }

         return resource.amount + (execute ? 1 : 0);
      }

      public FluidStack drain(ForgeDirection side, FluidStack resource, boolean execute) {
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
}
