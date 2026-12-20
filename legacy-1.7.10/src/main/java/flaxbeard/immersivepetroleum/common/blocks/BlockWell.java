package flaxbeard.immersivepetroleum.common.blocks;

import flaxbeard.immersivepetroleum.common.tile.TileEntityWell;
import java.util.Random;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public final class BlockWell extends BlockContainer {
   public BlockWell() {
      super(Material.rock);
      this.setBlockName("immersivepetroleum.well");
      this.setBlockTextureName("bedrock");
      this.setBlockUnbreakable();
      this.setResistance(6000000.0F);
      this.setStepSound(soundTypePiston);
      this.disableStats();
   }

   public TileEntity createNewTileEntity(World world, int meta) {
      return new TileEntityWell();
   }

   public Item getItemDropped(int meta, Random random, int fortune) {
      return null;
   }
}
