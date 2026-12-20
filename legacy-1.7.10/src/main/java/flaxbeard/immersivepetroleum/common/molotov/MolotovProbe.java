package flaxbeard.immersivepetroleum.common.molotov;

import blusunrize.immersiveengineering.api.crafting.BottlingMachineRecipe;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluids;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCraftResult;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.inventory.SlotCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IChatComponent;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.world.BlockEvent.MultiPlaceEvent;
import net.minecraftforge.event.world.BlockEvent.PlaceEvent;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;
import net.minecraftforge.oredict.OreDictionary;

public final class MolotovProbe {
   public static final String PROPERTY = "immersivepetroleum.molotovProbe";
   private static final int X = 116032;
   private static final int Y = 80;
   private static final int Z = 116032;
   private static final GameProfile PROFILE = new GameProfile(UUID.fromString("78c8f223-f3d5-49c2-8dc6-13690a601070"), "[MolotovProbe]");

   private MolotovProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.molotovProbe", "").trim();
      if (!mode.isEmpty()) {
         WorldServer world = server.worldServerForDimension(0);

         for (int cx = 7250; cx <= 7264; cx++) {
            for (int cz = 7250; cz <= 7254; cz++) {
               world.getChunkFromChunkCoords(cx, cz);
            }
         }

         MolotovProbe.ProbePlayer player = new MolotovProbe.ProbePlayer(world);
         world.playerEntities.add(player);

         try {
            if ("write".equals(mode)) {
               write(world, player);
            } else {
               if (!"verify-reload".equals(mode)) {
                  throw new IllegalArgumentException("Molotov probe mode");
               }

               verifyReload(world, player);
            }

            world.perWorldStorage.saveAllData();
            ImmersivePetroleum.logger.info("MOLOTOV_PROBE_PASS mode={} fixture={},{},{}", new Object[]{mode, 116032, 80, 116032});
         } finally {
            world.playerEntities.remove(player);
         }

         server.initiateShutdown();
      }
   }

   private static void write(WorldServer world, MolotovProbe.ProbePlayer p) {
      world.getGameRules().setOrCreateGameRule("doFireTick", "false");
      platform(world, 116032);
      verifyRecipes(world, p);
      verifyIgnition(world, p);
      verifyLaunchCancellation(world, p);
      verifyFluids(world, p);
      clearInventory(p);
      ItemStack lit = ItemMolotov.freshLit();
      p.inventory.mainInventory[0] = lit;

      for (int i = 0; i < 87; i++) {
         PetroleumMolotovContent.MOLOTOV_LIT.onUpdate(lit, world, p, 0, true);
      }

      require(ItemMolotov.state(lit).remaining() == 213, "relative fuse fixture");
      world.setBlock(116032, 80, 116032, Blocks.chest, 0, 3);
      TileEntityChest chest = (TileEntityChest)world.getTileEntity(116032, 80, 116032);
      chest.setInventorySlotContents(0, lit.copy());
      p.inventory.mainInventory[0] = null;
      ItemStack expired = ItemMolotov.freshLit();
      p.inventory.mainInventory[0] = expired;

      for (int i = 0; i < 299; i++) {
         PetroleumMolotovContent.MOLOTOV_LIT.onUpdate(expired, world, p, 0, true);
      }

      require(p.inventory.mainInventory[0] == expired && ItemMolotov.state(expired).remaining() == 1, "fuse expired early");
      PetroleumMolotovContent.MOLOTOV_LIT.onUpdate(expired, world, p, 0, true);
      require(p.inventory.mainInventory[0].getItem() == Items.glass_bottle, "fuse did not return one glass");
      clearInventory(p);
      p.setPosition(116036.0, 144.0, 116032.0);
      p.rotationYaw = 0.0F;
      p.rotationPitch = -30.0F;
      p.inventory.mainInventory[0] = ItemMolotov.freshLit();
      require(PetroleumMolotovContent.MOLOTOV_LIT.launch(p, p.inventory.mainInventory[0]), "accepted native projectile launch");
      List<?> entities = world.getEntitiesWithinAABB(EntityMolotov.class, AxisAlignedBB.getBoundingBox(116022.0, 110.0, 116022.0, 116042.0, 170.0, 116042.0));
      require(entities.size() == 1, "accepted launch entity count");
      EntityMolotov entity = (EntityMolotov)entities.get(0);
      entity.motionX = entity.motionY = entity.motionZ = 0.0;
      require(entity.getThrower() == p && !entity.getTransactionToken().isEmpty(), "projectile owner/transaction");
      require(MolotovWorldData.get(world).pendingCount() == 2, "uncertain launch and gasoline callbacks must remain in journal");
      ImmersivePetroleum.logger
         .info("MOLOTOV_ITEMS_PASS nativeUseTicks=20 fuseTicks=300 gasoline=250 craftingRemainder=0 canceledSpawnConserved=true uncertaintyRetained=true");
   }

   private static void verifyRecipes(World world, MolotovProbe.ProbePlayer p) {
      require(
         PetroleumMolotovContent.GASOLINE_BOTTLE.getItemStackLimit(new ItemStack(PetroleumMolotovContent.GASOLINE_BOTTLE)) == 16, "gasoline bottle stack limit"
      );
      require(
         !PetroleumMolotovContent.GASOLINE_BOTTLE.hasContainerItem(new ItemStack(PetroleumMolotovContent.GASOLINE_BOTTLE)), "crafting leaked glass container"
      );
      FluidStack fluid = FluidContainerRegistry.getFluidForFilledItem(new ItemStack(PetroleumMolotovContent.GASOLINE_BOTTLE));
      require(fluid != null && fluid.amount == 250 && fluid.getFluid() == gasoline(), "filled bottle registry");
      require(
         FluidContainerRegistry.drainFluidContainer(new ItemStack(PetroleumMolotovContent.GASOLINE_BOTTLE)).getItem() == Items.glass_bottle,
         "fluid emptying glass remainder"
      );
      require(
         BottlingMachineRecipe.findRecipe(new ItemStack(Items.glass_bottle), new FluidStack(gasoline(), 250)) != null, "native IE gasoline bottling recipe"
      );
      craft(world, p, new ItemStack(Blocks.wool, 1, 11));
      List<ItemStack> fabrics = OreDictionary.getOres("fabricHemp");
      require(!fabrics.isEmpty(), "IE hemp fabric ore entry missing");
      craft(world, p, fabrics.get(0).copy());
   }

   private static void craft(World world, MolotovProbe.ProbePlayer p, ItemStack top) {
      clearInventory(p);
      InventoryCrafting grid = new InventoryCrafting(new Container() {
         public boolean canInteractWith(EntityPlayer player) {
            return true;
         }
      }, 3, 3);
      top.stackSize = 1;
      grid.setInventorySlotContents(1, top);
      grid.setInventorySlotContents(4, new ItemStack(PetroleumMolotovContent.GASOLINE_BOTTLE));
      ItemStack result = CraftingManager.getInstance().findMatchingRecipe(grid, world);
      require(result != null && result.getItem() == PetroleumMolotovContent.MOLOTOV && result.stackSize == 1, "vertical Molotov recipe");
      InventoryCraftResult output = new InventoryCraftResult();
      output.setInventorySlotContents(0, result);
      new SlotCrafting(p, grid, output, 0, 0, 0).onPickupFromSlot(p, result);

      for (int i = 0; i < grid.getSizeInventory(); i++) {
         require(grid.getStackInSlot(i) == null, "Molotov crafting grid remainder");
      }

      require(count(p, Items.glass_bottle) == 0, "Molotov crafting duplicated empty bottle");
   }

   private static void verifyIgnition(World world, MolotovProbe.ProbePlayer p) {
      clearInventory(p);
      ItemStack unlit = new ItemStack(PetroleumMolotovContent.MOLOTOV, 3);
      p.inventory.mainInventory[0] = unlit;
      p.inventory.mainInventory[2] = new ItemStack(Items.flint_and_steel);
      p.inventory.mainInventory[5] = new ItemStack(Items.flint_and_steel);
      p.setPosition(116036.0, 80.0, 116036.0);
      PetroleumMolotovContent.MOLOTOV.onItemRightClick(unlit, world, p);

      for (int i = 0; i < 19; i++) {
         tickPlayer(p);
      }

      require(p.inventory.mainInventory[0] == unlit && unlit.stackSize == 3, "ignition completed before twenty use ticks");
      tickPlayer(p);
      require(
         p.inventory.mainInventory[0] != null
            && p.inventory.mainInventory[0].getItem() == PetroleumMolotovContent.MOLOTOV_LIT
            && count(p, PetroleumMolotovContent.MOLOTOV) == 2,
         "native ignition lost stacked remainder"
      );
      require(
         p.inventory.mainInventory[2].getItemDamage() == 1 && p.inventory.mainInventory[5].getItemDamage() == 0, "deterministic hotbar lighter damage"
      );
      clearInventory(p);
      unlit = new ItemStack(PetroleumMolotovContent.MOLOTOV);
      p.inventory.mainInventory[0] = unlit;
      p.inventory.mainInventory[2] = new ItemStack(Items.flint_and_steel);
      PetroleumMolotovContent.MOLOTOV.onItemRightClick(unlit, world, p);

      for (int i = 0; i < 19; i++) {
         tickPlayer(p);
      }

      p.inventory.mainInventory[2] = new ItemStack(Items.diamond);
      tickPlayer(p);
      require(
         p.inventory.mainInventory[0] == unlit && p.inventory.mainInventory[2].getItem() == Items.diamond,
         "changed lighter was consumed or overwritten"
      );
      clearInventory(p);
      p.inventory.mainInventory[0] = new ItemStack(PetroleumMolotovContent.MOLOTOV, 2);
      p.inventory.mainInventory[2] = new ItemStack(Items.flint_and_steel);

      for (int i = 1; i < p.inventory.mainInventory.length; i++) {
         if (i != 2) {
            p.inventory.mainInventory[i] = new ItemStack(Items.diamond, 64);
         }
      }

      unlit = p.inventory.mainInventory[0];
      PetroleumMolotovContent.MOLOTOV.onItemRightClick(unlit, world, p);

      for (int ix = 0; ix < 20; ix++) {
         tickPlayer(p);
      }

      require(
         p.inventory.mainInventory[0] == unlit && unlit.stackSize == 2 && p.inventory.mainInventory[2].getItemDamage() == 0,
         "full inventory consumed ignition inputs"
      );
   }

   private static void verifyLaunchCancellation(World world, MolotovProbe.ProbePlayer p) {
      clearInventory(p);
      p.setPosition(116036.0, 82.0, 116036.0);
      ItemStack lit = ItemMolotov.freshLit();
      p.inventory.mainInventory[0] = lit;
      MolotovProbe.CancelLaunch listener = new MolotovProbe.CancelLaunch(p, lit);
      MinecraftForge.EVENT_BUS.register(listener);

      try {
         require(!PetroleumMolotovContent.MOLOTOV_LIT.launch(p, lit), "canceled projectile accepted");
      } finally {
         MinecraftForge.EVENT_BUS.unregister(listener);
      }

      require(
         listener.calls == 1 && !listener.reentered && count(p, PetroleumMolotovContent.MOLOTOV_LIT) == 1, "canceled/reentrant launch lost or duplicated item"
      );
      require(p.inventory.mainInventory[0].getItem() == Items.diamond, "canceled launch overwrote callback held replacement");
      require(MolotovWorldData.get(world).pendingCount() == 0, "explicit cancellation left unresolved journal");
      clearInventory(p);
      lit = ItemMolotov.freshLit();
      p.inventory.mainInventory[0] = lit;
      MolotovProbe.ThrowLaunch throwing = new MolotovProbe.ThrowLaunch();
      MinecraftForge.EVENT_BUS.register(throwing);

      try {
         require(!PetroleumMolotovContent.MOLOTOV_LIT.launch(p, lit), "throwing spawn callback accepted");
      } finally {
         MinecraftForge.EVENT_BUS.unregister(throwing);
      }

      require(
         throwing.calls == 1 && count(p, PetroleumMolotovContent.MOLOTOV_LIT) == 0 && MolotovWorldData.get(world).pendingCount() == 1,
         "uncertain spawn retried or automatically refunded"
      );
   }

   private static void verifyFluids(WorldServer world, MolotovProbe.ProbePlayer p) {
      clearInventory(p);
      world.setBlock(116042, 80, 116032, Blocks.furnace, 0, 2);
      MolotovProbe.ProbeFluidHandler handler = new MolotovProbe.ProbeFluidHandler(p);
      world.setTileEntity(116042, 80, 116032, handler);

      try {
         ItemStack bottles = new ItemStack(PetroleumMolotovContent.GASOLINE_BOTTLE, 3);
         p.inventory.mainInventory[0] = bottles;
         require(PetroleumMolotovContent.GASOLINE_BOTTLE.transfer(p, bottles, handler), "gasoline direct fill");
         require(
            handler.amount == 250 && !handler.reentered && count(p, PetroleumMolotovContent.GASOLINE_BOTTLE) == 2 && count(p, Items.glass_bottle) == 1,
            "gasoline conservation/reentrancy"
         );
         handler.mode = 1;
         bottles = p.inventory.mainInventory[0];
         require(!PetroleumMolotovContent.GASOLINE_BOTTLE.transfer(p, bottles, handler), "simulation held replacement accepted");
         require(
            handler.amount == 250 && p.inventory.mainInventory[0].getItem() == Items.diamond, "simulation held replacement was overwritten"
         );
         clearInventory(p);
         bottles = new ItemStack(PetroleumMolotovContent.GASOLINE_BOTTLE, 2);
         p.inventory.mainInventory[0] = bottles;
         handler.mode = 2;
         require(!PetroleumMolotovContent.GASOLINE_BOTTLE.transfer(p, bottles, handler), "throwing external fill accepted");
         require(
            handler.amount == 500
               && count(p, PetroleumMolotovContent.GASOLINE_BOTTLE) == 1
               && count(p, Items.glass_bottle) == 0
               && MolotovWorldData.get(world).pendingCount() == 2,
            "uncertain fill was automatically refunded or lost evidence"
         );
      } finally {
         world.removeTileEntity(116042, 80, 116032);
         world.setBlockToAir(116042, 80, 116032);
      }
   }

   private static void verifyReload(WorldServer world, MolotovProbe.ProbePlayer p) {
      TileEntityChest chest = (TileEntityChest)world.getTileEntity(116032, 80, 116032);
      require(chest != null && chest.getStackInSlot(0) != null, "fuse checkpoint missing");
      require(ItemMolotov.state(chest.getStackInSlot(0)).remaining() == 213, "chest/restart changed relative fuse");
      require(MolotovWorldData.get(world).pendingCount() == 2, "uncertain external callbacks did not survive restart");
      MolotovWorldData.get(world).tick(world);
      require(
         MolotovWorldData.get(world).pendingCount() == 2
            && count(p, PetroleumMolotovContent.GASOLINE_BOTTLE) == 0
            && count(p, PetroleumMolotovContent.MOLOTOV_LIT) == 0,
         "uncertain publication retried on reload"
      );
      List<EntityMolotov> projectiles = new ArrayList<>();

      for (Object e : world.loadedEntityList) {
         if (e instanceof EntityMolotov) {
            projectiles.add((EntityMolotov)e);
         }
      }

      require(projectiles.size() == 1, "saved projectile count");
      EntityMolotov saved = projectiles.get(0);
      require(saved.getThrower() == p && !saved.isQuarantined() && !saved.getTransactionToken().isEmpty(), "projectile UUID ownership not restored");
      verifyOpaqueProjectileState(world, saved);
      platform(world, 116080);
      p.setPosition(116080.0, 80.0, 116042.0);
      EntityPig pig = new EntityPig(world);
      pig.setPosition(116081.0, 80.1, 116032.5);
      require(world.spawnEntityInWorld(pig), "damage fixture spawn");
      float health = pig.getHealth();
      MolotovProbe.DamageObserver observer = new MolotovProbe.DamageObserver(p, pig);
      MinecraftForge.EVENT_BUS.register(observer);

      try {
         saved.impactAt(116080, 80, 116032);
         saved.impactAt(116080, 80, 116032);
      } finally {
         MinecraftForge.EVENT_BUS.unregister(observer);
      }

      require(
         saved.isConsumed() && saved.isDead && observer.calls == 1 && observer.attributed && pig.getHealth() == health - 1.0F,
         "single terminal impact/player damage attribution"
      );
      int fires = fireCount(world, 116080);
      require(fires > 0, "native fire placement produced no fire");

      for (int dx = -5; dx <= 5; dx++) {
         for (int dy = -3; dy <= 3; dy++) {
            for (int dz = -5; dz <= 5; dz++) {
               if (world.getBlock(116080 + dx, 80 + dy, 116032 + dz) == Blocks.fire) {
                  require(dx * dx + dy * dy + dz * dz <= 9, "fire focus outside radius squared nine");
               }
            }
         }
      }

      pig.setDead();
      verifyWaterAndMobRules(world, p);
      verifyProtection(world, p);
      verifyUnloaded(world, p);
      ImmersivePetroleum.logger
         .info(
            "MOLOTOV_WORLD_PASS savedProjectile=1 playerDamage=1 radiusSquared=9 waterExtinguishes=true mobGriefing=true protection=true multiPlaceRollback=true chunkLoads=0"
         );
   }

   private static void verifyOpaqueProjectileState(WorldServer world, EntityMolotov saved) {
      NBTTagCompound baseline = new NBTTagCompound();
      saved.writeEntityToNBT(baseline);

      for (int mode = 0; mode < 2; mode++) {
         NBTTagCompound mutated = (NBTTagCompound)baseline.copy();
         NBTTagCompound raw = mutated.getCompoundTag("molotov");
         if (mode == 0) {
            raw.setString("futureField", "retain");
         } else {
            raw.setByte("consumed", (byte)2);
         }

         NBTTagCompound expected = (NBTTagCompound)raw.copy();
         EntityMolotov opaque = new EntityMolotov(world);
         opaque.readEntityFromNBT(mutated);
         require(opaque.isQuarantined(), "future/malformed projectile state executed mode=" + mode);
         NBTTagCompound roundtrip = new NBTTagCompound();
         opaque.writeEntityToNBT(roundtrip);
         require(roundtrip.hasKey("molotov") && expected.equals(roundtrip.getTag("molotov")), "opaque projectile state changed mode=" + mode);
      }

      ImmersivePetroleum.logger.info("MOLOTOV_PROJECTILE_ENVELOPE_PASS future=true strictBoolean=true opaqueRoundtrip=true");
   }

   private static void verifyWaterAndMobRules(WorldServer world, MolotovProbe.ProbePlayer p) {
      platform(world, 116112);
      world.setBlock(116112, 80, 116032, Blocks.water, 0, 2);
      EntityMolotov wet = new EntityMolotov(world, p);
      wet.impactAt(116112, 80, 116032);
      require(wet.isConsumed() && fireCount(world, 116112) == 0, "water impact created fire");
      world.setBlockToAir(116112, 80, 116032);
      EntityPig mob = new EntityPig(world);
      mob.setPosition(116112.0, 80.0, 116042.0);
      world.getGameRules().setOrCreateGameRule("mobGriefing", "false");
      new EntityMolotov(world, mob).impactAt(116112, 80, 116032);
      require(fireCount(world, 116112) == 0, "mobGriefing=false created fire");
      world.getGameRules().setOrCreateGameRule("mobGriefing", "true");
      new EntityMolotov(world, mob).impactAt(116112, 80, 116032);
      require(fireCount(world, 116112) > 0, "mobGriefing=true did not use native placement");
   }

   private static void verifyProtection(WorldServer world, MolotovProbe.ProbePlayer p) {
      platform(world, 116144);
      MolotovProbe.CancelFire cancel = new MolotovProbe.CancelFire(world, p, 116144, false);
      MinecraftForge.EVENT_BUS.register(cancel);
      EntityPig protectedPig = new EntityPig(world);
      protectedPig.setPosition(116145.0, 80.1, 116032.5);
      require(world.spawnEntityInWorld(protectedPig), "protected damage fixture spawn");
      float health = protectedPig.getHealth();
      MolotovProbe.CancelDamage damage = new MolotovProbe.CancelDamage(protectedPig);
      MinecraftForge.EVENT_BUS.register(damage);

      try {
         new EntityMolotov(world, p).impactAt(116144, 80, 116032);
      } finally {
         MinecraftForge.EVENT_BUS.unregister(cancel);
         MinecraftForge.EVENT_BUS.unregister(damage);
      }

      require(cancel.calls > 0 && fireCount(world, 116144) == 0 && !cancel.reentered, "protected fire or reentrant placement leaked");
      require(damage.calls == 1 && protectedPig.getHealth() == health, "native attack cancellation ignored");
      protectedPig.setDead();
      int portalX = 116176;
      platform(world, portalX);

      for (int dx = -1; dx <= 2; dx++) {
         for (int dy = -1; dy <= 3; dy++) {
            world.setBlock(portalX + dx, 80 + dy, 116032, dx != -1 && dx != 2 && dy != -1 && dy != 3 ? Blocks.air : Blocks.obsidian, 0, 2);
         }
      }

      MolotovProbe.CancelFire multi = new MolotovProbe.CancelFire(world, p, portalX, true);
      MinecraftForge.EVENT_BUS.register(multi);

      try {
         require(!MolotovFirePlacement.place(world, p, portalX, 80, 116032), "canceled native portal placement accepted");
      } finally {
         MinecraftForge.EVENT_BUS.unregister(multi);
      }

      require(
         multi.multi > 0 && !multi.reentered && world.getBlock(portalX, 80, 116032) == Blocks.diamond_block,
         "MultiPlaceEvent rollback clobbered third-party block"
      );

      for (int dx = 0; dx <= 1; dx++) {
         for (int dy = 0; dy < 3; dy++) {
            require(world.getBlock(portalX + dx, 80 + dy, 116032) != Blocks.portal, "canceled portal mutation survived");
         }
      }

      require(!world.captureBlockSnapshots && !world.restoringBlockSnapshots && world.capturedBlockSnapshots.isEmpty(), "native snapshot scope leaked");
   }

   private static void verifyUnloaded(WorldServer world, MolotovProbe.ProbePlayer p) {
      int remote = 20000000;
      require(!world.getChunkProvider().chunkExists(remote >> 4, remote >> 4), "unloaded fixture was already loaded");
      EntityMolotov entity = new EntityMolotov(world, p);
      entity.setPosition(remote + 0.5, 80.0, remote + 0.5);
      entity.motionX = 0.75;
      entity.motionY = entity.motionZ = 0.0;
      require(!entity.pathLoaded(), "unloaded flight accepted");
      entity.onUpdate();
      require(
         entity.posX == remote + 0.5 && !entity.isDead && !world.getChunkProvider().chunkExists(remote >> 4, remote >> 4),
         "unloaded flight forced chunk or discarded projectile"
      );
   }

   private static void platform(World world, int x) {
      for (int dx = -5; dx <= 5; dx++) {
         for (int dz = -5; dz <= 5; dz++) {
            world.setBlock(x + dx, 79, 116032 + dz, Blocks.stone, 0, 2);

            for (int dy = 0; dy < 5; dy++) {
               world.setBlockToAir(x + dx, 80 + dy, 116032 + dz);
            }
         }
      }
   }

   private static int fireCount(World world, int x) {
      int total = 0;

      for (int dx = -4; dx <= 4; dx++) {
         for (int dz = -4; dz <= 4; dz++) {
            for (int dy = 0; dy <= 3; dy++) {
               if (world.getBlock(x + dx, 80 + dy, 116032 + dz) == Blocks.fire) {
                  total++;
               }
            }
         }
      }

      return total;
   }

   private static Fluid gasoline() {
      return PetroleumFluids.getByRegistryName("gasoline").getCurrentDefault();
   }

   private static void tickPlayer(MolotovProbe.ProbePlayer player) {
      double x = player.posX;
      double y = player.posY;
      double z = player.posZ;
      player.motionX = player.motionY = player.motionZ = 0.0;
      player.fallDistance = 0.0F;
      player.onGround = true;
      player.ticksExisted++;
      player.onUpdate();
      player.setPosition(x, y, z);
      player.motionX = player.motionY = player.motionZ = 0.0;
      player.fallDistance = 0.0F;
      player.onGround = true;
   }

   private static int count(EntityPlayer player, Item item) {
      int amount = 0;

      for (ItemStack stack : player.inventory.mainInventory) {
         if (stack != null && stack.getItem() == item) {
            amount += stack.stackSize;
         }
      }

      return amount;
   }

   private static void clearInventory(EntityPlayer player) {
      player.clearItemInUse();

      for (int i = 0; i < player.inventory.mainInventory.length; i++) {
         player.inventory.mainInventory[i] = null;
      }

      player.inventory.currentItem = 0;
   }

   private static void require(boolean condition, String reason) {
      if (!condition) {
         throw new IllegalStateException("MOLOTOV_PROBE_FAIL " + reason);
      }
   }

   public static final class CancelDamage {
      final EntityPig target;
      int calls;

      CancelDamage(EntityPig target) {
         this.target = target;
      }

      @SubscribeEvent
      public void attack(LivingAttackEvent event) {
         if (event.entityLiving == this.target) {
            this.calls++;
            event.setCanceled(true);
         }
      }
   }

   public static final class CancelFire {
      final World world;
      final EntityPlayer player;
      final int x;
      final boolean replace;
      int calls;
      int multi;
      boolean reentered;

      CancelFire(World world, EntityPlayer player, int x, boolean replace) {
         this.world = world;
         this.player = player;
         this.x = x;
         this.replace = replace;
      }

      @SubscribeEvent
      public void place(PlaceEvent event) {
         if (event.world == this.world && Math.abs(event.x - this.x) <= 4 && Math.abs(event.z - 116032) <= 4) {
            this.calls++;
            if (event instanceof MultiPlaceEvent) {
               this.multi++;
            }

            this.reentered = this.reentered | MolotovFirePlacement.place(this.world, this.player, this.x + 4, 80, 116036);
            if (this.replace) {
               this.world.setBlock(this.x, 80, 116032, Blocks.diamond_block, 0, 2);
            }

            event.setCanceled(true);
         }
      }
   }

   public static final class CancelLaunch {
      final EntityPlayer player;
      final ItemStack original;
      int calls;
      boolean reentered;

      CancelLaunch(EntityPlayer player, ItemStack original) {
         this.player = player;
         this.original = original;
      }

      @SubscribeEvent
      public void join(EntityJoinWorldEvent event) {
         if (event.entity instanceof EntityMolotov) {
            this.calls++;
            this.reentered = PetroleumMolotovContent.MOLOTOV_LIT.launch(this.player, this.original);
            this.player.inventory.mainInventory[0] = new ItemStack(Items.diamond);
            event.setCanceled(true);
         }
      }
   }

   public static final class DamageObserver {
      final EntityPlayer player;
      final EntityPig target;
      int calls;
      boolean attributed;

      DamageObserver(EntityPlayer player, EntityPig target) {
         this.player = player;
         this.target = target;
      }

      @SubscribeEvent
      public void damage(LivingAttackEvent event) {
         if (event.entityLiving == this.target) {
            this.calls++;
            this.attributed = event.source.getEntity() == this.player && event.ammount == 1.0F;
         }
      }
   }

   public static final class ProbeFluidHandler extends TileEntity implements IFluidHandler {
      final EntityPlayer player;
      int amount;
      int mode;
      boolean reentered;

      ProbeFluidHandler(EntityPlayer player) {
         this.player = player;
      }

      public int fill(ForgeDirection from, FluidStack fluid, boolean commit) {
         if (!commit) {
            if (this.mode == 1) {
               this.player.inventory.mainInventory[0] = new ItemStack(Items.diamond);
            }

            return fluid.amount;
         } else {
            if (this.mode == 0) {
               this.reentered = PetroleumMolotovContent.GASOLINE_BOTTLE.transfer(this.player, this.player.inventory.mainInventory[0], this);
            }

            this.amount = this.amount + fluid.amount;
            if (this.mode == 2) {
               throw new IllegalStateException("intentional Molotov external fluid callback fault after accept");
            } else {
               return fluid.amount;
            }
         }
      }

      public FluidStack drain(ForgeDirection side, FluidStack fluid, boolean commit) {
         return null;
      }

      public FluidStack drain(ForgeDirection side, int max, boolean commit) {
         return null;
      }

      public boolean canFill(ForgeDirection side, Fluid fluid) {
         return true;
      }

      public boolean canDrain(ForgeDirection side, Fluid fluid) {
         return false;
      }

      public FluidTankInfo[] getTankInfo(ForgeDirection side) {
         return new FluidTankInfo[]{new FluidTankInfo(this.amount == 0 ? null : new FluidStack(MolotovProbe.gasoline(), this.amount), 8000)};
      }
   }

   public static final class ProbePlayer extends EntityPlayer {
      public ProbePlayer(World world) {
         super(world, MolotovProbe.PROFILE);
         this.capabilities.allowEdit = true;
         this.capabilities.isCreativeMode = false;
         this.setPosition(116036.0, 80.0, 116036.0);
      }

      public void addChatMessage(IChatComponent message) {
      }

      public boolean canCommandSenderUseCommand(int level, String command) {
         return false;
      }

      public ChunkCoordinates getPlayerCoordinates() {
         return new ChunkCoordinates((int)this.posX, (int)this.posY, (int)this.posZ);
      }
   }

   public static final class ThrowLaunch {
      int calls;

      @SubscribeEvent
      public void join(EntityJoinWorldEvent event) {
         if (event.entity instanceof EntityMolotov) {
            this.calls++;
            throw new IllegalStateException("intentional Molotov spawn callback uncertainty");
         }
      }
   }
}
