package flaxbeard.immersivepetroleum.common.compat.recipes;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerItems;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerMaterials;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerRecipeCodec;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerRecipeSpec;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerRecipes;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerState;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerStructure;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockCokerUnit;
import flaxbeard.immersivepetroleum.common.tile.TileEntityCokerUnit;
import java.util.Locale;
import minetweaker.MineTweakerAPI;
import minetweaker.runtime.providers.ScriptProviderMemory;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class CokerScriptProbe {
   private static final int X = 140800;
   private static final int Y = 100;
   private static final int Z = 140800;
   private static final String ID = "immersivepetroleum:probe/custom_coker";

   private CokerScriptProbe() {
   }

   public static void run(MinecraftServer server, String mode) {
      WorldServer world = server.worldServerForDimension(0);
      byte[] original = MineTweakerAPI.tweaker.getScriptData();

      try {
         if ("coker-write".equals(mode)) {
            write(world);
         } else if ("coker-finish".equals(mode)) {
            finish(world);
         } else if ("coker-teardown".equals(mode)) {
            teardown(world);
         } else {
            if (!"coker-verify".equals(mode)) {
               throw new IllegalArgumentException("unknown custom Coker probe " + mode);
            }

            verify(world);
         }
      } finally {
         MineTweakerAPI.tweaker.rollback();
         MineTweakerAPI.tweaker.setScriptProvider(new ScriptProviderMemory(original));
         MineTweakerAPI.tweaker.load();
      }

      world.perWorldStorage.saveAllData();
      ImmersivePetroleum.logger.info("COKER_CUSTOM_PROBE_PASS mode={}", new Object[]{mode});
      server.initiateShutdown();
   }

   private static String script(String id, boolean replacement) {
      return "mods.immersivepetroleum.Coker.addRecipe(\""
         + id
         + "\", <minecraft:dye:4>*3, <liquid:lubricant>*500, "
         + (replacement ? "<minecraft:dye:2>*7, <liquid:diesel_sulfur>*17, 80, 10);" : "<minecraft:dye:1>*4, <liquid:kerosene>*13, 50, 5);");
   }

   private static void write(WorldServer world) {
      verifyLegacyRegistryName();
      RecipeCompatProbe.load(script("immersivepetroleum:probe/custom_coker", false));
      CokerRecipes book = PetroleumRecipeCompatibility.coker();
      CokerRecipeSpec recipe = book.find("minecraft:dye", 4, "lubricant");
      require(recipe != null && "immersivepetroleum:probe/custom_coker".equals(recipe.id), "compiled script not active");
      TileEntityCokerUnit machine = fixture(world, 140800, true);
      feed(world, 140800, machine);
      CokerRecipeSpec saved = contract(machine);
      require(saved.equals(recipe) && machine.getGuiValue(6) == 2, "admitted process checkpoint");
      require(machine.getEnergyStored() == 9980 && machine.getInputFluidAmount() == 1000, "write accounting");
      RecipeCompatProbe.load(script("immersivepetroleum:probe/custom_coker", true));
      require(
         book.get("immersivepetroleum:probe/custom_coker").outputMeta == 2 && book.get("immersivepetroleum:probe/custom_coker").outputCount == 7,
         "script replacement not applied"
      );
      require(saved.equals(contract(machine)) && contract(machine).outputMeta == 1, "accepted contract overwritten");
      CokerRecipeSpec original = book.get("immersivepetroleum:coking/petcoke");
      RecipeCompatProbe.load(
         "mods.immersivepetroleum.Coker.removeRecipe(\"immersivepetroleum:coking/petcoke\");" + script("immersivepetroleum:coking/petcoke", true)
      );
      require(book.get("immersivepetroleum:coking/petcoke").outputMeta == 2, "default same-ID replacement failed");
      RecipeCompatProbe.load("");
      require(
         book.get("immersivepetroleum:coking/petcoke") == original
            && book.isActive("immersivepetroleum:coking/petcoke")
            && !book.isActive("immersivepetroleum:probe/custom_coker"),
         "script undo changed original contract"
      );
      require(saved.equals(contract(machine)), "undo changed paid chamber");
      require(PetroleumRecipeView.snapshot(PetroleumRecipeView.Family.COKER).size() == 1, "browser retained removed recipe");
      ImmersivePetroleum.logger.info("COKER_CUSTOM_SCRIPT_PASS nativeZen=true metadata=true replace=true exactUndo=true queuedSnapshot=true");
   }

   private static void verifyLegacyRegistryName() {
      String selected = null;

      for (Object key : Item.itemRegistry.getKeys()) {
         String candidate = key.toString();
         if (candidate.startsWith("IC2:") && candidate.matches("[A-Za-z0-9_.-]+:[A-Za-z0-9_./-]+")) {
            selected = candidate;
            break;
         }
      }

      require(selected != null, "pinned legacy dependency registry not available");
      String id = "immersivepetroleum:probe/legacy_registry";
      String source = "mods.immersivepetroleum.Coker.addRecipe(\""
         + id
         + '"'
         + ", <"
         + selected
         + ">, <liquid:water>*125, <minecraft:gravel>, <liquid:kerosene>*27, 100, 10);";
      RecipeCompatProbe.load(source);
      CokerRecipeSpec recipe = PetroleumRecipeCompatibility.coker().find(selected, 0, "water");
      require(recipe != null && selected.equals(recipe.inputItem), "legacy item case changed or script rejected");
      require(PetroleumRecipeCompatibility.coker().find(selected.toLowerCase(Locale.ROOT), 0, "water") == null, "legacy case-insensitive alias invented");
      require(CokerItems.stack(recipe.inputItem, 0, 1).getItem() == Item.itemRegistry.getObject(selected), "legacy registry identity");
      RecipeCompatProbe.load("");
      require(!PetroleumRecipeCompatibility.coker().isActive(id), "legacy fixture recipe not removed");
      ImmersivePetroleum.logger.info("COKER_LEGACY_REGISTRY_PASS id={} exactCase=true nativeScript=true undo=true", new Object[]{selected});
   }

   private static void finish(WorldServer world) {
      require(!PetroleumRecipeCompatibility.coker().isActive("immersivepetroleum:probe/custom_coker"), "custom script unexpectedly present");
      TileEntityCokerUnit machine = fixture(world, 140800, false);
      require(contract(machine).outputMeta == 1, "snapshot metadata missing");
      require(machine.getGuiValue(6) == 2 && machine.getInputFluidAmount() == 1000, "restart checkpoint changed");
      require(
         machine.getStackInSlot(0) != null && machine.getStackInSlot(0).getItemDamage() == 4 && machine.getStackInSlot(0).stackSize == 2,
         "removed recipe invalidated stored inventory"
      );
      CokerScriptProbe.CancelOne listener = new CokerScriptProbe.CancelOne(world, 140800, 1, machine);
      MinecraftForge.EVENT_BUS.register(listener);

      try {
         for (int tick = 0; tick < 250 && (machine.getGuiValue(3) != 0 || machine.getGuiValue(8) != 0); tick++) {
            machine.updateEntity();
            require(!machine.isTransactionQuarantined(), machine.getQuarantineReason());
         }
      } finally {
         MinecraftForge.EVENT_BUS.unregister(listener);
      }

      require(listener.cancelled == 1 && listener.snapshot != null, "cancellation not exercised");
      CokerState uncertain = CokerState.read(listener.snapshot);
      require(uncertain.quarantined && uncertain.pendingItems == 4, "in-flight snapshot allowed replay");
      require(machine.getGuiValue(3) == 0 && machine.getGuiValue(8) == 0, "custom cycle incomplete");
      require(machine.getEnergyStored() == 9700 && machine.getInputFluidAmount() == 0, "custom RF/wash accounting");
      require(machine.getOutputFluidAmount() == 26 && count(world, 140800, Items.dye, 1) == 8, "custom residue/items accounting");
      FluidStack result = part(world, 140800, CokerStructure.FLUID_OUT).drain(ForgeDirection.SOUTH, 26, false);
      require(result != null && result.amount == 26 && result.getFluid() == FluidRegistry.getFluid("kerosene"), "custom residue identity");
      machine.updateEntity();
      require(count(world, 140800, Items.dye, 1) == 8, "completed batch repeated");
      prepareSave(world);
      ImmersivePetroleum.logger.info("COKER_CUSTOM_RESTART_PASS scriptsAbsent=true input=6 output=8 metadata=1 wash=1000 residue=26 energy=300 cancelled=1");
   }

   private static void teardown(WorldServer world) {
      TileEntityCokerUnit completed = fixture(world, 140800, false);
      require(count(world, 140800, Items.dye, 1) == 8 && completed.getOutputFluidAmount() == 26, "completed output did not persist");
      RecipeCompatProbe.load(script("immersivepetroleum:probe/custom_coker", false));
      int x = 140864;
      TileEntityCokerUnit machine = fixture(world, x, true);
      feed(world, x, machine);

      for (int i = 0; i < 13; i++) {
         machine.updateEntity();
      }

      require(machine.getGuiValue(4) == 1 && machine.getGuiValue(5) == 1, "raw/processed split not established");
      machine.setInventorySlotContents(0, new ItemStack(Items.dye, 2, 4));
      CokerScriptProbe.CancelOne listener = new CokerScriptProbe.CancelOne(world, x, 4, machine);
      MinecraftForge.EVENT_BUS.register(listener);
      CokerStructure.WorldPos target = at(x, CokerStructure.TRIGGER);

      try {
         require(
            !PetroleumBlocks.COKER_UNIT_MULTIBLOCK.removedByPlayer(world, null, target.x, target.y, target.z, false), "cancelled teardown removed structure"
         );
         require(listener.cancelled == 1 && count(world, x, Items.dye, 4) == 0 && machine.isFormed(), "cancelled teardown lost input");
      } finally {
         MinecraftForge.EVENT_BUS.unregister(listener);
      }

      require(PetroleumBlocks.COKER_UNIT_MULTIBLOCK.removedByPlayer(world, null, target.x, target.y, target.z, false), "teardown retry refused");
      require(count(world, x, Items.dye, 4) == 5 && count(world, x, Items.dye, 1) == 4, "teardown replaced custom ingredients/products");
      require(count(world, x, PetroleumItems.BITUMEN, 0) == 0 && count(world, x, PetroleumItems.PETCOKE, 0) == 0, "legacy item emitted by custom teardown");
      require(count(world, x, PetroleumItems.COKER_RECOVERY, 0) == 1, "recovery receipt absent or repeated");
      prepareSave(world);
      ImmersivePetroleum.logger.info("COKER_CUSTOM_TEARDOWN_PASS rawMetadata=4 rawItems=5 cookedMetadata=1 cookedItems=4 cancel=true recovery=1");
   }

   private static void verify(WorldServer world) {
      fixture(world, 140800, false);
      load(world, 140864);
      require(
         count(world, 140800, Items.dye, 1) == 8
            && count(world, 140864, Items.dye, 4) == 5
            && count(world, 140864, Items.dye, 1) == 4,
         "metadata items lost after restart"
      );
      require(count(world, 140864, PetroleumItems.COKER_RECOVERY, 0) == 1, "recovery receipt persistence");
      ImmersivePetroleum.logger.info("COKER_CUSTOM_FINAL_PASS restart=true metadata=true noReplay=true recovery=1");
   }

   private static void feed(WorldServer world, int x, TileEntityCokerUnit machine) {
      CokerRecipeSpec recipe = PetroleumRecipeCompatibility.coker().get("immersivepetroleum:probe/custom_coker");
      require(recipe != null && machine.isItemValidForSlot(0, new ItemStack(Items.dye, 6, 4)), "custom item admission");
      require(!machine.isItemValidForSlot(0, new ItemStack(Items.dye, 6, 0)), "wrong metadata admission");
      require(
         part(world, x, CokerStructure.FLUID_IN).fill(ForgeDirection.SOUTH, new FluidStack(FluidRegistry.getFluid("lubricant"), 1000), true) == 1000,
         "washing fluid admission"
      );
      require(part(world, x, CokerStructure.ENERGY_IN).receiveEnergy(ForgeDirection.SOUTH, 10000, false) == 10000, "energy admission");
      machine.setInventorySlotContents(0, new ItemStack(Items.dye, 8, 4));

      for (int i = 0; i < 3; i++) {
         machine.updateEntity();
         require(!machine.isTransactionQuarantined(), machine.getQuarantineReason());
      }

      require(machine.getStackInSlot(0) != null && machine.getStackInSlot(0).stackSize == 2 && machine.getGuiValue(4) == 2, "recipe unit consumption");
      PetroleumRecipeView view = null;

      for (PetroleumRecipeView candidate : PetroleumRecipeView.snapshot(PetroleumRecipeView.Family.COKER)) {
         if ("immersivepetroleum:probe/custom_coker".equals(candidate.id)) {
            view = candidate;
         }
      }

      require(view != null && view.ingredients.get(0).metadata == 4 && view.products.get(0).metadata == 1, "browser contract metadata");
      ItemStack preview = PetroleumRecipeView.item(view.products.get(0));
      require(preview.getItem() == Items.dye && preview.getItemDamage() == 1 && preview.stackSize == 4, "browser native item metadata");
      require(machine.getGuiValue(16) == 15 && machine.getGuiValue(20) == 16, "GUI custom duration/capacity");
   }

   private static TileEntityCokerUnit fixture(WorldServer world, int x, boolean create) {
      load(world, x);
      if (create) {
         for (CokerStructure.Entry e : CokerStructure.getEntries()) {
            CokerStructure.WorldPos p = at(x, e.getPos());
            require(world.isAirBlock(p.x, p.y, p.z), "fixture occupied");
            require(
               world.setBlock(p.x, p.y, p.z, CokerMaterials.getBlock(e.getComponent()), CokerMaterials.getWorldMeta(e.getComponent()), 3),
               "fixture placement"
            );
         }

         CokerStructure.WorldPos trigger = at(x, CokerStructure.TRIGGER);
         require(
            MultiblockCokerUnit.INSTANCE.createStructure(world, trigger.x, trigger.y, trigger.z, ForgeDirection.NORTH.ordinal(), null),
            "custom fixture formation"
         );
      }

      TileEntityCokerUnit master = part(world, x, CokerStructure.MASTER);
      int parts = 0;

      for (CokerStructure.Entry e : CokerStructure.getEntries()) {
         TileEntityCokerUnit tile = part(world, x, e.getPos());
         require(tile.master() == master && tile.getEntry() == e, "custom fixture ownership");
         parts++;
      }

      require(parts == 612, "custom fixture not complete");
      return master;
   }

   private static void load(WorldServer world, int x) {
      for (int cx = x - 12 >> 4; cx <= x + 12 >> 4; cx++) {
         for (int cz = 8799; cz <= 8800; cz++) {
            world.getChunkFromChunkCoords(cx, cz);
         }
      }
   }

   private static CokerStructure.WorldPos at(int x, CokerStructure.LocalPos pos) {
      return CokerStructure.toWorld(x, 100, 140800, ForgeDirection.NORTH, false, pos);
   }

   private static TileEntityCokerUnit part(WorldServer world, int x, CokerStructure.LocalPos pos) {
      CokerStructure.WorldPos p = at(x, pos);
      require(world.blockExists(p.x, p.y, p.z), "fixture chunk unavailable");
      TileEntity tile = world.getTileEntity(p.x, p.y, p.z);
      require(tile instanceof TileEntityCokerUnit, "fixture part missing");
      return (TileEntityCokerUnit)tile;
   }

   private static CokerRecipeSpec contract(TileEntityCokerUnit machine) {
      return CokerRecipeCodec.read(machine.getStateSnapshot().getCompoundTag("chamber0").getCompoundTag("contract"));
   }

   private static int count(WorldServer world, int x, Item target, int metadata) {
      int count = 0;

      for (Object raw : world.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(x - 12, 96.0, 140788.0, x + 12, 126.0, 140812.0))) {
         EntityItem entity = (EntityItem)raw;
         ItemStack item = entity.getEntityItem();
         if (!entity.isDead && item != null && item.getItem() == target && item.getItemDamage() == metadata) {
            count += item.stackSize;
         }
      }

      return count;
   }

   private static void prepareSave(WorldServer world) {
      world.getWorldInfo().incrementTotalWorldTime(world.getTotalWorldTime() + 1L);

      for (Object raw : world.loadedEntityList) {
         if (raw instanceof EntityItem) {
            EntityItem item = (EntityItem)raw;
            if (!(Math.abs(item.posZ - 140800.0) > 16.0) && !(item.posX < 140784.0) && !(item.posX > 140880.0)) {
               require(world.getChunkFromChunkCoords(item.chunkCoordX, item.chunkCoordZ).needsSaving(true), "entity chunk not eligible for native save");
            }
         }
      }
   }

   private static void require(boolean condition, String message) {
      if (!condition) {
         throw new IllegalStateException("Coker custom recipe probe: " + message);
      }
   }

   public static final class CancelOne {
      final WorldServer world;
      final int x;
      final int meta;
      final TileEntityCokerUnit machine;
      int cancelled;
      NBTTagCompound snapshot;

      CancelOne(WorldServer world, int x, int meta, TileEntityCokerUnit machine) {
         this.world = world;
         this.x = x;
         this.meta = meta;
         this.machine = machine;
      }

      @SubscribeEvent
      public void join(EntityJoinWorldEvent event) {
         if (this.cancelled == 0 && event.world == this.world && event.entity instanceof EntityItem) {
            EntityItem entity = (EntityItem)event.entity;
            ItemStack item = entity.getEntityItem();
            if (item.getItem() == Items.dye
               && item.getItemDamage() == this.meta
               && !(Math.abs(entity.posX - this.x) > 12.0)
               && !(Math.abs(entity.posZ - 140800.0) > 12.0)) {
               this.cancelled++;
               this.snapshot = this.machine.getStateSnapshot();
               event.setCanceled(true);
               this.machine.updateEntity();
               CokerScriptProbe.require(this.snapshot.equals(this.machine.getStateSnapshot()), "item callback reentered chamber state");
            }
         }
      }
   }
}
