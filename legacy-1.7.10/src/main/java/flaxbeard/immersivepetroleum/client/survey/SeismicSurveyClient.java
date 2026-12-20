package flaxbeard.immersivepetroleum.client.survey;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.client.diagnostics.SeismicSurveyRendererProbe;
import flaxbeard.immersivepetroleum.client.render.TileRenderSeismicSurvey;
import flaxbeard.immersivepetroleum.common.survey.PetroleumSurveyContent;
import flaxbeard.immersivepetroleum.common.tile.TileEntitySeismicSurvey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.IItemRenderer.ItemRendererHelper;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class SeismicSurveyClient {
   private SeismicSurveyClient() {
   }

   public static void register() {
      TileRenderSeismicSurvey renderer = new TileRenderSeismicSurvey();
      ClientRegistry.bindTileEntitySpecialRenderer(TileEntitySeismicSurvey.class, renderer);
      MinecraftForgeClient.registerItemRenderer(Item.getItemFromBlock(PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY), new IItemRenderer() {
         public boolean handleRenderType(ItemStack item, ItemRenderType type) {
            return type != ItemRenderType.FIRST_PERSON_MAP;
         }

         public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper) {
            return true;
         }

         public void renderItem(ItemRenderType type, ItemStack item, Object... data) {
            GL11.glPushMatrix();

            try {
               Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
               GL11.glTranslated(0.5, -0.38, 0.5);
               GL11.glScaled(0.42, 0.42, 0.42);
               TileRenderSeismicSurvey.drawModel(0.0F, 15728880);
            } finally {
               GL11.glPopMatrix();
            }
         }
      });
      if ("smoke".equals(System.getProperty("immersivepetroleum.seismicRendererProbe", "").trim())) {
         SeismicSurveyRendererProbe probe = new SeismicSurveyRendererProbe(renderer);
         FMLCommonHandler.instance().bus().register(probe);
         MinecraftForge.EVENT_BUS.register(probe);
      }
   }
}
