package flaxbeard.immersivepetroleum.common.machine.coker;

import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.TileEntityIESlab;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityFluidPipe;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public final class CokerMaterials {
   private CokerMaterials() {
   }

   public static Block getBlock(CokerStructure.Component c) {
      switch (c) {
         case REDSTONE_ENGINEERING:
            return IEContent.blockMetalDecoration2;
         case STEEL_GRATING_SLAB_TOP:
            return PetroleumBlocks.STEEL_GRATING_SLAB;
         case FLUID_PIPE:
            return IEContent.blockMetalDevice2;
         case CONCRETE:
         case CONCRETE_TILE:
            return IEContent.blockStoneDecoration;
         case STEEL_SLAB_BOTTOM:
            return IEContent.blockStorageSlabs;
         case STEEL_BLOCK:
            return IEContent.blockStorage;
         case TREATED_WOOD:
            return IEContent.blockTreatedWood;
         default:
            return IEContent.blockMetalDecoration;
      }
   }

   public static int getWorldMeta(CokerStructure.Component c) {
      switch (c) {
         case REDSTONE_ENGINEERING:
            return 3;
         case STEEL_GRATING_SLAB_TOP:
            return 8;
         case FLUID_PIPE:
            return 5;
         case CONCRETE:
            return 4;
         case CONCRETE_TILE:
            return 5;
         case STEEL_SLAB_BOTTOM:
         case STEEL_BLOCK:
            return 7;
         case TREATED_WOOD:
            return 0;
         case STEEL_SCAFFOLDING:
            return 1;
         case IRON_SHEETMETAL:
            return 10;
         case LIGHT_ENGINEERING:
            return 7;
         case HEAVY_ENGINEERING:
            return 5;
         case STEEL_FENCE:
            return 0;
         default:
            throw new IllegalArgumentException("component");
      }
   }

   public static ItemStack stackFor(CokerStructure.Component c) {
      return new ItemStack(getBlock(c), 1, c == CokerStructure.Component.STEEL_GRATING_SLAB_TOP ? 0 : getWorldMeta(c));
   }

   public static ItemStack stackForCanonicalIndex(int index) {
      CokerStructure.Entry e = CokerStructure.getEntryByIndex(index);
      return e == null ? null : stackFor(e.getComponent());
   }

   public static boolean matches(World world, CokerStructure.WorldPos p, CokerStructure.Component c) {
      if (world != null
         && world.blockExists(p.x, p.y, p.z)
         && world.getBlock(p.x, p.y, p.z) == getBlock(c)
         && world.getBlockMetadata(p.x, p.y, p.z) == getWorldMeta(c)) {
         TileEntity tile = world.getTileEntity(p.x, p.y, p.z);
         if (c == CokerStructure.Component.FLUID_PIPE) {
            return tile instanceof TileEntityFluidPipe && ((TileEntityFluidPipe)tile).scaffoldCovering == null;
         } else {
            return c != CokerStructure.Component.STEEL_SLAB_BOTTOM ? tile == null : tile instanceof TileEntityIESlab && ((TileEntityIESlab)tile).slabType == 0;
         }
      } else {
         return false;
      }
   }
}
