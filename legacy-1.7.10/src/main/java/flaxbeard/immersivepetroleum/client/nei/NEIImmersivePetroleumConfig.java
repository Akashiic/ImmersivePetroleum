package flaxbeard.immersivepetroleum.client.nei;

import codechicken.nei.api.API;
import codechicken.nei.api.IConfigureNEI;
import codechicken.nei.event.NEIRegisterHandlerInfosEvent;
import codechicken.nei.recipe.HandlerInfo;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.registry.GameData;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.compat.recipes.PetroleumRecipeView;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;

@SideOnly(Side.CLIENT)
public final class NEIImmersivePetroleumConfig implements IConfigureNEI {
   private static boolean registered;

   public void loadConfig() {
      if (!registered && PetroleumConfig.enableNEI) {
         for (PetroleumRecipeView.Family family : PetroleumRecipeView.Family.values()) {
            PetroleumRecipeHandler handler = new PetroleumRecipeHandler(family);
            API.registerRecipeHandler(handler);
            API.registerUsageHandler(handler);
         }

         MinecraftForge.EVENT_BUS.register(this);
         this.registerHandlerInfo(new NEIRegisterHandlerInfosEvent());
         registered = true;
      }
   }

   @SubscribeEvent
   public void registerHandlerInfo(NEIRegisterHandlerInfosEvent event) {
      if (PetroleumConfig.enableNEI) {
         for (PetroleumRecipeView.Family family : PetroleumRecipeView.Family.values()) {
            String id = new PetroleumRecipeHandler(family).getHandlerId();
            HandlerInfo info = new HandlerInfo(id, "Immersive Petroleum", "immersivepetroleum", false, "");
            info.setHandlerDimensions(166, 131);
            info.setMultipleWidgetsAllowed(false);
            info.setAllowOverflowX(false);
            info.setAllowOverflowY(true);
            ItemStack icon = family == PetroleumRecipeView.Family.DISTILLATION
               ? new ItemStack(PetroleumItems.BITUMEN)
               : family == PetroleumRecipeView.Family.HYDROTREATER ? PetroleumItems.sulfurDust(1) : new ItemStack(PetroleumItems.PETCOKE);
            info.setItem(GameData.getItemRegistry().getNameForObject(icon.getItem()) + ":" + icon.getItemDamage(), null);
            event.registerHandlerInfo(info);
         }
      }
   }

   public String getName() {
      return "Immersive Petroleum";
   }

   public String getVersion() {
      return "recipe-contracts-v1";
   }
}
