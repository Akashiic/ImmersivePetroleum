package flaxbeard.immersivepetroleum.common.machine.oiltank;

import blusunrize.immersiveengineering.common.IEContent;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

public final class OilTankMaterials {
   private OilTankMaterials() {
   }

   public static Block getBlock(OilTankStructure.Component component) {
      return (Block)(component == OilTankStructure.Component.STEEL_GRATING_SLAB_TOP ? PetroleumBlocks.STEEL_GRATING_SLAB : IEContent.blockMetalDecoration);
   }

   public static int getWorldMeta(OilTankStructure.Component component) {
      switch (component) {
         case IRON_SHEETMETAL:
            return 10;
         case STEEL_FENCE:
            return 0;
         case STEEL_SCAFFOLDING:
            return 1;
         case STEEL_GRATING_SLAB_TOP:
            return 8;
         default:
            throw new IllegalArgumentException("component");
      }
   }

   public static boolean matches(World world, OilTankStructure.WorldPos pos, OilTankStructure.Component component) {
      return world != null
         && pos != null
         && component != null
         && world.blockExists(pos.x, pos.y, pos.z)
         && world.getBlock(pos.x, pos.y, pos.z) == getBlock(component)
         && world.getBlockMetadata(pos.x, pos.y, pos.z) == getWorldMeta(component)
         && world.getTileEntity(pos.x, pos.y, pos.z) == null;
   }

   public static ItemStack stackFor(OilTankStructure.Component component) {
      return new ItemStack(getBlock(component), 1, component == OilTankStructure.Component.STEEL_GRATING_SLAB_TOP ? 0 : getWorldMeta(component));
   }

   public static ItemStack stackForCanonicalIndex(int index) {
      OilTankStructure.Entry entry = OilTankStructure.getEntryByIndex(index);
      return entry == null ? null : stackFor(entry.getComponent());
   }
}
