package flaxbeard.immersivepetroleum.common.achievements;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.Achievement;
import net.minecraftforge.common.AchievementPage;

/**
 * 1.7.10 stand-in for the upstream advancement tree: survey, projector, each multiblock
 * formed, and picking up bitumen and petroleum coke.
 */
public final class PetroleumAchievements {
   private static final Map<String, Achievement> BY_ID = new LinkedHashMap<>();
   private static boolean registered;

   private PetroleumAchievements() {
   }

   public static synchronized void register() {
      if (registered) {
         return;
      }
      registered = true;
      Achievement root = add("root", 0, 0, "survey_result", null);
      add("projector", 2, -1, "projector", root);
      Achievement derrick = add("mb_derrick", 0, 2, "derrick_recovery", root);
      Achievement pumpjack = add("mb_pumpjack", 2, 2, "crudeoil_bucket", derrick);
      Achievement tank = add("mb_oiltank", 4, 2, "oil_tank_recovery", pumpjack);
      Achievement tower = add("mb_distillationtower", 6, 2, "kerosene_bucket", tank);
      add("mb_hydrotreater", 8, 1, "hydrotreater_recovery", tower);
      Achievement bitumen = add("bitumen", 6, 4, "bitumen", tower);
      Achievement coker = add("mb_cokerunit", 8, 4, "coker_recovery", bitumen);
      add("petcoke", 10, 4, "petcoke", coker);
      AchievementPage.registerAchievementPage(new AchievementPage("Immersive Petroleum", BY_ID.values().toArray(new Achievement[0])));
      FMLCommonHandler.instance().bus().register(new PetroleumAchievements());
   }

   private static Achievement add(String id, int col, int row, String icon, Achievement parent) {
      Item item = GameRegistry.findItem("immersivepetroleum", icon);
      ItemStack stack = new ItemStack(item == null ? Items.bucket : item);
      Achievement achievement = new Achievement("achievement.immersivepetroleum." + id, "immersivepetroleum." + id, col, row, stack, parent);
      if (parent == null) {
         achievement.initIndependentStat();
      }
      achievement.registerStat();
      BY_ID.put(id, achievement);
      return achievement;
   }

   /** Grants an achievement (and any missing parents, since 1.7.10 refuses a child first). */
   public static void grant(EntityPlayer player, String id) {
      Achievement achievement = BY_ID.get(id);
      if (player == null || achievement == null || player.worldObj == null || player.worldObj.isRemote) {
         return;
      }
      grant(player, achievement);
   }

   private static void grant(EntityPlayer player, Achievement achievement) {
      if (player instanceof EntityPlayerMP && ((EntityPlayerMP)player).func_147099_x().hasAchievementUnlocked(achievement)) {
         return;
      }
      if (achievement.parentAchievement != null) {
         grant(player, achievement.parentAchievement);
      }
      player.triggerAchievement(achievement);
   }

   @SubscribeEvent
   public void onPickup(PlayerEvent.ItemPickupEvent event) {
      grantFor(event.player, event.pickedUp == null ? null : event.pickedUp.getEntityItem());
   }

   /**
    * Upstream uses an inventory_changed trigger. Reports from the Seismic Survey and products
    * taken out of a machine or chest never fire a pickup event, so also look at the inventory
    * once a second.
    */
   @SubscribeEvent
   public void onPlayerTick(TickEvent.PlayerTickEvent event) {
      if (event.phase != TickEvent.Phase.END || event.player == null || event.player.worldObj == null
         || event.player.worldObj.isRemote || event.player.ticksExisted % 20 != 0) {
         return;
      }
      for (ItemStack stack : event.player.inventory.mainInventory) {
         grantFor(event.player, stack);
      }
   }

   private static void grantFor(EntityPlayer player, ItemStack stack) {
      if (stack == null || stack.getItem() == null) {
         return;
      }
      GameRegistry.UniqueIdentifier id = GameRegistry.findUniqueIdentifierFor(stack.getItem());
      String name = id == null ? null : id.toString();
      if ("immersivepetroleum:bitumen".equals(name)) {
         grant(player, "bitumen");
      } else if ("immersivepetroleum:petcoke".equals(name)) {
         grant(player, "petcoke");
      } else if ("immersivepetroleum:survey_result".equals(name)) {
         grant(player, "root");
      }
   }

   @SubscribeEvent
   public void onCrafted(PlayerEvent.ItemCraftedEvent event) {
      if (event.crafting != null && event.crafting.getItem() == GameRegistry.findItem("immersivepetroleum", "projector")) {
         grant(event.player, "projector");
      }
   }
}
