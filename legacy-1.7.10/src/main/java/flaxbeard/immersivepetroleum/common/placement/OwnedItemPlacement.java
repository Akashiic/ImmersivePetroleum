package flaxbeard.immersivepetroleum.common.placement;

import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.ForgeEventFactory;

public final class OwnedItemPlacement {
   private static final Set<World> WORLDS = Collections.newSetFromMap(new IdentityHashMap<>());
   private static final Set<EntityPlayer> PLAYERS = Collections.newSetFromMap(new IdentityHashMap<>());

   private OwnedItemPlacement() {
   }

   public static boolean busy(World world) {
      return WORLDS.contains(world);
   }

   public static boolean place(
      ItemStack stack,
      EntityPlayer player,
      World world,
      Block block,
      int x,
      int y,
      int z,
      int side,
      int[] metadata,
      boolean consume,
      OwnedItemPlacement.Builder builder
   ) {
      return place(stack, player, world, block, x, y, z, side, metadata, consume, false, builder);
   }

   public static boolean placeStackable(
      ItemStack stack,
      EntityPlayer player,
      World world,
      Block block,
      int x,
      int y,
      int z,
      int side,
      int[] metadata,
      boolean consume,
      OwnedItemPlacement.Builder builder
   ) {
      return place(stack, player, world, block, x, y, z, side, metadata, consume, true, builder);
   }

   private static boolean place(
      ItemStack stack,
      EntityPlayer player,
      World world,
      Block block,
      int x,
      int y,
      int z,
      int side,
      int[] metadata,
      boolean consume,
      boolean stackable,
      OwnedItemPlacement.Builder builder
   ) {
      if (world != null
         && !world.isRemote
         && player != null
         && player.worldObj == world
         && stack != null
         && (stackable ? stack.stackSize > 0 : stack.stackSize == 1)
         && player.getCurrentEquippedItem() == stack
         && metadata != null
         && metadata.length >= 1
         && side >= 0
         && side <= 5
         && !WORLDS.contains(world)
         && !PLAYERS.contains(player)
         && !OwnedMetadataPlacement.busy(world)
         && world.capturedBlockSnapshots.isEmpty()
         && !world.restoringBlockSnapshots) {
         int slot = player.inventory.currentItem;
         ItemStack original = stack.copy();
         OwnedItemPlacement.Context context = new OwnedItemPlacement.Context(world, block, x, y, z, metadata);

         for (int i = 0; i < metadata.length; i++) {
            if (!world.blockExists(x, y + i, z)
               || !world.getBlock(x, y + i, z).isReplaceable(world, x, y + i, z)
               || world.getTileEntity(x, y + i, z) != null
               || !world.canMineBlock(player, x, y + i, z)
               || !player.canPlayerEdit(x, y + i, z, side, stack)) {
               return false;
            }

            context.original[i] = BlockSnapshot.getBlockSnapshot(world, x, y + i, z, 3);
         }

         WORLDS.add(world);
         PLAYERS.add(player);
         boolean committed = false;

         try {
            world.captureBlockSnapshots = true;

            try {
               builder.build(context);
            } finally {
               world.captureBlockSnapshots = false;
               context.snapshots.addAll(world.capturedBlockSnapshots);
               world.capturedBlockSnapshots.clear();
            }

            if (!context.matches() || !builder.valid(context) || !sameHeld(player, slot, stack, original) || context.snapshots.size() != metadata.length) {
               return false;
            } else {
               context.checkpoint();
               boolean canceled = context.snapshots.size() > 1
                  ? ForgeEventFactory.onPlayerMultiBlockPlace(player, context.snapshots, ForgeDirection.getOrientation(side)).isCanceled()
                  : ForgeEventFactory.onPlayerBlockPlace(player, context.snapshots.get(0), ForgeDirection.getOrientation(side)).isCanceled();
               if (canceled || !context.matches() || !context.unchanged() || !builder.valid(context) || !sameHeld(player, slot, stack, original)) {
                  return false;
               } else {
                  for (int i = 0; i < metadata.length; i++) {
                     if (!world.canMineBlock(player, x, y + i, z) || !player.canPlayerEdit(x, y + i, z, side, stack)) {
                        return false;
                     }
                  }

                  if (consume && !player.capabilities.isCreativeMode) {
                     stack.stackSize--;
                  }

                  committed = true;
                  builder.commit(context);
                  player.inventory.markDirty();

                  for (int ix = 0; ix < metadata.length; ix++) {
                     try {
                        world.markBlockForUpdate(x, y + ix, z);
                        world.notifyBlockChange(x, y + ix, z, block);
                     } catch (RuntimeException var118) {
                        ImmersivePetroleum.logger
                           .error("Owned placement notification stopped after commit at {},{},{}: {}", new Object[]{x, y + ix, z, var118.toString()});
                     }
                  }

                  return true;
               }
            }
         } catch (RuntimeException var121) {
            if (!committed) {
               ImmersivePetroleum.logger.warn("Owned placement rejected before item commit: {}", new Object[]{var121.toString()});
               return false;
            } else {
               ImmersivePetroleum.logger.error("Owned placement callback stopped after item commit: {}", new Object[]{var121.toString()});
               return true;
            }
         } finally {
            try {
               if (!committed) {
                  builder.abort(context);
                  context.restore();
               }
            } finally {
               world.captureBlockSnapshots = false;
               WORLDS.remove(world);
               PLAYERS.remove(player);
            }
         }
      } else {
         return false;
      }
   }

