package flaxbeard.immersivepetroleum.common.motorboat;

import blusunrize.immersiveengineering.common.IEContent;
import cpw.mods.fml.common.registry.EntityRegistry;
import cpw.mods.fml.common.registry.GameRegistry;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import java.util.EnumMap;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.ShapedOreRecipe;

public final class MotorboatContent {
   public static final ItemMotorboat BOAT = new ItemMotorboat();
   private static final EnumMap<MotorboatUpgrade, ItemMotorboatUpgrade> UPGRADES = new EnumMap<>(MotorboatUpgrade.class);
   private static MotorboatFuels fuels = MotorboatFuels.defaults();
   private static boolean registered;
   private static boolean initialized;

   private MotorboatContent() {
   }

   public static ItemMotorboatUpgrade upgrade(MotorboatUpgrade upgrade) {
      return UPGRADES.get(upgrade);
   }

   public static MotorboatFuels fuels() {
      return fuels;
   }

   public static void configureFuels(String[] configured) {
      fuels = new MotorboatFuels(configured);
   }

   public static void preInit() {
      if (!registered) {
         registered = true;
         GameRegistry.registerItem(BOAT, "motorboat");

         for (MotorboatUpgrade upgrade : MotorboatUpgrade.values()) {
            GameRegistry.registerItem(upgrade(upgrade), "upgrade_" + upgrade.id);
         }

         EntityRegistry.registerModEntity(EntityMotorboat.class, "Motorboat", 60, ImmersivePetroleum.instance, 160, 3, true);
         EntityRegistry.registerModEntity(EntityMotorboatSeat.class, "MotorboatSeat", 61, ImmersivePetroleum.instance, 160, 3, false);
         MotorboatNetwork.register();
         net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new MotorboatFireGuard());
      }
   }

   public static void init() {
      if (!initialized) {
         initialized = true;
         String[] materials = IEContent.itemMaterial.getSubNames();
         if (materials.length > 11 && "componentIron".equals(materials[11]) && "treatedStick".equals(materials[0])) {
            GameRegistry.addRecipe(
               new ShapedOreRecipe(
                  new ItemStack(BOAT),
                  new Object[]{
                     "PME",
                     "PPP",
                     'P',
                     new ItemStack(IEContent.blockWoodenDecoration, 1, 0),
                     'M',
                     new ItemStack(IEContent.itemMaterial, 1, 11),
                     'E',
                     new ItemStack(IEContent.blockMetalDecoration, 1, 7)
                  }
               )
            );
            recipe(MotorboatUpgrade.REINFORCED_HULL, "P P", "PBP", 'P', "plateSteel", 'B', "blockSteel");
            recipe(MotorboatUpgrade.ICEBREAKER, "I P", " IP", "PPB", 'I', "ingotSteel", 'P', "plateSteel", 'B', "blockSteel");
            recipe(MotorboatUpgrade.TANK, " P ", "PTP", " P ", 'P', "plateIron", 'T', new ItemStack(IEContent.blockMetalDevice2, 1, 7));
            recipe(MotorboatUpgrade.RUDDERS, " RR", "PPP", "PPP", 'R', "stickIron", 'P', "plateIron");
            recipe(MotorboatUpgrade.PADDLES, "S S", "S S", "P P", 'S', "treatedStick", 'P', new ItemStack(IEContent.blockWoodenDecoration, 1, 0));
         } else {
            throw new IllegalStateException("Unsupported IE iron component mapping");
         }
      }
   }

   private static void recipe(MotorboatUpgrade upgrade, Object... recipe) {
      GameRegistry.addRecipe(new ShapedOreRecipe(new ItemStack(upgrade(upgrade)), recipe));
   }

   static {
      for (MotorboatUpgrade upgrade : MotorboatUpgrade.values()) {
         UPGRADES.put(upgrade, new ItemMotorboatUpgrade(upgrade));
      }
   }
}
