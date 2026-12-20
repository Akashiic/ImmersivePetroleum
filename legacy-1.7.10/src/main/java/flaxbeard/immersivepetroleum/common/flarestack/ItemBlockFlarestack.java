package flaxbeard.immersivepetroleum.common.flarestack;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.placement.OwnedItemPlacement;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

public final class ItemBlockFlarestack extends ItemBlock {
   public ItemBlockFlarestack(Block block) {
      super(block);
      this.setMaxStackSize(1);
   }

   public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hx, float hy, float hz) {
      if (PetroleumConfig.enableFlarestack && player != null && world.blockExists(x, y, z) && side >= 0 && side <= 5) {
         if (!world.getBlock(x, y, z).isReplaceable(world, x, y, z)) {
            ForgeDirection face = ForgeDirection.getOrientation(side);
            x += face.offsetX;
            y += face.offsetY;
            z += face.offsetZ;
         }

         return world.isRemote
            ? PetroleumFlarestackContent.BLOCK_FLARESTACK.canPlaceBlockAt(world, x, y, z)
            : this.place(stack, player, world, x, y, z, side, true);
      } else {
         return false;
      }
   }

   public boolean placeBlockAt(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hx, float hy, float hz, int meta) {
      return this.place(stack, player, world, x, y, z, side, false);
   }

   private boolean place(final ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, boolean consume) {
      return PetroleumConfig.enableFlarestack
            && player != null
            && !(player.getDistanceSq(x + 0.5, y + 0.5, z + 0.5) > 64.0)
            && PetroleumFlarestackContent.BLOCK_FLARESTACK.canPlaceBlockAt(world, x, y, z)
         ? OwnedItemPlacement.place(
            stack, player, world, PetroleumFlarestackContent.BLOCK_FLARESTACK, x, y, z, side, new int[]{0, 1}, consume, new OwnedItemPlacement.Builder() {
               @Override
               public void build(OwnedItemPlacement.Context context) {
                  TileEntity raw = context.set(0);
                  if (!(raw instanceof TileEntityFlarestack)) {
                     throw new IllegalStateException("missing flarestack master");
                  } else {
                     TileEntityFlarestack tile = (TileEntityFlarestack)raw;
                     tile.beginPlacement();
                     context.set(1);
                     tile.readPacked(stack);
                  }
               }

               @Override
               public boolean valid(OwnedItemPlacement.Context context) {
                  return context.tiles[0] instanceof TileEntityFlarestack && ((TileEntityFlarestack)context.tiles[0]).complete();
               }

               @Override
               public void abort(OwnedItemPlacement.Context context) {
                  if (context.tiles[0] instanceof TileEntityFlarestack) {
                     ((TileEntityFlarestack)context.tiles[0]).cancelPlacement();
                  }
               }

               @Override
               public void commit(OwnedItemPlacement.Context context) {
                  ((TileEntityFlarestack)context.tiles[0]).endPlacement();
               }
            }
         )
         : false;
   }

   @SideOnly(Side.CLIENT)
   public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
      if (stack.hasTagCompound() && stack.getTagCompound().hasKey("flarestack")) {
         try {
            if (!stack.getTagCompound().hasKey("flarestack", 10)) {
               throw new IllegalArgumentException("payload");
            }

            FlarestackState state = FlarestackState.read(stack.getTagCompound().getCompoundTag("flarestack"));
            lines.add(state.getAmount() + " / 250 mB");
            if (stack.getTagCompound().getBoolean("quarantined")) {
               throw new IllegalArgumentException("quarantine");
            }
         } catch (RuntimeException var6) {
            lines.add(StatCollector.translateToLocal("flarestack.immersivepetroleum.quarantined"));
         }
      }

      lines.add(StatCollector.translateToLocal("flarestack.immersivepetroleum.help"));
   }
}
