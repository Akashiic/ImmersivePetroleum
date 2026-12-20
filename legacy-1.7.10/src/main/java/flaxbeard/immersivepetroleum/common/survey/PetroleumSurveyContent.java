package flaxbeard.immersivepetroleum.common.survey;

import blusunrize.immersiveengineering.common.IEContent;
import cpw.mods.fml.common.registry.GameRegistry;
import flaxbeard.immersivepetroleum.common.blocks.BlockSeismicSurvey;
import flaxbeard.immersivepetroleum.common.items.ItemBlockSeismicSurvey;
import flaxbeard.immersivepetroleum.common.items.ItemSurveyResult;
import flaxbeard.immersivepetroleum.common.tile.TileEntitySeismicSurvey;
import net.minecraft.item.ItemStack;

public final class PetroleumSurveyContent {
   public static final BlockSeismicSurvey BLOCK_SEISMIC_SURVEY = new BlockSeismicSurvey();
   public static final ItemSurveyResult ITEM_SURVEY_RESULT = new ItemSurveyResult();
   private static boolean registered;
   private static boolean recipes;

   private PetroleumSurveyContent() {
   }

   public static synchronized void registerAll() {
      if (!registered) {
         GameRegistry.registerBlock(BLOCK_SEISMIC_SURVEY, ItemBlockSeismicSurvey.class, "seismic_survey");
         GameRegistry.registerItem(ITEM_SURVEY_RESULT, "survey_result");
         GameRegistry.registerTileEntity(TileEntitySeismicSurvey.class, "immersivepetroleum:seismic_survey");
         registered = true;
      }
   }

   public static synchronized void registerRecipes() {
      if (!recipes) {
         if (!registered) {
            throw new IllegalStateException("register survey content first");
         } else {
            String[] materials = IEContent.itemMaterial.getSubNames();
            if (materials.length > 11 && "gunpartBarrel".equals(materials[7]) && "gunpartHammer".equals(materials[10]) && "componentIron".equals(materials[11])
               )
             {
               GameRegistry.addRecipe(
                  new ItemStack(BLOCK_SEISMIC_SURVEY),
                  new Object[]{
                     "SBH",
                     "SBS",
                     "MLM",
                     'S',
                     new ItemStack(IEContent.blockMetalDecoration, 1, 1),
                     'B',
                     new ItemStack(IEContent.itemMaterial, 1, 7),
                     'H',
                     new ItemStack(IEContent.itemMaterial, 1, 10),
                     'M',
                     new ItemStack(IEContent.itemMaterial, 1, 11),
                     'L',
                     new ItemStack(IEContent.blockMetalDecoration, 1, 7)
                  }
               );
               recipes = true;
            } else {
               throw new IllegalStateException("unsupported IE seismic recipe materials");
            }
         }
      }
   }

   public static boolean isBuckshot(ItemStack stack) {
      return stack != null && stack.stackSize > 0 && stack.getItem() == IEContent.itemBullet && stack.getItemDamage() == 4 && !stack.hasTagCompound();
   }

   public static ItemStack ammunition(boolean spent) {
      return new ItemStack(IEContent.itemBullet, 1, spent ? 1 : 4);
   }
}
