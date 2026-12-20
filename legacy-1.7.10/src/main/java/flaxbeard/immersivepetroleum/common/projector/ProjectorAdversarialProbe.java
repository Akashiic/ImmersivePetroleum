package flaxbeard.immersivepetroleum.common.projector;

import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.world.BlockEvent.PlaceEvent;

public final class ProjectorAdversarialProbe {
   private ProjectorAdversarialProbe() {
   }

   public static void verify(WorldServer world) {
      List<String> failures = new ArrayList<>();

      for (int mode = 0; mode < 10; mode++) {
         placement(world, mode, failures);
      }

      verifyOwnerEnvelope(world, failures);
      if (!failures.isEmpty()) {
         throw new IllegalStateException("PROJECTOR_ADVERSARIAL_FAIL " + failures);
      } else {
         ImmersivePetroleum.logger
            .info(
               "PROJECTOR_ADVERSARIAL_PASS eventFailureRestore=true foreignReplacementPreserved=true ownerChangeRejected=true inventoryPreserved=true editPermission=true malformedSettingsRetained=true"
            );
      }
   }

   private static void placement(WorldServer world, int mode, List<String> failures) {
      int ax = 161024 + mode * 64;
      int ay = 220;
      int az = 161024;

      for (int cx = ax - 8 >> 4; cx <= ax + 8 >> 4; cx++) {
         for (int cz = az - 8 >> 4; cz <= az + 8 >> 4; cz++) {
            world.getChunkFromChunkCoords(cx, cz);
         }
      }

      ProjectorAdversarialProbe.Actor actor = new ProjectorAdversarialProbe.Actor(world, mode);
      actor.capabilities.isCreativeMode = true;
      actor.setPosition(ax + 0.5, ay, az + 0.5);
      ItemStack item = new ItemStack(PetroleumProjectorContent.ITEM_PROJECTOR);
      ProjectorSettings settings = new ProjectorSettings(44257L, mode + 1, 0, "IP:Derrick", 0, false, true, true, 0, ax, ay, az, -1);
      ItemProjector.save(item, settings);
      actor.inventory.currentItem = 0;
      actor.inventory.setInventorySlotContents(0, item);
      ProjectorTemplate template = ProjectorCatalog.get(settings.multiblock);
      ProjectorTemplate.Cell cell = template.cells.get(0);
      ProjectorTransform transform = new ProjectorTransform(template.sizeX, template.sizeY, template.sizeZ, 0, false);
      int x = ax + transform.localX(cell.x, cell.z);
      int y = ay + cell.y;
      int z = az + transform.localZ(cell.x, cell.z);
      if (!world.isAirBlock(x, y, z)) {
         throw new IllegalStateException("Projector scratch cell occupied");
      } else {
         TileEntityChest chest = null;
         if (mode == 3) {
            world.setBlock(x, y, z, Blocks.chest, 0, 2);
            chest = (TileEntityChest)world.getTileEntity(x, y, z);
            chest.setInventorySlotContents(0, new ItemStack(Items.diamond, 7));
         }

         actor.deny = mode == 4;
         ProjectorAdversarialProbe.Listener listener = new ProjectorAdversarialProbe.Listener(world, actor, item, settings, mode);
         int previousBudget = PetroleumConfig.projectorChecksPerTick;
         MinecraftForge.EVENT_BUS.register(listener);

         try {
            PetroleumConfig.projectorChecksPerTick = 1;
            if (!ProjectorCreativeBuild.begin(actor, item, settings)) {
               throw new IllegalStateException("Projector fixture job rejected");
            }

            ProjectorCreativeBuild.tick();
            if (mode != 3 && mode != 4 && listener.calls != 1) {
               failures.add("event-not-exercised-" + mode);
            }

            if ((mode == 0 || mode == 2 || mode == 4 || mode == 5 || mode == 6 || mode == 8) && !world.isAirBlock(x, y, z)) {
               failures.add("unexpected-owned-block-" + mode);
            }

            if (mode == 1 && world.getBlock(x, y, z) != Blocks.diamond_block) {
               failures.add("foreign-block-overwritten");
            }

            if (mode == 3
               && (
                  world.getTileEntity(x, y, z) != chest
                     || chest.getStackInSlot(0) == null
                     || chest.getStackInSlot(0).getItem() != Items.diamond
                     || chest.getStackInSlot(0).stackSize != 7
               )) {
               failures.add("inventory-changed");
            }

            if ((mode == 3 || mode == 4) && listener.calls != 0) {
               failures.add("forbidden-event-" + mode);
            }

            if (mode == 7) {
               TileEntity raw = world.getTileEntity(x, y, z);
               if (!(raw instanceof TileEntityChest)
                  || ((TileEntityChest)raw).getStackInSlot(0) == null
                  || ((TileEntityChest)raw).getStackInSlot(0).getItem() != Items.diamond
                  || ((TileEntityChest)raw).getStackInSlot(0).stackSize != 9) {
                  failures.add("foreign-inventory-not-preserved");
               }
            }

            if (mode == 9 && !cell.matches(world, x, y, z)) {
               failures.add("ordinary-placement-not-confirmed");
            }
         } finally {
            ProjectorCreativeBuild.cancel(actor);
            MinecraftForge.EVENT_BUS.unregister(listener);
            PetroleumConfig.projectorChecksPerTick = previousBudget;
         }
      }
   }

