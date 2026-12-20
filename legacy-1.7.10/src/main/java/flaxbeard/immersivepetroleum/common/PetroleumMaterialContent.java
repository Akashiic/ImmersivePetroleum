package flaxbeard.immersivepetroleum.common;

import blusunrize.immersiveengineering.api.crafting.ArcFurnaceRecipe;
import blusunrize.immersiveengineering.api.crafting.BlastFurnaceRecipe;
import blusunrize.immersiveengineering.api.crafting.CrusherRecipe;
import blusunrize.immersiveengineering.api.energy.DieselHandler;
import blusunrize.immersiveengineering.common.IEContent;
import cpw.mods.fml.common.IFuelHandler;
import cpw.mods.fml.common.registry.GameRegistry;
import flaxbeard.immersivepetroleum.common.blocks.BlockAsphaltSlab;
import flaxbeard.immersivepetroleum.common.blocks.BlockAsphaltStairs;
import flaxbeard.immersivepetroleum.common.blocks.BlockPetroleumMaterial;
import flaxbeard.immersivepetroleum.common.items.ItemAsphaltSlab;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;

public final class PetroleumMaterialContent implements IFuelHandler {
   public static final BlockPetroleumMaterial ASPHALT = new BlockPetroleumMaterial(BlockPetroleumMaterial.Kind.ASPHALT);
   public static final BlockPetroleumMaterial PETCOKE_BLOCK = new BlockPetroleumMaterial(BlockPetroleumMaterial.Kind.PETCOKE);
   public static final BlockPetroleumMaterial PARAFFIN_WAX_BLOCK = new BlockPetroleumMaterial(BlockPetroleumMaterial.Kind.PARAFFIN_WAX);
   public static final BlockAsphaltSlab ASPHALT_SLAB = new BlockAsphaltSlab(false);
   public static final BlockAsphaltSlab ASPHALT_DOUBLE_SLAB = new BlockAsphaltSlab(true);
   public static final BlockAsphaltStairs ASPHALT_STAIRS = new BlockAsphaltStairs(ASPHALT);
   private static boolean registered;
   private static boolean recipes;

   private PetroleumMaterialContent() {
   }

   public static synchronized void registerAll() {
      if (!registered) {
         GameRegistry.registerBlock(ASPHALT, "asphalt");
         GameRegistry.registerBlock(PETCOKE_BLOCK, "petcoke_block");
         GameRegistry.registerBlock(PARAFFIN_WAX_BLOCK, "paraffin_wax_block");
         GameRegistry.registerBlock(ASPHALT_SLAB, ItemAsphaltSlab.class, "asphalt_slab");
         GameRegistry.registerBlock(ASPHALT_DOUBLE_SLAB, (Class)null, "asphalt_double_slab");
         GameRegistry.registerBlock(ASPHALT_STAIRS, "asphalt_stair");
         OreDictionary.registerOre("fuelPetcoke", PetroleumItems.PETCOKE);
         OreDictionary.registerOre("dustPetcoke", PetroleumItems.PETCOKE_DUST);
         OreDictionary.registerOre("blockPetcoke", PETCOKE_BLOCK);
         OreDictionary.registerOre("waxParaffin", PetroleumItems.PARAFFIN_WAX);
         OreDictionary.registerOre("dustSulfur", PetroleumItems.SULFUR_DUST);
         OreDictionary.registerOre("blockAsphalt", ASPHALT);
         GameRegistry.registerFuelHandler(new PetroleumMaterialContent());
         MinecraftForge.EVENT_BUS.register(new PetroleumSurfaceMovement());
         registered = true;
      }
   }

   public static synchronized void registerRecipes() {
      if (!recipes) {
         if (!registered) {
            throw new IllegalStateException("register materials first");
         } else {
            compress(PetroleumItems.PETCOKE, PETCOKE_BLOCK);
            compress(PetroleumItems.PARAFFIN_WAX, PARAFFIN_WAX_BLOCK);
            GameRegistry.addRecipe(
               new ShapedOreRecipe(
                  new ItemStack(ASPHALT, 8),
                  new Object[]{
                     "SCS", "GBG", "SCS", 'S', Blocks.sand, 'C', PetroleumItems.BITUMEN, 'G', Blocks.gravel, 'B', Items.water_bucket
                  }
               )
            );
            GameRegistry.addRecipe(new ItemStack(ASPHALT_SLAB, 6), new Object[]{"AAA", 'A', ASPHALT});
            GameRegistry.addRecipe(new ItemStack(ASPHALT, 1), new Object[]{"S", "S", 'S', ASPHALT_SLAB});
            GameRegistry.addRecipe(new ItemStack(ASPHALT_STAIRS, 6), new Object[]{"A  ", "AA ", "AAA", 'A', ASPHALT});
            CrusherRecipe.addRecipe(new ItemStack(PetroleumItems.PETCOKE_DUST), "fuelPetcoke", 2400);
            CrusherRecipe.addRecipe(new ItemStack(PetroleumItems.PETCOKE_DUST, 9), "blockPetcoke", 4800);
            BlastFurnaceRecipe.addBlastFuel("fuelPetcoke", 1200);
            BlastFurnaceRecipe.addBlastFuel("blockPetcoke", 12000);
            ArcFurnaceRecipe.addRecipe(
               new ItemStack(IEContent.itemMetal, 1, 7), "ingotIron", new ItemStack(IEContent.itemMaterial, 1, 13), 400, 512, new Object[]{"dustPetcoke"}
            );
            DieselHandler.addSqueezerRecipe(new ItemStack(PetroleumItems.PETCOKE_DUST, 8), 240, null, new ItemStack(IEContent.itemMetal, 1, 19));
            recipes = true;
         }
      }
   }

   private static void compress(Item input, Block block) {
      GameRegistry.addRecipe(new ItemStack(block), new Object[]{"CCC", "CCC", "CCC", 'C', input});
      GameRegistry.addShapelessRecipe(new ItemStack(input, 9), new Object[]{new ItemStack(block)});
   }

   public int getBurnTime(ItemStack stack) {
      if (stack != null && stack.stackSize > 0) {
         Item item = stack.getItem();
         if (item == PetroleumItems.PETCOKE) {
            return 3200;
         } else if (item == PetroleumItems.PARAFFIN_WAX) {
            return 800;
         } else if (item == Item.getItemFromBlock(PETCOKE_BLOCK)) {
            return 32000;
         } else {
            return item == Item.getItemFromBlock(PARAFFIN_WAX_BLOCK) ? 8000 : 0;
         }
      } else {
         return 0;
      }
   }
}
