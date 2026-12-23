package flaxbeard.immersivepetroleum.client.nei;

import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.GuiRecipeTab;
import codechicken.nei.recipe.GuiUsageRecipe;
import codechicken.nei.recipe.HandlerInfo;
import codechicken.nei.recipe.IRecipeHandler;
import codechicken.nei.recipe.TemplateRecipeHandler.CachedRecipe;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.common.gameevent.TickEvent.RenderTickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.compat.recipes.PetroleumRecipeCompatibility;
import flaxbeard.immersivepetroleum.common.compat.recipes.PetroleumRecipeView;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecipeBook;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecipeSpec;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.WorldSettings.GameType;
import net.minecraftforge.fluids.FluidRegistry;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class PetroleumNEIProbe {
   private final String identity = UUID.randomUUID().toString();
   private final PetroleumRecipeView.Family[] families = PetroleumRecipeView.Family.values();
   private boolean requested;
   private boolean capture;
   private boolean finished;
   private boolean customInstalled;
   private int readyTicks;
   private int familyIndex;
   private int recipeIndex;
   private int frames;
   private int cards;
   private int queries;
   private PetroleumRecipeHandler current;

   public static void register() {
      FMLCommonHandler.instance().bus().register(new PetroleumNEIProbe());
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END && !this.finished) {
         Minecraft mc = Minecraft.getMinecraft();
         if (mc.theWorld != null && mc.thePlayer != null) {
            if (this.readyTicks++ >= 80 && !this.capture) {
               if (CokerBrowserProbe.enabled() && !this.customInstalled) {
                  CokerBrowserProbe.install();
                  this.customInstalled = true;
               }

               if (this.familyIndex < this.families.length) {
                  if (this.current == null) {
                     this.current = open(this.families[this.familyIndex]);
                     this.recipeIndex = 0;
                  } else {
                     advancePage((GuiRecipe<?>)mc.currentScreen);
                  }

                  this.frames = 0;
                  this.capture = true;
               } else {
                  this.verifyQueries();
                  this.verifyReload();
                  PetroleumNEIInteractionProbe.run();
                  this.verifyMetadataReload();
                  if (this.customInstalled) {
                     CokerBrowserProbe.verify();
                  }

                  this.finish(mc);
               }
            }
         } else {
            if (!this.requested && mc.currentScreen instanceof GuiMainMenu) {
               this.requested = true;
               WorldSettings settings = new WorldSettings(123456789L, GameType.CREATIVE, false, false, WorldType.FLAT);
               mc.launchIntegratedServer("ip-nei-probe-" + this.identity, "Petroleum NEI probe", settings);
            }
         }
      }
   }

   @SubscribeEvent
   public void render(RenderTickEvent event) {
      if (event.phase == Phase.END && this.capture && !this.finished && ++this.frames >= 12) {
         Minecraft mc = Minecraft.getMinecraft();
         require(mc.currentScreen instanceof GuiRecipe, "native recipe screen disappeared");
         require(((GuiRecipe)mc.currentScreen).getRecipeIndices().contains(this.recipeIndex), "native page index mismatch");
         this.validateDraws(this.current);
         String name = "nei-probe-" + this.identity + "-" + this.families[this.familyIndex].name().toLowerCase(Locale.ROOT) + "-" + this.recipeIndex + ".png";
         File image = new File(new File(mc.mcDataDir, "screenshots"), name);
         require(!image.exists(), "screenshot identity reused");
         ScreenShotHelper.saveScreenshot(mc.mcDataDir, name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
         require(image.isFile() && image.length() > 1024L, "screenshot not created");
         ImmersivePetroleum.logger
            .info(
               "PETROLEUM_NEI_SCREEN_PASS family={} recipes={} screenshot={}",
               new Object[]{this.families[this.familyIndex], this.current.numRecipes(), image.getAbsolutePath()}
            );
         this.recipeIndex++;
         this.capture = false;
         if (this.recipeIndex == this.current.numRecipes()) {
            this.familyIndex++;
            this.current = null;
         }
      }
   }

   private static void advancePage(GuiRecipe<?> gui) {
      try {
         Method next = GuiRecipe.class.getDeclaredMethod("nextPage");
         next.setAccessible(true);
         next.invoke(gui);
      } catch (ReflectiveOperationException var2) {
         throw new IllegalStateException("NEI native page advance failed", var2);
      }
   }

   private static PetroleumRecipeHandler open(PetroleumRecipeView.Family family) {
      String id = "immersivepetroleum." + family.name().toLowerCase(Locale.ROOT);
      require(GuiCraftingRecipe.openRecipeGui(id, new Object[0]), "native category not registered: " + id);
      require(Minecraft.getMinecraft().currentScreen instanceof GuiRecipe, "native GUI not opened");
      GuiRecipe<?> screen = (GuiRecipe<?>)Minecraft.getMinecraft().currentScreen;
      IRecipeHandler handler = find(screen.getCurrentRecipeHandlers(), id);
      require(handler instanceof PetroleumRecipeHandler, "native handler missing: " + id);
      require(handler.numRecipes() == PetroleumRecipeView.snapshot(family).size(), "category count mismatch");
      require(handler.numRecipes() > 0, "empty default category");
      HandlerInfo info = GuiRecipeTab.getHandlerInfo(handler);
      require(info != null && info.getItemStack() != null, "native tab icon missing");
      Item icon = family == PetroleumRecipeView.Family.DISTILLATION
         ? PetroleumItems.BITUMEN
         : (family == PetroleumRecipeView.Family.HYDROTREATER ? PetroleumItems.sulfurDust(1).getItem() : PetroleumItems.PETCOKE);
      require(info.getItemStack().getItem() == icon, "native tab icon identity");
      return (PetroleumRecipeHandler)handler;
   }

   private void validateDraws(PetroleumRecipeHandler handler) {
      int[] states = new int[]{3042, 2884, 2896, 2929, 3553};
      int i = this.recipeIndex;
      require(handler.getRecipeHeight(i) > 0, "invalid card height");
      verifyFluidAlternatives(handler.arecipes.get(i));

      try {
         Field output = ((CachedRecipe)handler.arecipes.get(i)).getClass().getDeclaredField("outputY");
         output.setAccessible(true);
         int outputY = output.getInt(handler.arecipes.get(i));

         for (PositionedStack input : handler.getIngredientStacks(i)) {
            require(input.rely + 16 < outputY - 9, "ingredient drawn in output section");
         }
      } catch (ReflectiveOperationException var12) {
         throw new IllegalStateException("NEI layout fixture cannot inspect card", var12);
      }

      boolean[] before = new boolean[states.length];

      for (int n = 0; n < states.length; n++) {
         before[n] = GL11.glIsEnabled(states[n]);
      }

      int n = 0;

      while (n < 32 && GL11.glGetError() != 0) {
         n++;
      }

      GL11.glPushMatrix();

      try {
         GL11.glTranslatef(-20000.0F, -20000.0F, 0.0F);
         handler.drawBackground(i);
         handler.drawForeground(i);
      } finally {
         GL11.glPopMatrix();
      }

      require(GL11.glGetError() == 0, "card draw left GL error");

      for (int nx = 0; nx < states.length; nx++) {
         require(before[nx] == GL11.glIsEnabled(states[nx]), "card leaked GL flag");
      }

      this.cards++;
   }

   private static void verifyFluidAlternatives(Object card) {
      try {
         Field boxes = card.getClass().getDeclaredField("fluids");
         boxes.setAccessible(true);

         for (Object box : (List)boxes.get(card)) {
            Method name = box.getClass().getDeclaredMethod("name", int.class);
            name.setAccessible(true);

            for (int phase = 0; phase < 6; phase++) {
               String fluid = (String)name.invoke(box, phase * 20);
               require(FluidRegistry.getFluid(fluid) != null, "unregistered default fluid in icon cycle: " + fluid);
            }
         }
      } catch (ReflectiveOperationException var7) {
         throw new IllegalStateException("NEI fluid alias fixture inaccessible", var7);
      }
   }

   private void verifyQueries() {
      this.expect(GuiCraftingRecipe.getCraftingHandlers("ip_fluid", new Object[]{"naphtha"}), "distillation", 1);
      this.expect(GuiCraftingRecipe.getCraftingHandlers("ip_fluid", new Object[]{"petroleum_gas"}), "hydrotreater", 1);
      this.expect(GuiUsageRecipe.getUsageHandlers("ip_fluid", new Object[]{"naphtha"}), "hydrotreater", 1);
      this.expect(GuiUsageRecipe.getUsageHandlers("item", new Object[]{new ItemStack(PetroleumItems.BITUMEN)}), "coker", 1);
      this.expect(GuiCraftingRecipe.getCraftingHandlers("item", new Object[]{new ItemStack(PetroleumItems.PETCOKE)}), "coker", 1);

      for (Object raw : GuiCraftingRecipe.getCraftingHandlers("ip_fluid", new Object[]{"probe_fluid_not_registered"})) {
         require(!((IRecipeHandler)raw).getHandlerId().startsWith("immersivepetroleum."), "unknown fluid matched");
      }

      this.queries++;
   }

   private void verifyReload() {
      DistillationRecipeBook book = PetroleumRecipeCompatibility.distillation();
      PetroleumRecipeHandler handler = open(PetroleumRecipeView.Family.DISTILLATION);
      int original = handler.numRecipes();
      DistillationRecipeSpec added = new DistillationRecipeSpec(
         "probe:nei_reload", Arrays.asList("water"), 100, Arrays.asList(new DistillationRecipeSpec.FluidOutput("water", 70)), Collections.emptyList(), 100, 5
      );

      try {
         book.register(added);
         handler.onUpdate();
         require(handler.numRecipes() == original + 1, "open handler missed new recipe");
         this.expect(GuiCraftingRecipe.getCraftingHandlers("ip_fluid", new Object[]{"water"}), "distillation", 1);
         require(book.deactivate(added.getRecipeId()), "synthetic recipe not active");
         handler.onUpdate();
         require(handler.numRecipes() == original, "open handler kept removed recipe");
      } finally {
         book.deactivate(added.getRecipeId());
      }

      ImmersivePetroleum.logger.info("PETROLEUM_NEI_RELOAD_PASS add=true remove=true openScreen=true");
   }

   private void expect(List<?> values, String family, int count) {
      IRecipeHandler handler = find(values, "immersivepetroleum." + family);
      require(handler != null && handler.numRecipes() == count, "query count: " + family);
      this.queries++;
   }

   private static IRecipeHandler find(List<?> values, String id) {
      IRecipeHandler found = null;

      for (Object value : values) {
         if (value instanceof IRecipeHandler) {
            IRecipeHandler handler = (IRecipeHandler)value;
            if (id.equals(handler.getHandlerId())) {
               require(found == null, "duplicate handler: " + id);
               found = handler;
            }
         }
      }

      return found;
   }

   private void verifyMetadataReload() {
      GuiRecipeTab.loadHandlerInfo();

      for (PetroleumRecipeView.Family family : this.families) {
         open(family);
      }

      new NEIImmersivePetroleumConfig().loadConfig();

      for (PetroleumRecipeView.Family family : this.families) {
         open(family);
      }

      ImmersivePetroleum.logger.info("PETROLEUM_NEI_METADATA_PASS categories=3 icons=true nativeReload=true idempotent=true");
   }

   private void finish(Minecraft mc) {
      require(Loader.isModLoaded("NotEnoughItems") && Loader.isModLoaded("angelica"), "client profile mismatch");
      require(this.familyIndex == 3 && this.cards == (this.customInstalled ? 7 : 6) && this.queries == 7, "incomplete browser campaign");
      String expected = System.getProperty("immersivepetroleum.neiProbeLanguage", "");
      require(expected.isEmpty() || expected.equals(mc.gameSettings.language), "unexpected client language");
      ImmersivePetroleum.logger.info("PETROLEUM_NEI_LANGUAGE_PASS language={}", new Object[]{mc.gameSettings.language});
      int scale = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
      String expectedScale = System.getProperty("immersivepetroleum.neiProbeScale", "");
      require(expectedScale.isEmpty() || scale == Integer.parseInt(expectedScale), "unexpected effective GUI scale");
      ImmersivePetroleum.logger.info("PETROLEUM_NEI_SCALE_PASS scale={} display={}x{}", new Object[]{scale, mc.displayWidth, mc.displayHeight});
      ImmersivePetroleum.logger.info("PETROLEUM_NEI_FLUID_ALIASES_PASS phases=6 registeredDefaults=true");
      this.finished = true;
      ImmersivePetroleum.logger
         .info(
            "PETROLEUM_NEI_CLIENT_PASS families=3 cards={} queries=7 nativeGui=true reload=true angelica=true identity={}",
            new Object[]{this.cards, this.identity}
         );
      mc.shutdown();
   }

   private static void require(boolean condition, String reason) {
      if (!condition) {
         throw new IllegalStateException("Petroleum NEI probe: " + reason);
      }
   }
}
