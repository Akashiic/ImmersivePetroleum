package flaxbeard.immersivepetroleum.common.fluids.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDispenser;
import net.minecraft.dispenser.BehaviorDefaultDispenseItem;
import net.minecraft.dispenser.IBehaviorDispenseItem;
import net.minecraft.dispenser.IBlockSource;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityDispenser;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;

public final class PetroleumBucketDispensers {
   private static boolean installed;

   private PetroleumBucketDispensers() {
   }

   public static synchronized void install() {
      if (!installed) {
         final IBehaviorDispenseItem previous = (IBehaviorDispenseItem)BlockDispenser.dispenseBehaviorRegistry.getObject(Items.bucket);
         final BehaviorDefaultDispenseItem collect = new BehaviorDefaultDispenseItem() {
            protected ItemStack dispenseStack(IBlockSource source, ItemStack stack) {
               if (stack != null && stack.getItem() == Items.bucket && stack.stackSize >= 1 && !source.getWorld().isRemote) {
                  PetroleumBucketDispensers.Target target = new PetroleumBucketDispensers.Target(source);
                  World world = source.getWorld();
                  if (!world.blockExists(target.x, target.y, target.z)) {
                     return stack;
                  } else {
                     Block raw = world.getBlock(target.x, target.y, target.z);
                     if (!(raw instanceof BlockPetroleumFluid)) {
                        return stack;
                     } else {
                        BlockPetroleumFluid fluid = (BlockPetroleumFluid)raw;
                        if (!(source.getBlockTileEntity() instanceof TileEntityDispenser)) {
                           return stack;
                        } else {
                           TileEntityDispenser inventory = (TileEntityDispenser)source.getBlockTileEntity();
                           int destination = -1;
                           if (stack.stackSize > 1) {
                              for (int i = 0; i < inventory.getSizeInventory(); i++) {
                                 if (inventory.getStackInSlot(i) == null) {
                                    destination = i;
                                    break;
                                 }
                              }

                              if (destination < 0) {
                                 return stack;
                              }
                           }

                           if (fluid.drain(world, target.x, target.y, target.z, true) == null) {
                              return stack;
                           } else {
                              ItemStack result = new ItemStack(PetroleumWorldFluids.bucket(fluid.fluidName()));
                              if (stack.stackSize == 1) {
                                 return result;
                              } else {
                                 stack.stackSize--;
                                 inventory.setInventorySlotContents(destination, result);
                                 return stack;
                              }
                           }
                        }
                     }
                  }
               } else {
                  return stack;
               }
            }
         };
         BlockDispenser.dispenseBehaviorRegistry
            .putObject(
               Items.bucket,
               new IBehaviorDispenseItem() {
                  public ItemStack dispense(IBlockSource source, ItemStack stack) {
                     PetroleumBucketDispensers.Target target = new PetroleumBucketDispensers.Target(source);
                     World world = source.getWorld();
                     return world.blockExists(target.x, target.y, target.z)
                           && world.getBlock(target.x, target.y, target.z) instanceof BlockPetroleumFluid
                        ? collect.dispense(source, stack)
                        : previous.dispense(source, stack);
                  }
               }
            );
         BehaviorDefaultDispenseItem place = new BehaviorDefaultDispenseItem() {
            protected ItemStack dispenseStack(IBlockSource source, ItemStack stack) {
               if (stack != null && stack.stackSize == 1 && stack.getItem() instanceof ItemPetroleumBucket) {
                  PetroleumBucketDispensers.Target target = new PetroleumBucketDispensers.Target(source);
                  return ((ItemPetroleumBucket)stack.getItem()).tryPlaceContainedLiquid(source.getWorld(), target.x, target.y, target.z)
                     ? new ItemStack(Items.bucket)
                     : super.dispenseStack(source, stack);
               } else {
                  return stack;
               }
            }
         };

         for (String name : PetroleumWorldFluids.blocks().keySet()) {
            BlockDispenser.dispenseBehaviorRegistry.putObject(PetroleumWorldFluids.bucket(name), place);
         }

         installed = true;
      }
   }

   private static final class Target {
      final int x;
      final int y;
      final int z;

      Target(IBlockSource source) {
         EnumFacing facing = BlockDispenser.func_149937_b(source.getBlockMetadata());
         this.x = source.getXInt() + facing.getFrontOffsetX();
         this.y = source.getYInt() + facing.getFrontOffsetY();
         this.z = source.getZInt() + facing.getFrontOffsetZ();
      }
   }
}
