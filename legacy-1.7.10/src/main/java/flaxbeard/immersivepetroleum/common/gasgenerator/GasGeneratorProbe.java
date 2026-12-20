package flaxbeard.immersivepetroleum.common.gasgenerator;

import blusunrize.immersiveengineering.api.energy.ImmersiveNetHandler;
import blusunrize.immersiveengineering.api.energy.WireType;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.TileEntityImmersiveConnectable;
import cofh.api.energy.IEnergyReceiver;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.diagnostics.MachineProbeFixtures;
import flaxbeard.immersivepetroleum.common.placement.OwnedPlacementProbe;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidContainerItem;
import net.minecraftforge.oredict.OreDictionary;

public final class GasGeneratorProbe {
   public static final String PROPERTY = "immersivepetroleum.gasGeneratorProbe";
   private static final int X = 100079;
   private static final int Y = 80;
   private static final int Z = 100000;

   private GasGeneratorProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.gasGeneratorProbe", "").trim();
      if (!mode.isEmpty()) {
         WorldServer world = server.worldServerForDimension(0);
         world.getChunkFromChunkCoords(6254, 6250);
         if ("write".equals(mode)) {
            write(world);
         } else if ("verify-break".equals(mode)) {
            verifyBreak(world);
         } else {
            if (!"verify-reform".equals(mode)) {
               throw new IllegalArgumentException("gas generator probe mode");
            }

            verifyReform(world);
         }

         world.perWorldStorage.saveAllData();
         ImmersivePetroleum.logger.info("GAS_GENERATOR_PROBE_PASS mode={} master={},{},{}", new Object[]{mode, 100079, 80, 100000});
         server.initiateShutdown();
      }
   }

   private static FakePlayer player(WorldServer world) {
      FakePlayer player = FakePlayerFactory.get(world, new GameProfile(new UUID(27223L, 4919L), "[IPGasGeneratorProbe]"));

      for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
         player.inventory.setInventorySlotContents(i, null);
      }

      player.inventory.currentItem = 0;
      player.capabilities.isCreativeMode = false;
      player.setPosition(100079.5, 80.5, 100001.5);
      return player;
   }

   private static void place(WorldServer world, FakePlayer player, ItemStack stack, int x, int z) {
      player.setPosition(x + 0.5, 80.5, z + 1.5);
      player.inventory.setInventorySlotContents(player.inventory.currentItem, stack);
      require(ForgeHooks.onPlaceItemIntoWorld(stack, player, world, x, 80, z, 1, 0.5F, 0.5F, 0.5F) && stack.stackSize == 0, "native survival placement");
      if (player.getCurrentEquippedItem() == stack) {
         player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
      }
   }

   private static TileEntityGasGenerator tile(WorldServer world) {
      return (TileEntityGasGenerator)world.getTileEntity(100079, 80, 100000);
   }

   private static void write(WorldServer world) {
      InventoryCrafting grid = new InventoryCrafting(new Container() {
         public boolean canInteractWith(EntityPlayer player) {
            return true;
         }
      }, 3, 3);
      require(!OreDictionary.getOres("plateIron").isEmpty(), "plateIron unavailable");

      for (int i = 0; i < 9; i++) {
         grid.setInventorySlotContents(i, ((ItemStack)OreDictionary.getOres("plateIron").get(0)).copy());
      }

      grid.setInventorySlotContents(4, new ItemStack(IEContent.blockMetalDevice, 1, 9));
      grid.setInventorySlotContents(5, new ItemStack(IEContent.blockMetalDevice, 1, 1));
      ItemStack recipe = CraftingManager.getInstance().findMatchingRecipe(grid, world);
      require(recipe != null && recipe.getItem() == Item.getItemFromBlock(PetroleumGasGeneratorContent.BLOCK_GAS_GENERATOR), "survival recipe");
      FakePlayer player = player(world);
      place(world, player, recipe, 100079, 100000);
      TileEntityGasGenerator tile = tile(world);
      ItemStack can = new ItemStack(IEContent.itemJerrycan);
      IFluidContainerItem container = (IFluidContainerItem)can.getItem();
      require(container.fill(can, new FluidStack(FluidRegistry.getFluid("gasoline"), 1000), true) == 1000, "IE jerrycan fuel fill");
      player.inventory.setInventorySlotContents(0, can);
      player.setPosition(100179.0, 80.0, 100000.0);
      require(!tile.interactContainer(player) && tile.getFuelAmount() == 0, "distance authority");
      player.setPosition(100079.5, 80.5, 100001.5);
      require(tile.interactContainer(player) && tile.getFuelAmount() == 1000, "survival jerrycan admission");
      OwnedPlacementProbe.verify(world, player, tile.packedStack(), 1);
      require(container.getFluid(player.getCurrentEquippedItem()) == null, "jerrycan source conserved");
      require(tile.fill(ForgeDirection.DOWN, new FluidStack(FluidRegistry.getFluid("gasoline"), 1000), true) == 0, "wrong fluid face");
      require(tile.fill(ForgeDirection.UP, new FluidStack(FluidRegistry.WATER, 1000), true) == 0, "invalid fuel admitted");
      step(world, tile);
      require(tile.getFuelAmount() == 994 && tile.getPaidTicks() == 19 && tile.getStoredEnergy() == 256, "first paid tick");
      ImmersivePetroleum.logger.info("GAS_GENERATOR_SURVIVAL_PASS recipe=true jerrycan=true fuel=994 paidTicks=19 energy=256");
   }

   private static void verifyBreak(WorldServer world) {
      TileEntityGasGenerator tile = tile(world);
      require(tile != null && tile.getPaidTicks() == 19 && tile.getFuelAmount() == 994 && tile.getStoredEnergy() == 256, "paid state reload");
      FakePlayer player = player(world);
      NBTTagCompound original = new NBTTagCompound();
      tile.writeToNBT(original);
      world.setBlock(100079, 81, 100000, Blocks.redstone_block, 0, 2);
      step(world, tile);
      require(tile.getPaidTicks() == 19 && tile.getStoredEnergy() == 256, "redstone pause");
      world.setBlockToAir(100079, 81, 100000);
      tile.receiveEnergy(tile.getFacing(), Integer.MAX_VALUE, false);
      step(world, tile);
      require(tile.getPaidTicks() == 19 && tile.getFuelAmount() == 994, "full buffer consumed paid work");
      tile.readFromNBT(original);
      GasGeneratorProbe.Receiver endpoint = new GasGeneratorProbe.Receiver(tile, false);
      ForgeDirection facing = tile.getFacing();
      int ex = 100079 + facing.offsetX;
      int ez = 100000 + facing.offsetZ;
      world.getChunkFromChunkCoords(ex >> 4, ez >> 4);
      world.setBlock(ex, 80, ez, Blocks.iron_block, 0, 2);
      MachineProbeFixtures.injectForeignTile(world, ex, 80, ez, endpoint);
      step(world, tile);
      require(endpoint.accepted > 0 && endpoint.reentry == 0 && tile.getStoredEnergy() + endpoint.accepted == 512, "RF endpoint conservation/reentry");
      world.setBlockToAir(ex, 80, ez);
      tile.readFromNBT(original);
      Object cancel = new GasGeneratorProbe.CancelPackedDrop(world);
      MinecraftForge.EVENT_BUS.register(cancel);

      try {
         require(
            !PetroleumGasGeneratorContent.BLOCK_GAS_GENERATOR.removedByPlayer(world, player, 100079, 80, 100000, true)
               && world.getTileEntity(100079, 80, 100000) == tile,
            "canceled packed drop lost machine"
         );
      } finally {
         MinecraftForge.EVENT_BUS.unregister(cancel);
      }

      require(PetroleumGasGeneratorContent.BLOCK_GAS_GENERATOR.removedByPlayer(world, player, 100079, 80, 100000, true), "packed break retry");
      require(world.isAirBlock(100079, 80, 100000) && dropped(world) != null, "packed break result");
      require(tile.prepareBreak(player), "idempotent repeat");
      dropped(world);
      ImmersivePetroleum.logger.info("GAS_GENERATOR_PACK_PASS reload=true redstone=true fullBuffer=true rfConserved=true canceled=true duplicate=0");
   }

   private static void verifyReform(WorldServer world) {
      EntityItem entity = dropped(world);
      FakePlayer player = player(world);
      ItemStack stack = entity.getEntityItem().copy();
      place(world, player, stack, 100079, 100000);
      entity.setDead();
      TileEntityGasGenerator tile = tile(world);
      require(tile.getPaidTicks() == 19 && tile.getFuelAmount() == 994 && tile.getStoredEnergy() == 256, "packed paid batch restored");

      for (int i = 0; i < 19; i++) {
         step(world, tile);
      }

      require(tile.getStoredEnergy() == 5120 && tile.getPaidTicks() == 0 && tile.getFuelAmount() == 994, "packed batch duplicated/lost");

      for (int i = 0; i < 36; i++) {
         player.inventory.setInventorySlotContents(i, new ItemStack(Items.stick, 64));
      }

      require(!tile.pickup(player) && world.getTileEntity(100079, 80, 100000) == tile, "full inventory pickup removed generator");
      player.inventory.setInventorySlotContents(0, null);
      require(tile.pickup(player) && world.isAirBlock(100079, 80, 100000), "sneak pickup");
      verifyWireBoundary(world, player);
      ImmersivePetroleum.logger.info("GAS_GENERATOR_WIRE_PASS nativeSolver=true boundaryDeferred=true chunkLoads=0 resumed=true pickup=true");
   }

   private static void verifyWireBoundary(WorldServer world, FakePlayer player) {
      int cx = 120015;
      int cz = 120000;
      int gx = 120013;
      world.getChunkFromChunkCoords(7500, 7500);
      require(!world.blockExists(120016, 80, 120000), "wire fixture neighbour already loaded");
      player.setPosition(120013.5, 80.5, 120000.5);
      place(world, player, new ItemStack(PetroleumGasGeneratorContent.BLOCK_GAS_GENERATOR), 120013, 120000);
      TileEntityGasGenerator source = (TileEntityGasGenerator)world.getTileEntity(120013, 80, 120000);
      source.receiveEnergy(source.getFacing(), 1000, false);
      world.setBlock(120015, 80, 120000, IEContent.blockMetalDevice, 0, 2);
      // Accessed through the superclass: TileEntityConnectorLV implements optional IC2 interfaces,
      // which are not on the compile classpath.
      TileEntityImmersiveConnectable connector = (TileEntityImmersiveConnectable)world.getTileEntity(120015, 80, 120000);
      try {
         connector.getClass().getField("facing").setInt(connector, ForgeDirection.EAST.ordinal());
      } catch (ReflectiveOperationException e) {
         throw new IllegalStateException("LV connector facing", e);
      }
      connector.markDirty();
      ImmersiveNetHandler.INSTANCE.addConnection(world, new ChunkCoordinates(120013, 80, 120000), new ChunkCoordinates(120015, 80, 120000), 2, WireType.COPPER);
      source.connectCable(WireType.COPPER, null);
      connector.connectCable(WireType.COPPER, null);
      boolean loadedDuringSetup = world.blockExists(120016, 80, 120000);
      world.theChunkProviderServer.unloadChunksIfNotNearSpawn(7501, 7500);
      world.theChunkProviderServer.unloadQueuedChunks();
      require(!world.blockExists(120016, 80, 120000), "wire fixture native neighbour unload failed");
      require(world.getTileEntity(120015, 80, 120000) == connector, "wire fixture unloaded the connector");
      ImmersivePetroleum.logger.info("GAS_WIRE_FIXTURE_UNLOAD_PASS setupLoaded={} neighbourAbsent=true nativeUnload=true", new Object[]{loadedDuringSetup});
      int chunks = world.theChunkProviderServer.getLoadedChunkCount();
      ImmersivePetroleum.logger
         .info(
            "GAS_WIRE_BOUNDARY_BEFORE chunks={} energy={} eastLoaded={} northLoaded={}",
            new Object[]{chunks, source.getStoredEnergy(), world.blockExists(120016, 80, 120000), world.blockExists(120013, 80, 119999)}
         );

      for (int i = 0; i < 4; i++) {
         step(world, source);
         ImmersivePetroleum.logger
            .info(
               "GAS_WIRE_BOUNDARY_TICK tick={} chunks={} energy={} eastLoaded={} northLoaded={}",
               new Object[]{
                  i,
                  world.theChunkProviderServer.getLoadedChunkCount(),
                  source.getStoredEnergy(),
                  world.blockExists(120016, 80, 120000),
                  world.blockExists(120013, 80, 119999)
               }
            );
      }

      require(
         !world.blockExists(120016, 80, 120000) && world.theChunkProviderServer.getLoadedChunkCount() == chunks && source.getStoredEnergy() == 1000,
         "wire preflight loaded neighbour or lost RF"
      );
      world.getChunkFromChunkCoords(7501, 7500);
      GasGeneratorProbe.Receiver target = new GasGeneratorProbe.Receiver(source, false);
      world.setBlock(120016, 80, 120000, Blocks.iron_block, 0, 2);
      MachineProbeFixtures.injectForeignTile(world, 120016, 80, 120000, target);

      for (int i = 0; i < 4 && target.accepted == 0; i++) {
         step(world, source);
      }

      require(
         target.accepted > 0 && source.getStoredEnergy() < 1000 && source.getStoredEnergy() + target.accepted <= 1000, "native wire did not resume/conserve"
      );
      world.setBlockToAir(120016, 80, 120000);
      world.setBlockToAir(120015, 80, 120000);
      world.setBlockToAir(120013, 80, 120000);
   }

   private static void step(WorldServer world, TileEntityGasGenerator tile) {
      world.getWorldInfo().incrementTotalWorldTime(world.getTotalWorldTime() + 1L);
      tile.updateEntity();
   }

   private static EntityItem dropped(WorldServer world) {
      List<?> items = world.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(100077.0, 78.0, 99998.0, 100082.0, 83.0, 100003.0));
      EntityItem found = null;

      for (Object raw : items) {
         EntityItem item = (EntityItem)raw;
         if (!item.isDead && item.getEntityItem().getItem() == Item.getItemFromBlock(PetroleumGasGeneratorContent.BLOCK_GAS_GENERATOR)) {
            require(found == null, "duplicate packed generator");
            found = item;
         }
      }

      require(found != null, "packed generator absent");
      return found;
   }

   private static void require(boolean condition, String detail) {
      if (!condition) {
         throw new IllegalStateException("Gas Generator probe: " + detail);
      }
   }

   public static final class CancelPackedDrop {
      private final WorldServer world;

      public CancelPackedDrop(WorldServer world) {
         this.world = world;
      }

      @SubscribeEvent
      public void onJoin(EntityJoinWorldEvent event) {
         if (event.world == this.world
            && event.entity instanceof EntityItem
            && ((EntityItem)event.entity).getEntityItem().getItem() == Item.getItemFromBlock(PetroleumGasGeneratorContent.BLOCK_GAS_GENERATOR)) {
            event.setCanceled(true);
         }
      }
   }

   private static final class Receiver extends TileEntity implements IEnergyReceiver {
      final TileEntityGasGenerator owner;
      final boolean throwing;
      int accepted;
      int reentry;

      Receiver(TileEntityGasGenerator owner, boolean throwing) {
         this.owner = owner;
         this.throwing = throwing;
      }

      public boolean canConnectEnergy(ForgeDirection side) {
         return true;
      }

      public int receiveEnergy(ForgeDirection side, int amount, boolean simulate) {
         if (!simulate) {
            this.reentry = this.reentry + this.owner.extractEnergy(this.owner.getFacing(), 100000, false);
            this.accepted += amount;
            if (this.throwing) {
               throw new IllegalStateException("after external publication");
            }
         }

         return amount;
      }

      public int getEnergyStored(ForgeDirection side) {
         return this.accepted;
      }

      public int getMaxEnergyStored(ForgeDirection side) {
         return Integer.MAX_VALUE;
      }
   }
}
