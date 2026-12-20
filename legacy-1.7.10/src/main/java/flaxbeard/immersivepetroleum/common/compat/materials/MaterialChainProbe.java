package flaxbeard.immersivepetroleum.common.compat.materials;

import blusunrize.immersiveengineering.common.IEContent;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.world.BlockEvent.PlaceEvent;
import net.minecraftforge.oredict.OreDictionary;

public final class MaterialChainProbe {
   private MaterialChainProbe() {
   }

   public static void verifyWrite(WorldServer world, int x, int y, int z) {
      load(world, x, z);
      require(PetroleumLegacyMaterialContent.registered() && PetroleumLegacyMaterialContent.recipesRegistered(), "legacy material registration");
      verifyCrafting(world);

      for (int px = x - 2; px <= x + 2; px++) {
         for (int pz = z - 2; pz <= z + 2; pz++) {
            world.setBlock(px, y - 1, pz, Blocks.stone, 0, 3);

            for (int py = y; py <= y + 2; py++) {
               world.setBlockToAir(px, py, pz);
            }
         }
      }

      FakePlayer player = FakePlayerFactory.get(world, new GameProfile(UUID.fromString("6aa6b68e-d1d8-4bd0-bf0a-f2ea651aa1c1"), "[IPMaterialProbe]"));
      player.capabilities.isCreativeMode = false;
      player.capabilities.allowEdit = true;
      player.inventory.currentItem = 0;
      player.setPosition(x + 0.5, y + 0.5, z + 0.5);
      ItemStack candles = new ItemStack(PetroleumLegacyMaterialContent.CANDLE, 6);
      player.inventory.setInventorySlotContents(0, candles);
      ItemBlockPetroleumCandle item = (ItemBlockPetroleumCandle)candles.getItem();
      MaterialChainProbe.Cancellation initial = new MaterialChainProbe.Cancellation(world, player, item, candles, x, y, z, false);
      MinecraftForge.EVENT_BUS.register(initial);

      try {
         require(!item.onItemUse(candles, player, world, x, y - 1, z, 1, 0.5F, 1.0F, 0.5F), "canceled initial placement accepted");
         require(world.isAirBlock(x, y, z) && candles.stackSize == 6 && initial.calls == 1, "canceled initial placement mutated state");
      } finally {
         MinecraftForge.EVENT_BUS.unregister(initial);
      }

      require(item.onItemUse(candles, player, world, x, y - 1, z, 1, 0.5F, 1.0F, 0.5F), "initial candle placement rejected");
      require(candles.stackSize == 5 && candle(world, x, y, z, 1, false), "initial placement accounting");
      MaterialChainProbe.Cancellation stacking = new MaterialChainProbe.Cancellation(world, player, item, candles, x, y, z, true);
      MinecraftForge.EVENT_BUS.register(stacking);

      try {
         require(!item.onItemUse(candles, player, world, x, y, z, 1, 0.5F, 0.5F, 0.5F), "canceled metadata stacking accepted");
         require(candles.stackSize == 5 && candle(world, x, y, z, 1, false) && stacking.calls == 1, "canceled metadata stacking mutated state");
      } finally {
         MinecraftForge.EVENT_BUS.unregister(stacking);
      }

      for (int flint = 2; flint <= 4; flint++) {
         require(item.onItemUse(candles, player, world, x, y, z, 1, 0.5F, 0.5F, 0.5F), "candle stack growth rejected count=" + flint);
         require(candle(world, x, y, z, flint, false), "candle metadata count drift=" + flint);
      }

      require(candles.stackSize == 2, "candle stack consumption mismatch");
      ItemStack flint = new ItemStack(Items.flint_and_steel);
      player.inventory.setInventorySlotContents(0, flint);
      require(PetroleumLegacyMaterialContent.CANDLE.onBlockActivated(world, x, y, z, player, 1, 0.5F, 0.5F, 0.5F), "flint ignition rejected");
      require(candle(world, x, y, z, 4, true) && flint.getItemDamage() == 1, "flint ignition metadata/tool accounting");
      require(PetroleumLegacyMaterialContent.CANDLE.getLightValue(world, x, y, z) == 12, "four-candle light value drift");
      player.inventory.setInventorySlotContents(0, null);
      require(PetroleumLegacyMaterialContent.CANDLE.onBlockActivated(world, x, y, z, player, 1, 0.5F, 0.5F, 0.5F), "empty-hand extinguish rejected");
      require(candle(world, x, y, z, 4, false), "extinguish changed candle count");
      ItemStack charges = new ItemStack(Items.fire_charge, 2);
      player.inventory.setInventorySlotContents(0, charges);
      require(PetroleumLegacyMaterialContent.CANDLE.onBlockActivated(world, x, y, z, player, 1, 0.5F, 0.5F, 0.5F), "fire-charge ignition rejected");
      require(charges.stackSize == 1 && candle(world, x, y, z, 4, true), "fire-charge ignition accounting");
      require(PetroleumLegacyMaterialContent.CANDLE.quantityDropped(world.getBlockMetadata(x, y, z), 0, world.rand) == 4, "stacked candle drop quantity");
      require(world.getTileEntity(x, y, z) == null, "candle unexpectedly owns TileEntity state");
      player.inventory.setInventorySlotContents(0, null);
      world.getChunkFromBlockCoords(x, z).setChunkModified();
      ImmersivePetroleum.logger
         .info("MATERIAL_CHAIN_LEGACY_PLACEMENT_PASS initialCancel=true metadataCancel=true crossReentry=true count=4 lit=true light=12 drops=4");
   }

