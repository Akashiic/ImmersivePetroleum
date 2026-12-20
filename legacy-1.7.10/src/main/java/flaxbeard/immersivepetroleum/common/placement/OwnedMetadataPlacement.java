package flaxbeard.immersivepetroleum.common.placement;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

public final class OwnedMetadataPlacement {
   private static final Set<World> WORLDS = Collections.newSetFromMap(new IdentityHashMap<>());
   private static final Set<EntityPlayer> PLAYERS = Collections.newSetFromMap(new IdentityHashMap<>());

   private OwnedMetadataPlacement() {
   }

   public static boolean busy(World world) {
      return WORLDS.contains(world);
   }

   // Method body recovered with CFR (Vineflower could not decompile it).
    public static boolean change(ItemStack stack, EntityPlayer player, World world, Block block, int x, int y, int z, int side, int oldMeta, int newMeta, boolean consume) {
        if (world == null || world.isRemote || player == null || player.worldObj != world || stack == null || stack.stackSize <= 0 || player.getCurrentEquippedItem() != stack || block == null || oldMeta == newMeta || side < 0 || side > 5 || WORLDS.contains(world) || PLAYERS.contains(player) || OwnedItemPlacement.busy(world) || !world.capturedBlockSnapshots.isEmpty() || world.restoringBlockSnapshots) {
            return false;
        }
        if (!(world.blockExists(x, y, z) && world.getBlock(x, y, z) == block && world.getBlockMetadata(x, y, z) == oldMeta && world.getTileEntity(x, y, z) == null && world.canMineBlock(player, x, y, z) && player.canPlayerEdit(x, y, z, side, stack))) {
            return false;
        }
        int slot = player.inventory.currentItem;
        ItemStack original = stack.copy();
        BlockSnapshot snapshot = BlockSnapshot.getBlockSnapshot((World)world, (int)x, (int)y, (int)z, (int)3);
        WORLDS.add(world);
        PLAYERS.add(player);
        boolean committed = false;
        try {
            if (!world.setBlockMetadataWithNotify(x, y, z, newMeta, 2) || !OwnedMetadataPlacement.matches(world, block, x, y, z, newMeta)) {
                boolean bl = false;
                return bl;
            }
            if (!(!ForgeEventFactory.onPlayerBlockPlace((EntityPlayer)player, (BlockSnapshot)snapshot, (ForgeDirection)ForgeDirection.getOrientation((int)side)).isCanceled() && OwnedMetadataPlacement.matches(world, block, x, y, z, newMeta) && OwnedMetadataPlacement.sameHeld(player, slot, stack, original) && world.canMineBlock(player, x, y, z) && player.canPlayerEdit(x, y, z, side, stack))) {
                boolean bl = false;
                return bl;
            }
            if (consume && !player.capabilities.isCreativeMode) {
                --stack.stackSize;
            }
            committed = true;
            player.inventory.markDirty();
            try {
                world.markBlockForUpdate(x, y, z);
                world.notifyBlockChange(x, y, z, block);
            }
            catch (RuntimeException callback) {
                ImmersivePetroleum.logger.error("Owned metadata notification stopped after commit at {},{},{}: {}", new Object[]{x, y, z, callback.toString()});
            }
            boolean callback = true;
            return callback;
        }
        catch (RuntimeException failure) {
            if (committed) {
                boolean bl = true;
                return bl;
            }
            ImmersivePetroleum.logger.warn("Owned metadata placement rejected before item commit: {}", new Object[]{failure.toString()});
            boolean bl = false;
            return bl;
        }
        finally {
            try {
                if (!committed && OwnedMetadataPlacement.matches(world, block, x, y, z, newMeta)) {
                    if (!world.setBlockMetadataWithNotify(x, y, z, oldMeta, 2) || !OwnedMetadataPlacement.matches(world, block, x, y, z, oldMeta)) {
                        throw new IllegalStateException("owned metadata rollback failed at " + x + "," + y + "," + z);
                    }
                    world.markBlockForUpdate(x, y, z);
                }
            }
            finally {
                WORLDS.remove(world);
                PLAYERS.remove(player);
            }
        }
    }

   private static boolean matches(World world, Block block, int x, int y, int z, int metadata) {
      return world.blockExists(x, y, z)
         && world.getBlock(x, y, z) == block
         && world.getBlockMetadata(x, y, z) == metadata
         && world.getTileEntity(x, y, z) == null;
   }

   private static boolean sameHeld(EntityPlayer player, int slot, ItemStack stack, ItemStack original) {
      return player.inventory.currentItem == slot && player.getCurrentEquippedItem() == stack && ItemStack.areItemStacksEqual(stack, original);
   }
}
