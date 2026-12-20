package flaxbeard.immersivepetroleum.client.molotov;

import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.molotov.EntityMolotov;
import flaxbeard.immersivepetroleum.common.molotov.PetroleumMolotovContent;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.common.MinecraftForge;

@SideOnly(Side.CLIENT)
public final class MolotovClient {
   private MolotovClient() {
   }

   public static void register() {
      MolotovRenderer renderer = new MolotovRenderer();
      RenderingRegistry.registerEntityRenderingHandler(EntityMolotov.class, renderer);
      MinecraftForgeClient.registerItemRenderer(PetroleumMolotovContent.GASOLINE_BOTTLE, renderer);
      MinecraftForgeClient.registerItemRenderer(PetroleumMolotovContent.MOLOTOV, renderer);
      MinecraftForgeClient.registerItemRenderer(PetroleumMolotovContent.MOLOTOV_LIT, renderer);
      if ("smoke".equals(System.getProperty("immersivepetroleum.molotovRendererProbe", ""))) {
         MolotovRendererProbe probe = new MolotovRendererProbe(renderer);
         FMLCommonHandler.instance().bus().register(probe);
         MinecraftForge.EVENT_BUS.register(probe);
      }
   }
}
