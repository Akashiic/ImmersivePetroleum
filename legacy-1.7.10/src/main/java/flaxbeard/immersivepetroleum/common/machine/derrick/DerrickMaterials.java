package flaxbeard.immersivepetroleum.common.machine.derrick;

import blusunrize.immersiveengineering.common.IEContent;
import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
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
            return IEContent.blockFluidPipe;
         case STEEL_GRATING_SLAB_TOP:
            return IEContent.blockScaffoldingSlabs;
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
            return 0;
         case STEEL_GRATING_SLAB_TOP:
            return IEParts.GRATE_TOP;
         default:
            throw new IllegalArgumentException("Unknown Derrick component " + component);
      }
   }

   public static boolean matches(World world, DerrickStructure.WorldPos pos, DerrickStructure.Component component) {
      if (world != null && pos != null && component != null && world.blockExists(pos.x, pos.y, pos.z)) {
         if (world.getBlock(pos.x, pos.y, pos.z) != getBlock(component) || world.getBlockMetadata(pos.x, pos.y, pos.z) != getWorldMeta(component)) {
            return false;
         } else if (component == DerrickStructure.Component.STEEL_GRATING_SLAB_TOP) {
            return IEParts.isTopSlab(world, pos.x, pos.y, pos.z);
         } else {
            return component != DerrickStructure.Component.FLUID_PIPE || IEParts.isPlainPipe(world, pos.x, pos.y, pos.z);
         }
      } else {
         return false;
      }
   }

   public static ItemStack stackFor(DerrickStructure.Component component) {
      int meta = getWorldMeta(component);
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
