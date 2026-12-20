package flaxbeard.immersivepetroleum.common.projector;

import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityFluidPipe;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import java.util.List;
import java.util.UUID;
import net.minecraft.block.BlockSlab;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.world.BlockEvent.PlaceEvent;

public final class ProjectorProbe {
   public static final String PROPERTY = "immersivepetroleum.projectorProbe";
   private static final int X = 100079;
   private static final int Y = 80;
   private static final int Z = 100000;
   private static final String[] IP = new String[]{"IP:Pumpjack", "IP:DistillationTower", "IP:Derrick", "IP:OilTank", "IP:Hydrotreater", "IP:CokerUnit"};

   private ProjectorProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.projectorProbe", "").trim();
      if (!mode.isEmpty()) {
         WorldServer world = server.worldServerForDimension(0);
         load(world, 100079, 100000, 16);
         if ("write".equals(mode)) {
            write(world);
         } else if ("verify-break".equals(mode)) {
            verify(world);
         } else {
            if (!"verify-reform".equals(mode)) {
               throw new IllegalArgumentException("projector probe mode");
            }

            creative(world);
            ProjectorAdversarialProbe.verify(world);
            ProjectorBuildMatrixProbe.verify(world);
         }

         world.perWorldStorage.saveAllData();
         ImmersivePetroleum.logger.info("PROJECTOR_PROBE_PASS mode={} master={},{},{}", new Object[]{mode, 100079, 80, 100000});
         server.initiateShutdown();
      }
   }

   private static void load(WorldServer w, int x, int z, int radius) {
      for (int cx = x - radius >> 4; cx <= x + radius >> 4; cx++) {
         for (int cz = z - radius >> 4; cz <= z + radius >> 4; cz++) {
            w.getChunkFromChunkCoords(cx, cz);
         }
      }
   }

   private static FakePlayer player(WorldServer w) {
      FakePlayer p = FakePlayerFactory.get(w, new GameProfile(new UUID(43826L, 2337L), "[IPProjectorProbe]"));

      for (int i = 0; i < p.inventory.getSizeInventory(); i++) {
         p.inventory.setInventorySlotContents(i, null);
      }

      p.inventory.currentItem = 0;
      p.capabilities.isCreativeMode = false;
      p.setPosition(100079.5, 80.0, 99998.0);
      p.rotationYaw = 0.0F;
      return p;
   }

   private static void write(WorldServer w) {
      require(PetroleumConfig.enableProjector, "disabled config");
      InventoryCrafting grid = new InventoryCrafting(new Container() {
         public boolean canInteractWith(EntityPlayer p) {
            return true;
         }
      }, 3, 3);
      grid.setInventorySlotContents(0, new ItemStack(Blocks.glass));
      grid.setInventorySlotContents(3, new ItemStack(Items.iron_ingot));
      grid.setInventorySlotContents(7, new ItemStack(Items.iron_ingot));
      grid.setInventorySlotContents(4, new ItemStack(IEContent.blockMetalDevice2, 1, 3));
      grid.setInventorySlotContents(8, new ItemStack(IEContent.blockWoodenDecoration, 1, 0));
      ItemStack item = CraftingManager.getInstance().findMatchingRecipe(grid, w);
      require(item != null && item.getItem() == PetroleumProjectorContent.ITEM_PROJECTOR, "survival recipe");
      FakePlayer p = player(w);
      p.inventory.setInventorySlotContents(0, item);
      ItemProjector.initialize(item, w);
      ProjectorSettings s = ItemProjector.settings(item);
      ProjectorMessage configure = new ProjectorMessage(s, 0, 0, "IP:Derrick", 1, true, -1);
      require(PetroleumProjectorContent.ITEM_PROJECTOR.apply(p, configure), "server configuration");
      require(!PetroleumProjectorContent.ITEM_PROJECTOR.apply(p, configure), "replayed revision accepted");
      s = ItemProjector.settings(item);
      ProjectorMessage turn = new ProjectorMessage(s, 0, 1, s.multiblock, 2, s.mirrored, -1);
      p.inventory.currentItem = 1;
      require(!PetroleumProjectorContent.ITEM_PROJECTOR.apply(p, turn), "wrong slot accepted");
      p.inventory.currentItem = 0;
      w.setBlock(100079, 79, 100000, Blocks.stone, 0, 2);
      p.setPosition(100179.0, 80.0, 100000.0);
      require(!PetroleumProjectorContent.ITEM_PROJECTOR.onItemUse(item, p, w, 100079, 79, 100000, 1, 0.5F, 1.0F, 0.5F), "distant pin accepted");
      p.setPosition(100079.5, 80.0, 99998.0);
      require(PetroleumProjectorContent.ITEM_PROJECTOR.onItemUse(item, p, w, 100079, 79, 100000, 1, 0.5F, 1.0F, 0.5F), "server pin");
      s = ItemProjector.settings(item);
      require(s.pinned && s.dimension == 0 && s.rotation == 1 && s.mirrored, "pin state");
      require(!ProjectorCreativeBuild.begin(p, item, s), "survival creative placement allowed");
      drop(w, item);
      p.inventory.setInventorySlotContents(0, null);
      ImmersivePetroleum.logger
         .info("PROJECTOR_SURVIVAL_PASS recipe=true token=true replayRejected=true wrongSlotRejected=true distantPinRejected=true survivalBuildRejected=true");
   }

   private static void verify(WorldServer w) {
      EntityItem entity = dropped(w);
      require(entity != null, "persisted item missing");
      ItemStack item = entity.getEntityItem();
      ProjectorSettings s = ItemProjector.settings(item);
      require(s != null && s.pinned && s.rotation == 1 && s.mirrored, "settings restart");
      int total = 0;
      boolean covered = false;
      boolean topSlab = false;

      for (int machine = 0; machine < IP.length; machine++) {
         ProjectorTemplate template = ProjectorCatalog.get(IP[machine]);
         require(template != null && template.exact, "IP formation adapter missing " + IP[machine]);
         int ax = 100143 + machine * 32;
         int az = 100064;
         load(w, ax, az, 16);
         ProjectorTransform transform = new ProjectorTransform(template.sizeX, template.sizeY, template.sizeZ, 1, true);

         for (ProjectorTemplate.Cell cell : template.cells) {
            int x = ax + transform.localX(cell.x, cell.z);
            int y = 80 + cell.y;
            int z = az + transform.localZ(cell.x, cell.z);
            require(
               w.setBlock(x, y, z, cell.block, cell.worldMeta, 2) || w.getBlock(x, y, z) == cell.block && w.getBlockMetadata(x, y, z) == cell.worldMeta,
               "material fixture placement"
            );
            require(cell.matches(w, x, y, z), "actual formation material refused " + template.id + " " + cell.x + "," + cell.y + "," + cell.z);
            total++;
            if (!covered && w.getTileEntity(x, y, z) instanceof TileEntityFluidPipe) {
               TileEntityFluidPipe pipe = (TileEntityFluidPipe)w.getTileEntity(x, y, z);
               pipe.scaffoldCovering = new ItemStack(Blocks.stone);
               require(!cell.matches(w, x, y, z), "covered pipe certified");
               pipe.scaffoldCovering = null;
               require(cell.matches(w, x, y, z), "clean pipe rejected");
               covered = true;
            }

            if (!topSlab && cell.block instanceof BlockSlab && (cell.worldMeta & 8) != 0) {
               w.setBlockMetadataWithNotify(x, y, z, cell.worldMeta & 7, 2);
               require(!cell.matches(w, x, y, z), "bottom item slab certified as top world slab");
               w.setBlockMetadataWithNotify(x, y, z, cell.worldMeta, 2);
               topSlab = true;
            }
         }

         for (ProjectorTemplate.Cell cell : template.cells) {
            w.setBlockToAir(ax + transform.localX(cell.x, cell.z), 80 + cell.y, az + transform.localZ(cell.x, cell.z));
         }
      }

      require(covered && topSlab, "adversarial material cases absent");
      NBTTagCompound bad = s.write();
      bad.setInteger("rotation", 99);
      ItemStack corrupt = item.copy();
      corrupt.getTagCompound().setTag("petroleumProjector", bad);
      require(ItemProjector.settings(corrupt) == null, "invalid NBT rotation accepted");
      ImmersivePetroleum.logger
         .info(
            "PROJECTOR_MATERIAL_PASS families=6 actualFormationRules=true cells={} coveredPipeRejected=true topSlabStrict=true restart=true",
            new Object[]{total}
         );
   }

   private static void creative(WorldServer w) {
      EntityItem entity = dropped(w);
      require(entity != null, "saved projector missing");
      ItemStack item = entity.getEntityItem().copy();
      FakePlayer p = player(w);
      p.capabilities.isCreativeMode = true;
      p.inventory.setInventorySlotContents(0, item);
      ProjectorSettings old = ItemProjector.settings(item);
      int ax = 100399;
      int az = 100064;
      load(w, ax, az, 8);
      p.setPosition(ax + 0.5, 80.0, az + 0.5);
      ProjectorSettings s = old.edit("IP:Derrick", 2, true, true, true, 0, ax, 80, az, -1);
      ItemProjector.save(item, s);
      ProjectorTemplate template = ProjectorCatalog.get(s.multiblock);
      ProjectorTransform transform = new ProjectorTransform(template.sizeX, template.sizeY, template.sizeZ, s.rotation, s.mirrored);

      for (ProjectorTemplate.Cell cell : template.cells) {
         w.setBlockToAir(ax + transform.localX(cell.x, cell.z), 80 + cell.y, az + transform.localZ(cell.x, cell.z));
      }

      int oldBudget = PetroleumConfig.projectorChecksPerTick;
      ProjectorProbe.CancelOnePlace cancel = new ProjectorProbe.CancelOnePlace(w);
      MinecraftForge.EVENT_BUS.register(cancel);

      try {
         PetroleumConfig.projectorChecksPerTick = 3;
         require(ProjectorCreativeBuild.begin(p, item, s), "creative start");
         ProjectorCreativeBuild.tick();
         int placed = matching(w, template, transform, ax, 80, az);
         require(cancel.canceled == 1 && placed <= 2, "tick budget/reentry/canceled placement");

         for (int i = 0; i < template.cells.size(); i++) {
            ProjectorCreativeBuild.tick();
         }

         require(matching(w, template, transform, ax, 80, az) == template.cells.size() - 1, "creative placement/event conservation");
      } finally {
         MinecraftForge.EVENT_BUS.unregister(cancel);
         PetroleumConfig.projectorChecksPerTick = oldBudget;
         ProjectorCreativeBuild.clear();
      }

      ProjectorTemplate.Cell var24 = template.cells.get(0);
      int var25 = ax + transform.localX(var24.x, var24.z);
      int fy = 80 + var24.y;
      int fz = az + transform.localZ(var24.x, var24.z);
      w.setBlockToAir(var25, fy, fz);
      require(ProjectorCreativeBuild.begin(p, item, s), "distance cancellation start");
      p.setPosition(ax + 100, 80.0, az);
      ProjectorCreativeBuild.tick();
      require(w.isAirBlock(var25, fy, fz), "creative continued beyond distance");
      p.setPosition(ax + 0.5, 80.0, az + 0.5);
      require(ProjectorCreativeBuild.begin(p, item, s), "distance cancellation left job behind");
      ProjectorCreativeBuild.clear();
      int bx = 160008;
      int bz = 160008;
      require(!w.getChunkProvider().chunkExists(bx >> 4, bz >> 4), "boundary preloaded");
      p.setPosition(bx + 0.5, 220.0, bz + 0.5);
      ProjectorSettings boundary = s.edit("IP:Derrick", 0, false, true, true, 0, bx, 220, bz, -1);
      ItemProjector.save(item, boundary);
      require(ProjectorCreativeBuild.begin(p, item, boundary), "waiting creative start");
      ProjectorCreativeBuild.tick();
      require(!w.getChunkProvider().chunkExists(bx >> 4, bz >> 4), "creative force-loaded chunk");
      w.getChunkFromChunkCoords(bx >> 4, bz >> 4);

      for (int i = 0; i < template.cells.size(); i++) {
         ProjectorCreativeBuild.tick();
      }

      require(matching(w, template, new ProjectorTransform(5, 8, 5, 0, false), bx, 220, bz) == template.cells.size(), "creative did not resume");
      ProjectorCreativeBuild.clear();
      ImmersivePetroleum.logger
         .info("PROJECTOR_CREATIVE_PASS budget=3 placeEventCanceled=1 reentryBlocked=true distanceCanceled=true chunkLoads=0 resumed=true");
   }

   private static int matching(WorldServer w, ProjectorTemplate template, ProjectorTransform t, int ax, int ay, int az) {
      int count = 0;

      for (ProjectorTemplate.Cell c : template.cells) {
         if (c.matches(w, ax + t.localX(c.x, c.z), ay + c.y, az + t.localZ(c.x, c.z))) {
            count++;
         }
      }

      return count;
   }

   private static void drop(WorldServer w, ItemStack item) {
      require(w.spawnEntityInWorld(new EntityItem(w, 100079.5, 80.5, 100000.5, item.copy())), "settings item publication");
   }

   private static EntityItem dropped(WorldServer w) {
      List<?> list = w.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(100076.0, 77.0, 99997.0, 100083.0, 84.0, 100004.0));
      EntityItem found = null;

      for (Object raw : list) {
         EntityItem e = (EntityItem)raw;
         if (!e.isDead && e.getEntityItem().getItem() == PetroleumProjectorContent.ITEM_PROJECTOR) {
            require(found == null, "duplicated projector");
            found = e;
         }
      }

      return found;
   }

   private static void require(boolean condition, String reason) {
      if (!condition) {
         throw new IllegalStateException("PROJECTOR_PROBE_FAIL " + reason);
      }
   }

   public static final class CancelOnePlace {
      final WorldServer world;
      public int canceled;

      public CancelOnePlace(WorldServer world) {
         this.world = world;
      }

      @SubscribeEvent
      public void place(PlaceEvent event) {
         if (event.world == this.world && this.canceled == 0) {
            this.canceled++;
            event.setCanceled(true);
            ProjectorCreativeBuild.tick();
         }
      }
   }
}
