package flaxbeard.immersivepetroleum.common.machine.distillation;

import blusunrize.immersiveengineering.common.IEContent;
import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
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
            return IEContent.blockScaffoldingSlabs;
         case FLUID_PIPE:
            return IEContent.blockFluidPipe;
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
            return IEParts.GRATE_TOP;
         case FLUID_PIPE:
            return 0;
         default:
            throw new IllegalArgumentException("Unknown Distillation component " + component);
      }
   }

   public static boolean matches(World world, DistillationStructure.WorldPos pos, DistillationStructure.Component component) {
      if (world != null && pos != null && component != null) {
         if (world.getBlock(pos.x, pos.y, pos.z) != getBlock(component) || world.getBlockMetadata(pos.x, pos.y, pos.z) != getWorldMeta(component)) {
            return false;
         } else if (component == DistillationStructure.Component.STEEL_GRATING_SLAB_TOP) {
            return IEParts.isTopSlab(world, pos.x, pos.y, pos.z);
         } else {
            return component != DistillationStructure.Component.FLUID_PIPE || IEParts.isPlainPipe(world, pos.x, pos.y, pos.z);
         }
      } else {
         return false;
      }
   }

   public static ItemStack stackFor(DistillationStructure.Component component) {
      int meta = getWorldMeta(component);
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
