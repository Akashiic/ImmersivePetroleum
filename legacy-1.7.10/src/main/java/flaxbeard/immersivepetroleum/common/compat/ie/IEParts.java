package flaxbeard.immersivepetroleum.common.compat.ie;

import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.TileEntityIESlab;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityFluidPipe;
import blusunrize.immersiveengineering.common.crafting.canon.CanonNames;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/** Items and blocks of Immersive Engineering that machines and recipes here are made of */
public final class IEParts {
   /** Slabs of the scaffolding that is open at the top and the bottom only */
   public static final int GRATE_TOP = 2;

   private IEParts() {
   }

   /** @param name as in the current Immersive Engineering, such as "component_iron" */
   public static ItemStack stack(String name) {
      return stack(name, 1);
   }

   public static ItemStack stack(String name, int amount) {
      ItemStack stack = CanonNames.instance().item("immersiveengineering:" + name);
      if (stack == null) {
         throw new IllegalStateException("Immersive Engineering has no " + name);
      } else {
         stack = stack.copy();
         stack.stackSize = amount;
         return stack;
      }
   }

   public static boolean isTopSlab(World world, int x, int y, int z) {
      TileEntity tile = world.getTileEntity(x, y, z);
      return tile instanceof TileEntityIESlab && ((TileEntityIESlab)tile).slabType == 1;
   }

   /** The slabs in the machines here are all in the upper half of their block */
   public static void raiseSlab(World world, int x, int y, int z, Block block) {
      if (block == IEContent.blockScaffoldingSlabs) {
         TileEntity tile = world.getTileEntity(x, y, z);
         if (tile instanceof TileEntityIESlab) {
            ((TileEntityIESlab)tile).slabType = 1;
            tile.markDirty();
         }
      }
   }

   /** Places a part of a machine, a slab in the upper half */
   public static boolean place(World world, int x, int y, int z, Block block, int meta, int flags) {
      boolean placed = world.setBlock(x, y, z, block, meta, flags);
      raiseSlab(world, x, y, z, block);
      return placed;
   }

   public static boolean isPlainPipe(World world, int x, int y, int z) {
      TileEntity tile = world.getTileEntity(x, y, z);
      return tile instanceof TileEntityFluidPipe && ((TileEntityFluidPipe)tile).scaffoldCovering == null;
   }

   /** Puts the parts of a machine into the picture of the manual */
   public static void placeForManual(World world, ItemStack[][][] structure) {
      for (int y = 0; y < structure.length; y++) {
         for (int z = 0; z < structure[y].length; z++) {
            for (int x = 0; x < structure[y][z].length; x++) {
               ItemStack stack = structure[y][z][x];
               if (stack != null) {
                  Block block = Block.getBlockFromItem(stack.getItem());
                  world.setBlock(x, y, z, block, stack.getItemDamage(), 0);
                  raiseSlab(world, x, y, z, block);
               }
            }
         }
      }
   }
}
