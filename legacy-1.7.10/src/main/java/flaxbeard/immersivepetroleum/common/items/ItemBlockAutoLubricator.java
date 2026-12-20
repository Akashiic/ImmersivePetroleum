package flaxbeard.immersivepetroleum.common.items;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.lubrication.PetroleumLubricationContent;
import flaxbeard.immersivepetroleum.common.placement.OwnedItemPlacement;
import flaxbeard.immersivepetroleum.common.tile.TileEntityAutoLubricator;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

public final class ItemBlockAutoLubricator extends ItemBlock {
   public ItemBlockAutoLubricator(Block block) {
      super(block);
      this.setMaxStackSize(1);
   }

   public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hx, float hy, float hz) {
      if (PetroleumConfig.enableAutoLubricator && stack.stackSize == 1 && player.getCurrentEquippedItem() == stack && world.blockExists(x, y, z)) {
         Block clicked = world.getBlock(x, y, z);
         if (!clicked.isReplaceable(world, x, y, z)) {
            ForgeDirection direction = ForgeDirection.getOrientation(side);
            x += direction.offsetX;
            y += direction.offsetY;
            z += direction.offsetZ;
         }

         return world.isRemote
            ? PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR.canPlaceBlockAt(world, x, y, z)
            : this.placePair(stack, player, world, x, y, z, side);
      } else {
         return false;
      }
   }

   public boolean placePair(final ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side) {
      Block block = PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR;
      if (PetroleumConfig.enableAutoLubricator
         && player != null
         && block.canPlaceBlockAt(world, x, y, z)
         && !(player.getDistanceSq(x + 0.5, y + 0.5, z + 0.5) > 64.0)) {
         final String token = TileEntityAutoLubricator.newToken();
         int yaw = MathHelper.floor_double(player.rotationYaw * 4.0F / 360.0F + 0.5) & 3;
         final ForgeDirection facing = new ForgeDirection[]{ForgeDirection.SOUTH, ForgeDirection.WEST, ForgeDirection.NORTH, ForgeDirection.EAST}[yaw];
         boolean placed = OwnedItemPlacement.place(stack, player, world, block, x, y, z, side, new int[]{0, 1}, true, new OwnedItemPlacement.Builder() {
            @Override
            public void build(OwnedItemPlacement.Context context) {
               for (int i = 0; i < 2; i++) {
                  TileEntity raw = context.set(i);
                  if (!(raw instanceof TileEntityAutoLubricator)) {
                     throw new IllegalStateException("placement tile missing");
                  }

                  TileEntityAutoLubricator tile = (TileEntityAutoLubricator)raw;
                  tile.beginPlacement();
                  tile.configure(i == 1, facing, token);
               }

               TileEntityAutoLubricator lower = (TileEntityAutoLubricator)context.tiles[0];
               if (stack.hasTagCompound() && stack.getTagCompound().hasKey("lubricatorState")) {
                  if (!stack.getTagCompound().hasKey("lubricatorState", 10)) {
                     throw new IllegalStateException("invalid packed state type");
                  }

                  lower.readState(stack.getTagCompound().getCompoundTag("lubricatorState"));
               }

               if (stack.hasTagCompound()) {
                  lower.restorePackedExtras(stack.getTagCompound());
               }
            }

            @Override
            public boolean valid(OwnedItemPlacement.Context context) {
               return context.tiles[0] instanceof TileEntityAutoLubricator && ((TileEntityAutoLubricator)context.tiles[0]).master() == context.tiles[0];
            }

            @Override
            public void abort(OwnedItemPlacement.Context context) {
               for (TileEntity tile : context.tiles) {
                  if (tile instanceof TileEntityAutoLubricator) {
                     ((TileEntityAutoLubricator)tile).abortPlacement();
                  }
               }
            }

            @Override
            public void commit(OwnedItemPlacement.Context context) {
               for (TileEntity tile : context.tiles) {
                  ((TileEntityAutoLubricator)tile).endPlacement();
               }
            }
         });
         if (placed && flaxbeard.immersivepetroleum.common.lubrication.LubricationMachines.resolve(world, x + facing.offsetX, y, z + facing.offsetZ) != null) {
            // Upstream: placed facing a machine it can lubricate.
            flaxbeard.immersivepetroleum.common.achievements.PetroleumAchievements.grant(player, "auto_lubricator");
         }

         return placed;
      } else {
         return false;
      }
   }

   @SideOnly(Side.CLIENT)
   public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
      lines.add(StatCollector.translateToLocal("tile.immersivepetroleum.autoLubricator.desc"));
      if (stack.hasTagCompound() && stack.getTagCompound().hasKey("lubricatorState", 10)) {
         TileEntityAutoLubricator tile = new TileEntityAutoLubricator();
         tile.readState(stack.getTagCompound().getCompoundTag("lubricatorState"));
         lines.add(tile.getFluidAmount() + " / 8000 mB");
         if (tile.isQuarantined()) {
            lines.add(StatCollector.translateToLocal("immersivepetroleum.lubrication.quarantined"));
         }
      }
   }
}
