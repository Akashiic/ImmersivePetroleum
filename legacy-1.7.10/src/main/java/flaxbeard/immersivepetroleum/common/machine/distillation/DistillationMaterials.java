package flaxbeard.immersivepetroleum.common.machine.distillation;

import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityFluidPipe;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public final class DistillationMaterials {
   private DistillationMaterials() {
   }

   public static Block getBlock(DistillationStructure.Component component) {
      switch (component) {
         case STEEL_SCAFFOLDING:
         case HEAVY_ENGINEERING:
         case IRON_SHEETMETAL:
            return IEContent.blockMetalDecoration;
         case REDSTONE_ENGINEERING:
            return IEContent.blockMetalDecoration2;
         case STEEL_GRATING_SLAB_TOP:
            return PetroleumBlocks.STEEL_GRATING_SLAB;
         case FLUID_PIPE:
            return IEContent.blockMetalDevice2;
         default:
            throw new IllegalArgumentException("Unknown Distillation component " + component);
      }
   }

   public static int getWorldMeta(DistillationStructure.Component component) {
      switch (component) {
         case STEEL_SCAFFOLDING:
            return 1;
         case HEAVY_ENGINEERING:
            return 5;
         case IRON_SHEETMETAL:
            return 10;
         case REDSTONE_ENGINEERING:
            return 3;
         case STEEL_GRATING_SLAB_TOP:
            return 8;
         case FLUID_PIPE:
            return 5;
         default:
            throw new IllegalArgumentException("Unknown Distillation component " + component);
      }
   }

   public static boolean matches(World world, DistillationStructure.WorldPos pos, DistillationStructure.Component component) {
      if (world != null && pos != null && component != null) {
         if (world.getBlock(pos.x, pos.y, pos.z) != getBlock(component) || world.getBlockMetadata(pos.x, pos.y, pos.z) != getWorldMeta(component)) {
            return false;
         } else if (component != DistillationStructure.Component.FLUID_PIPE) {
            return true;
         } else {
            TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
            return tile instanceof TileEntityFluidPipe && ((TileEntityFluidPipe)tile).scaffoldCovering == null;
         }
      } else {
         return false;
      }
   }

   public static ItemStack stackFor(DistillationStructure.Component component) {
      int meta = component == DistillationStructure.Component.STEEL_GRATING_SLAB_TOP ? 0 : getWorldMeta(component);
      return new ItemStack(getBlock(component), 1, meta);
   }

   public static ItemStack stackForCanonicalIndex(int index) {
      for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
         if (entry.getCanonicalIndex() == index) {
            return stackFor(entry.getComponent());
         }
      }

      return null;
   }
}
