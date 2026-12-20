package flaxbeard.immersivepetroleum.client.diagnostics;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.client.gui.GuiSurveyReport;
import flaxbeard.immersivepetroleum.client.render.TileRenderSeismicSurvey;
import flaxbeard.immersivepetroleum.common.survey.PetroleumSurveyContent;
import flaxbeard.immersivepetroleum.common.survey.SurveyReport;
import flaxbeard.immersivepetroleum.common.tile.TileEntitySeismicSurvey;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class SeismicSurveyRendererProbe {
   public static final String PROPERTY = "immersivepetroleum.seismicRendererProbe";
   private final TileRenderSeismicSurvey renderer;
   private final String runId = UUID.randomUUID().toString();
   private boolean requested;
   private boolean installed;
   private boolean matrix;
   private boolean worldCapture;
   private int readyTicks;
   private int visibleFrames;
   private int guiTicks;
   private int stage;
   private int draws;
   private ResourceLocation mapTexture;
   private Object mapPixels;
   private int mapTextureId;
   private SurveyReport mapReport;

   public SeismicSurveyRendererProbe(TileRenderSeismicSurvey renderer) {
      if (renderer == null) {
         throw new IllegalArgumentException("renderer");
      } else {
         this.renderer = renderer;
      }
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END && enabled()) {
         Minecraft mc = Minecraft.getMinecraft();
         if (mc.theWorld == null || mc.thePlayer == null) {
            this.requestWorld(mc);
         } else if (!this.installed) {
            if (++this.readyTicks >= 40) {
               this.installVisible(mc);
               this.installed = true;
            }
         } else if (this.worldCapture) {
            this.capture(mc, "seismic-world-");
            this.worldCapture = false;
            this.openMap(mc);
         } else if (mc.currentScreen instanceof GuiSurveyReport) {
            if (++this.guiTicks >= 8) {
               if (this.stage == 1) {
                  this.verifyMapTexture(mc);
                  this.capture(mc, "seismic-map-signal-");
                  invokeButton((GuiSurveyReport)mc.currentScreen, 0);
                  this.stage = 2;
                  this.guiTicks = 0;
               } else if (this.stage == 2) {
                  this.capture(mc, "seismic-map-deposits-");
                  this.verifyResourceReload(mc);
                  this.openDetail(mc);
                  this.stage = 3;
                  this.guiTicks = 0;
               } else if (this.stage == 3) {
                  this.capture(mc, "seismic-reservoir-detail-");
                  this.openReport(mc, this.mapReport);
                  this.stage = 4;
                  this.guiTicks = 0;
               } else {
                  if (this.stage == 4) {
                     this.verifyMapTextureReuse(mc);
                     mc.displayGuiScreen(null);
                     require(Loader.isModLoaded("angelica"), "Angelica client profile missing");
                     ImmersivePetroleum.logger
                        .info(
                           "SEISMIC_CLIENT_PROBE_PASS draws={} angelica=true map=4225 overlay=true detail=true reload=true textureReused=true",
                           new Object[]{this.draws}
                        );
                     this.stage = 5;
                     mc.shutdown();
                  }
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      if (enabled() && this.installed && this.stage == 0) {
         if (!this.matrix) {
            this.validateMatrix(Minecraft.getMinecraft());
            this.matrix = true;
         }

         if (++this.visibleFrames >= 5) {
            this.stage = 1;
            this.worldCapture = true;
         }
      }
   }

   private void requestWorld(Minecraft mc) {
      if (!this.requested && mc.currentScreen != null) {
         this.requested = true;
         mc.launchIntegratedServer(
            "ip-seismic-client-" + this.runId,
            "IP Seismic Client Probe",
            new WorldSettings(98655260L, GameType.CREATIVE, false, false, WorldType.FLAT)
         );
      }
   }

   private void installVisible(Minecraft mc) {
      mc.thePlayer.prevRotationYaw = mc.thePlayer.rotationYaw = 0.0F;
      mc.thePlayer.prevRotationPitch = mc.thePlayer.rotationPitch = -4.0F;
      int x = MathHelper.floor_double(mc.thePlayer.posX);
      int y = MathHelper.floor_double(mc.thePlayer.posY);
      int z = MathHelper.floor_double(mc.thePlayer.posZ) + 8;

      for (int i = 0; i < 3; i++) {
         require(
            mc.theWorld.setBlock(x, y + i, z, PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY, i, 3)
               || mc.theWorld.getBlock(x, y + i, z) == PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY,
            "visible survey placement " + i
         );
      }

      TileEntitySeismicSurvey tile = (TileEntitySeismicSurvey)mc.theWorld.getTileEntity(x, y, z);
      require(tile != null, "visible survey master missing");
      tile.readState(state(2, 10));
      mc.thePlayer.inventory.currentItem = 0;
      mc.thePlayer.inventory.setInventorySlotContents(0, new ItemStack(Item.getItemFromBlock(PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY)));
      mc.renderGlobal.markBlockForRenderUpdate(x, y, z);
   }

   private void validateMatrix(Minecraft mc) {
      drainErrors();

      for (float recoil : new float[]{0.0F, 5.0F, 10.0F}) {
         this.flags(() -> {
            GL11.glPushMatrix();

            try {
               GL11.glTranslated(8192.0, 8192.0, 8192.0);
               mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
               TileRenderSeismicSurvey.drawModel(recoil, 15728880);
            } finally {
               GL11.glPopMatrix();
            }
         });
         this.draws++;
      }

      ItemStack instrument = new ItemStack(Item.getItemFromBlock(PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY));

      for (ItemRenderType type : new ItemRenderType[]{
         ItemRenderType.INVENTORY, ItemRenderType.EQUIPPED, ItemRenderType.EQUIPPED_FIRST_PERSON, ItemRenderType.ENTITY
      }) {
         IItemRenderer itemRenderer = MinecraftForgeClient.getItemRenderer(instrument, type);
         require(itemRenderer != null, "missing survey item renderer " + type);
         this.flags(() -> {
            GL11.glPushMatrix();

            try {
               GL11.glTranslated(4096.0, 4096.0, 4096.0);
               itemRenderer.renderItem(type, instrument, new Object[0]);
            } finally {
               GL11.glPopMatrix();
            }
         });
         this.draws++;
      }

      require(this.draws == 7, "incomplete survey render matrix");
   }

   private void openMap(Minecraft mc) {
      byte[] signal = new byte[4225];
      byte[] deposits = new byte[4225];

      for (int z = 0; z < 65; z++) {
         for (int x = 0; x < 65; x++) {
            int index = z * 65 + x;
            int dx = x - 32;
            int dz = z - 32;
            signal[index] = (byte)Math.min(255, 32 + Math.abs(dx * 3 + dz * 5));
            deposits[index] = (byte)(dx * dx + dz * dz < 145 ? 1 : 0);
         }
      }

      this.mapReport = SurveyReport.map(123456, -654321, 0, UUID.fromString("1861e393-66d4-4bf3-8ed8-c4b201cdce25"), signal, deposits);
      this.openReport(mc, this.mapReport);
      this.stage = 1;
      this.guiTicks = 0;
   }

   private void openDetail(Minecraft mc) {
      Fluid crude = FluidRegistry.getFluid("crudeoil");
      require(crude != null, "crude oil fluid missing on client");
      String localized = crude.getLocalizedName(new FluidStack(crude, 1));
      require(localized != null && !localized.isEmpty() && !localized.startsWith("fluid."), "crude oil localization unresolved: " + localized);
      SurveyReport report = SurveyReport.reservoir(
         123456, -654321, 0, UUID.fromString("8af83f36-60c9-4ad9-994a-f4e8998cbc1c"), "crudeoil", 3750000L, 5000000L, 1250, false
      );
      this.openReport(mc, report);
   }

   private void openReport(Minecraft mc, SurveyReport report) {
      ItemStack stack = new ItemStack(PetroleumSurveyContent.ITEM_SURVEY_RESULT);
      NBTTagCompound root = new NBTTagCompound();
      root.setTag("immersivepetroleumSurvey", report.write());
      stack.setTagCompound(root);
      List<String> tooltip = new ArrayList<>();
      PetroleumSurveyContent.ITEM_SURVEY_RESULT.addInformation(stack, mc.thePlayer, tooltip, true);
      require(tooltip.size() >= 3 && tooltip.get(1).contains("X 123456") && tooltip.get(1).contains("Z -654321"), "portable report tooltip lost coordinates");
      PetroleumSurveyContent.ITEM_SURVEY_RESULT.onItemRightClick(stack, mc.theWorld, mc.thePlayer);
      require(mc.currentScreen instanceof GuiSurveyReport, "survey item did not open native notebook");
   }

   private void verifyMapTexture(Minecraft mc) {
      GuiSurveyReport gui = (GuiSurveyReport)mc.currentScreen;

      try {
         Field textureField = GuiSurveyReport.class.getDeclaredField("texture");
         textureField.setAccessible(true);
         Field pixelsField = GuiSurveyReport.class.getDeclaredField("pixels");
         pixelsField.setAccessible(true);
         this.mapTexture = (ResourceLocation)textureField.get(gui);
         this.mapPixels = pixelsField.get(gui);
         require(this.mapTexture != null && this.mapPixels != null, "survey map dynamic texture missing");
         ITextureObject object = mc.getTextureManager().getTexture(this.mapTexture);
         require(object != null, "survey map texture manager entry missing");
         this.mapTextureId = object.getGlTextureId();
         require(GL11.glIsTexture(this.mapTextureId), "survey map GL texture missing");
      } catch (ReflectiveOperationException var6) {
         throw new IllegalStateException("survey map texture fixture inaccessible", var6);
      }
   }

   private void verifyMapTextureReuse(Minecraft mc) {
      GuiSurveyReport gui = (GuiSurveyReport)mc.currentScreen;

      try {
         Field textureField = GuiSurveyReport.class.getDeclaredField("texture");
         textureField.setAccessible(true);
         Field pixelsField = GuiSurveyReport.class.getDeclaredField("pixels");
         pixelsField.setAccessible(true);
         ResourceLocation reopenedTexture = (ResourceLocation)textureField.get(gui);
         Object reopenedPixels = pixelsField.get(gui);
         require(this.mapTexture.equals(reopenedTexture) && this.mapPixels == reopenedPixels, "survey notebook allocated another dynamic texture");
         ITextureObject object = mc.getTextureManager().getTexture(reopenedTexture);
         require(object == reopenedPixels && GL11.glIsTexture(object.getGlTextureId()), "reused survey map texture is not live");
      } catch (ReflectiveOperationException var8) {
         throw new IllegalStateException("survey map reuse fixture inaccessible", var8);
      }
   }

   private void verifyResourceReload(Minecraft mc) {
      require(this.mapTexture != null && this.mapTextureId != 0, "survey map reload without texture");
      mc.refreshResources();
      ITextureObject reloaded = mc.getTextureManager().getTexture(this.mapTexture);
      require(reloaded != null && GL11.glIsTexture(reloaded.getGlTextureId()), "survey map did not survive resource reload");
      this.mapTextureId = reloaded.getGlTextureId();
   }

   private static void invokeButton(GuiSurveyReport gui, int id) {
      try {
         Method action = GuiSurveyReport.class.getDeclaredMethod("actionPerformed", GuiButton.class);
         action.setAccessible(true);
         action.invoke(gui, new GuiButton(id, 0, 0, "probe"));
      } catch (ReflectiveOperationException var3) {
         throw new IllegalStateException("survey notebook control fixture inaccessible", var3);
      }
   }

   private void flags(Runnable render) {
      int[] states = new int[]{2884, 3553, 2896, 2929, 3042};
      boolean[] before = new boolean[states.length];

      for (int i = 0; i < states.length; i++) {
         before[i] = GL11.glIsEnabled(states[i]);
      }

      drainErrors();
      render.run();
      int error = GL11.glGetError();
      require(error == 0, "survey renderer GL error " + error);

      for (int i = 0; i < states.length; i++) {
         require(before[i] == GL11.glIsEnabled(states[i]), "survey renderer leaked GL flag");
      }
   }

   private void capture(Minecraft mc, String prefix) {
      String name = prefix + this.runId + ".png";
      File image = new File(new File(mc.mcDataDir, "screenshots"), name);
      require(!image.exists(), "survey screenshot identity reused");
      ScreenShotHelper.saveScreenshot(mc.mcDataDir, name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
      require(image.isFile() && image.length() > 1024L, "survey screenshot missing");
      ImmersivePetroleum.logger.info("SEISMIC_CLIENT_CAPTURE stage={} screenshot={}", new Object[]{prefix, image.getAbsolutePath()});
   }

   private static NBTTagCompound state(int chamber, int recoil) {
      NBTTagCompound tag = new NBTTagCompound();
      tag.setInteger("schema", 1);
      tag.setInteger("chamber", chamber);
      tag.setInteger("recoil", recoil);
      tag.setBoolean("pending", false);
      tag.setBoolean("deliveryUncertain", false);
      tag.setString("failure", "");
      return tag;
   }

   private static void drainErrors() {
      for (int i = 0; i < 32; i++) {
         if (GL11.glGetError() == 0) {
            return;
         }
      }

      throw new IllegalStateException("persistent preexisting GL error in survey probe");
   }

   private static boolean enabled() {
      return "smoke".equals(System.getProperty("immersivepetroleum.seismicRendererProbe", "").trim());
   }

   private static void require(boolean condition, String reason) {
      if (!condition) {
         throw new IllegalStateException("Seismic client probe: " + reason);
      }
   }
}
