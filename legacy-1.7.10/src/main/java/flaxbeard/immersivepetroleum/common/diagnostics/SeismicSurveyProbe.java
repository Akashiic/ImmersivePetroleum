package flaxbeard.immersivepetroleum.common.diagnostics;

import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import blusunrize.immersiveengineering.common.IEContent;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirNoiseFieldV1;
import flaxbeard.immersivepetroleum.common.items.ItemBlockSeismicSurvey;
import flaxbeard.immersivepetroleum.common.items.ItemSurveyResult;
import flaxbeard.immersivepetroleum.common.survey.PetroleumSurveyContent;
import flaxbeard.immersivepetroleum.common.survey.SurveyReport;
import flaxbeard.immersivepetroleum.common.tile.TileEntitySeismicSurvey;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;

public final class SeismicSurveyProbe {
   public static final String PROPERTY = "immersivepetroleum.seismicSurveyProbe";
   private static final int X = 100079;
   private static final int Y = 80;
   private static final int Z = 100000;

   private SeismicSurveyProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.seismicSurveyProbe", "").trim();
      if (!mode.isEmpty()) {
         WorldServer world = server.worldServerForDimension(0);
         world.getChunkFromChunkCoords(6254, 6250);
         if ("write".equals(mode)) {
            write(world);
         } else if ("verify-break".equals(mode)) {
            verifyBreak(world);
         } else {
            if (!"verify-reform".equals(mode)) {
               throw new IllegalArgumentException("unknown seismic mode");
            }

            verifyReform(world);
         }

         world.perWorldStorage.saveAllData();
         ImmersivePetroleum.logger.info("SEISMIC_SURVEY_PROBE_PASS mode={} master={},{},{}", new Object[]{mode, 100079, 80, 100000});
         server.initiateShutdown();
      }
   }

   private static FakePlayer player(WorldServer world, int x) {
      FakePlayer player = FakePlayerFactory.get(world, new GameProfile(new UUID(335381L, 4660L), "[PetroleumSurveyProbe]"));

      for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
         player.inventory.setInventorySlotContents(i, null);
      }

      player.inventory.currentItem = 0;
      player.capabilities.isCreativeMode = false;
      player.setPosition(x + 0.5, 80.5, 100001.5);
      return player;
   }

   private static void write(WorldServer world) {
      verifyRecipe(world);
      FakePlayer player = player(world, 100079);
      clear(world, 100079);
      place(world, player, 100079, new ItemStack(PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY));
      TileEntitySeismicSurvey tile = tile(world, 100079);
      player.inventory.setInventorySlotContents(0, PetroleumSurveyContent.ammunition(false));
      player.setPosition(100099.0, 80.0, 100000.0);
      require(!tile.interact(player) && tile.getChamber() == 0, "distant player could load");
      player.setPosition(100079.5, 80.5, 100001.5);
      fire(world, player, 100079);
      require(tile.isPending() && tile.getChamber() == 2, "paid shot not persisted as pending/spent");
      require(!world.isAirBlock(100079, 82, 100000), "three-cell instrument missing");
      ImmersivePetroleum.logger.info("SEISMIC_AMMO_AUTHORITY_PASS buckshot=1 spentShell=1 pending=true distance=true recipe=true");
   }

   private static void verifyRecipe(WorldServer world) {
      InventoryCrafting grid = new InventoryCrafting(new Container() {
         public boolean canInteractWith(EntityPlayer player) {
            return true;
         }
      }, 3, 3);
      ItemStack scaffold = new ItemStack(IEContent.blockMetalDecoration, 1, 1);
      ItemStack barrel = IEParts.stack("gunpart_barrel");
      grid.setInventorySlotContents(0, scaffold.copy());
      grid.setInventorySlotContents(1, barrel.copy());
      grid.setInventorySlotContents(2, IEParts.stack("gunpart_hammer"));
      grid.setInventorySlotContents(3, scaffold.copy());
      grid.setInventorySlotContents(4, barrel.copy());
      grid.setInventorySlotContents(5, scaffold.copy());
      grid.setInventorySlotContents(6, IEParts.stack("component_iron"));
      grid.setInventorySlotContents(7, new ItemStack(IEContent.blockMetalDecoration, 1, 7));
      grid.setInventorySlotContents(8, IEParts.stack("component_iron"));
      ItemStack crafted = CraftingManager.getInstance().findMatchingRecipe(grid, world);
      require(
         crafted != null && crafted.getItem() == Item.getItemFromBlock(PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY) && crafted.stackSize == 1,
         "seismic recipe not craftable"
      );
   }

   private static void verifyBreak(WorldServer world) {
      FakePlayer player = player(world, 100079);
      TileEntitySeismicSurvey tile = tile(world, 100079);
      require(tile.isPending() && tile.getChamber() == 2, "pending shot did not survive real restart");
      UUID id = pendingId(tile);
      Set<Long> chunks = loadedChunks(world);
      finish(tile);

      while (tile.getRecoil() > 0) {
         world.getWorldInfo().incrementTotalWorldTime(world.getTotalWorldTime() + 1L);
         tile.updateEntity();
      }

      Set<Long> afterChunks = loadedChunks(world);
      afterChunks.removeAll(chunks);
      ImmersivePetroleum.logger
         .info("SEISMIC_CHUNK_DIAGNOSTIC before={} after={} added={}", new Object[]{chunks.size(), world.theChunkProviderServer.getLoadedChunkCount(), afterChunks});
      require(afterChunks.isEmpty(), "survey loaded terrain chunks");
      SurveyReport report = tile.getReport();
      require(report != null && !report.isMap() && report.getId().equals(id), "local deposit observation missing/identity drift");
      player.capabilities.isCreativeMode = true;

      for (int i = 0; i < 36; i++) {
         player.inventory.setInventorySlotContents(i, new ItemStack(Blocks.stone, 64));
      }

      player.inventory.currentItem = 0;
      player.setSneaking(true);
      tile.interact(player);
      require(tile.getReport() != null && tile.getChamber() == 2, "full inventory discarded buffered output");
      player.setSneaking(false);
      player.capabilities.isCreativeMode = false;
      player = player(world, 100079);
      tile.interact(player);
      require(tile.getReport() == null && count(player, PetroleumSurveyContent.ITEM_SURVEY_RESULT, -1) == 1, "report not delivered exactly once");

      for (ItemStack item : player.inventory.mainInventory) {
         if (item != null && item.getItem() == PetroleumSurveyContent.ITEM_SURVEY_RESULT) {
            require(ItemSurveyResult.readReport(item).getId().equals(id), "delivered report identity changed");
         }
      }

      player.inventory.currentItem = 1;
      tile.interact(player);
      require(tile.getChamber() == 0 && count(player, IEContent.itemBullet, 1) == 1, "spent shell conservation failed");
      player.inventory.currentItem = 2;
      tile.interact(player);
      require(count(player, PetroleumSurveyContent.ITEM_SURVEY_RESULT, -1) == 1, "repeat interaction duplicated report");
      fire(world, player, 100079);
      require(tile.isPending(), "second paid shot not started");
      NBTTagCompound paid = tile.writeState();
      SeismicSurveyProbe.PackedDropCancellation cancellation = new SeismicSurveyProbe.PackedDropCancellation(world);
      MinecraftForge.EVENT_BUS.register(cancellation);

      try {
         require(
            !PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY.removedByPlayer(world, player, 100079, 82, 100000, true),
            "canceled packed drop still removed instrument"
         );
         require(cancellation.canceled == 1, "cancellation did not exercise packed publication");
         require(tile.writeState().equals(paid), "canceled packed publication changed paid state");

         for (int i = 0; i < 3; i++) {
            require(
               world.getBlock(100079, 80 + i, 100000) == PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY && world.getBlockMetadata(100079, 80 + i, 100000) == i,
               "canceled break removed a part"
            );
         }
      } finally {
         MinecraftForge.EVENT_BUS.unregister(cancellation);
      }

      require(PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY.removedByPlayer(world, player, 100079, 82, 100000, true), "top harvest refused");
      PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY.harvestBlock(world, player, 100079, 82, 100000, 2);

      for (int var19 = 0; var19 < 3; var19++) {
         require(world.isAirBlock(100079, 80 + var19, 100000) && world.getTileEntity(100079, 80 + var19, 100000) == null, "ghost seismic part");
      }

      EntityItem dropped = dropped(world);
      require(tile.preparePlayerBreak(player), "repeat publication did not acknowledge completed ownership transfer");
      require(dropped(world) == dropped, "repeat break duplicated packed item");
      require(dropped.getEntityItem().getTagCompound().getCompoundTag("seismicState").getBoolean("pending"), "packed paid job lost on break");
      ImmersivePetroleum.logger.info("SEISMIC_RESULT_AND_PACK_PASS report=1 shell=1 duplicate=0 packedPending=true chunkLoads=0 canceled=true");
   }

   private static void verifyReform(WorldServer world) {
      FakePlayer player = player(world, 100079);
      EntityItem drop = dropped(world);
      ItemStack packed = drop.getEntityItem().copy();
      NBTTagCompound state = packed.getTagCompound().getCompoundTag("seismicState");
      UUID expected = new UUID(state.getLong("idMost"), state.getLong("idLeast"));
      place(world, player, 100079, packed);
      drop.setDead();
      TileEntitySeismicSurvey restored = tile(world, 100079);
      require(restored.isPending() && pendingId(restored).equals(expected), "packed job failed to restore");
      finish(restored);
      require(restored.getReport() != null && restored.getReport().getId().equals(expected), "packed scan changed identity");
      ReservoirNoiseFieldV1 field = new ReservoirNoiseFieldV1(world.getSeed());
      int scanX = 100080;

      while (field.sample(scanX, 100000) >= 0.0 && scanX < 100207) {
         scanX++;
      }

      require(field.sample(scanX, 100000) < 0.0, "outside map fixture not found");
      world.getChunkFromChunkCoords(scanX >> 4, 6250);
      clear(world, scanX);
      player = player(world, scanX);
      place(world, player, scanX, new ItemStack(PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY));
      fire(world, player, scanX);
      int chunks = world.theChunkProviderServer.getLoadedChunkCount();
      TileEntitySeismicSurvey mapTile = tile(world, scanX);
      int ticks = finish(mapTile);
      require(world.theChunkProviderServer.getLoadedChunkCount() == chunks, "map scan loaded terrain chunks");
      SurveyReport map = mapTile.getReport();
      require(map != null && map.isMap(), "outside scan did not produce 65x65 map");
      require(map.write().getByteArray("map").length == 4225, "scan dimensions mismatch");
      int deposits = 0;

      for (int i = 0; i < 4225; i++) {
         if (map.hasDeposit(i)) {
            deposits++;
            require(field.sample(map.getX() + i % 65 - 32, map.getZ() + i / 65 - 32) >= 0.0, "false reservoir outside noise field");
         }
      }

      require(SurveyReport.read(map.write()).write().equals(map.write()), "map NBT not stable");
      ImmersivePetroleum.logger
         .info("SEISMIC_MAP_RUNTIME_PASS cells=4225 deposits={} updates={} chunkLoads=0 packedResume=true", new Object[]{deposits, ticks});
   }

   private static void clear(WorldServer world, int x) {
      for (int i = 0; i < 3; i++) {
         world.setBlockToAir(x, 80 + i, 100000);
      }
   }

   private static void place(WorldServer world, FakePlayer player, int x, ItemStack stack) {
      ItemBlockSeismicSurvey item = (ItemBlockSeismicSurvey)Item.getItemFromBlock(PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY);
      require(item.placeBlockAt(stack, player, world, x, 80, 100000, 1, 0.5F, 0.5F, 0.5F, 0), "seismic placement failed");

      for (int i = 0; i < 3; i++) {
         require(
            world.getBlockMetadata(x, 80 + i, 100000) == i && world.getTileEntity(x, 80 + i, 100000) instanceof TileEntitySeismicSurvey, "seismic part identity"
         );
      }
   }

   private static void fire(WorldServer world, FakePlayer player, int x) {
      TileEntitySeismicSurvey tile = tile(world, x);
      player.inventory.currentItem = 8;
      player.inventory.setInventorySlotContents(8, PetroleumSurveyContent.ammunition(false));
      require(tile.interact(player) && tile.getChamber() == 1, "buckshot loading failed");
      require(player.inventory.getStackInSlot(8) == null, "buckshot not consumed");
      require(tile.interact(player) && tile.isPending(), "empty-hand firing failed");
      UUID id = pendingId(tile);
      tile.interact(player);
      require(pendingId(tile).equals(id) && tile.getChamber() == 2, "duplicate use restarted paid shot");
   }

   private static UUID pendingId(TileEntitySeismicSurvey tile) {
      NBTTagCompound state = tile.writeState();
      return new UUID(state.getLong("idMost"), state.getLong("idLeast"));
   }

   private static int finish(TileEntitySeismicSurvey tile) {
      int ticks = 0;

      while (tile.isPending() && ticks++ < 100000) {
         tile.getWorldObj().getWorldInfo().incrementTotalWorldTime(tile.getWorldObj().getTotalWorldTime() + 1L);
         tile.updateEntity();
      }

      require(!tile.isPending() && !tile.isQuarantined() && tile.getReport() != null, "survey did not complete: " + tile.getFailure());
      return ticks;
   }

   private static TileEntitySeismicSurvey tile(WorldServer world, int x) {
      TileEntity tile = world.getTileEntity(x, 80, 100000);
      require(tile instanceof TileEntitySeismicSurvey, "master tile missing");
      return (TileEntitySeismicSurvey)tile;
   }

   private static Set<Long> loadedChunks(WorldServer world) {
      Set<Long> result = new HashSet<>();

      for (Object raw : world.theChunkProviderServer.loadedChunks) {
         Chunk chunk = (Chunk)raw;
         result.add((long)chunk.xPosition << 32 ^ chunk.zPosition & 4294967295L);
      }

      return result;
   }

   private static int count(FakePlayer player, Item item, int meta) {
      int amount = 0;

      for (ItemStack stack : player.inventory.mainInventory) {
         if (stack != null && stack.getItem() == item && (meta < 0 || stack.getItemDamage() == meta)) {
            amount += stack.stackSize;
         }
      }

      return amount;
   }

   private static EntityItem dropped(WorldServer world) {
      List<?> items = world.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(100077.0, 78.0, 99998.0, 100082.0, 85.0, 100003.0));
      EntityItem found = null;

      for (Object value : items) {
         EntityItem item = (EntityItem)value;
         if (!item.isDead && item.getEntityItem().getItem() == Item.getItemFromBlock(PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY)) {
            require(found == null, "multiple packed seismic items");
            found = item;
         }
      }

      require(found != null, "packed seismic item missing");
      return found;
   }

   private static void require(boolean condition, String detail) {
      if (!condition) {
         throw new IllegalStateException("Seismic survey probe: " + detail);
      }
   }

   public static final class PackedDropCancellation {
      private final WorldServer world;
      private int canceled;

      PackedDropCancellation(WorldServer world) {
         this.world = world;
      }

      @SubscribeEvent
      public void onJoin(EntityJoinWorldEvent event) {
         if (event.world == this.world
            && event.entity instanceof EntityItem
            && ((EntityItem)event.entity).getEntityItem().getItem() == Item.getItemFromBlock(PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY)) {
            event.setCanceled(true);
            this.canceled++;
         }
      }
   }
}
