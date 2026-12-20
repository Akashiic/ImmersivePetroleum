package flaxbeard.immersivepetroleum.common.placement;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.flarestack.TileEntityFlarestack;
import flaxbeard.immersivepetroleum.common.gasgenerator.TileEntityGasGenerator;
import flaxbeard.immersivepetroleum.common.lubrication.LubricationWorldData;
import flaxbeard.immersivepetroleum.common.tile.TileEntityAutoLubricator;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IWorldAccess;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.world.BlockEvent.MultiPlaceEvent;
import net.minecraftforge.event.world.BlockEvent.PlaceEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidHandler;

public final class OwnedPlacementProbe {
   private static final int X = 120064;
   private static final int Y = 220;
   private static final int Z = 120064;

   private OwnedPlacementProbe() {
   }

   public static void verify(WorldServer world, EntityPlayer player, ItemStack packed, int height) {
      for (int cx = 7503; cx <= 7504; cx++) {
         for (int cz = 7503; cz <= 7504; cz++) {
            world.getChunkFromChunkCoords(cx, cz);
         }
      }

      for (int dx = 0; dx <= 2; dx += 2) {
         for (int dy = -1; dy < height; dy++) {
            require(world.isAirBlock(120064 + dx, 220 + dy, 120064), "fixture collision");
         }
      }

      int slot = player.inventory.currentItem;
      ItemStack held = player.getCurrentEquippedItem();
      double px = player.posX;
      double py = player.posY;
      double pz = player.posZ;
      float yaw = player.rotationYaw;
      Block block = Block.getBlockFromItem(packed.getItem());
      int escrow = LubricationWorldData.get(world).pendingDrops();
      require(packed.hasTagCompound(), "packed fluid fixture missing");

      try {
         player.setPosition(120064.5, 220.5, 120065.5);
         require(
            world.setBlock(120064, 219, 120064, Blocks.stone, 0, 2) && world.setBlock(120066, 219, 120064, Blocks.stone, 0, 2),
            "fixture support"
         );
         ItemStack foreign = packed.copy();
         player.inventory.setInventorySlotContents(slot, foreign);
         BlockSnapshot sentinel = BlockSnapshot.getBlockSnapshot(world, 120064, 219, 120064, 3);
         world.capturedBlockSnapshots.add(sentinel);
         world.captureBlockSnapshots = true;

         try {
            require(
               !foreign.getItem().onItemUse(foreign, player, world, 120064, 219, 120064, 1, 0.5F, 0.5F, 0.5F)
                  && world.capturedBlockSnapshots.size() == 1
                  && world.capturedBlockSnapshots.get(0) == sentinel
                  && world.captureBlockSnapshots,
               "external snapshot ownership"
            );
         } finally {
            world.capturedBlockSnapshots.clear();
            world.captureBlockSnapshots = false;
         }

         for (int mode = 0; mode < 6; mode++) {
            ItemStack source = packed.copy();
            player.inventory.setInventorySlotContents(slot, source);
            OwnedPlacementProbe.Listener listener = new OwnedPlacementProbe.Listener(world, player, source, block, height, mode);
            MinecraftForge.EVENT_BUS.register(listener);
            world.addWorldAccess(listener);

            boolean accepted;
            try {
               accepted = ForgeHooks.onPlaceItemIntoWorld(source, player, world, 120064, 219, 120064, 1, 0.5F, 0.5F, 0.5F);
            } finally {
               world.removeWorldAccess(listener);
               MinecraftForge.EVENT_BUS.unregister(listener);
            }

            require(listener.calls == 1, "native event missing or duplicated mode=" + mode);
            require(listener.failure == null, listener.failure == null ? "callback" : listener.failure);
            require(world.capturedBlockSnapshots.isEmpty() && !world.captureBlockSnapshots && !world.restoringBlockSnapshots, "native capture leaked");
            if (mode < 4) {
               require(!accepted && ItemStack.areItemStacksEqual(source, packed), "canceled item changed mode=" + mode);
               require(mode == 2 ? player.getCurrentEquippedItem() == listener.replacement : player.getCurrentEquippedItem() == source, "held slot overwritten");
               require(
                  world.getBlock(120064, 220, 120064) == (mode == 3 ? Blocks.diamond_block : Blocks.air),
                  "canceled cell ownership mode=" + mode
               );

               for (int dy = 1; dy < height; dy++) {
                  require(world.isAirBlock(120064, 220 + dy, 120064), "upper rollback");
               }

               require(drops(world).isEmpty() && LubricationWorldData.get(world).pendingDrops() == escrow, "canceled packed resource publication");
               if (mode == 3) {
                  world.setBlockToAir(120064, 220, 120064);
               }
            } else {
               require(accepted && source.stackSize == 0, "survival item refund after accepted publication");
               if (mode == 4) {
                  require(ItemStack.areItemStacksEqual(packed(world.getTileEntity(120064, 220, 120064)), packed), "packed state placement roundtrip");
                  require(block.removedByPlayer(world, player, 120064, 220, 120064, false), "accepted normal break");
               } else {
                  require(listener.publishedBreak, "publication callback did not run");
               }

               List<EntityItem> items = drops(world);
               require(
                  items.size() == 1 && ItemStack.areItemStacksEqual(items.get(0).getEntityItem(), packed), "accepted break did not conserve exactly one packed item"
               );
               items.get(0).setDead();
               world.removeEntity((Entity)items.get(0));

               for (int dy = 0; dy < height; dy++) {
                  require(world.isAirBlock(120064, 220 + dy, 120064), "accepted break left owned cells");
               }
            }

            require(world.isAirBlock(120066, 220, 120064), "nested placement escaped world guard");
         }

         ImmersivePetroleum.logger.info("OWNED_ITEM_PLACEMENT_PASS item={} cases=6 nativeForgeHooks=true packed=true", new Object[]{packed.getUnlocalizedName()});
      } finally {
         player.inventory.currentItem = slot;
         player.inventory.setInventorySlotContents(slot, held);
         player.setPosition(px, py, pz);
         player.rotationYaw = yaw;
         world.setBlockToAir(120064, 219, 120064);
         world.setBlockToAir(120066, 219, 120064);
      }
   }

