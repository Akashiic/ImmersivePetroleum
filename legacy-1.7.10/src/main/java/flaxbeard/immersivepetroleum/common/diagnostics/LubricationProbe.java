package flaxbeard.immersivepetroleum.common.diagnostics;

import blusunrize.immersiveengineering.common.Config;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityBucketWheel;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityCrusher;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityExcavator;
import blusunrize.immersiveengineering.common.blocks.multiblocks.MultiblockCrusher;
import blusunrize.immersiveengineering.common.util.IEPotions;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.compat.drilloil.DrillOilProbe;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluids;
import flaxbeard.immersivepetroleum.common.items.ItemOilCan;
import flaxbeard.immersivepetroleum.common.lubrication.LubricantChemthrowerEffect;
import flaxbeard.immersivepetroleum.common.lubrication.LubricationMachines;
import flaxbeard.immersivepetroleum.common.lubrication.LubricationWorldData;
import flaxbeard.immersivepetroleum.common.lubrication.PetroleumLubricationContent;
import flaxbeard.immersivepetroleum.common.placement.OwnedPlacementProbe;
import flaxbeard.immersivepetroleum.common.tile.TileEntityAutoLubricator;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;
import net.minecraftforge.fluids.ItemFluidContainer;
import net.minecraftforge.oredict.OreDictionary;

public final class LubricationProbe {
   public static final String PROPERTY = "immersivepetroleum.lubricationProbe";
   private static final int X = 108032;
   private static final int Y = 80;
   private static final int Z = 108032;

   private LubricationProbe() {
   }

   private static Fluid lubricant() {
      return PetroleumFluids.getByRegistryName("lubricant").getCurrentDefault();
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.lubricationProbe", "").trim();
      if (!mode.isEmpty()) {
         WorldServer world = server.worldServerForDimension(0);

         for (int cx = 6751; cx <= 6764; cx++) {
            for (int cz = 6751; cz <= 6753; cz++) {
               world.getChunkFromChunkCoords(cx, cz);
            }
         }

         if ("write".equals(mode)) {
            write(world);
         } else if ("verify-break".equals(mode)) {
            verifyBreak(world);
         } else if ("verify-reform".equals(mode)) {
            verifyReform(world);
         } else {
            if (!"orientation-matrix".equals(mode)) {
               throw new IllegalArgumentException("lubrication probe mode");
            }

            orientations(world);
         }

         world.perWorldStorage.saveAllData();
         ImmersivePetroleum.logger.info("LUBRICATION_PROBE_PASS mode={} master={},{},{}", new Object[]{mode, 108032, 80, 108032});
         server.initiateShutdown();
      }
   }

   private static FakePlayer player(WorldServer world, int x, int y, int z) {
      FakePlayer p = FakePlayerFactory.get(world, new GameProfile(new UUID(27991207L, 74565L), "[LubricationProbe]"));

      for (int i = 0; i < p.inventory.getSizeInventory(); i++) {
         p.inventory.setInventorySlotContents(i, null);
      }

      p.inventory.currentItem = 0;
      p.capabilities.isCreativeMode = false;
      p.setSneaking(false);
      p.setPosition(x + 0.5, y + 0.5, z + 0.5);
      p.rotationYaw = 0.0F;
      return p;
   }

