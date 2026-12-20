package flaxbeard.immersivepetroleum.common.machine.coker;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public final class CokerItems {
   private CokerItems() {
   }

   public static String identity(ItemStack stack) {
      if (stack != null
         && stack.getItem() != null
         && stack.stackSize > 0
         && stack.stackSize <= 64
         && !stack.hasTagCompound()
         && stack.getItemDamage() >= 0
         && stack.getItemDamage() < 32767) {
         Object name = Item.itemRegistry.getNameForObject(stack.getItem());
         return name == null ? null : name.toString();
      } else {
         return null;
      }
   }

   public static ItemStack stack(String id, int metadata, int amount) {
      Object raw = Item.itemRegistry.getObject(id);
      if (raw instanceof Item && id.equals(Item.itemRegistry.getNameForObject(raw))) {
         ItemStack result = new ItemStack((Item)raw, amount, metadata);
         ItemStack query = result.copy();
         int limit = query.getMaxStackSize();
         if (ItemStack.areItemStacksEqual(query, result) && amount >= 1 && amount <= Math.min(64, limit)) {
            return result;
         } else {
            throw new IllegalArgumentException("Coker item stack limit or callback " + id);
         }
      } else {
         throw new IllegalArgumentException("unregistered Coker item " + id);
      }
   }
}
