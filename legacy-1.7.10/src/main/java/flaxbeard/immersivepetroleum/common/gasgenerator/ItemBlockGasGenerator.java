package flaxbeard.immersivepetroleum.common.gasgenerator;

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
import net.minecraft.util.MathHelper;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

public final class ItemBlockGasGenerator extends ItemBlock {
   public ItemBlockGasGenerator(Block block) {
      super(block);
      this.setMaxStackSize(1);
   }

   public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hx, float hy, float hz) {
      if (PetroleumConfig.enableGasGenerator && player != null && world.blockExists(x, y, z) && side >= 0 && side <= 5) {
         if (!world.getBlock(x, y, z).isReplaceable(world, x, y, z)) {
            ForgeDirection face = ForgeDirection.getOrientation(side);
            x += face.offsetX;
            y += face.offsetY;
            z += face.offsetZ;
         }

         return world.isRemote
            ? PetroleumGasGeneratorContent.BLOCK_GAS_GENERATOR.canPlaceBlockAt(world, x, y, z)
            : this.place(stack, player, world, x, y, z, side, true);
      } else {
         return false;
      }
   }

   public boolean placeBlockAt(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hx, float hy, float hz, int meta) {
      return this.place(stack, player, world, x, y, z, side, false);
   }

   private boolean place(final ItemStack stack, final EntityPlayer player, World world, int x, int y, int z, int side, boolean consume) {
      return PetroleumConfig.enableGasGenerator && player != null && !(player.getDistanceSq(x + 0.5, y + 0.5, z + 0.5) > 64.0)
         ? OwnedItemPlacement.place(
            stack, player, world, PetroleumGasGeneratorContent.BLOCK_GAS_GENERATOR, x, y, z, side, new int[]{0}, consume, new OwnedItemPlacement.Builder() {
               @Override
               public void build(OwnedItemPlacement.Context context) {
                  TileEntity raw = context.set(0);
                  if (!(raw instanceof TileEntityGasGenerator)) {
                     throw new IllegalStateException("missing generator owner");
                  } else {
                     TileEntityGasGenerator tile = (TileEntityGasGenerator)raw;
                     tile.beginPlacement();
                     ForgeDirection[] directions = new ForgeDirection[]{ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.WEST};
                     tile.setPlacementFacing(directions[MathHelper.floor_double(player.rotationYaw * 4.0F / 360.0F + 0.5) & 3]);
                     if (stack.hasTagCompound() && stack.getTagCompound().hasKey("gasGenerator")) {
                        tile.readPacked(stack.getTagCompound().getTag("gasGenerator"));
                     }
                  }
               }

               @Override
               public boolean valid(OwnedItemPlacement.Context context) {
                  return context.tiles[0] instanceof TileEntityGasGenerator;
               }

               @Override
               public void abort(OwnedItemPlacement.Context context) {
                  if (context.tiles[0] instanceof TileEntityGasGenerator) {
                     ((TileEntityGasGenerator)context.tiles[0]).cancelPlacement();
                  }
               }

               @Override
               public void commit(OwnedItemPlacement.Context context) {
                  ((TileEntityGasGenerator)context.tiles[0]).endPlacement();
               }
            }
         )
         : false;
   }

   @SideOnly(Side.CLIENT)
   public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
      if (stack.hasTagCompound() && stack.getTagCompound().hasKey("gasGenerator")) {
         try {
            if (!stack.getTagCompound().hasKey("gasGenerator", 10)) {
               throw new IllegalArgumentException("payload");
            }

            GasGeneratorState state = GasGeneratorState.read(stack.getTagCompound().getCompoundTag("gasGenerator"), TileEntityGasGenerator.storageCapacity());
            lines.add(state.getEnergy() + " RF / " + state.getAmount() + " mB / " + state.getRemainingTicks() + " ticks");
            if (state.isQuarantined()) {
               lines.add(StatCollector.translateToLocal("gasgenerator.immersivepetroleum.quarantined"));
            }
         } catch (RuntimeException var6) {
            lines.add(StatCollector.translateToLocal("gasgenerator.immersivepetroleum.quarantined"));
         }
      }

      lines.add(StatCollector.translateToLocal("gasgenerator.immersivepetroleum.help"));
   }
}
