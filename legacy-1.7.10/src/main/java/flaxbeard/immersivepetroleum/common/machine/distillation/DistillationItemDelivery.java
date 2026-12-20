package flaxbeard.immersivepetroleum.common.machine.distillation;

import blusunrize.immersiveengineering.common.util.Utils;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

public final class DistillationItemDelivery {
   private DistillationItemDelivery() {
   }

   public static String flush(
      World world, int x, int y, int z, ForgeDirection direction, DistillationDeliveryLedger ledger, DistillationItemDelivery.Owner owner
   ) {
      if (world != null && !world.isRemote && owner.live()) {
         if (!world.blockExists(x, y, z)) {
            return null;
         } else {
            for (int attempt = 0; attempt < 16 && ledger.canOffer(); attempt++) {
               DistillationDeliveryLedger.Ticket ticket = null;

               try {
                  if (!world.blockExists(x, y, z)) {
                     return null;
                  }

                  DistillationDeliveryLedger.Entry head = ledger.peek();
                  Item item = findItem(head.getItemId());
                  if (item == null) {
                     return "unregistered byproduct " + head.getItemId();
                  }

                  ItemStack limitProbe = new ItemStack(item, 1);
                  ItemStack limitBefore = limitProbe.copy();
                  int limit = limitProbe.getMaxStackSize();
                  if (limit < 1 || !ItemStack.areItemStacksEqual(limitProbe, limitBefore) || !owner.live()) {
                     return "invalid stack-limit callback";
                  }

                  int offered = Math.min(head.getCount(), Math.min(limit, 64));
                  ItemStack offer = new ItemStack(item, offered);
                  TileEntity target = world.getTileEntity(x, y, z);
                  if (target instanceof IInventory) {
                     ticket = ledger.begin(offered);
                     owner.checkpoint();
                     ItemStack argument = offer.copy();
                     ItemStack remainder = Utils.insertStackIntoInventory((IInventory)target, argument, direction.getOpposite().ordinal());
                     if (!owner.live()
                        || !world.blockExists(x, y, z)
                        || target.isInvalid()
                        || world.getTileEntity(x, y, z) != target
                        || !sameKind(argument, offer)
                        || argument.stackSize < 0
                        || argument.stackSize > offered
                        || remainder != null && (!sameKind(remainder, offer) || remainder.stackSize < 0 || remainder.stackSize > offered)) {
                        return uncertain(ledger, ticket, owner, "inventory acknowledgement/identity");
                     }

                     int left = remainder == null ? 0 : remainder.stackSize;
                     ledger.acknowledge(ticket, offered - left);
                     ticket = null;
                     owner.checkpoint();
                     if (left == 0) {
                        continue;
                     }

                     offered = left;
                     offer = new ItemStack(item, left);
                  }

                  if (!owner.live()) {
                     return "owner changed before item publication";
                  }

                  if (!world.blockExists(x, y, z)) {
                     return null;
                  }

                  ticket = ledger.begin(offered);
                  owner.checkpoint();
                  EntityItem entity = new EntityItem(world, x + 0.5, y + 0.25, z + 0.5, offer.copy());
                  entity.motionX = 0.075 * direction.offsetX;
                  entity.motionY = 0.025;
                  entity.motionZ = 0.075 * direction.offsetZ;
                  boolean accepted = world.spawnEntityInWorld(entity);
                  boolean unchanged = entity.worldObj == world && !entity.isDead && ItemStack.areItemStacksEqual(entity.getEntityItem(), offer);
                  boolean present = world.loadedEntityList.contains(entity);
                  if (!owner.live() || !unchanged || accepted != present || accepted != entity.addedToChunk) {
                     return uncertain(ledger, ticket, owner, "entity acknowledgement/identity");
                  }

                  ledger.acknowledge(ticket, accepted ? offered : 0);
                  ticket = null;
                  owner.checkpoint();
                  if (!accepted) {
                     return null;
                  }
               } catch (RuntimeException var21) {
                  return uncertain(ledger, ticket, owner, "callback " + var21.getClass().getSimpleName());
               }
            }

            return null;
         }
      } else {
         return "delivery owner unavailable";
      }
   }

   private static boolean sameKind(ItemStack stack, ItemStack expected) {
      return stack != null && stack.isItemEqual(expected) && ItemStack.areItemStackTagsEqual(stack, expected);
   }

   private static Item findItem(String id) {
      int split = id.indexOf(58);
      return GameRegistry.findItem(id.substring(0, split), id.substring(split + 1));
   }

   private static String uncertain(
      DistillationDeliveryLedger ledger, DistillationDeliveryLedger.Ticket ticket, DistillationItemDelivery.Owner owner, String reason
   ) {
      if (ticket != null && ledger.getPhase() == DistillationDeliveryLedger.Phase.IN_FLIGHT) {
         ledger.markUncertain(ticket);
      }

      try {
         owner.checkpoint();
         return reason;
      } catch (RuntimeException var5) {
         return reason + "; checkpoint " + var5.getClass().getSimpleName();
      }
   }

   public interface Owner {
      boolean live();

      void checkpoint();
   }
}
