package flaxbeard.immersivepetroleum.common.molotov;

import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluids;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidHandler;

public final class ItemGasolineBottle extends Item {
   public static final int FILLED_AMOUNT = 250;

   public ItemGasolineBottle() {
      this.setMaxStackSize(16);
      this.setUnlocalizedName("immersivepetroleum.gasoline_bottle");
      this.setTextureName("immersivepetroleum:gasoline_bottle");
      this.setCreativeTab(CreativeTabs.tabMisc);
   }

   public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hx, float hy, float hz) {
      if (!world.captureBlockSnapshots
         && PetroleumConfig.enableGasolineBottle
         && world.blockExists(x, y, z)
         && world.canMineBlock(player, x, y, z)
         && player.canPlayerEdit(x, y, z, side, stack)) {
         TileEntity tile = world.getTileEntity(x, y, z);
         if (!(tile instanceof IFluidHandler)) {
            return false;
         } else {
            return world.isRemote ? true : this.transfer(player, stack, tile);
         }
      } else {
         return false;
      }
   }

   public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
      if (PetroleumConfig.enableGasolineBottle && !world.captureBlockSnapshots && !MolotovTransactions.busy(player)) {
         double reach = player instanceof EntityPlayerMP ? ((EntityPlayerMP)player).theItemInWorldManager.getBlockReachDistance() : 5.0;
         Vec3 start = Vec3.createVectorHelper(player.posX, player.posY + player.getEyeHeight(), player.posZ);
         Vec3 look = player.getLook(1.0F);
         Vec3 end = start.addVector(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach);
         if (!Double.isNaN(reach)
            && !Double.isInfinite(reach)
            && !(reach <= 0.0)
            && !Double.isNaN(end.xCoord)
            && !Double.isNaN(end.yCoord)
            && !Double.isNaN(end.zCoord)
            && !(Math.abs(end.xCoord) > 2.9999999E7)
            && !(Math.abs(end.zCoord) > 2.9999999E7)) {
            int minX = (int)Math.floor(Math.min(start.xCoord, end.xCoord)) >> 4;
            int maxX = (int)Math.floor(Math.max(start.xCoord, end.xCoord)) >> 4;
            int minZ = (int)Math.floor(Math.min(start.zCoord, end.zCoord)) >> 4;
            int maxZ = (int)Math.floor(Math.max(start.zCoord, end.zCoord)) >> 4;

            for (int cx = minX; cx <= maxX; cx++) {
               for (int cz = minZ; cz <= maxZ; cz++) {
                  if (!world.getChunkProvider().chunkExists(cx, cz)) {
                     return stack;
                  }
               }
            }

            MovingObjectPosition hit = world.rayTraceBlocks(start, end, false);
            if (hit != null && hit.typeOfHit == MovingObjectType.BLOCK) {
               this.onItemUse(stack, player, world, hit.blockX, hit.blockY, hit.blockZ, hit.sideHit, 0.0F, 0.0F, 0.0F);
            }

            return player.inventory.getCurrentItem();
         } else {
            return stack;
         }
      } else {
         return stack;
      }
   }

   public boolean transfer(EntityPlayer player, ItemStack held, TileEntity tile) {
      World world = player.worldObj;
      if (PetroleumConfig.enableGasolineBottle
         && !world.isRemote
         && held != null
         && held.getItem() == this
         && held.stackSize >= 1
         && tile instanceof IFluidHandler
         && !tile.isInvalid()
         && tile.getWorldObj() == world
         && world.blockExists(tile.xCoord, tile.yCoord, tile.zCoord)
         && world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) == tile
         && MolotovTransactions.enter(player)) {
         int slot = player.inventory.currentItem;
         ItemStack before = held.copy();
         String token = null;
         MolotovWorldData journal = MolotovWorldData.get(world);
         boolean success = false;

         int accepted;
         try {
            if (journal.isQuarantined() || !MolotovTransactions.sameHeld(player, slot, held, before)) {
               return false;
            }

            FluidStack offered = new FluidStack(PetroleumFluids.getByRegistryName("gasoline").getCurrentDefault(), 250);
            int simulated = ((IFluidHandler)tile).fill(ForgeDirection.UNKNOWN, offered.copy(), false);
            if (simulated != 250
               || !MolotovTransactions.sameHeld(player, slot, held, before)
               || tile.isInvalid()
               || !world.blockExists(tile.xCoord, tile.yCoord, tile.zCoord)
               || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile) {
               return false;
            }

            ItemStack one = before.copy();
            one.stackSize = 1;
            token = journal.begin(player, one, "gasoline_fill");
            if (token != null) {
               if (!player.capabilities.isCreativeMode) {
                  MolotovTransactions.reserveOne(player, slot);
               }

               accepted = ((IFluidHandler)tile).fill(ForgeDirection.UNKNOWN, offered.copy(), true);
               if (accepted == 250) {
                  journal.complete(token, player.capabilities.isCreativeMode ? null : new ItemStack(Items.glass_bottle));
                  return true;
               } else if (accepted == 0) {
                  if (player.capabilities.isCreativeMode) {
                     journal.complete(token, null);
                  } else {
                     journal.rejected(token);
                  }

                  return success;
               } else {
                  journal.uncertain(token, "non_atomic_fluid_ack", accepted);
                  return success;
               }
            }

            accepted = 0;
         } catch (RuntimeException var17) {
            if (token != null) {
               journal.uncertain(token, "fluid_callback: " + var17.getClass().getName(), -1);
            }

            return success;
         } finally {
            MolotovTransactions.leave(player);
            if (token != null) {
               journal.deliver(world, token);
            }
         }

         return false;
      } else {
         return false;
      }
   }
}