   public static void verifyRestart(WorldServer world, int x, int y, int z) {
      load(world, x, z);
      require(candle(world, x, y, z, 4, true), "persisted candle metadata drift");
      require(world.getTileEntity(x, y, z) == null, "persisted candle gained TileEntity");
      require(PetroleumLegacyMaterialContent.CANDLE.getLightValue(world, x, y, z) == 12, "persisted candle light drift");
      require(PetroleumLegacyMaterialContent.CANDLE.quantityDropped(world.getBlockMetadata(x, y, z), 0, world.rand) == 4, "persisted candle drop quantity");
      ImmersivePetroleum.logger.info("MATERIAL_CHAIN_LEGACY_RESTART_PASS count=4 lit=true light=12 drops=4 tile=false");
   }

   private static void verifyCrafting(WorldServer world) {
      ItemStack fabric = new ItemStack(IEContent.itemMaterial, 1, 4);
      ItemStack wax = new ItemStack(PetroleumItems.PARAFFIN_WAX);
      ItemStack ersatz = craft(world, fabric, fabric, fabric, fabric, wax, fabric, fabric, fabric, fabric);
      require(
         ersatz != null && ersatz.getItem() == PetroleumLegacyMaterialContent.ERSATZ_LEATHER && ersatz.stackSize == 8, "ersatz leather recipe drift"
      );
      ItemStack candle = craft(world, new ItemStack(Items.string), null, null, wax);
      require(
         candle != null && candle.getItem() == Item.getItemFromBlock(PetroleumLegacyMaterialContent.CANDLE) && candle.stackSize == 1,
         "candle recipe drift"
      );
      require(
         oreContains("leather", new ItemStack(Items.leather)) && oreContains("leather", new ItemStack(PetroleumLegacyMaterialContent.ERSATZ_LEATHER)),
         "leather ore compatibility missing"
      );
      ItemStack leather = new ItemStack(PetroleumLegacyMaterialContent.ERSATZ_LEATHER);
      ItemStack book = craft(world, new ItemStack(Items.paper), new ItemStack(Items.paper), new ItemStack(Items.paper), leather);
      require(book != null && book.getItem() == Items.book, "ersatz book recipe");
      ItemStack frame = craft(
         world,
         new ItemStack(Items.stick),
         new ItemStack(Items.stick),
         new ItemStack(Items.stick),
         new ItemStack(Items.stick),
         leather,
         new ItemStack(Items.stick),
         new ItemStack(Items.stick),
         new ItemStack(Items.stick),
         new ItemStack(Items.stick)
      );
      require(frame != null && frame.getItem() == Items.item_frame, "ersatz item-frame recipe");
      require(item(craft(world, leather, leather, leather, leather, null, leather)) == Items.leather_helmet, "ersatz helmet recipe");
      require(
         item(craft(world, leather, null, leather, leather, leather, leather, leather, leather, leather)) == Items.leather_chestplate, "ersatz chestplate recipe"
      );
      require(item(craft(world, leather, leather, leather, leather, null, leather, leather, null, leather)) == Items.leather_leggings, "ersatz leggings recipe");
      require(item(craft(world, leather, null, leather, leather, null, leather)) == Items.leather_boots, "ersatz boots recipe");
      ItemStack conveyor = craft(
         world, leather, leather, leather, new ItemStack(Items.iron_ingot), new ItemStack(Items.redstone), new ItemStack(Items.iron_ingot)
      );
      require(
         conveyor != null
            && conveyor.getItem() == Item.getItemFromBlock(IEContent.blockMetalDevice)
            && conveyor.getItemDamage() == 11
            && conveyor.stackSize == 8,
         "ersatz conveyor recipe"
      );
      ImmersivePetroleum.logger.info("MATERIAL_CHAIN_LEGACY_RECIPES_PASS ersatz=8 candle=1 book=true frame=true armor=4 conveyor=8");
   }

