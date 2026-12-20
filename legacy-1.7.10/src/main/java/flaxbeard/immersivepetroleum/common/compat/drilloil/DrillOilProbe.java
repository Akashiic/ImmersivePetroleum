package flaxbeard.immersivepetroleum.common.compat.drilloil;

import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.items.ItemDrill;
import com.mojang.authlib.GameProfile;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import java.util.Random;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fluids.FluidStack;

public final class DrillOilProbe {
   private DrillOilProbe() {
   }

   public static void verify(WorldServer world, int x, int y, int z) {
      require("single-call-v1".equals(System.getProperty("immersivepetroleum.drillOilTransformer")), "IE wear transformer not active");
      ItemDrill item = (ItemDrill)IEContent.itemDrill;
      final FakePlayer player = FakePlayerFactory.get(world, new GameProfile(UUID.fromString("1746a1db-c9ae-412e-9023-3892aba59738"), "[IPDrillOil]"));
      player.capabilities.isCreativeMode = false;
      ItemStack plain = prepared(item, false);
      ItemStack oiled = prepared(item, true);
      InventoryBasic inventory = new InventoryBasic("Drill oil probe", true, 5);
      Container container = new Container() {
         public boolean canInteractWith(EntityPlayer actor) {
            return actor == player;
         }
      };
      Slot[] slots = item.getWorkbenchSlots(container, plain, inventory);
      require(slots[1].isItemValid(new ItemStack(PetroleumDrillOilContent.UPGRADE)), "native workbench rejects upgrade");
      require(!PetroleumDrillOilContent.UPGRADE.canApplyUpgrades(oiled, new ItemStack(PetroleumDrillOilContent.UPGRADE)), "duplicate upgrade admitted");
      NBTTagCompound saved = new NBTTagCompound();
      oiled.writeToNBT(saved);
      oiled = ItemStack.loadItemStackFromNBT(saved);
      require(oiled != null && item.getUpgrades(oiled).getBoolean("immersivepetroleumOiled"), "saved oil upgrade absent");
      int expectedPlain = 0;
      int expectedOiled = 0;
      int skips = 0;

      for (int trial = 0; trial < 128; trial++) {
         long seed = 225513633L + trial * 7919L;
         int wear = ForgeHooks.isToolEffective(plain, Blocks.stone, world.getBlockMetadata(x, y, z)) ? 1 : 3;
         boolean damage = new Random(seed).nextInt(4) == 0;
         world.rand.setSeed(seed);
         item.onBlockDestroyed(plain, world, Blocks.stone, x, y, z, player);
         expectedPlain += wear;
         require(item.getHeadDamage(plain) == expectedPlain, "ordinary drill wear changed");
         world.rand.setSeed(seed);
         item.onBlockDestroyed(oiled, world, Blocks.stone, x, y, z, player);
         if (damage) {
            expectedOiled += wear;
         } else {
            skips++;
         }

         require(item.getHeadDamage(oiled) == expectedOiled, "oiled wear probability or native callback drift");
         require(item.getFluid(plain).amount == 1000 - trial - 1 && item.getFluid(oiled).amount == 1000 - trial - 1, "lubrication altered fuel debit");
      }

      require(skips > 0 && skips < 128, "seed matrix failed to cover both wear outcomes");
      ItemStack[] contents = item.getContainedItems(oiled);
      contents[1] = null;
      item.setContainedItems(oiled, contents);
      item.recalculateUpgrades(oiled);
      require(!item.getUpgrades(oiled).getBoolean("immersivepetroleumOiled"), "removing upgrade retained oil effect");
      int before = item.getHeadDamage(oiled);
      item.onBlockDestroyed(oiled, world, Blocks.stone, x, y, z, player);
      require(item.getHeadDamage(oiled) > before && item.getFluid(oiled).amount == 871, "removed oil upgrade still changes wear/fuel");
      ImmersivePetroleum.logger
         .info("DRILL_OIL_RUNTIME_PASS nativeWorkbench=true trials=128 skipped={} unchangedFuel=true nbt=true removal=true", new Object[]{skips});
   }

   private static ItemStack prepared(ItemDrill item, boolean oil) {
      ItemStack result = new ItemStack(item);
      ItemStack[] contents = new ItemStack[item.getInternalSlots(result)];
      contents[0] = new ItemStack(IEContent.itemDrillhead);
      if (oil) {
         contents[1] = new ItemStack(PetroleumDrillOilContent.UPGRADE);
      }

      item.setContainedItems(result, contents);
      item.recalculateUpgrades(result);
      require(item.fill(result, new FluidStack(IEContent.fluidBiodiesel, 1000), true) == 1000, "native drill fixture fuel rejected");
      require(item.getUpgrades(result).getBoolean("immersivepetroleumOiled") == oil, "upgrade recalculation failed");
      return result;
   }

   private static void require(boolean value, String message) {
      if (!value) {
         throw new IllegalStateException(message);
      }
   }
}
