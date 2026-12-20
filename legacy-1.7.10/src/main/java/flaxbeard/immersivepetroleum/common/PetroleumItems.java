package flaxbeard.immersivepetroleum.common;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.items.ItemConcreteBucket;
import flaxbeard.immersivepetroleum.common.items.ItemOilTankRecovery;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

public final class PetroleumItems {
   /** Sulfur dust from the ore dictionary, preferring another mod's dustSulfur over ours. */
   public static ItemStack sulfurDust(int amount) {
      for (ItemStack candidate : net.minecraftforge.oredict.OreDictionary.getOres("dustSulfur")) {
         if (candidate == null || candidate.getItem() == null) {
            continue;
         }
         if (candidate.getItem() != SULFUR_DUST) {
            ItemStack stack = candidate.copy();
            if (stack.getItemDamage() == net.minecraftforge.oredict.OreDictionary.WILDCARD_VALUE) {
               stack.setItemDamage(0);
            }
            stack.stackSize = amount;
            return stack;
         }
      }
      return SULFUR_DUST == null ? null : new ItemStack(SULFUR_DUST, amount);
   }

   public static final Item SULFUR_DUST = new Item()
      .setUnlocalizedName("immersivepetroleum.sulfurDust")
      .setTextureName("immersivepetroleum:sulfur_dust")
      .setCreativeTab(ImmersiveEngineering.creativeTab);
   public static final Item PETCOKE = new Item()
      .setUnlocalizedName("immersivepetroleum.petcoke")
      .setTextureName("immersivepetroleum:petcoke")
      .setCreativeTab(ImmersiveEngineering.creativeTab);
   public static final Item PETCOKE_DUST = new Item()
      .setUnlocalizedName("immersivepetroleum.petcokeDust")
      .setTextureName("immersivepetroleum:petcoke_dust")
      .setCreativeTab(ImmersiveEngineering.creativeTab);
   public static final Item PARAFFIN_WAX = new Item()
      .setUnlocalizedName("immersivepetroleum.paraffinWax")
      .setTextureName("immersivepetroleum:paraffin_wax")
      .setCreativeTab(ImmersiveEngineering.creativeTab);
   public static final Item NAPALM_DRY_BUCKET = new Item()
      .setMaxStackSize(1)
      .setUnlocalizedName("immersivepetroleum.napalmDryBucket")
      .setTextureName("minecraft:bucket_empty")
      .setCreativeTab(ImmersiveEngineering.creativeTab);
   public static final Item OIL_TANK_RECOVERY = new ItemOilTankRecovery();
   public static final Item DEBUG = new flaxbeard.immersivepetroleum.common.items.ItemDebug();
   public static final Item COKER_RECOVERY = new Item().setMaxStackSize(1).setUnlocalizedName("immersivepetroleum.cokerRecovery").setTextureName("minecraft:paper");
   public static final Item HYDROTREATER_RECOVERY = new Item()
      .setMaxStackSize(1)
      .setUnlocalizedName("immersivepetroleum.hydrotreaterRecovery")
      .setTextureName("minecraft:paper");
   public static final ItemConcreteBucket CONCRETE_BUCKET = new ItemConcreteBucket();
   public static final Item CONCRETE_DRY_BUCKET = new Item()
      .setMaxStackSize(1)
      .setUnlocalizedName("immersivepetroleum.concreteDryBucket")
      .setTextureName("minecraft:bucket_lava")
      .setCreativeTab(ImmersiveEngineering.creativeTab);
   public static final Item DERRICK_RECOVERY = (new Item() {
      @SideOnly(Side.CLIENT)
      public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
         lines.add(StatCollector.translateToLocal("item.immersivepetroleum.derrickRecovery.desc"));
      }
   }).setUnlocalizedName("immersivepetroleum.derrickRecovery").setTextureName("minecraft:paper").setMaxStackSize(1);
   public static final Item BITUMEN = new Item()
      .setUnlocalizedName("immersivepetroleum.bitumen")
      .setTextureName("immersivepetroleum:bitumen")
      .setCreativeTab(ImmersiveEngineering.creativeTab);
   private static boolean registered;

   private PetroleumItems() {
   }

   public static synchronized void registerAll() {
      if (!registered) {
         GameRegistry.registerItem(BITUMEN, "bitumen");
         GameRegistry.registerItem(PETCOKE, "petcoke");
         GameRegistry.registerItem(SULFUR_DUST, "sulfur_dust");
         GameRegistry.registerItem(PETCOKE_DUST, "petcoke_dust");
         GameRegistry.registerItem(PARAFFIN_WAX, "paraffin_wax");
         GameRegistry.registerItem(NAPALM_DRY_BUCKET, "napalm_dry_bucket");
         GameRegistry.registerItem(OIL_TANK_RECOVERY, "oil_tank_recovery");
         GameRegistry.registerItem(COKER_RECOVERY, "coker_recovery");
         GameRegistry.registerItem(HYDROTREATER_RECOVERY, "hydrotreater_recovery");
         GameRegistry.registerItem(CONCRETE_BUCKET, "concrete_bucket");
         GameRegistry.registerItem(CONCRETE_DRY_BUCKET, "concrete_dry_bucket");
         GameRegistry.registerItem(DERRICK_RECOVERY, "derrick_recovery");
         GameRegistry.registerItem(DEBUG, "debug");
         registered = true;
      }
   }

   public static boolean isRegistered() {
      return registered;
   }
}