   private static void write(WorldServer world) {
      FakePlayer p = player(world, 108032, 80, 108032);
      verifyRecipes(world);
      verifyPackedFluidState();
      DrillOilProbe.verify(world, 108032, 80, 108032);

      for (int dx = -3; dx <= 3; dx++) {
         for (int dz = -3; dz <= 3; dz++) {
            world.setBlock(108032 + dx, 79, 108032 + dz, Blocks.stone, 0, 2);
         }
      }

      TileEntityCrusher boosted = crusher(world, p, 108032, 80, 108034, ForgeDirection.NORTH, false);
      TileEntityCrusher reference = crusher(world, p, 108048, 80, 108034, ForgeDirection.NORTH, false);
      TileEntityAutoLubricator base = place(
         world, p, 108032, 80, 108032, new ItemStack(PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR), ForgeDirection.SOUTH
      );
      TileEntityAutoLubricator top = tile(world, 108032, 81, 108032);
      require(base.fill(ForgeDirection.UP, new FluidStack(lubricant(), 1000), true) == 0, "lower tile exposed fluid port");
      require(top.fill(ForgeDirection.NORTH, new FluidStack(lubricant(), 1000), true) == 0, "horizontal upper port admitted fluid");
      require(top.fill(ForgeDirection.UP, new FluidStack(lubricant(), 1000), false) == 1000 && base.getFluidAmount() == 0, "simulation mutated tank");
      require(top.fill(ForgeDirection.UP, new FluidStack(lubricant(), 1000), true) == 1000, "top port fill");
      OwnedPlacementProbe.verify(world, p, base.packedStack(), 2);
      prepareCrusher(boosted);
      prepareCrusher(reference);
      int start = boosted.process;
      int energy = boosted.energyStorage.getEnergyStored();
      int perTick = Config.getInt("crusher_consumption");
      require(start > 10 * perTick, "fixture recipe too short for measured window");

      for (int i = 0; i < 8; i++) {
         boosted.updateEntity();
         base.updateEntity();
         reference.updateEntity();
      }

      require(start - boosted.process == 10 * perTick && start - reference.process == 8 * perTick, "native Crusher acceleration ratio");
      require(
         energy - boosted.energyStorage.getEnergyStored() == 10 * perTick && energy - reference.energyStorage.getEnergyStored() == 8 * perTick,
         "native RF conservation"
      );
      require(base.getFluidAmount() == 994 && base.getPhase() == 0, "modern immediate phase/cost");

      for (int i = 0; i < 3; i++) {
         base.updateEntity();
      }

      require(base.getFluidAmount() == 991 && base.getPhase() == 3, "persisted partial active phase");
      stop(boosted);
      stop(reference);
      verifyContainers(world, p, base, top);
      verifyCanExternalTransactions(world, p);
      ItemOilCan can = PetroleumLubricationContent.ITEM_OIL_CAN;
      ItemStack canStack = new ItemStack(can);
      require(can.fill(canStack, new FluidStack(lubricant(), 1800), true) == 1800, "oil can capacity constructor");
      p.inventory.setInventorySlotContents(0, canStack);
      p.setPosition(108032.5, 80.5, 108033.5);
      require(can.onItemUse(canStack, p, world, 108032, 80, 108034, 1, 0.0F, 0.0F, 0.0F), "manual lubrication rejected formed Crusher");
      require(can.getFluid(canStack).amount == 1500 && LubricationWorldData.get(world).remaining(boosted) == 600, "manual cost/duration");
      require(
         !can.onItemUse(canStack, p, world, 108032, 80, 108034, 1, 0.0F, 0.0F, 0.0F) && can.getFluid(canStack).amount == 1500,
         "repeat manual use consumed fluid"
      );
      EntityIronGolem golem = new EntityIronGolem(world);
      golem.setHealth(golem.getMaxHealth() - 10.0F);
      require(can.itemInteractionForEntity(canStack, p, golem) && golem.getHealth() == golem.getMaxHealth() - 8.0F, "golem +2 healing");
      require(golem.getActivePotionEffect(Potion.moveSpeed).getAmplifier() == 1 && golem.getActivePotionEffect(Potion.damageBoost).getDuration() == 1200, "golem effects");
      require(can.hitEntity(canStack, golem, null) && can.getFluid(canStack).amount == 900, "null attacker conservation");
      new LubricantChemthrowerEffect(true).applyToEntity(golem, null, null, lubricant());
      require(golem.getActivePotionEffect(IEPotions.slippery) != null, "combined chemthrower slippery");
      p.inventory.setInventorySlotContents(0, null);
      base.markDirty();
      boosted.markDirty();
      reference.markDirty();
      ImmersivePetroleum.logger
         .info(
            "LUBRICATION_NATIVE_PROCESS_PASS normalTicks=8 boostedTicks=10 rfPerTick={} lubricant=991 phase=3 manualCost=300 golemHeal=2",
            new Object[]{perTick}
         );
   }

