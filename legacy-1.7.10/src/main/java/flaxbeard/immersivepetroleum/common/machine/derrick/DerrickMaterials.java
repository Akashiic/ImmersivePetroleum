package flaxbeard.immersivepetroleum.common.machine.derrick;

import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityFluidPipe;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public final class DerrickMaterials {
   private DerrickMaterials() {
   }

   public static Block getBlock(DerrickStructure.Component component) {
      switch (component) {
         case STEEL_SCAFFOLDING:
         case STEEL_FENCE:
         case LIGHT_ENGINEERING:
         case HEAVY_ENGINEERING:
            return IEContent.blockMetalDecoration;
         case REDSTONE_ENGINEERING:
            return IEContent.blockMetalDecoration2;
         case FLUID_PIPE:
            return IEContent.blockMetalDevice2;
         case STEEL_GRATING_SLAB_TOP:
            return PetroleumBlocks.STEEL_GRATING_SLAB;
         default:
            throw new IllegalArgumentException("Unknown Derrick component " + component);
      }
   }

   public static int getWorldMeta(DerrickStructure.Component component) {
      switch (component) {
         case STEEL_SCAFFOLDING:
            return 1;
         case STEEL_FENCE:
            return 0;
         case LIGHT_ENGINEERING:
            return 7;
         case HEAVY_ENGINEERING:
            return 5;
         case REDSTONE_ENGINEERING:
            return 3;
         case FLUID_PIPE:
            return 5;
         case STEEL_GRATING_SLAB_TOP:
            return 8;
         default:
            throw new IllegalArgumentException("Unknown Derrick component " + component);
      }
   }

   public static boolean matches(World world, DerrickStructure.WorldPos pos, DerrickStructure.Component component) {
      if (world != null && pos != null && component != null && world.blockExists(pos.x, pos.y, pos.z)) {
         if (world.getBlock(pos.x, pos.y, pos.z) != getBlock(component) || world.getBlockMetadata(pos.x, pos.y, pos.z) != getWorldMeta(component)) {
            return false;
         } else if (component != DerrickStructure.Component.FLUID_PIPE) {
            return true;
         } else {
            TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
            return tile instanceof TileEntityFluidPipe && ((TileEntityFluidPipe)tile).scaffoldCovering == null;
         }
      } else {
         return false;
      }
   }

   public static ItemStack stackFor(DerrickStructure.Component component) {
      int meta = component == DerrickStructure.Component.STEEL_GRATING_SLAB_TOP ? 0 : getWorldMeta(component);
      return new ItemStack(getBlock(component), 1, meta);
   }

   public static ItemStack stackForCanonicalIndex(int index) {
      for (DerrickStructure.Entry entry : DerrickStructure.getEntries()) {
         if (entry.getCanonicalIndex() == index) {
            return stackFor(entry.getComponent());
         }
      }

      return null;
   }
}
