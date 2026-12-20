package flaxbeard.immersivepetroleum.common.achievements;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import flaxbeard.immersivepetroleum.common.motorboat.EntityMotorboat;
import flaxbeard.immersivepetroleum.common.motorboat.EntityMotorboatSeat;
import flaxbeard.immersivepetroleum.common.motorboat.MotorboatUpgrade;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.Achievement;
import net.minecraft.util.DamageSource;
import net.minecraftforge.common.AchievementPage;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;

/**
 * 1.7.10 achievements mirroring the 25 upstream advancements (advancement/main in 1.21.1).
 * Upstream "goal"/"challenge" frames have no 1.7.10 equivalent; challenges are drawn special.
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
      // Same tree as upstream's advancement/main/*.json (1.21.1).
      Achievement root = add("root", 0, 0, "seismic_survey", null);
      add("projector", 2, -2, "projector", root);
      add("flarestack", 0, -2, "flarestack", root);
      Achievement derrick = add("mb_derrick", 0, 2, "derrick_recovery", root);
      Achievement pumpjack = add("mb_pumpjack", 2, 2, "crudeoil_bucket", derrick);
      add("mb_oiltank", 0, 4, "oil_tank_recovery", derrick);
      Achievement tower = add("mb_distillationtower", 4, 2, "kerosene_bucket", pumpjack);
      add("gas_generator", 3, 0, "gas_generator", tower);
      add("auto_lubricator", 4, 0, "auto_lubricator", tower);
      add("oil_can", 5, 0, "oil_can", tower);
      Achievement bitumen = add("bitumen", 4, 4, "bitumen", tower);
      Achievement coker = add("mb_cokerunit", 4, 6, "coker_recovery", bitumen);
      add("petcoke", 6, 6, "petcoke", coker);
      Achievement hydrotreater = add("mb_hydrotreater", 6, 1, "hydrotreater_recovery", tower);
      Achievement cracking = add("cracking", 8, 1, "petroleum_gas_bucket", hydrotreater);
      add("duroplast", 10, 1, "paraffin_wax_block", cracking).setSpecial();
      Achievement kerosene = add("kerosene", 6, 3, "benzol_bucket", tower);
      Achievement gasoline = add("gasoline", 8, 3, "gasoline_bucket", kerosene);
      add("napalm", 10, 3, "napalm_bucket", gasoline);
      Achievement motorboat = add("motorboat", -2, 2, "motorboat", root);
      add("ice_breaker", -4, 0, "upgrade_icebreaker", motorboat);
      add("paddles", -4, 1, "upgrade_paddles", motorboat);
      add("reinforced_hull", -4, 2, "upgrade_reinforced_hull", motorboat);
      add("rudders", -4, 3, "upgrade_rudders", motorboat).setSpecial();
      add("tank", -4, 4, "upgrade_tank", motorboat);
      AchievementPage.registerAchievementPage(new AchievementPage("Immersive Petroleum", BY_ID.values().toArray(new Achievement[0])));
      PetroleumAchievements events = new PetroleumAchievements();
      FMLCommonHandler.instance().bus().register(events);
      MinecraftForge.EVENT_BUS.register(events);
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
      Set<String> held = new HashSet<>();
      for (ItemStack stack : event.player.inventory.mainInventory) {
         grantFor(event.player, stack);
         String name = name(stack);
         if (name != null) {
            held.add(name);
         }
      }
      // Upstream "duroplast": benzol and petroleum gas made from oil, plus a duroplast block where the
      // installed Immersive Engineering has one (IE for 1.7.10 does not, so the two fluids suffice).
      if (held.contains("immersivepetroleum:benzol_bucket") && held.contains("immersivepetroleum:petroleum_gas_bucket")
         && (DUROPLAST == null || held.contains(DUROPLAST))) {
         grant(event.player, "duroplast");
      }
   }

   private static final String DUROPLAST = GameRegistry.findItem("ImmersiveEngineering", "duroplast") == null ? null : "ImmersiveEngineering:duroplast";

   private static String name(ItemStack stack) {
      if (stack == null || stack.getItem() == null) {
         return null;
      }
      GameRegistry.UniqueIdentifier id = GameRegistry.findUniqueIdentifierFor(stack.getItem());
      return id == null ? null : id.toString();
   }

   private static void grantFor(EntityPlayer player, ItemStack stack) {
      String name = name(stack);
      if (name == null) {
         return;
      }
      String id = INVENTORY.get(name);
      if (id != null) {
         grant(player, id);
      }
   }

   /** Upstream inventory_changed criteria: item id -> achievement. */
   private static final Map<String, String> INVENTORY = new HashMap<>();
   static {
      INVENTORY.put("immersivepetroleum:bitumen", "bitumen");
      INVENTORY.put("immersivepetroleum:petcoke", "petcoke");
      INVENTORY.put("immersivepetroleum:survey_result", "root");
      INVENTORY.put("immersivepetroleum:projector", "projector");
      INVENTORY.put("immersivepetroleum:petroleum_gas_bucket", "cracking");
      INVENTORY.put("immersivepetroleum:benzol_bucket", "kerosene");
      INVENTORY.put("immersivepetroleum:gasoline_bucket", "gasoline");
      INVENTORY.put("immersivepetroleum:napalm_bucket", "napalm");
   }

   /**
    * Upstream "flarestack" (a goat burnt by a flarestack; 1.7.10 has no goats, so any animal) and
    * "rudders" (a skeleton shot from a spinning motorboat with rudders).
    */
   @SubscribeEvent
   public void onDeath(LivingDeathEvent event) {
      EntityLivingBase dead = event.entityLiving;
      DamageSource source = event.source;
      if (dead == null || source == null || dead.worldObj == null || dead.worldObj.isRemote) {
         return;
      }
      if ("immersivepetroleum.flarestack".equals(source.getDamageType()) && dead instanceof EntityAnimal) {
         for (Object raw : dead.worldObj.getEntitiesWithinAABB(EntityPlayer.class, dead.boundingBox.expand(8.0, 8.0, 8.0))) {
            grant((EntityPlayer)raw, "flarestack");
         }
      }
      if (dead instanceof EntitySkeleton && source.getEntity() instanceof EntityPlayer && source.getSourceOfDamage() != source.getEntity()) {
         EntityPlayer player = (EntityPlayer)source.getEntity();
         Entity vehicle = player.ridingEntity;
         if (vehicle instanceof EntityMotorboatSeat) {
            vehicle = ((EntityMotorboatSeat)vehicle).host();
         }
         if (vehicle instanceof EntityMotorboat && ((EntityMotorboat)vehicle).hasUpgrade(MotorboatUpgrade.RUDDERS)
            && ((EntityMotorboat)vehicle).isSpinningFastEnough()) {
            grant(player, "rudders");
         }
      }
   }

   @SubscribeEvent
   public void onCrafted(PlayerEvent.ItemCraftedEvent event) {
      if (event.crafting != null && event.crafting.getItem() == GameRegistry.findItem("immersivepetroleum", "projector")) {
         grant(event.player, "projector");
      }
   }
}