   private static void verifyPackedFluidState() {
      NBTTagCompound properties = new NBTTagCompound();
      properties.setInteger("batch", 7);
      FluidStack stack = new FluidStack(lubricant(), 7133);
      stack.tag = properties;
      NBTTagCompound state = new NBTTagCompound();
      state.setInteger("schema", 1);
      state.setInteger("phase", 3);
      state.setString("quarantine", "");
      state.setBoolean("uncertain", false);
      state.setTag("fluid", stack.writeToNBT(new NBTTagCompound()));
      TileEntityAutoLubricator tile = new TileEntityAutoLubricator();
      tile.readState(state);
      require(
         !tile.isQuarantined() && tile.getFluidAmount() == 7133 && tile.getPhase() == 3 && tile.getFluidCopy().tag.getInteger("batch") == 7,
         "packed tagged lubricant state"
      );
      FluidStack detached = tile.getFluidCopy();
      detached.amount = 1;
      detached.tag.setInteger("batch", 8);
      TileEntityAutoLubricator copy = new TileEntityAutoLubricator();
      copy.readState(tile.writeState());
      require(copy.getFluidAmount() == 7133 && copy.getFluidCopy().tag.getInteger("batch") == 7, "fluid getter leaked mutable state");
      NBTTagCompound overfilled = (NBTTagCompound)state.copy();
      overfilled.setTag("fluid", new FluidStack(lubricant(), 8001).writeToNBT(new NBTTagCompound()));
      tile.readState(overfilled);
      require(tile.isQuarantined() && overfilled.equals(tile.writeState()) && tile.getFluidAmount() == 0, "malformed fluid was normalized");
      ImmersivePetroleum.logger.info("LUBRICATION_FLUID_NBT_PASS tagged=true detached=true capacityRejected=true opaqueRetained=true");
   }

   private static void verifyContainers(WorldServer world, FakePlayer p, TileEntityAutoLubricator base, TileEntityAutoLubricator top) {
      LubricationProbe.ReentrantContainer container = new LubricationProbe.ReentrantContainer();
      container.target = top;
      container.player = p;
      ItemStack held = new ItemStack(container);
      p.inventory.setInventorySlotContents(0, held);
      p.setPosition(108032.5, 80.5, 108032.5);
      require(base.interact(p) && container.stolen == 0 && base.getFluidAmount() == 0, "reentrant item callback duplicated lubricant");
      require(container.getFluid(p.getCurrentEquippedItem()).amount == 991, "container output conservation");
      require(base.interact(p) && base.getFluidAmount() == 991, "container input conservation");
      container.replaceHeld = true;
      p.inventory.setInventorySlotContents(0, new ItemStack(container));
      require(
         !base.interact(p) && base.getFluidAmount() == 991 && p.getCurrentEquippedItem().getItem() == Items.stick,
         "held replacement was overwritten/debited"
      );
      p.inventory.setInventorySlotContents(0, null);
   }

   private static void verifyRecipes(WorldServer world) {
      InventoryCrafting grid = new InventoryCrafting(new Container() {
         public boolean canInteractWith(EntityPlayer player) {
            return true;
         }
      }, 3, 3);
      grid.setInventorySlotContents(1, new ItemStack(Blocks.glass));
      grid.setInventorySlotContents(3, new ItemStack(Blocks.glass));
      grid.setInventorySlotContents(5, new ItemStack(Blocks.glass));
      List<ItemStack> wood = OreDictionary.getOres("plankTreatedWood");
      require(!wood.isEmpty(), "treated wood ore missing");
      grid.setInventorySlotContents(6, wood.get(0).copy());
      grid.setInventorySlotContents(8, wood.get(0).copy());
      grid.setInventorySlotContents(7, new ItemStack(IEContent.blockMetalDevice2, 1, 5));
      ItemStack result = CraftingManager.getInstance().findMatchingRecipe(grid, world);
      require(
         result != null && result.getItem() == Item.getItemFromBlock(PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR), "auto-lubricator survival recipe"
      );

      for (int i = 0; i < 9; i++) {
         grid.setInventorySlotContents(i, null);
      }

      List<ItemStack> plate = OreDictionary.getOres("plateIron");
      require(!plate.isEmpty(), "iron plate ore missing");
      grid.setInventorySlotContents(1, new ItemStack(Items.dye, 1, 1));
      grid.setInventorySlotContents(3, plate.get(0).copy());
      grid.setInventorySlotContents(4, new ItemStack(Items.bucket));
      grid.setInventorySlotContents(5, plate.get(0).copy());
      result = CraftingManager.getInstance().findMatchingRecipe(grid, world);
      require(result != null && result.getItem() == PetroleumLubricationContent.ITEM_OIL_CAN, "oil-can survival recipe");
   }

