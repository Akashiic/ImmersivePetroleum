package flaxbeard.immersivepetroleum.common.motorboat;

import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.wooden.TileEntityModWorkbench;
import blusunrize.immersiveengineering.common.gui.ContainerModWorkbench;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import java.util.UUID;
import net.minecraft.block.material.Material;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidContainerItem;
import net.minecraftforge.oredict.OreDictionary;

public final class MotorboatServerProbe {
   public static final String PROPERTY = "immersivepetroleum.motorboatProbe";
   private static final int X = 100079;
   private static final int Y = 80;
   private static final int Z = 100000;
   private static final String DATA = "immersivepetroleum_motorboat_probe";

   private MotorboatServerProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.motorboatProbe", "").trim();
      if (!mode.isEmpty()) {
         WorldServer world = server.worldServerForDimension(0);

         for (int x = 6252; x <= 6256; x++) {
            for (int z = 6248; z <= 6252; z++) {
               world.getChunkFromChunkCoords(x, z);
            }
         }

         require(PetroleumConfig.enableMotorboat, "motorboat disabled");
         if ("write".equals(mode)) {
            write(world);
         } else if ("verify-break".equals(mode)) {
            verifyBreak(world);
         } else {
            if (!"verify-reform".equals(mode)) {
               throw new IllegalArgumentException("motorboat probe mode");
            }

            verifyReform(world);
         }

         world.perWorldStorage.saveAllData();
         ImmersivePetroleum.logger.info("MOTORBOAT_PROBE_PASS mode={} master={},{},{}", new Object[]{mode, 100079, 80, 100000});
         server.initiateShutdown();
      }
   }

   private static MotorboatServerProbe.ProbePlayer player(WorldServer world, int id) {
      MotorboatServerProbe.ProbePlayer player = new MotorboatServerProbe.ProbePlayer(world, id);
      player.inventory.currentItem = 0;
      player.capabilities.isCreativeMode = false;
      player.setPosition(100079.5, 80.5, 100000.5);
      return player;
   }

   private static MotorboatState upgraded(MotorboatUpgrade... installed) {
      MotorboatState state = new MotorboatState();
      MotorboatUpgrade[] slots = new MotorboatUpgrade[3];
      System.arraycopy(installed, 0, slots, 0, installed.length);
      require(state.configure(slots, new NBTTagCompound[3]), "fixture upgrades");
      return state;
   }

   private static EntityMotorboat spawn(WorldServer world, MotorboatState state) {
      EntityMotorboat boat = new EntityMotorboat(world, 100079.5, 79.5, 100000.5, state);
      require(world.spawnEntityInWorld(boat) && boat.bound(), "boat spawn/ownership");
      return boat;
   }

   private static void write(WorldServer world) {
      require(world.getEntitiesWithinAABB(EntityMotorboat.class, area()).isEmpty(), "fresh entity fixture");

      for (int x = 100063; x <= 100095; x++) {
         for (int z = 99984; z <= 100016; z++) {
            world.setBlock(x, 78, z, Blocks.stone, 0, 2);
            world.setBlock(x, 79, z, Blocks.water, 0, 2);

            for (int y = 80; y <= 83; y++) {
               world.setBlockToAir(x, y, z);
            }
         }
      }

      MotorboatServerProbe.ProbePlayer pilot = player(world, 1);
      verifyRecipes(world);
      ItemStack packed = verifyWorkbench(world, pilot);
      EntityMotorboat boat = spawn(world, ItemMotorboat.readState(packed));
      ItemStack can = new ItemStack(IEContent.itemJerrycan);
      IFluidContainerItem canItem = (IFluidContainerItem)can.getItem();
      require(canItem.fill(can, new FluidStack(FluidRegistry.getFluid("gasoline"), 1000), true) == 1000, "jerrycan fill");
      pilot.inventory.setInventorySlotContents(0, can);
      require(boat.interactFirst(pilot) && boat.fuelAmount() == 1000, "deployed refill");
      require(canItem.getFluid(pilot.getCurrentEquippedItem()) == null, "jerrycan debit");
      pilot.inventory.setInventorySlotContents(0, null);
      require(boat.interactFirst(pilot) && pilot.ridingEntity == boat, "pilot mount");
      MotorboatServerProbe.ProbePlayer passenger = player(world, 2);
      require(boat.interactFirst(passenger) && passenger.ridingEntity instanceof EntityMotorboatSeat, "second passenger mount");
      require(!boat.acceptInput(passenger, boat.getEntityId(), 0, 4), "second passenger steering accepted");
      require(
         !boat.acceptInput(pilot, boat.getEntityId() + 1, 0, 4)
            && !boat.acceptInput(pilot, boat.getEntityId(), 0, 32)
            && !boat.acceptInput(pilot, boat.getEntityId(), -1, 4),
         "malformed input accepted"
      );
      require(boat.acceptInput(pilot, boat.getEntityId(), 65535, 20), "legitimate boost input");
      require(!boat.acceptInput(pilot, boat.getEntityId(), 65535, 4), "replay accepted");
      require(boat.acceptInput(pilot, boat.getEntityId(), 0, 20), "sequence wrap");
      double before = boat.posZ;

      for (int i = 0; i < 10; i++) {
         boat.onUpdate();
      }

      require(boat.fuelAmount() == 970 && boat.posZ > before, "server paid propulsion");

      for (int i = 0; i < 3; i++) {
         boat.onUpdate();
      }

      require(boat.fuelAmount() == 970, "expired input continued consuming");
      pilot.mountEntity(null);
      boat.onUpdate();
      require(passenger.ridingEntity == boat, "passenger promotion");
      passenger.mountEntity(null);
      boat.onUpdate();
      verifyContainers(world, pilot);
      verifyUpgrades(world);
      verifyModernSemantics(world);
      verifyPersistenceCorruption(world);
      verifyUncertainDrop(world);
      MotorboatServerProbe.ProbeData data = new MotorboatServerProbe.ProbeData("immersivepetroleum_motorboat_probe");
      data.boat = boat.getUniqueID().toString();
      data.fuel = 970;
      world.perWorldStorage.setData("immersivepetroleum_motorboat_probe", data);
      data.markDirty();
      ImmersivePetroleum.logger.info("MOTORBOAT_SURVIVAL_PASS recipes=6 workbench=3 upgrades=5 passengers=2 serverFuel=970 inputs=validated escrow=16000");
   }

   private static void verifyBreak(WorldServer world) {
      MotorboatServerProbe.ProbeData data = data(world);
      EntityMotorboat boat = find(world, data.boat);
      require(
         boat.fuelAmount() == data.fuel
            && boat.hasUpgrade(MotorboatUpgrade.TANK)
            && boat.hasUpgrade(MotorboatUpgrade.REINFORCED_HULL)
            && boat.hasUpgrade(MotorboatUpgrade.RUDDERS),
         "entity persistence"
      );
      MotorboatServerProbe.ProbePlayer pilot = player(world, 1);
      pilot.setPosition(boat.posX, boat.posY, boat.posZ);

      for (int i = 0; i < pilot.inventory.mainInventory.length; i++) {
         pilot.inventory.mainInventory[i] = new ItemStack(Items.stick, 64);
      }

      int before = boatDrops(world);
      MotorboatServerProbe.DropListener listener = new MotorboatServerProbe.DropListener(boat, false);
      MinecraftForge.EVENT_BUS.register(listener);

      try {
         boat.attackEntityFrom(DamageSource.causePlayerDamage(pilot), 5.0F);
         require(listener.calls == 1 && !boat.isDead && boat.fuelAmount() == 970 && boatDrops(world) == before, "cancelled publication lost boat");
      } finally {
         MinecraftForge.EVENT_BUS.unregister(listener);
      }

      boat.attackEntityFrom(DamageSource.causePlayerDamage(pilot), 5.0F);
      require(boat.isDead && boatDrops(world) == before + 1, "confirmed pickup cardinality");
      ItemStack picked = null;

      for (Object raw : world.getEntitiesWithinAABB(EntityItem.class, area())) {
         EntityItem item = (EntityItem)raw;
         if (item.getEntityItem().getItem() == MotorboatContent.BOAT) {
            require(picked == null, "multiple boat outputs");
            picked = item.getEntityItem().copy();
            item.setDead();
         }
      }

      require(picked != null && ItemMotorboat.readState(picked).amount() == 970, "packed fuel conservation");
      data.packed = new NBTTagCompound();
      picked.writeToNBT(data.packed);
      data.markDirty();
      ImmersivePetroleum.logger.info("MOTORBOAT_PACK_PASS restart=true cancel=true reentry=true exactDrop=1 fuel=970");
   }

   private static void verifyReform(WorldServer world) {
      MotorboatServerProbe.ProbeData data = data(world);
      ItemStack packed = ItemStack.loadItemStackFromNBT(data.packed);
      require(packed != null && packed.getItem() == MotorboatContent.BOAT, "saved packed boat");
      MotorboatState state = ItemMotorboat.readState(packed);
      require(state.amount() == 970, "packed restart fuel");
      EntityMotorboat boat = spawn(world, state);
      EntityMotorboat stale = new EntityMotorboat(world);
      NBTTagCompound nbt = new NBTTagCompound();
      boat.writeToNBT(nbt);
      stale.readFromNBT(nbt);
      require(stale.fillFuel(new FluidStack(FluidRegistry.getFluid("gasoline"), 1), true) == 0, "detached entity fuel admission");
      boolean enabled = PetroleumConfig.enableMotorboat;
      PetroleumConfig.enableMotorboat = false;

      try {
         require(boat.fillFuel(new FluidStack(FluidRegistry.getFluid("gasoline"), 1), true) == 0, "disabled admission");
         boat.onUpdate();
         require(boat.fuelAmount() == 970, "paused fuel debit");
      } finally {
         PetroleumConfig.enableMotorboat = enabled;
      }

      MotorboatServerProbe.ProbePlayer pilot = player(world, 1);
      pilot.setPosition(boat.posX, boat.posY, boat.posZ);
      require(boat.interactFirst(pilot), "redeployed boat interaction");
      require(boat.acceptInput(pilot, boat.getEntityId(), 3, 8), "reverse request");
      boat.onUpdate();
      require(boat.fuelAmount() == 969 && boat.motionZ < 0.0, "redeployed reverse work");
      pilot.mountEntity(null);
      boat.setDead();
      require(boat.fillFuel(new FluidStack(FluidRegistry.getFluid("gasoline"), 1), true) == 0, "dead reference accepted fuel");
      ImmersivePetroleum.logger.info("MOTORBOAT_REDEPLOY_PASS itemRestart=true reverse=true stale=false disabled=false");
   }

   private static ItemStack verifyWorkbench(WorldServer world, MotorboatServerProbe.ProbePlayer player) {
      world.setBlock(100086, 80, 100000, IEContent.blockWorkbench, 2, 3);
      require(world.getTileEntity(100086, 80, 100000) instanceof TileEntityModWorkbench, "actual IE workbench mapping");
      TileEntityModWorkbench tile = (TileEntityModWorkbench)world.getTileEntity(100086, 80, 100000);
      ItemStack boat = new ItemStack(MotorboatContent.BOAT);
      tile.setInventorySlotContents(0, boat);
      ContainerModWorkbench container = new ContainerModWorkbench(player.inventory, tile);
      require(container.toolInv != null && container.toolInv.getSizeInventory() == 3, "IE workbench slots");
      Slot[] slots = MotorboatContent.BOAT.getWorkbenchSlots(container, boat, container.toolInv);
      MotorboatUpgrade[] wanted = new MotorboatUpgrade[]{MotorboatUpgrade.TANK, MotorboatUpgrade.REINFORCED_HULL, MotorboatUpgrade.RUDDERS};

      for (int i = 0; i < 3; i++) {
         ItemStack upgrade = new ItemStack(MotorboatContent.upgrade(wanted[i]));
         require(slots[i].isItemValid(upgrade), "valid upgrade rejected");
         slots[i].putStack(upgrade);
         container.toolInv.markDirty();
      }

      require(!slots[1].isItemValid(new ItemStack(MotorboatContent.upgrade(MotorboatUpgrade.TANK))), "duplicate upgrade accepted");
      MotorboatState state = ItemMotorboat.readState(boat);
      require(state.upgradeMask() == (wanted[0].bit() | wanted[1].bit() | wanted[2].bit()), "IE storage did not persist upgrades");
      state.fill("gasoline", null, 16000, false, MotorboatContent.fuels());
      ItemMotorboat.writeState(boat, state);
      Slot tank = slots[0];
      require(tank.canTakeStack(player), "tank cannot leave workbench");
      ItemStack removed = tank.decrStackSize(1);
      container.toolInv.markDirty();
      require(
         removed != null && ItemMotorboat.readState(boat).amount() == 16000 && ItemMotorboat.readState(boat).capacity() == 8000,
         "tank removal discarded excess"
      );
      tank.putStack(removed);
      container.toolInv.markDirty();
      require(ItemMotorboat.readState(boat).amount() == 16000, "reinstall duplicated/discarded fuel");
      state = ItemMotorboat.readState(boat);
      state.drain(16000, false);
      ItemMotorboat.writeState(boat, state);
      tile.setInventorySlotContents(0, null);
      return boat;
   }

   private static void verifyRecipes(WorldServer world) {
      require(
         craft(
                  world,
                  "PME",
                  "PPP",
                  'P',
                  IEParts.stack("treated_wood_horizontal"),
                  'M',
                  IEParts.stack("component_iron"),
                  'E',
                  new ItemStack(IEContent.blockMetalDecoration, 1, 7)
               )
               .getItem()
            == MotorboatContent.BOAT,
         "boat recipe"
      );
      recipe(world, MotorboatUpgrade.REINFORCED_HULL, "P P", "PBP", 'P', ore("plateSteel"), 'B', ore("blockSteel"));
      recipe(world, MotorboatUpgrade.ICEBREAKER, "I P", " IP", "PPB", 'I', ore("ingotSteel"), 'P', ore("plateSteel"), 'B', ore("blockSteel"));
      recipe(world, MotorboatUpgrade.TANK, " P ", "PTP", " P ", 'P', ore("plateIron"), 'T', IEParts.stack("metal_barrel"));
      recipe(world, MotorboatUpgrade.RUDDERS, " RR", "PPP", "PPP", 'R', ore("stickIron"), 'P', ore("plateIron"));
      recipe(world, MotorboatUpgrade.PADDLES, "S S", "S S", "P P", 'S', ore("treatedStick"), 'P', IEParts.stack("treated_wood_horizontal"));
   }

   private static void recipe(WorldServer world, MotorboatUpgrade expected, Object... definition) {
      require(craft(world, definition).getItem() == MotorboatContent.upgrade(expected), "upgrade recipe " + expected);
   }

   private static ItemStack craft(WorldServer world, Object... definition) {
      InventoryCrafting grid = new InventoryCrafting(new Container() {
         public boolean canInteractWith(EntityPlayer player) {
            return true;
         }
      }, 3, 3);
      int rows = 0;

      while (rows < definition.length && definition[rows] instanceof String) {
         rows++;
      }

      for (int y = 0; y < rows; y++) {
         String row = (String)definition[y];

         for (int x = 0; x < row.length(); x++) {
            char key = row.charAt(x);

            for (int i = rows; i < definition.length; i += 2) {
               if ((Character)definition[i] == key) {
                  grid.setInventorySlotContents(x + y * 3, ((ItemStack)definition[i + 1]).copy());
               }
            }
         }
      }

      ItemStack result = CraftingManager.getInstance().findMatchingRecipe(grid, world);
      require(result != null && result.stackSize == 1, "missing/sized recipe");
      return result;
   }

   private static ItemStack ore(String name) {
      require(!OreDictionary.getOres(name).isEmpty(), "missing ore " + name);
      return ((ItemStack)OreDictionary.getOres(name).get(0)).copy();
   }

   private static void verifyContainers(WorldServer world, MotorboatServerProbe.ProbePlayer player) {
      EntityMotorboat boat = spawn(world, new MotorboatState());
      player.setPosition(boat.posX, boat.posY, boat.posZ);

      for (int mode = 0; mode < 4; mode++) {
         MotorboatServerProbe.AdversarialCan item = new MotorboatServerProbe.AdversarialCan();
         item.mode = mode;
         item.boat = boat;
         ItemStack stack = new ItemStack(item);
         player.inventory.setInventorySlotContents(0, stack);
         item.original = stack;
         NBTTagCompound before = boat.stateCopy().write();
         require(!boat.interactFirst(player) && before.equals(boat.stateCopy().write()), "adversarial container committed mode=" + mode);
      }

      boat.setDead();
      player.inventory.setInventorySlotContents(0, null);
   }

   private static void verifyUpgrades(WorldServer world) {
      EntityMotorboat paddles = spawn(world, upgraded(MotorboatUpgrade.PADDLES));
      MotorboatServerProbe.ProbePlayer pilot = player(world, 3);
      require(paddles.interactFirst(pilot), "paddle mount");
      require(paddles.acceptInput(pilot, paddles.getEntityId(), 1, 4), "paddle input");
      paddles.onUpdate();
      require(paddles.fuelAmount() == 0 && paddles.motionZ > 0.0, "emergency paddles failed");
      pilot.mountEntity(null);
      paddles.setDead();
      EntityMotorboat ice = spawn(world, upgraded(MotorboatUpgrade.ICEBREAKER));
      ice.setPosition(100079.5, 80.0, 100000.5);
      world.setBlock(100079, 80, 100001, Blocks.ice, 0, 2);
      ice.onUpdate();
      require(world.getBlock(100079, 80, 100001) == Blocks.water, "icebreaker forward ice");
      ice.setDead();
      EntityMotorboat hull = spawn(world, upgraded(MotorboatUpgrade.REINFORCED_HULL));
      NBTTagCompound before = hull.stateCopy().write();
      require(
         !hull.attackEntityFrom(DamageSource.inFire, 5.0F) && !hull.isDead && before.equals(hull.stateCopy().write()), "reinforced fire protection"
      );
      world.setBlock(100079, 79, 100000, Blocks.lava, 0, 2);
      hull.onUpdate();
      require(hull.motionY > -0.04 && !hull.isDead, "reinforced lava buoyancy");
      hull.setDead();
      world.setBlock(100079, 79, 100000, Blocks.water, 0, 2);
   }

   private static void verifyModernSemantics(WorldServer world) {
      EntityMotorboat strike = spawn(world, upgraded(MotorboatUpgrade.PADDLES, MotorboatUpgrade.ICEBREAKER));

      for (int settle = 0; settle < 4; settle++) {
         strike.motionX = strike.motionZ = 0.0;
         strike.onUpdate();
         require(!strike.isDead, "icebreaker settle");
      }

      MotorboatServerProbe.ProbePlayer driver = player(world, 4);
      driver.setPosition(strike.posX, strike.posY, strike.posZ);
      require(strike.interactFirst(driver) && strike.emergency(), "emergency icebreaker fixture");
      MotorboatServerProbe.CollisionTarget target = new MotorboatServerProbe.CollisionTarget(world);
      target.setPosition(strike.posX, strike.posY, strike.posZ + 0.2);
      require(world.spawnEntityInWorld(target), "icebreaker target spawn");
      require(target.boundingBox.intersectsWith(strike.boundingBox.expand(0.2, -0.01, 0.2)), "icebreaker target overlap");
      strike.onUpdate();
      require(target.attacks == 1 && Math.abs(target.lastAmount - 4.0F) < 1.0E-6F, "emergency icebreaker entity strike");
      driver.mountEntity(null);
      target.setDead();
      strike.setDead();
      EntityMotorboat damaged = spawn(world, new MotorboatState());
      MotorboatServerProbe.ProbePlayer creative = player(world, 5);
      creative.capabilities.isCreativeMode = true;
      creative.setPosition(damaged.posX, damaged.posY, damaged.posZ);
      EntityItem projectile = new EntityItem(world, damaged.posX, damaged.posY, damaged.posZ, new ItemStack(Items.snowball));
      DamageSource indirect = new EntityDamageSourceIndirect("motorboatProbe", projectile, creative).setProjectile();
      require(damaged.attackEntityFrom(indirect, 1.0F) && !damaged.isDead, "creative shooter mistaken for direct damage entity");
      require(damaged.interactFirst(creative), "direct-source passenger fixture");
      DamageSource passengerDirect = new EntityDamageSourceIndirect("motorboatPassenger", creative, projectile).setProjectile();
      require(!damaged.attackEntityFrom(passengerDirect, 1.0F) && !damaged.isDead, "direct passenger indirect damage accepted");
      creative.mountEntity(null);
      damaged.setDead();
      EntityMotorboat hull = spawn(world, upgraded(MotorboatUpgrade.REINFORCED_HULL));
      hull.setPosition(100103.5, 79.5, 100000.5);
      MotorboatServerProbe.ProbePlayer lavaRider = player(world, 6);
      lavaRider.setPosition(hull.posX, hull.posY, hull.posZ);
      require(hull.interactFirst(lavaRider), "lava passenger mount");
      int lavaY = MathHelper.floor_double(hull.boundingBox.minY);
      int lavaMinX = MathHelper.floor_double(hull.boundingBox.minX);
      int lavaMaxX = MathHelper.floor_double(hull.boundingBox.maxX);
      int lavaMinZ = MathHelper.floor_double(hull.boundingBox.minZ);
      int lavaMaxZ = MathHelper.floor_double(hull.boundingBox.maxZ);

      for (int x = lavaMinX; x <= lavaMaxX; x++) {
         for (int z = lavaMinZ; z <= lavaMaxZ; z++) {
            world.setBlock(x, lavaY, z, Blocks.lava, 0, 2);
            world.setBlock(x, lavaY + 1, z, Blocks.lava, 0, 2);
         }
      }

      require(
         world.getBlock(MathHelper.floor_double(hull.posX), lavaY, MathHelper.floor_double(hull.posZ)).getMaterial()
            == Material.lava,
         "lava fixture material"
      );
      hull.onUpdate();
      hull.updateRiderPosition();
      double offset = MotorboatPhysics.mountedOffset(true);
      require(hull.inLava() && Math.abs(hull.getMountedYOffset() - offset) < 1.0E-9, "lava mounted offset state");
      require(Math.abs(lavaRider.posY - (hull.posY + offset + lavaRider.getYOffset())) < 1.0E-6, "lava passenger position");
      MotorboatFireGuard guard = new MotorboatFireGuard();
      net.minecraftforge.event.entity.living.LivingAttackEvent lavaHit =
         new net.minecraftforge.event.entity.living.LivingAttackEvent(lavaRider, DamageSource.lava, 4.0F);
      guard.onAttack(lavaHit);
      require(lavaHit.isCanceled(), "fireproof rider lava immunity");
      lavaRider.setFire(5);
      guard.onUpdate(new net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent(lavaRider));
      require(!lavaRider.isBurning(), "fireproof rider extinguished");
      lavaRider.mountEntity(null);
      lavaRider.setFire(5);
      guard.onUpdate(new net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent(lavaRider));
      lavaRider.setFire(5);
      net.minecraftforge.event.entity.living.LivingAttackEvent dismountHit =
         new net.minecraftforge.event.entity.living.LivingAttackEvent(lavaRider, DamageSource.onFire, 1.0F);
      guard.onAttack(dismountHit);
      require(dismountHit.isCanceled() && !lavaRider.isBurning(), "anti dismount fire grace");
      net.minecraftforge.event.entity.living.LivingAttackEvent secondHit =
         new net.minecraftforge.event.entity.living.LivingAttackEvent(lavaRider, DamageSource.lava, 4.0F);
      guard.onAttack(secondHit);
      require(!secondHit.isCanceled(), "anti dismount fire grace is one-shot");
      hull.setDead();

      for (int x = lavaMinX; x <= lavaMaxX; x++) {
         for (int z = lavaMinZ; z <= lavaMaxZ; z++) {
            world.setBlockToAir(x, lavaY, z);
            world.setBlockToAir(x, lavaY + 1, z);
         }
      }

      int before = boatDrops(world);
      EntityMotorboat falling = spawn(world, new MotorboatState());
      require(falling.bound(), "fall callback fixture ownership");
      falling.fall(4.0F);
      require(falling.isDead && boatDrops(world) == before + 1, "AIR-to-LAND fall callback did not publish one boat");

      for (Object raw : world.getEntitiesWithinAABB(EntityItem.class, area())) {
         EntityItem item = (EntityItem)raw;
         if (!item.isDead && item.getEntityItem().getItem() == MotorboatContent.BOAT) {
            item.setDead();
         }
      }

      require(MotorboatPhysics.propellerAngle(1085.0F) == 5.0F && MotorboatPhysics.propellerAngle(-1085.0F) == -5.0F, "propeller modulo semantics");
      ImmersivePetroleum.logger
         .info("MOTORBOAT_SEMANTICS_PASS emergencyIcebreaker=true directDamage=true lavaOffset=true fallCallback=true propellerModulo=true");
   }

   private static void verifyPersistenceCorruption(WorldServer world) {
      EntityMotorboat boat = spawn(world, new MotorboatState());
      NBTTagCompound raw = new NBTTagCompound();
      boat.writeToNBT(raw);
      boat.setDead();
      raw.getCompoundTag("motorboat").setInteger("schema", 999);
      raw.getCompoundTag("motorboat").setString("opaque", "retained");
      EntityMotorboat read = new EntityMotorboat(world);
      read.readFromNBT(raw);
      NBTTagCompound saved = new NBTTagCompound();
      read.writeToNBT(saved);
      require(read.isQuarantined() && raw.getTag("motorboat").equals(saved.getTag("motorboat")), "future state preservation");
   }

   private static void verifyUncertainDrop(WorldServer world) {
      EntityMotorboat boat = spawn(world, new MotorboatState());
      boat.fillFuel(new FluidStack(FluidRegistry.getFluid("gasoline"), 47), true);
      MotorboatServerProbe.DropListener listener = new MotorboatServerProbe.DropListener(boat, true);
      MinecraftForge.EVENT_BUS.register(listener);

      try {
         boat.attackEntityFrom(DamageSource.generic, 25.0F);
         require(!boat.isDead && boat.isQuarantined() && boat.fuelAmount() == 47 && listener.calls == 1, "uncertain drop reservation");
         NBTTagCompound raw = new NBTTagCompound();
         boat.writeToNBT(raw);
         EntityMotorboat restored = new EntityMotorboat(world);
         restored.readFromNBT(raw);
         require(restored.stateCopy().isPublicationUncertain(), "uncertain drop reload");
         boat.attackEntityFrom(DamageSource.generic, 25.0F);
         require(listener.calls == 1, "uncertain publication retried");
      } finally {
         MinecraftForge.EVENT_BUS.unregister(listener);
         boat.setDead();
      }
   }

   private static AxisAlignedBB area() {
      return AxisAlignedBB.getBoundingBox(100055.0, 70.0, 99976.0, 100103.0, 90.0, 100024.0);
   }

   private static int boatDrops(WorldServer world) {
      int amount = 0;

      for (Object raw : world.getEntitiesWithinAABB(EntityItem.class, area())) {
         EntityItem item = (EntityItem)raw;
         if (!item.isDead && item.getEntityItem().getItem() == MotorboatContent.BOAT) {
            amount += item.getEntityItem().stackSize;
         }
      }

      return amount;
   }

   private static EntityMotorboat find(WorldServer world, String uuid) {
      for (Object raw : world.getEntitiesWithinAABB(EntityMotorboat.class, area())) {
         EntityMotorboat boat = (EntityMotorboat)raw;
         if (!boat.isDead && boat.getUniqueID().toString().equals(uuid)) {
            return boat;
         }
      }

      throw new IllegalStateException("Saved Motorboat not found");
   }

   private static MotorboatServerProbe.ProbeData data(WorldServer world) {
      MotorboatServerProbe.ProbeData data = (MotorboatServerProbe.ProbeData)world.perWorldStorage
         .loadData(MotorboatServerProbe.ProbeData.class, "immersivepetroleum_motorboat_probe");
      require(data != null, "missing probe journal");
      return data;
   }

   private static void require(boolean condition, String message) {
      if (!condition) {
         throw new IllegalStateException("Motorboat probe: " + message);
      }
   }

   public static final class AdversarialCan extends Item implements IFluidContainerItem {
      int mode;
      EntityMotorboat boat;
      ItemStack original;

      public FluidStack getFluid(ItemStack stack) {
         return stack.hasTagCompound() && stack.getTagCompound().getBoolean("drained") ? null : new FluidStack(FluidRegistry.getFluid("gasoline"), 250);
      }

      public int getCapacity(ItemStack stack) {
         return 1000;
      }

      public int fill(ItemStack stack, FluidStack fluid, boolean execute) {
         return 0;
      }

      public FluidStack drain(ItemStack stack, int amount, boolean execute) {
         if (this.mode != 3) {
            stack.setTagCompound(new NBTTagCompound());
            stack.getTagCompound().setBoolean("drained", true);
         }

         if (this.mode == 0) {
            stack.stackSize = 2;
         }

         if (this.mode == 1) {
            this.original.stackSize++;
         }

         if (this.mode == 2) {
            MotorboatServerProbe.require(this.boat.fillFuel(new FluidStack(FluidRegistry.getFluid("gasoline"), 1), true) == 0, "reentrant adapter fill");
         }

         return new FluidStack(FluidRegistry.getFluid("gasoline"), Math.min(amount, 250));
      }

      public int getItemStackLimit(ItemStack stack) {
         if (this.mode == 2) {
            stack.stackSize = 2;
         }

         return 1;
      }
   }

   public static final class CollisionTarget extends EntityPig {
      int attacks;
      float lastAmount;
      DamageSource lastSource;

      CollisionTarget(WorldServer world) {
         super(world);
      }

      public boolean attackEntityFrom(DamageSource source, float amount) {
         this.attacks++;
         this.lastAmount = amount;
         this.lastSource = source;
         return true;
      }
   }

   public static final class DropListener {
      final EntityMotorboat boat;
      final boolean throwFailure;
      int calls;

      DropListener(EntityMotorboat boat, boolean throwFailure) {
         this.boat = boat;
         this.throwFailure = throwFailure;
      }

      @SubscribeEvent
      public void onJoin(EntityJoinWorldEvent event) {
         if (event.entity instanceof EntityItem && ((EntityItem)event.entity).getEntityItem().getItem() == MotorboatContent.BOAT) {
            this.calls++;
            MotorboatServerProbe.require(this.boat.fillFuel(new FluidStack(FluidRegistry.getFluid("gasoline"), 1), true) == 0, "reentrant fill");
            MotorboatServerProbe.require(!this.boat.attackEntityFrom(DamageSource.generic, 25.0F), "reentrant pickup");
            if (this.throwFailure) {
               throw new IllegalStateException("Intentional Motorboat publication failure");
            }

            event.setCanceled(true);
         }
      }
   }

   public static final class ProbeData extends WorldSavedData {
      String boat = "";
      int fuel;
      NBTTagCompound packed = new NBTTagCompound();

      public ProbeData(String name) {
         super(name);
      }

      public void readFromNBT(NBTTagCompound tag) {
         this.boat = tag.getString("boat");
         this.fuel = tag.getInteger("fuel");
         this.packed = tag.getCompoundTag("packed");
      }

      public void writeToNBT(NBTTagCompound tag) {
         tag.setString("boat", this.boat);
         tag.setInteger("fuel", this.fuel);
         tag.setTag("packed", this.packed.copy());
      }
   }

   public static final class ProbePlayer extends EntityPlayer {
      public ProbePlayer(WorldServer world, int id) {
         super(world, new GameProfile(new UUID(45127L, id), "[IPBoat" + id + "]"));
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
}
