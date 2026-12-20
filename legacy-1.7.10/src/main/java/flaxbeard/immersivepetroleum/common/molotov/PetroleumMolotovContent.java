package flaxbeard.immersivepetroleum.common.molotov;

import blusunrize.immersiveengineering.api.crafting.BottlingMachineRecipe;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.registry.EntityRegistry;
import cpw.mods.fml.common.registry.GameRegistry;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluids;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.ShapedOreRecipe;

public final class PetroleumMolotovContent {
   public static final ItemGasolineBottle GASOLINE_BOTTLE = new ItemGasolineBottle();
   public static final ItemMolotov MOLOTOV = new ItemMolotov(false);
   public static final ItemMolotov MOLOTOV_LIT = new ItemMolotov(true);
   private static boolean registered;
   private static boolean initialized;

   private PetroleumMolotovContent() {
   }

   public static synchronized void register() {
      if (!registered) {
         GameRegistry.registerItem(GASOLINE_BOTTLE, "gasoline_bottle");
         GameRegistry.registerItem(MOLOTOV, "molotov");
         GameRegistry.registerItem(MOLOTOV_LIT, "molotov_lit");
         EntityRegistry.registerModEntity(EntityMolotov.class, "Molotov", 62, ImmersivePetroleum.instance, 64, 10, true);
         registered = true;
      }
   }

   public static synchronized void registerRecipesAndEvents() {
      if (!initialized) {
         if (!registered) {
            throw new IllegalStateException("Molotov content must be registered first");
         } else {
            FluidStack gasoline = new FluidStack(PetroleumFluids.getByRegistryName("gasoline").getCurrentDefault(), 250);
            FluidContainerRegistry.registerFluidContainer(gasoline, new ItemStack(GASOLINE_BOTTLE), new ItemStack(Items.glass_bottle));
            BottlingMachineRecipe.addRecipe(new ItemStack(GASOLINE_BOTTLE), new ItemStack(Items.glass_bottle), gasoline.copy());
            GameRegistry.addRecipe(
               new ShapedOreRecipe(new ItemStack(MOLOTOV), new Object[]{"W", "G", 'W', new ItemStack(Blocks.wool, 1, 32767), 'G', GASOLINE_BOTTLE})
            );
            GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(MOLOTOV), new Object[]{"F", "G", 'F', "fabricHemp", 'G', GASOLINE_BOTTLE}));
            FMLCommonHandler.instance().bus().register(new MolotovWorldData.Events());
            initialized = true;
         }
      }
   }
}