   private static ItemStack packed(TileEntity tile) {
      if (tile instanceof TileEntityAutoLubricator) {
         return ((TileEntityAutoLubricator)tile).packedStack();
      } else if (tile instanceof TileEntityGasGenerator) {
         return ((TileEntityGasGenerator)tile).packedStack();
      } else if (tile instanceof TileEntityFlarestack) {
         return ((TileEntityFlarestack)tile).packedStack();
      } else {
         throw new IllegalStateException("placement probe tile");
      }
   }

   private static List<EntityItem> drops(WorldServer world) {
      List<EntityItem> result = new ArrayList<>();

      for (EntityItem item : (List<EntityItem>)world.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(120062.0, 218.0, 120062.0, 120068.0, 224.0, 120067.0))) {
         if (!item.isDead) {
            result.add(item);
         }
      }

      return result;
   }

   private static void require(boolean value, String message) {
      if (!value) {
         throw new IllegalStateException("Owned placement probe: " + message);
      }
   }

   public static final class Listener implements IWorldAccess {
      private final WorldServer world;
      private final EntityPlayer player;
      private final ItemStack source;
      private final Block block;
      private final int height;
      private final int mode;
      private final ItemStack replacement = new ItemStack(Items.diamond);
      private int calls;
      private String failure;
      private boolean publishedBreak;

      public Listener(WorldServer world, EntityPlayer player, ItemStack source, Block block, int height, int mode) {
         this.world = world;
         this.player = player;
         this.source = source;
         this.block = block;
         this.height = height;
         this.mode = mode;
      }

      @SubscribeEvent
      public void placement(PlaceEvent event) {
         if (event.world == this.world && event.player == this.player && event.x == 120064 && event.y == 220 && event.z == 120064) {
            this.calls++;
            if (this.height == 2 != (event instanceof MultiPlaceEvent)) {
               this.failure = "wrong native placement event shape";
            }

            if (event instanceof MultiPlaceEvent && ((MultiPlaceEvent)event).getReplacedBlockSnapshots().size() != this.height) {
               this.failure = "multi placement snapshot count";
            }

            if (event.itemInHand != this.source || this.source.stackSize != 1) {
               this.failure = "protection did not see original held item";
            }

            if (this.mode == 1) {
               if (this.block.removedByPlayer(this.world, this.player, 120064, 220, 120064, false)) {
                  this.failure = "pending player break accepted";
               }

               for (int dy = 0; dy < this.height; dy++) {
                  TileEntity tile = this.world.getTileEntity(120064, 220 + dy, 120064);
                  if (tile != null) {
                     tile.updateEntity();
                  }

                  if (tile instanceof IFluidHandler) {
                     for (ForgeDirection face : ForgeDirection.VALID_DIRECTIONS) {
                        FluidStack taken = ((IFluidHandler)tile).drain(face, 8000, true);
                        if (taken != null && taken.amount > 0) {
                           this.failure = "pending fluid extraction";
                        }
                     }
                  }
               }

               if (ForgeHooks.onPlaceItemIntoWorld(this.source, this.player, this.world, 120066, 219, 120064, 1, 0.5F, 0.5F, 0.5F)) {
                  this.failure = "nested native placement accepted";
               }
            }

            if (this.mode == 2) {
               this.player.inventory.setInventorySlotContents(this.player.inventory.currentItem, this.replacement);
            }

            if (this.mode == 3) {
               this.world.setBlock(120064, 220, 120064, Blocks.diamond_block, 0, 2);
            }

            if (this.mode < 3) {
               event.setCanceled(true);
            }
         }
      }

      public void markBlockForUpdate(int x, int y, int z) {
         if (this.mode == 5 && !this.publishedBreak && x == 120064 && y == 220 && z == 120064 && this.world.getBlock(120064, 220, 120064) == this.block) {
            this.publishedBreak = true;
            if (this.calls == 1 && this.source.stackSize == 0) {
               if (!this.block.removedByPlayer(this.world, this.player, 120064, 220, 120064, false)) {
                  this.failure = "postcommit observer break rejected";
               }
            } else {
               this.failure = "notification before native event and item commit";
            }
         }
      }

      public void markBlockForRenderUpdate(int x, int y, int z) {
      }

      public void markBlockRangeForRenderUpdate(int a, int b, int c, int d, int e, int f) {
      }

      public void playSound(String s, double x, double y, double z, float v, float p) {
      }

      public void playSoundToNearExcept(EntityPlayer p, String s, double x, double y, double z, float v, float pitch) {
      }

      public void spawnParticle(String s, double x, double y, double z, double vx, double vy, double vz) {
      }

      public void onEntityCreate(Entity entity) {
      }

      public void onEntityDestroy(Entity entity) {
      }

      public void playRecord(String s, int x, int y, int z) {
      }

      public void broadcastSound(int a, int b, int c, int d, int e) {
      }

      public void playAuxSFX(EntityPlayer p, int a, int b, int c, int d, int e) {
      }

      public void destroyBlockPartially(int a, int b, int c, int d, int e) {
      }

      public void onStaticEntitiesChanged() {
      }
   }
}
