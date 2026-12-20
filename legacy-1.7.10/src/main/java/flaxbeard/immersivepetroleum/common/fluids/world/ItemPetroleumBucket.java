package flaxbeard.immersivepetroleum.common.fluids.world;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBucket;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class ItemPetroleumBucket extends ItemBucket {
   private final BlockPetroleumFluid fluidBlock;
   private final int tint;

   ItemPetroleumBucket(BlockPetroleumFluid block, int tint) {
      super(block);
      this.fluidBlock = block;
      this.tint = tint;
      this.setUnlocalizedName("immersivepetroleum." + block.fluidName() + "Bucket");
      this.setTextureName("minecraft:bucket_water");
      this.setContainerItem(Items.bucket);
      this.setCreativeTab(ImmersiveEngineering.creativeTab);
   }

   public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
      return stack != null
            && stack.getItem() == this
            && stack.stackSize == 1
            && player != null
            && player.worldObj == world
            && !player.isDead
            && player.getCurrentEquippedItem() == stack
         ? super.onItemRightClick(stack, world, player)
         : stack;
   }

   public boolean tryPlaceContainedLiquid(World world, int x, int y, int z) {
      if (world != null && world.blockExists(x, y, z) && world.getTileEntity(x, y, z) == null) {
         Block old = world.getBlock(x, y, z);
         int meta = world.getBlockMetadata(x, y, z);
         if (!old.getMaterial().isSolid() && (old != this.fluidBlock || meta != 0)) {
            if (world.isRemote) {
               return false;
            } else {
               boolean placed;
               try {
                  placed = world.setBlock(x, y, z, this.fluidBlock, 0, 3);
               } catch (RuntimeException var10) {
                  placed = world.getBlock(x, y, z) == this.fluidBlock && world.getBlockMetadata(x, y, z) == 0;
                  ImmersivePetroleum.logger.error("Petroleum bucket placement callback failed at {},{},{}: {}", new Object[]{x, y, z, var10.toString()});
               }

               if (placed && !old.getMaterial().isLiquid()) {
                  try {
                     old.dropBlockAsItem(world, x, y, z, meta, 0);
                  } catch (RuntimeException var9) {
                     ImmersivePetroleum.logger.error("Replaced block drop failed at {},{},{}: {}", new Object[]{x, y, z, var9.toString()});
                  }
               }

               return placed;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public String getItemStackDisplayName(ItemStack stack) {
      Fluid fluid = FluidRegistry.getFluid(this.fluidBlock.fluidName());
      String name = fluid == null ? this.fluidBlock.fluidName() : new FluidStack(fluid, 1000).getLocalizedName();
      return StatCollector.translateToLocalFormatted("item.immersivepetroleum.fluidBucket.format", new Object[]{name});
   }

   @SideOnly(Side.CLIENT)
   public int getColorFromItemStack(ItemStack stack, int pass) {
      return this.tint;
   }
}
