package flaxbeard.immersivepetroleum.common.crafting;

import flaxbeard.immersivepetroleum.common.PetroleumItems;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.World;

public final class ConcreteMixRecipe implements IRecipe {
   public boolean matches(InventoryCrafting grid, World world) {
      int sand = 0;
      int gravel = 0;
      int clay = 0;
      int bucket = 0;

      for (int slot = 0; slot < grid.getSizeInventory(); slot++) {
         ItemStack stack = grid.getStackInSlot(slot);
         if (stack != null) {
            if (stack.stackSize <= 0) {
               return false;
            }

            Item item = stack.getItem();
            if (item == Item.getItemFromBlock(Blocks.sand) && stack.getItemDamage() <= 1 && stack.getItemDamage() >= 0) {
               sand++;
            } else if (item == Item.getItemFromBlock(Blocks.gravel) && stack.getItemDamage() == 0) {
               gravel++;
            } else if (item == Items.clay_ball) {
               clay++;
            } else {
               if (item != Items.bucket
                  && (item != PetroleumItems.CONCRETE_BUCKET || stack.stackSize != 1 || stack.hasTagCompound() && stack.getTagCompound().hasKey("Fluid"))
                  )
                {
                  return false;
               }

               bucket++;
            }
         }
      }

      return sand == 4 && gravel == 2 && clay == 2 && bucket == 1;
   }

   public ItemStack getCraftingResult(InventoryCrafting grid) {
      return this.getRecipeOutput();
   }

   public int getRecipeSize() {
      return 9;
   }

   public ItemStack getRecipeOutput() {
      return new ItemStack(PetroleumItems.CONCRETE_DRY_BUCKET);
   }
}
