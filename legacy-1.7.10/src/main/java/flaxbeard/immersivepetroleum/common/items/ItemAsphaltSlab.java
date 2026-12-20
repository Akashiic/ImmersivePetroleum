package flaxbeard.immersivepetroleum.common.items;

import flaxbeard.immersivepetroleum.common.PetroleumMaterialContent;
import net.minecraft.block.Block;
import net.minecraft.item.ItemSlab;

public final class ItemAsphaltSlab extends ItemSlab {
   public ItemAsphaltSlab(Block block) {
      super(block, PetroleumMaterialContent.ASPHALT_SLAB, PetroleumMaterialContent.ASPHALT_DOUBLE_SLAB, false);
   }
}