   private static ItemStack craft(WorldServer world, ItemStack... contents) {
      InventoryCrafting grid = new InventoryCrafting(new Container() {
         public boolean canInteractWith(EntityPlayer player) {
            return true;
         }
      }, 3, 3);

      for (int i = 0; i < contents.length && i < 9; i++) {
         if (contents[i] != null) {
            grid.setInventorySlotContents(i, contents[i].copy());
         }
      }

      ItemStack result = CraftingManager.getInstance().findMatchingRecipe(grid, world);
      return result == null ? null : result.copy();
   }

   private static Item item(ItemStack stack) {
      return stack == null ? null : stack.getItem();
   }

   private static boolean oreContains(String name, ItemStack wanted) {
      for (ItemStack candidate : OreDictionary.getOres(name)) {
         if (candidate != null && OreDictionary.itemMatches(candidate, wanted, false)) {
            return true;
         }
      }

      return false;
   }

   private static boolean candle(WorldServer world, int x, int y, int z, int count, boolean lit) {
      if (world.getBlock(x, y, z) != PetroleumLegacyMaterialContent.CANDLE) {
         return false;
      } else {
         int metadata = world.getBlockMetadata(x, y, z);
         return PetroleumCandleGeometry.count(metadata) == count && PetroleumCandleGeometry.lit(metadata) == lit;
      }
   }

   private static void load(WorldServer world, int x, int z) {
      world.getChunkFromChunkCoords(x >> 4, z >> 4);
   }

   private static void require(boolean condition, String message) {
      if (!condition) {
         throw new IllegalStateException("Material chain probe: " + message);
      }
   }

   public static final class Cancellation {
      private final WorldServer world;
      private final FakePlayer player;
      private final ItemBlockPetroleumCandle item;
      private final ItemStack stack;
      private final int x;
      private final int y;
      private final int z;
      private final boolean metadata;
      private int calls;

      private Cancellation(WorldServer world, FakePlayer player, ItemBlockPetroleumCandle item, ItemStack stack, int x, int y, int z, boolean metadata) {
         this.world = world;
         this.player = player;
         this.item = item;
         this.stack = stack;
         this.x = x;
         this.y = y;
         this.z = z;
         this.metadata = metadata;
      }

      @SubscribeEvent
      public void onPlace(PlaceEvent event) {
         if (event.world == this.world && event.player == this.player && event.x == this.x && event.y == this.y && event.z == this.z) {
            this.calls++;
            int before = this.stack.stackSize;
            boolean nested;
            if (!this.metadata) {
               nested = this.item.onItemUse(this.stack, this.player, this.world, this.x, this.y, this.z, 1, 0.5F, 0.5F, 0.5F);
            } else {
               boolean sneaking = this.player.isSneaking();
               this.player.setSneaking(true);

               try {
                  nested = this.item.onItemUse(this.stack, this.player, this.world, this.x, this.y, this.z, 5, 0.5F, 0.5F, 0.5F);
               } finally {
                  this.player.setSneaking(sneaking);
               }
            }

            MaterialChainProbe.require(!nested && this.stack.stackSize == before, "placement callback reentered another owner");
            event.setCanceled(true);
         }
      }
   }
}