   private static boolean sameHeld(EntityPlayer player, int slot, ItemStack stack, ItemStack original) {
      return player.inventory.currentItem == slot && player.getCurrentEquippedItem() == stack && ItemStack.areItemStacksEqual(stack, original);
   }

   public interface Builder {
      void build(OwnedItemPlacement.Context var1);

      boolean valid(OwnedItemPlacement.Context var1);

      void abort(OwnedItemPlacement.Context var1);

      void commit(OwnedItemPlacement.Context var1);
   }

   public static final class Context {
      public final World world;
      public final Block block;
      public final int x;
      public final int y;
      public final int z;
      public final int[] metadata;
      public final TileEntity[] tiles;
      private final BlockSnapshot[] original;
      private final NBTTagCompound[] states;
      private final boolean[] attempted;
      private final List<BlockSnapshot> snapshots = new ArrayList<>();

      private Context(World world, Block block, int x, int y, int z, int[] metadata) {
         this.world = world;
         this.block = block;
         this.x = x;
         this.y = y;
         this.z = z;
         this.metadata = (int[])metadata.clone();
         this.tiles = new TileEntity[metadata.length];
         this.original = new BlockSnapshot[metadata.length];
         this.states = new NBTTagCompound[metadata.length];
         this.attempted = new boolean[metadata.length];
      }

      public TileEntity set(int index) {
         int py = this.y + index;
         BlockSnapshot old = this.original[index];
         if (this.world.blockExists(this.x, py, this.z)
            && this.world.getBlock(this.x, py, this.z) == old.replacedBlock
            && this.world.getBlockMetadata(this.x, py, this.z) == old.meta
            && this.world.getTileEntity(this.x, py, this.z) == null) {
            this.attempted[index] = true;

            try {
               if (!this.world.setBlock(this.x, py, this.z, this.block, this.metadata[index], 3)) {
                  throw new IllegalStateException("placement setBlock rejected");
               }
            } finally {
               if (this.world.blockExists(this.x, py, this.z)
                  && this.world.getBlock(this.x, py, this.z) == this.block
                  && this.world.getBlockMetadata(this.x, py, this.z) == this.metadata[index]) {
                  this.tiles[index] = this.world.getTileEntity(this.x, py, this.z);
               }
            }

            return this.tiles[index];
         } else {
            throw new IllegalStateException("placement original changed");
         }
      }

      public boolean matches() {
         for (int i = 0; i < this.metadata.length; i++) {
            if (!this.attempted[i]
               || !this.world.blockExists(this.x, this.y + i, this.z)
               || this.world.getBlock(this.x, this.y + i, this.z) != this.block
               || this.world.getBlockMetadata(this.x, this.y + i, this.z) != this.metadata[i]
               || this.world.getTileEntity(this.x, this.y + i, this.z) != this.tiles[i]
               || this.tiles[i] != null && this.tiles[i].isInvalid()) {
               return false;
            }
         }

         return true;
      }

      private void checkpoint() {
         for (int i = 0; i < this.tiles.length; i++) {
            if (this.tiles[i] != null) {
               this.states[i] = new NBTTagCompound();
               this.tiles[i].writeToNBT(this.states[i]);
            }
         }
      }

      private boolean unchanged() {
         for (int i = 0; i < this.tiles.length; i++) {
            if (this.tiles[i] != null) {
               NBTTagCompound now = new NBTTagCompound();
               this.tiles[i].writeToNBT(now);
               if (!now.equals(this.states[i])) {
                  return false;
               }
            }
         }

         return true;
      }

      private void restore() {
         boolean previous = this.world.restoringBlockSnapshots;
         this.world.restoringBlockSnapshots = true;

         try {
            for (int i = this.tiles.length - 1; i >= 0; i--) {
               if (this.attempted[i]
                  && this.world.blockExists(this.x, this.y + i, this.z)
                  && this.world.getBlock(this.x, this.y + i, this.z) == this.block
                  && this.world.getBlockMetadata(this.x, this.y + i, this.z) == this.metadata[i]
                  && this.world.getTileEntity(this.x, this.y + i, this.z) == this.tiles[i]) {
                  BlockSnapshot old = this.original[i];
                  this.world.setBlock(this.x, this.y + i, this.z, old.replacedBlock, old.meta, 2);
                  if (this.world.getBlock(this.x, this.y + i, this.z) != old.replacedBlock
                     || this.world.getBlockMetadata(this.x, this.y + i, this.z) != old.meta
                     || this.world.getTileEntity(this.x, this.y + i, this.z) != null) {
                     throw new IllegalStateException("owned placement absolute rollback failed at " + this.x + "," + (this.y + i) + "," + this.z);
                  }

                  this.world.markBlockForUpdate(this.x, this.y + i, this.z);
               }
            }
         } finally {
            this.world.restoringBlockSnapshots = previous;
         }
      }
   }
}
