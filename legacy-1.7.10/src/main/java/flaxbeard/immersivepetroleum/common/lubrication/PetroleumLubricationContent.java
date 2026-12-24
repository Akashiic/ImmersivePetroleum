package flaxbeard.immersivepetroleum.common.lubrication;

import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import blusunrize.immersiveengineering.api.tool.ChemthrowerHandler;
import blusunrize.immersiveengineering.common.IEContent;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.registry.GameRegistry;
import flaxbeard.immersivepetroleum.api.crafting.LubricantHandler;
import flaxbeard.immersivepetroleum.common.blocks.BlockAutoLubricator;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluids;
import flaxbeard.immersivepetroleum.common.items.ItemBlockAutoLubricator;
import flaxbeard.immersivepetroleum.common.items.ItemOilCan;
import flaxbeard.immersivepetroleum.common.tile.TileEntityAutoLubricator;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.oredict.ShapedOreRecipe;

public final class PetroleumLubricationContent {
   public static final BlockAutoLubricator BLOCK_AUTO_LUBRICATOR = new BlockAutoLubricator();
   public static final ItemOilCan ITEM_OIL_CAN = new ItemOilCan();
   private static boolean registered;
   private static boolean events;
   public static PetroleumLubricationContent.ParticleSink particles = new PetroleumLubricationContent.ParticleSink() {
      @Override
      public void drips(World world, double x, double y, double z) {
      }
   };

   private PetroleumLubricationContent() {
   }

   public static synchronized void register() {
      if (!registered) {
         GameRegistry.registerBlock(BLOCK_AUTO_LUBRICATOR, ItemBlockAutoLubricator.class, "auto_lubricator");
         GameRegistry.registerItem(ITEM_OIL_CAN, "oil_can");
         GameRegistry.registerTileEntity(TileEntityAutoLubricator.class, "immersivepetroleum:auto_lubricator");
         registered = true;
      }
   }

   public static synchronized void registerEvents() {
      if (!events) {
         if (!registered) {
            throw new IllegalStateException("register lubrication content first");
         } else {
            Fluid lubricant = PetroleumFluids.getByRegistryName("lubricant").getCurrentDefault();
            LubricantHandler.register(lubricant, 3);
            LubricantHandler.register(IEContent.fluidPlantoil, 12);
            GameRegistry.addRecipe(
               new ShapedOreRecipe(
                  new ItemStack(BLOCK_AUTO_LUBRICATOR),
                  new Object[]{" G ", "G G", "TPT", 'G', "blockGlass", 'T', "plankTreatedWood", 'P', IEParts.stack("fluid_pipe")}
               )
            );
            GameRegistry.addRecipe(
               new ShapedOreRecipe(new ItemStack(ITEM_OIL_CAN), new Object[]{" R ", "PBP", 'R', "dyeRed", 'P', "plateIron", 'B', Items.bucket})
            );
            ChemthrowerHandler.registerEffect(lubricant, new LubricantChemthrowerEffect(true));
            ChemthrowerHandler.registerEffect(IEContent.fluidPlantoil, new LubricantChemthrowerEffect(false));
            FMLCommonHandler.instance().bus().register(new LubricationWorldData.Events());
            MinecraftForge.EVENT_BUS.register(new LubricationWorldData.Events());
            LubricationNetwork.register();
            events = true;
         }
      }
   }

   public interface ParticleSink {
      void drips(World var1, double var2, double var4, double var6);
   }
}
