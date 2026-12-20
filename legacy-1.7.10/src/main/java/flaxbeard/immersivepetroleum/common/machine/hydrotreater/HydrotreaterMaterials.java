package flaxbeard.immersivepetroleum.common.machine.hydrotreater;

import blusunrize.immersiveengineering.common.IEContent;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

public final class HydrotreaterMaterials {
   private HydrotreaterMaterials() {
   }

   public static Block getBlock(HydrotreaterStructure.Component component) {
      switch (component) {
         case STEEL_SCAFFOLDING:
         case IRON_SHEETMETAL:
         case LIGHT_ENGINEERING:
         case HEAVY_ENGINEERING:
            return IEContent.blockMetalDecoration;
         case REDSTONE_ENGINEERING:
            return IEContent.blockMetalDecoration2;
         default:
            throw new IllegalArgumentException("Unknown Hydrotreater component " + component);
      }
   }

   public static int getWorldMeta(HydrotreaterStructure.Component component) {
      switch (component) {
         case STEEL_SCAFFOLDING:
            return 1;
         case IRON_SHEETMETAL:
            return 10;
         case LIGHT_ENGINEERING:
            return 7;
         case HEAVY_ENGINEERING:
            return 5;
         case REDSTONE_ENGINEERING:
            return 3;
         default:
            throw new IllegalArgumentException("Unknown Hydrotreater component " + component);
      }
   }

   public static boolean matches(World world, HydrotreaterStructure.WorldPos pos, HydrotreaterStructure.Component component) {
      if (world != null && pos != null && component != null && world.blockExists(pos.x, pos.y, pos.z)) {
         return world.getBlock(pos.x, pos.y, pos.z) == getBlock(component) && world.getBlockMetadata(pos.x, pos.y, pos.z) == getWorldMeta(component)
            ? world.getTileEntity(pos.x, pos.y, pos.z) == null
            : false;
      } else {
         return false;
      }
   }

   public static ItemStack stackFor(HydrotreaterStructure.Component component) {
      int meta = getWorldMeta(component);
      return new ItemStack(getBlock(component), 1, meta);
   }

   public static ItemStack stackForCanonicalIndex(int index) {
      for (HydrotreaterStructure.Entry entry : HydrotreaterStructure.getEntries()) {
         if (entry.getCanonicalIndex() == index) {
            return stackFor(entry.getComponent());
         }
      }

      return null;
   }
}
