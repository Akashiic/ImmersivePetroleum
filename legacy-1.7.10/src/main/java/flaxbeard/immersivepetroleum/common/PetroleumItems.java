package flaxbeard.immersivepetroleum.common;

import blusunrize.immersiveengineering.common.crafting.canon.CanonNames;
import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import blusunrize.immersiveengineering.ImmersiveEngineering;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.items.ItemOilTankRecovery;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

public final class PetroleumItems {
   /** The sulfur dust that Immersive Engineering prefers */
   public static ItemStack sulfurDust(int amount) {
      ItemStack preferred = CanonNames.instance().preferred("c:dusts/sulfur");
      if (preferred == null) {
         return IEParts.stack("dust_sulfur", amount);
      } else {
         preferred = preferred.copy();
         preferred.stackSize = amount;
         return preferred;
      }
   }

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
   public static final Item OIL_TANK_RECOVERY = new ItemOilTankRecovery();
   public static final Item DEBUG = new flaxbeard.immersivepetroleum.common.items.ItemDebug();
   public static final Item COKER_RECOVERY = new Item().setMaxStackSize(1).setUnlocalizedName("immersivepetroleum.cokerRecovery").setTextureName("minecraft:paper");
   public static final Item HYDROTREATER_RECOVERY = new Item()
      .setMaxStackSize(1)
      .setUnlocalizedName("immersivepetroleum.hydrotreaterRecovery")
      .setTextureName("minecraft:paper");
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
         GameRegistry.registerItem(PETCOKE_DUST, "petcoke_dust");
         GameRegistry.registerItem(PARAFFIN_WAX, "paraffin_wax");
         GameRegistry.registerItem(OIL_TANK_RECOVERY, "oil_tank_recovery");
         GameRegistry.registerItem(COKER_RECOVERY, "coker_recovery");
         GameRegistry.registerItem(HYDROTREATER_RECOVERY, "hydrotreater_recovery");
         GameRegistry.registerItem(DERRICK_RECOVERY, "derrick_recovery");
         GameRegistry.registerItem(DEBUG, "debug");
         registered = true;
      }
   }

   public static boolean isRegistered() {
      return registered;
   }
}
