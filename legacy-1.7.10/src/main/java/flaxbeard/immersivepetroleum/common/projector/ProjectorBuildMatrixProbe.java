package flaxbeard.immersivepetroleum.common.projector;

import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import java.util.UUID;
import net.minecraft.item.ItemStack;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.world.BlockEvent.PlaceEvent;

public final class ProjectorBuildMatrixProbe {
   private static final String[] IDS = new String[]{"IP:Pumpjack", "IP:DistillationTower", "IP:Derrick", "IP:OilTank", "IP:Hydrotreater", "IP:CokerUnit"};

   private ProjectorBuildMatrixProbe() {
   }

   public static void verify(WorldServer world) {
      int previous = PetroleumConfig.projectorChecksPerTick;
      int total = 0;

      try {
         PetroleumConfig.projectorChecksPerTick = 7;

         for (int family = 0; family < IDS.length; family++) {
            total += build(world, family);
         }
      } finally {
         PetroleumConfig.projectorChecksPerTick = previous;
      }

      require(total == 956, "native family material total changed");
      ImmersivePetroleum.logger.info("PROJECTOR_BUILD_MATRIX_PASS families=6 cells=956 budget=7 idempotent=true inventoryUnchanged=true");
   }

   private static int build(WorldServer world, int family) {
      int ax = 164352 + family * 64;
      int ay = 170;
      int az = 165376;

      for (int x = ax - 10 >> 4; x <= ax + 10 >> 4; x++) {
         for (int z = az - 10 >> 4; z <= az + 10 >> 4; z++) {
            world.getChunkFromChunkCoords(x, z);
         }
      }

      FakePlayer player = new FakePlayer(world, new GameProfile(new UUID(45437L, family + 1), "[IPProjectorMatrix]"));
      player.capabilities.isCreativeMode = true;
      player.setPosition(ax + 0.5, ay, az + 0.5);
      ItemStack projector = new ItemStack(PetroleumProjectorContent.ITEM_PROJECTOR);
      ProjectorSettings settings = new ProjectorSettings(
         5062996L, family + 1, 0, IDS[family], family % 4, family % 2 == 1, true, true, world.provider.dimensionId, ax, ay, az, -1
      );
      ItemProjector.save(projector, settings);
      player.inventory.currentItem = 0;
      player.inventory.setInventorySlotContents(0, projector);
      ItemStack original = projector.copy();
      ProjectorTemplate template = ProjectorCatalog.get(IDS[family]);
      require(template != null && template.exact, "missing native exact template");
      ProjectorTransform transform = new ProjectorTransform(template.sizeX, template.sizeY, template.sizeZ, settings.rotation, settings.mirrored);

      for (ProjectorTemplate.Cell c : template.cells) {
         require(world.isAirBlock(ax + transform.localX(c.x, c.z), ay + c.y, az + transform.localZ(c.x, c.z)), "fixture occupied");
      }

      ProjectorBuildMatrixProbe.Counter counter = new ProjectorBuildMatrixProbe.Counter(player);
      MinecraftForge.EVENT_BUS.register(counter);

      try {
         require(ProjectorCreativeBuild.begin(player, projector, settings), "native creative admission failed");
         advance(template, counter);
         require(counter.calls == template.cells.size(), "not every native cell published one event");

         for (ProjectorTemplate.Cell c : template.cells) {
            require(
               c.matches(world, ax + transform.localX(c.x, c.z), ay + c.y, az + transform.localZ(c.x, c.z)), "native placement does not match formation rule"
            );
         }

         int before = counter.calls;
         require(ProjectorCreativeBuild.begin(player, projector, settings), "completed job not retired");
         advance(template, counter);
         require(counter.calls == before, "repeating correct template published blocks again");
         require(ItemStack.areItemStacksEqual(original, projector) && player.getCurrentEquippedItem() == projector, "creative build consumed or changed held owner");
      } finally {
         ProjectorCreativeBuild.cancel(player);
         MinecraftForge.EVENT_BUS.unregister(counter);
      }

      return template.cells.size();
   }

   private static void advance(ProjectorTemplate template, ProjectorBuildMatrixProbe.Counter counter) {
      for (int tick = 0; tick < (template.cells.size() + 6) / 7 + 1; tick++) {
         int before = counter.calls;
         ProjectorCreativeBuild.tick();
         require(counter.calls - before <= 7, "creative tick exceeded the configured work budget");
      }
   }

   private static void require(boolean condition, String reason) {
      if (!condition) {
         throw new IllegalStateException("PROJECTOR_BUILD_MATRIX_FAIL " + reason);
      }
   }

   public static final class Counter {
      final FakePlayer player;
      int calls;

      Counter(FakePlayer player) {
         this.player = player;
      }

      @SubscribeEvent
      public void placed(PlaceEvent event) {
         if (event.player == this.player) {
            this.calls++;
            ProjectorCreativeBuild.tick();
         }
      }
   }
}