   private static void verifyOwnerEnvelope(WorldServer world, List<String> failures) {
      ProjectorAdversarialProbe.Actor actor = new ProjectorAdversarialProbe.Actor(world, 42);
      ItemStack item = new ItemStack(PetroleumProjectorContent.ITEM_PROJECTOR);
      actor.inventory.currentItem = 0;
      actor.inventory.setInventorySlotContents(0, item);
      ItemProjector.initialize(item, world);
      ProjectorSettings original = ItemProjector.settings(item);
      NBTTagCompound settings = item.getTagCompound().getCompoundTag("petroleumProjector");
      settings.setString("unknownFutureField", "must survive");
      NBTTagCompound before = (NBTTagCompound)item.getTagCompound().copy();
      PetroleumProjectorContent.ITEM_PROJECTOR.onUpdate(item, world, actor, 0, true);
      if (ItemProjector.settings(item) != null || !before.equals(item.getTagCompound())) {
         failures.add("opaque-settings-overwritten");
      }

      ProjectorMessage action = new ProjectorMessage(original, 0, 1, "IP:Derrick", 2, false, -1);
      if (PetroleumProjectorContent.ITEM_PROJECTOR.apply(actor, action) || !before.equals(item.getTagCompound())) {
         failures.add("opaque-settings-edited");
      }

      item.getTagCompound().setString("petroleumProjector", "opaque string");
      before = (NBTTagCompound)item.getTagCompound().copy();
      ItemProjector.initialize(item, world);
      if (!before.equals(item.getTagCompound())) {
         failures.add("wrong-type-settings-overwritten");
      }
   }

   public static final class Actor extends FakePlayer {
      boolean deny;

      Actor(WorldServer world, int mode) {
         super(world, new GameProfile(new UUID(56801L, mode + 1), "[IPProjectorAudit]"));
      }

      public boolean canPlayerEdit(int x, int y, int z, int side, ItemStack item) {
         return !this.deny && super.canPlayerEdit(x, y, z, side, item);
      }
   }

   public static final class Listener {
      final WorldServer world;
      final ProjectorAdversarialProbe.Actor actor;
      final ItemStack held;
      final ProjectorSettings settings;
      final int mode;
      int calls;

      Listener(WorldServer world, ProjectorAdversarialProbe.Actor actor, ItemStack held, ProjectorSettings settings, int mode) {
         this.world = world;
         this.actor = actor;
         this.held = held;
         this.settings = settings;
         this.mode = mode;
      }

      @SubscribeEvent
      public void place(PlaceEvent event) {
         if (event.world == this.world && event.player == this.actor) {
            this.calls++;
            ProjectorCreativeBuild.tick();
            if (this.mode == 0) {
               throw new IllegalStateException("PROJECTOR_PROBE_EXPECTED_EVENT_FAILURE");
            } else if (this.mode == 1) {
               this.world.setBlock(event.x, event.y, event.z, Blocks.diamond_block, 0, 2);
               throw new IllegalStateException("PROJECTOR_PROBE_EXPECTED_AFTER_REPLACEMENT");
            } else {
               if (this.mode == 2) {
                  ItemProjector.save(
                     this.held,
                     this.settings
                        .edit(this.settings.multiblock, 1, false, true, true, this.settings.dimension, this.settings.x, this.settings.y, this.settings.z, -1)
                  );
               }

               if (this.mode == 5) {
                  event.blockSnapshot.replacedBlock = Blocks.gold_block;
                  event.setCanceled(true);
               }

               if (this.mode == 6) {
                  ItemProjector.save(
                     this.held,
                     new ProjectorSettings(
                        this.settings.tokenHigh,
                        this.settings.tokenLow,
                        this.settings.revision,
                        this.settings.multiblock,
                        this.settings.rotation,
                        this.settings.mirrored,
                        true,
                        true,
                        this.settings.dimension,
                        this.settings.x + 1,
                        this.settings.y,
                        this.settings.z,
                        -1
                     )
                  );
               }

               if (this.mode == 7) {
                  this.world.setBlock(event.x, event.y, event.z, Blocks.chest, 0, 2);
                  ((TileEntityChest)this.world.getTileEntity(event.x, event.y, event.z)).setInventorySlotContents(0, new ItemStack(Items.diamond, 9));
                  event.setCanceled(true);
               }

               if (this.mode == 8) {
                  this.actor.capabilities.isCreativeMode = false;
               }
            }
         }
      }
   }
}