   private static void verifyCanExternalTransactions(WorldServer world, FakePlayer p) {
      int x = 108039;
      world.setBlock(x, 80, 108032, IEContent.blockMetalDevice2, 7, 2);
      LubricationProbe.ExternalTank target = new LubricationProbe.ExternalTank();
      world.setTileEntity(x, 80, 108032, target);
      ItemOilCan can = PetroleumLubricationContent.ITEM_OIL_CAN;

      try {
         p.setPosition(x + 0.5, 80.5, 108032.5);
         target.player = p;
         ItemStack stack = new ItemStack(can);
         can.fill(stack, new FluidStack(lubricant(), 1800), true);
         p.inventory.setInventorySlotContents(0, stack);
         target.held = stack;
         require(
            can.onItemUse(stack, p, world, x, 80, 108032, 1, 0.0F, 0.0F, 0.0F)
               && target.stolen == 0
               && target.amount == 1000
               && can.getFluid(stack).amount == 800,
            "oil-can reserve before reentrant external fill"
         );
         stack = new ItemStack(can);
         p.inventory.setInventorySlotContents(0, stack);
         target.held = stack;
         require(
            can.onItemUse(stack, p, world, x, 80, 108032, 1, 0.0F, 0.0F, 0.0F)
               && target.stolen == 0
               && target.amount == 0
               && can.getFluid(stack).amount == 1000,
            "oil-can reentrant pull/capacity reservation"
         );
         target.replaceDuringSimulation = true;
         stack = new ItemStack(can);
         can.fill(stack, new FluidStack(lubricant(), 1800), true);
         p.inventory.setInventorySlotContents(0, stack);
         target.held = stack;
         require(
            !can.onItemUse(stack, p, world, x, 80, 108032, 1, 0.0F, 0.0F, 0.0F)
               && target.amount == 0
               && can.getFluid(stack).amount == 1800
               && p.getCurrentEquippedItem().getItem() == Items.stick,
            "oil-can simulation replaced held item"
         );
         target.replaceDuringSimulation = false;
         target.throwAfterFill = true;
         stack = new ItemStack(can);
         can.fill(stack, new FluidStack(lubricant(), 1800), true);
         p.inventory.setInventorySlotContents(0, stack);
         target.held = stack;
         require(
            !can.onItemUse(stack, p, world, x, 80, 108032, 1, 0.0F, 0.0F, 0.0F)
               && target.amount == 1000
               && can.getFluid(stack) == null
               && stack.getTagCompound().getCompoundTag("oilCanPending").getInteger("Amount") == 1000
               && stack.getTagCompound().getCompoundTag("Fluid").getInteger("Amount") == 800,
            "oil-can uncertain transfer refunded or lost reservation"
         );
         ItemStack reloaded = ItemStack.loadItemStackFromNBT(stack.writeToNBT(new NBTTagCompound()));
         require(can.getFluid(reloaded) == null && can.drain(reloaded, 1000, true) == null, "quarantined can became usable after NBT roundtrip");
      } finally {
         world.removeTileEntity(x, 80, 108032);
         world.setBlockToAir(x, 80, 108032);
         p.inventory.setInventorySlotContents(0, null);
      }
   }

