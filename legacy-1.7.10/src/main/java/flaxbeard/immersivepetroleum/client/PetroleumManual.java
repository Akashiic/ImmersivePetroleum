package flaxbeard.immersivepetroleum.client;

import blusunrize.immersiveengineering.api.ManualHelper;
import blusunrize.immersiveengineering.api.ManualPageMultiblock;
import blusunrize.immersiveengineering.api.MultiblockHandler.IMultiblock;
import blusunrize.lib.manual.IManualPage;
import blusunrize.lib.manual.ManualInstance;
import blusunrize.lib.manual.ManualPages.Crafting;
import blusunrize.lib.manual.ManualPages.Text;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockCokerUnit;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockDerrick;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockDistillationTower;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockHydrotreater;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockOilTank;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockPumpjack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

@SideOnly(Side.CLIENT)
public final class PetroleumManual {
   public static final String CATEGORY = "immersivepetroleum";
   private static boolean registered;

   private PetroleumManual() {
   }

   public static void register() {
      if (!registered) {
         ManualInstance manual = ManualHelper.getManual();
         if (manual == null) {
            throw new IllegalStateException("Petroleum manual requires initialized IE client");
         } else {
            add(manual, "journey", null);
            add(manual, "survey", null, "seismic_survey");
            add(manual, "derrick", MultiblockDerrick.INSTANCE, "concrete_dry_bucket", "steel_grating_slab");
            add(manual, "pumpjack", MultiblockPumpjack.INSTANCE);
            add(manual, "oiltank", MultiblockOilTank.INSTANCE);
            add(manual, "distillation", MultiblockDistillationTower.INSTANCE);
            add(manual, "hydrotreater", MultiblockHydrotreater.INSTANCE);
            add(manual, "coker", MultiblockCokerUnit.INSTANCE);
            add(manual, "generator", null, "gas_generator");
            add(manual, "lubrication", null, "auto_lubricator", "oil_can");
            add(manual, "drilloil", null, "toolupgrade_drill_lube");
            add(manual, "flarestack", null, "flarestack");
            add(manual, "projector", null, "projector");
            add(manual, "motorboat", null, "speedboat");
            add(manual, "materials", null, "asphalt", "petcoke_block", "paraffin_wax_block");
            add(manual, "fluids", null);
            add(manual, "napalm", null, "napalm_dry_bucket");
            add(manual, "molotov", null, "molotov");
            registered = true;
         }
      }
   }

   private static void add(ManualInstance manual, String name, IMultiblock multiblock, String... recipes) {
      String key = "immersivepetroleum." + name;
      List<IManualPage> pages = new ArrayList<>();
      pages.add(new Text(manual, key + ".0"));
      if (multiblock != null) {
         pages.add(new ManualPageMultiblock(manual, "", multiblock));
      }

      pages.add(new Text(manual, key + ".1"));
      // Optional "Connections" page: where power, fluids, items and redstone go.
      if (net.minecraft.util.StatCollector.canTranslate("ie.manual.entry." + key + ".2")) {
         pages.add(new Text(manual, key + ".2"));
      }

      for (String recipe : recipes) {
         Item item = GameRegistry.findItem("immersivepetroleum", recipe);
         if (item != null) {
            pages.add(new Crafting(manual, "", new Object[]{new ItemStack(item)}));
         }
      }

      manual.addEntry(key, "immersivepetroleum", pages.toArray(new IManualPage[pages.size()]));
   }
}
