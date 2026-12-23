package flaxbeard.immersivepetroleum.common.machine.pumpjack;

import blusunrize.immersiveengineering.common.IEContent;
import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

public final class PumpjackMaterials {
   private PumpjackMaterials() {
   }

   public static Block getBlock(PumpjackStructure.Component component) {
      switch (component) {
         case STEEL_SCAFFOLDING:
         case LIGHT_ENGINEERING:
         case HEAVY_ENGINEERING:
            return IEContent.blockMetalDecoration;
         case TREATED_FENCE:
            return IEContent.blockWoodenDecoration;
         case REDSTONE_ENGINEERING:
         case STEEL_SHEETMETAL:
            return IEContent.blockMetalDecoration2;
         case STEEL_BLOCK:
            return IEContent.blockStorage;
         case FLUID_PIPE:
            return IEContent.blockFluidPipe;
         default:
            throw new IllegalArgumentException("Unknown Pumpjack component " + component);
      }
   }

   public static int getMeta(PumpjackStructure.Component component) {
      switch (component) {
         case STEEL_SCAFFOLDING:
            return 1;
         case LIGHT_ENGINEERING:
            return 7;
         case HEAVY_ENGINEERING:
            return 5;
         case TREATED_FENCE:
            return 1;
         case REDSTONE_ENGINEERING:
            return 3;
         case STEEL_SHEETMETAL:
            return 2;
         case STEEL_BLOCK:
            return 7;
         case FLUID_PIPE:
            return 0;
         default:
            throw new IllegalArgumentException("Unknown Pumpjack component " + component);
      }
   }

   public static boolean matches(World world, PumpjackStructure.WorldPos pos, PumpjackStructure.Component component) {
      if (world != null && pos != null && component != null) {
         if (world.getBlock(pos.x, pos.y, pos.z) != getBlock(component) || world.getBlockMetadata(pos.x, pos.y, pos.z) != getMeta(component)) {
            return false;
         } else {
            return component != PumpjackStructure.Component.FLUID_PIPE || IEParts.isPlainPipe(world, pos.x, pos.y, pos.z);
         }
      } else {
         return false;
      }
   }

   public static ItemStack stackFor(PumpjackStructure.Component component) {
      return new ItemStack(getBlock(component), 1, getMeta(component));
   }

   public static ItemStack stackForCanonicalIndex(int index) {
      PumpjackStructure.Entry entry = PumpjackStructure.getEntryByCanonicalIndex(index);
      return entry == null ? null : stackFor(entry.getComponent());
   }
}