   private static void verifyBreak(WorldServer world) {
      FakePlayer p = player(world, 108032, 80, 108032);
      TileEntityAutoLubricator base = tile(world, 108032, 80, 108032);
      require(base.getFluidAmount() == 991 && base.getPhase() == 3, "saved fluid/phase changed across restart");
      TileEntityCrusher crusher = (TileEntityCrusher)world.getTileEntity(108032, 80, 108034);
      int remaining = LubricationWorldData.get(world).remaining(crusher);
      require(remaining >= 0 && remaining <= 600, "oil-can binding/duration did not survive native TE save");
      require(world.setBlockToAir(108032, 80, 108034), "native lubricated master break failed");

      for (int yy = 0; yy < 3; yy++) {
         for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
               world.setBlockToAir(108032 + dx, 80 + yy, 108034 + dz);
            }
         }
      }

      TileEntityCrusher replacement = crusher(world, p, 108032, 80, 108034, ForgeDirection.NORTH, false);
      require(replacement != crusher && LubricationWorldData.get(world).remaining(replacement) == -1, "new machine inherited previous timer");
      LubricationWorldData.get(world).tick(world);
      require(LubricationWorldData.get(world).remaining(replacement) == -1, "old timed application rebound after tick");
      stop(replacement);
      LubricationProbe.CancelPacked cancel = new LubricationProbe.CancelPacked();
      MinecraftForge.EVENT_BUS.register(cancel);

      try {
         require(
            !PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR.removedByPlayer(world, p, 108032, 81, 108032, false), "canceled packed drop allowed removal"
         );
         require(base.getFluidAmount() == 991 && !base.isPublished() && tile(world, 108032, 81, 108032).master() == base, "canceled drop lost pair/resource");
      } finally {
         MinecraftForge.EVENT_BUS.unregister(cancel);
      }

      require(PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR.removedByPlayer(world, p, 108032, 81, 108032, false), "normal upper break rejected");
      require(
         world.isAirBlock(108032, 80, 108032) && world.isAirBlock(108032, 81, 108032) && packed(world, 108032).size() == 1,
         "pair did not produce exactly one packed block"
      );
      ItemStack stack = packed(world, 108032).get(0).getEntityItem();
      TileEntityAutoLubricator state = new TileEntityAutoLubricator();
      state.readState(stack.getTagCompound().getCompoundTag("lubricatorState"));
      require(state.getFluidAmount() == 991 && state.getPhase() == 3, "packed state lost fluid/phase");
      ImmersivePetroleum.logger
         .info(
            "LUBRICATION_BREAK_PASS canceled=true packed=1 fluid=991 phase=3 remaining={} identityRestart=true replacementTimerRejected=true",
            new Object[]{remaining}
         );
   }

   private static void verifyReform(WorldServer world) {
      require(LubricationWorldData.get(world).remaining(world.getTileEntity(108032, 80, 108034)) == -1, "replacement machine inherited timer after restart");
      FakePlayer p = player(world, 108032, 80, 108032);
      List<EntityItem> items = packed(world, 108032);
      require(items.size() == 1, "packed entity did not survive restart");
      ItemStack stack = items.get(0).getEntityItem().copy();
      items.get(0).setDead();
      TileEntityAutoLubricator base = place(world, p, 108032, 80, 108032, stack, ForgeDirection.SOUTH);
      require(base.getFluidAmount() == 991 && base.getPhase() == 3, "reinstalled packed fluid/phase");
      TileEntityAutoLubricator top = tile(world, 108032, 81, 108032);
      NBTTagCompound cleanTop = new NBTTagCompound();
      top.writeToNBT(cleanTop);
      NBTTagCompound cleanBase = base.writeState();
      NBTTagCompound badTop = (NBTTagCompound)cleanTop.copy();
      NBTTagCompound futureUpper = new NBTTagCompound();
      futureUpper.setInteger("schema", 999);
      futureUpper.setString("opaque", "upper-raw");
      badTop.setTag("lubricatorState", futureUpper);
      top.readFromNBT(badTop);
      require(top.drain(ForgeDirection.UP, 100, true) == null, "corrupt upper port remained open");
      ItemStack recovery = base.packedStack();
      require(recovery.getTagCompound().getCompoundTag("upperRecovery").getCompoundTag("invalidTileOriginal").equals(badTop), "upper raw envelope was discarded");
      top.readFromNBT(cleanTop);
      base.readState(cleanBase);
      LubricationProbe.CancelPacked cancel = new LubricationProbe.CancelPacked();
      MinecraftForge.EVENT_BUS.register(cancel);

      try {
         world.setBlockToAir(108032, 80, 108032);
         LubricationWorldData.get(world).tick(world);
         require(LubricationWorldData.get(world).pendingDrops() == 1 && packed(world, 108032).isEmpty(), "external removal lost canceled packed item");
      } finally {
         MinecraftForge.EVENT_BUS.unregister(cancel);
      }

      LubricationWorldData.get(world).tick(world);
      require(LubricationWorldData.get(world).pendingDrops() == 0 && packed(world, 108032).size() == 1, "external escrow did not publish exactly once");
      LubricationWorldData.get(world).tick(world);
      require(packed(world, 108032).size() == 1, "external escrow duplicated item");
      items = packed(world, 108032);
      stack = items.get(0).getEntityItem().copy();
      items.get(0).setDead();
      base = place(world, p, 108032, 80, 108032, stack, ForgeDirection.SOUTH);
      NBTTagCompound future = base.writeState();
      future.setInteger("schema", 999);
      future.setString("opaque", "retain-future-lube-state");
      base.readState(future);
      require(base.isQuarantined() && tile(world, 108032, 81, 108032).drain(ForgeDirection.UP, 100, true) == null, "future state remained operational");
      require(base.writeState().equals(future), "future state was rewritten");
      base.markDirty();
      ImmersivePetroleum.logger.info("LUBRICATION_REFORM_PASS escrowCanceled=true escrowExactlyOnce=true fluid=991 futureRawPreserved=true");
   }

   private static void orientations(WorldServer world) {
      require(
         tile(world, 108032, 80, 108032).isQuarantined()
            && tile(world, 108032, 80, 108032).writeState().getString("opaque").equals("retain-future-lube-state"),
         "future raw envelope lost across restart"
      );
      int cases = 0;

      for (ForgeDirection direction : new ForgeDirection[]{ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.WEST}) {
         for (boolean mirror : new boolean[]{false, true}) {
            int x = 108072 + cases * 16;
            FakePlayer p = player(world, x, 80, 108032);
            TileEntityCrusher crusher = crusher(world, p, x, 80, 108036, direction, mirror);
            LubricationMachines.Target target = LubricationMachines.resolve(world, x, 80, 108036);
            require(target != null && target.master == crusher, "orientation master resolution");
            LubricationMachines.Placement pos = LubricationMachines.getPlacement(target);
            TileEntityAutoLubricator base = place(world, p, pos.x, pos.y, pos.z, new ItemStack(PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR), pos.facing);
            require(LubricationMachines.adjacent(world, pos.x, pos.y, pos.z, pos.facing).master == crusher, "orientation placement mismatch");
            TileEntityAutoLubricator top = tile(world, pos.x, pos.y + 1, pos.z);
            require(top.fill(ForgeDirection.UP, new FluidStack(IEContent.fluidPlantoil, 24), true) == 24, "plant-oil port acceptance");
            prepareCrusher(crusher);
            int previous = crusher.process;
            base.updateEntity();
            require(base.getFluidAmount() == 12 && crusher.process < previous, "plant-oil cost/native boost");
            stop(crusher);
            cases++;
         }
      }

      verifyWheelNative(world);
      ImmersivePetroleum.logger.info("LUBRICATION_ORIENTATION_MATRIX_PASS cases={} nativeCrusherFormation=true nativeWheelFixture=true", new Object[]{cases});
   }

   private static void verifyWheelNative(WorldServer world) {
      int x = 108208;
      int z = 108044;
      world.setBlock(x, 80, z, IEContent.blockMetalMultiblocks, 7, 2);
      TileEntityExcavator excavator = (TileEntityExcavator)world.getTileEntity(x, 80, z);
      excavator.formed = true;
      excavator.pos = 4;
      excavator.offset = new int[3];
      excavator.facing = 2;
      world.setBlock(x, 80, z + 4, IEContent.blockMetalMultiblocks, 6, 2);
      TileEntityBucketWheel wheel = (TileEntityBucketWheel)world.getTileEntity(x, 80, z + 4);
      wheel.formed = true;
      wheel.pos = 24;
      wheel.offset = new int[3];
      wheel.active = true;
      wheel.rotation = 30.0F;
      wheel.facing = 4;
      LubricationMachines.Target target = LubricationMachines.resolve(world, x, 80, z);
      require(LubricationMachines.boost(target), "native wheel boost rejected");
      require(Math.abs(wheel.rotation - (30.0 + Config.getDouble("excavator_speed"))) < 1.0E-4, "native wheel rotational step mismatch");
      wheel.active = false;
      excavator.computerControlled = true;
      excavator.computerOn = false;
      excavator.markDirty();
      wheel.markDirty();
   }

   private static TileEntityCrusher crusher(WorldServer world, FakePlayer p, int mx, int my, int mz, ForgeDirection f, boolean mirror) {
      ItemStack[][][] layout = MultiblockCrusher.instance.getStructureManual();
      ForgeDirection lateral = LubricationMachines.left(f);
      if (mirror) {
         lateral = lateral.getOpposite();
      }

      for (int yy = 0; yy < 3; yy++) {
         for (int lat = 0; lat < 5; lat++) {
            for (int depth = 0; depth < 3; depth++) {
               ItemStack material = layout[yy][lat][depth];
               int x = mx + lateral.offsetX * (lat - 2) - f.offsetX * (depth - 1);
               int z = mz + lateral.offsetZ * (lat - 2) - f.offsetZ * (depth - 1);
               require(
                  world.isAirBlock(x, my + yy, z),
                  "native Crusher fixture collision at " + x + "," + (my + yy) + "," + z + " block=" + world.getBlock(x, my + yy, z)
               );
               if (material != null) {
                  require(
                     world.setBlock(x, my + yy, z, Block.getBlockFromItem(material.getItem()), material.getItemDamage(), 2), "native fixture placement"
                  );
               }
            }
         }
      }

      require(MultiblockCrusher.instance.createStructure(world, mx + f.offsetX, my + 1, mz + f.offsetZ, f.ordinal(), p), "native Crusher formation rejected");
      TileEntity raw = world.getTileEntity(mx, my, mz);
      require(raw instanceof TileEntityCrusher, "native Crusher master coordinate");
      TileEntityCrusher crusher = (TileEntityCrusher)raw;
      require(crusher.pos == 17 && crusher.formed && crusher.facing == f.ordinal() && crusher.mirrored == mirror, "native Crusher orientation");
      return crusher;
   }

   private static void prepareCrusher(TileEntityCrusher crusher) {
      crusher.computerControlled = true;
      crusher.computerOn = true;
      crusher.inputs.clear();
      crusher.inputs.add(new ItemStack(Blocks.cobblestone, 64));
      crusher.energyStorage.setEnergyStored(crusher.energyStorage.getMaxEnergyStored());
      crusher.process = crusher.getRecipeTime((ItemStack)crusher.inputs.get(0));
      require(crusher.process > 0, "native cobblestone recipe missing");
      crusher.active = true;
      crusher.hasPower = true;
      crusher.markDirty();
   }

   private static void stop(TileEntityCrusher crusher) {
      crusher.computerControlled = true;
      crusher.computerOn = false;
      crusher.updateEntity();
      crusher.active = false;
      crusher.markDirty();
   }

   private static TileEntityAutoLubricator place(WorldServer world, FakePlayer p, int x, int y, int z, ItemStack stack, ForgeDirection facing) {
      p.setPosition(x + 0.5, y + 0.5, z + 0.5);
      p.rotationYaw = facing == ForgeDirection.SOUTH ? 0.0F : (facing == ForgeDirection.WEST ? 90.0F : (facing == ForgeDirection.NORTH ? 180.0F : 270.0F));
      p.inventory.setInventorySlotContents(0, stack);
      require(
         ForgeHooks.onPlaceItemIntoWorld(stack, p, world, x, y, z, 1, 0.5F, 0.5F, 0.5F) && stack.stackSize == 0,
         "native survival pair placement/consumption"
      );
      if (p.getCurrentEquippedItem() == stack) {
         p.inventory.setInventorySlotContents(p.inventory.currentItem, null);
      }

      return tile(world, x, y, z);
   }

   private static TileEntityAutoLubricator tile(WorldServer world, int x, int y, int z) {
      TileEntity tile = world.getTileEntity(x, y, z);
      require(tile instanceof TileEntityAutoLubricator, "lubricator tile missing");
      return (TileEntityAutoLubricator)tile;
   }

   private static List<EntityItem> packed(WorldServer world, int x) {
      List<EntityItem> all = world.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(x - 2, 77.0, 108030.0, x + 3, 84.0, 108035.0));
      ArrayList<EntityItem> result = new ArrayList<>();

      for (EntityItem item : all) {
         if (!item.isDead
            && item.getEntityItem() != null
            && item.getEntityItem().getItem() == Item.getItemFromBlock(PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR)) {
            result.add(item);
         }
      }

      return result;
   }

   private static void require(boolean condition, String message) {
      if (!condition) {
         throw new IllegalStateException("Lubrication probe: " + message);
      }
   }

   public static final class CancelPacked {
      @SubscribeEvent
      public void cancel(EntityJoinWorldEvent event) {
         if (event.entity instanceof EntityItem) {
            ItemStack stack = ((EntityItem)event.entity).getEntityItem();
            if (stack != null && stack.getItem() == Item.getItemFromBlock(PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR)) {
               event.setCanceled(true);
            }
         }
      }
   }

   public static final class ExternalTank extends TileEntity implements IFluidHandler {
      int amount;
      int stolen;
      EntityPlayer player;
      ItemStack held;
      boolean replaceDuringSimulation;
      boolean throwAfterFill;

      public int fill(ForgeDirection from, FluidStack resource, boolean commit) {
         if (this.replaceDuringSimulation && !commit) {
            this.player.inventory.setInventorySlotContents(this.player.inventory.currentItem, new ItemStack(Items.stick));
         }

         int accepted = Math.min(1000 - this.amount, resource.amount);
         if (commit) {
            FluidStack moved = PetroleumLubricationContent.ITEM_OIL_CAN.drain(this.held, 1000, true);
            this.stolen = this.stolen + (moved == null ? 0 : moved.amount);
            this.amount += accepted;
            if (this.throwAfterFill) {
               throw new IllegalStateException("injected post-accept failure");
            }
         }

         return accepted;
      }

      public FluidStack drain(ForgeDirection from, int maximum, boolean commit) {
         if (this.amount == 0) {
            return null;
         } else {
            int moved = Math.min(this.amount, maximum);
            if (commit) {
               this.stolen = this.stolen + PetroleumLubricationContent.ITEM_OIL_CAN.fill(this.held, new FluidStack(LubricationProbe.lubricant(), 8000), true);
               this.amount -= moved;
            }

            return new FluidStack(LubricationProbe.lubricant(), moved);
         }
      }

      public FluidStack drain(ForgeDirection from, FluidStack fluid, boolean commit) {
         return this.drain(from, fluid.amount, commit);
      }

      public boolean canFill(ForgeDirection from, Fluid fluid) {
         return fluid == LubricationProbe.lubricant();
      }

      public boolean canDrain(ForgeDirection from, Fluid fluid) {
         return fluid == LubricationProbe.lubricant();
      }

      public FluidTankInfo[] getTankInfo(ForgeDirection from) {
         return new FluidTankInfo[]{new FluidTankInfo(this.amount == 0 ? null : new FluidStack(LubricationProbe.lubricant(), this.amount), 1000)};
      }
   }

   public static final class ReentrantContainer extends ItemFluidContainer {
      TileEntityAutoLubricator target;
      EntityPlayer player;
      int stolen;
      boolean replaceHeld;

      public ReentrantContainer() {
         super(0, 1000);
         this.setMaxStackSize(1);
      }

      public int fill(ItemStack stack, FluidStack fluid, boolean commit) {
         if (commit) {
            FluidStack moved = this.target.drain(ForgeDirection.UP, 1000, true);
            this.stolen = this.stolen + (moved == null ? 0 : moved.amount);
            if (this.replaceHeld) {
               this.player.inventory.setInventorySlotContents(this.player.inventory.currentItem, new ItemStack(Items.stick));
            }
         }

         return super.fill(stack, fluid, commit);
      }
   }
}
