package flaxbeard.immersivepetroleum.client.diagnostics;

import blusunrize.immersiveengineering.api.ManualHelper;
import blusunrize.lib.manual.ManualInstance;
import blusunrize.lib.manual.gui.GuiManual;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.client.PetroleumManual;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ScreenShotHelper;

/**
 * Visual check of the manual: {@code -Dimmersivepetroleum.manualShots=derrick:0,fluids:3,...} opens each
 * page from the main menu, saves screenshots/manual-&lt;entry&gt;-&lt;page&gt;.png and quits. An entry name
 * alone ({@code fluids}) shoots every page of it.
 */
@SideOnly(Side.CLIENT)
public final class ManualShowcase {
   private final String[] shots;
   private int index;
   private int page;
   private int wait;

   private ManualShowcase(String[] shots) {
      this.shots = shots;
   }

   public static void registerIfRequested() {
      String value = System.getProperty("immersivepetroleum.manualShots", "").trim();
      if (!value.isEmpty()) {
         FMLCommonHandler.instance().bus().register(new ManualShowcase(value.split(",")));
      }
   }

   @SubscribeEvent
   public void tick(TickEvent.ClientTickEvent event) {
      if (event.phase != TickEvent.Phase.END || ++this.wait < 20) {
         return;
      }
      Minecraft mc = Minecraft.getMinecraft();
      ManualInstance manual = ManualHelper.getManual();
      if (this.index >= this.shots.length || manual == null) {
         ImmersivePetroleum.logger.info("IP_MANUAL_SHOTS_DONE");
         mc.shutdown();
         return;
      }

      String[] shot = this.shots[this.index].trim().split(":");
      String key = "immersivepetroleum." + shot[0];
      ManualInstance.ManualEntry entry = manual.getEntry(key);
      int pages = entry == null ? 0 : entry.getPages().length;
      boolean all = shot.length == 1;
      int target = all ? this.page : Integer.parseInt(shot[1]);
      if (this.wait == 20) {
         GuiManual.selectedCategory = PetroleumManual.CATEGORY;
         GuiManual.selectedEntry = key;
         GuiManual.page = target;
         mc.displayGuiScreen(manual.getGui());
         return;
      }
      if (this.wait < 30) {
         return;
      }
      String file = "manual-" + shot[0] + "-" + target + ".png";
      ScreenShotHelper.saveScreenshot(mc.mcDataDir, file, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
      ImmersivePetroleum.logger.info("IP_MANUAL_SHOT {} of {} pages", new Object[]{file, pages});
      this.wait = 0;
      if (all && this.page + 1 < pages) {
         this.page++;
      } else {
         this.page = 0;
         this.index++;
      }
   }
}
