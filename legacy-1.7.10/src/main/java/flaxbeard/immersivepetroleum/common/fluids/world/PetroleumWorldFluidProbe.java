package flaxbeard.immersivepetroleum.common.fluids.world;

import blusunrize.immersiveengineering.common.util.IEPotions;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.Event.Result;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.diagnostics.PetroleumBottlingProbe;
import flaxbeard.immersivepetroleum.common.diagnostics.PetroleumNativeFuelProbe;
import java.util.UUID;
import net.minecraft.block.BlockDispenser;
import net.minecraft.block.BlockSourceImpl;
import net.minecraft.dispenser.IBehaviorDispenseItem;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntityDispenser;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class PetroleumWorldFluidProbe {
   public static final String PROPERTY = "immersivepetroleum.worldFluidProbe";
   private static final int X = 102400;
   private static final int Y = 100;
   private static final int Z = 102400;

   private PetroleumWorldFluidProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.worldFluidProbe", "").trim();
      if (!mode.isEmpty()) {
         WorldServer world = server.worldServerForDimension(0);

         for (int cx = 6399; cx <= 6404; cx++) {
            for (int cz = 6399; cz <= 6402; cz++) {
               world.getChunkFromChunkCoords(cx, cz);
            }
         }

         if ("write".equals(mode)) {
            write(world);
         } else {
            if (!"verify".equals(mode)) {
               throw new IllegalArgumentException("Unknown world-fluid probe mode: " + mode);
            }

            verify(world);
         }

         world.perWorldStorage.saveAllData();
         ImmersivePetroleum.logger.info("PETROLEUM_WORLD_FLUID_PROBE_PASS mode={} master={},{},{}", new Object[]{mode, 102400, 100, 102400});
         server.initiateShutdown();
      }
   }

   private static void write(WorldServer world) {
      require(PetroleumWorldFluids.blocks().size() == 10, "ten physical fluids missing");
      int index = 0;

      for (String name : PetroleumWorldFluids.blocks().keySet()) {
         int x = 102402 + index++ * 4;
         basin(world, x, 100, 102400);
         ItemPetroleumBucket bucket = PetroleumWorldFluids.bucket(name);
         FluidStack contained = FluidContainerRegistry.getFluidForFilledItem(new ItemStack(bucket));
         require(contained != null && contained.amount == 1000 && contained.getFluid() == FluidRegistry.getFluid(name), "bucket delegate " + name);
         require(FluidContainerRegistry.drainFluidContainer(new ItemStack(bucket)).getItem() == Items.bucket, "empty remainder " + name);
         require(bucket.tryPlaceContainedLiquid(world, x, 100, 102400), "bucket placement " + name);
         require(!bucket.tryPlaceContainedLiquid(world, x, 100, 102400), "duplicate source placement " + name);
         BlockPetroleumFluid fluid = PetroleumWorldFluids.block(name);
         require(fluid.drain(world, x, 100, 102400, false).amount == 1000 && world.getBlock(x, 100, 102400) == fluid, "simulation changed source " + name);
      }

      verifyBuckets(world);
      verifyContact(world);
      verifyFlow(world);
      verifyDispenser(world);
      PetroleumBottlingProbe.verify(world, 102448, 108, 102416);
      PetroleumNativeFuelProbe.verify(world, 102448, 112, 102416);
      ImmersivePetroleum.logger
         .info("PETROLEUM_WORLD_FLUID_SURVIVAL_PASS buckets=10 rayTrace=true automation=true contact=true finiteSources=true unloadedBoundary=true napalm=true");
   }

   private static void verify(WorldServer world) {
      int index = 0;

      for (String name : PetroleumWorldFluids.blocks().keySet()) {
         int x = 102402 + index++ * 4;
         BlockPetroleumFluid fluid = PetroleumWorldFluids.block(name);
         require(world.getBlock(x, 100, 102400) == fluid && world.getBlockMetadata(x, 100, 102400) == 0, "source persistence " + name);
         require(fluid.drain(world, x, 100, 102400, true).getFluid() == FluidRegistry.getFluid(name), "restored drain " + name);
         require(fluid.drain(world, x, 100, 102400, true) == null && !fluid.canDrain(world, x, 100, 102400), "repeat drain " + name);
      }

      ImmersivePetroleum.logger.info("PETROLEUM_WORLD_FLUID_RESTART_PASS sources=10 duplicateDrain=0");
   }

   private static FakePlayer player(WorldServer world, int x, int y, int z) {
      FakePlayer player = FakePlayerFactory.get(world, new GameProfile(new UUID(987165L, 4096L), "[IPFluidProbe]"));

      for (int slot = 0; slot < player.inventory.getSizeInventory(); slot++) {
         player.inventory.setInventorySlotContents(slot, null);
      }

      player.inventory.currentItem = 0;
      player.capabilities.isCreativeMode = false;
      player.capabilities.allowEdit = true;
      player.setPosition(x + 0.5, y + 0.5 - player.getEyeHeight(), z - 2.0);
      player.rotationYaw = 0.0F;
      player.rotationPitch = 0.0F;
      return player;
   }

   private static FillBucketEvent event(WorldServer world, FakePlayer player, int x, int y, int z) {
      return new FillBucketEvent(player, player.getCurrentEquippedItem(), world, new MovingObjectPosition(x, y, z, 2, Vec3.createVectorHelper(x + 0.5, y + 0.5, z)));
   }

   private static void verifyBuckets(WorldServer world) {
      int x = 102408;
      int y = 104;
      int z = 102408;
      BlockPetroleumFluid fluid = PetroleumWorldFluids.block("crudeoil");
      world.setBlock(x, y - 1, z, Blocks.stone, 0, 2);
      world.setBlock(x, y, z, fluid, 0, 2);
      FakePlayer player = player(world, x, y, z);
      ItemStack empty = new ItemStack(Items.bucket);
      player.inventory.setInventorySlotContents(0, empty);
      ItemStack result = Items.bucket.onItemRightClick(empty, world, player);
      require(
         result != null && result.getItem() == PetroleumWorldFluids.bucket("crudeoil") && world.isAirBlock(x, y, z), "vanilla bucket ray-trace result"
      );
      world.setBlock(x, y, z, fluid, 0, 2);

      for (int slot = 0; slot < 36; slot++) {
         player.inventory.setInventorySlotContents(slot, new ItemStack(Blocks.stone, 64));
      }

      player.inventory.setInventorySlotContents(0, new ItemStack(Items.bucket, 2));
      FillBucketEvent full = event(world, player, x, y, z);
      require(MinecraftForge.EVENT_BUS.post(full) && full.result == null && world.getBlock(x, y, z) == fluid, "full inventory consumed source");
      player.inventory.setInventorySlotContents(1, null);
      player.setPosition(x + 20, y, z);
      FillBucketEvent distant = event(world, player, x, y, z);
      require(MinecraftForge.EVENT_BUS.post(distant) && world.getBlock(x, y, z) == fluid, "distant collection");
      player = player(world, x, y, z);
      player.inventory.setInventorySlotContents(0, new ItemStack(Items.bucket));
      FillBucketEvent cancelled = event(world, player, x, y, z);
      cancelled.setCanceled(true);
      MinecraftForge.EVENT_BUS.post(cancelled);
      require(cancelled.result == null && world.getBlock(x, y, z) == fluid, "cancelled collection");
      world.setBlockMetadataWithNotify(x, y, z, 1, 2);
      FillBucketEvent flowing = event(world, player, x, y, z);
      require(
         MinecraftForge.EVENT_BUS.post(flowing) && flowing.getResult() == Result.DEFAULT && fluid.drain(world, x, y, z, true) == null,
         "flowing cell became bucket"
      );
      world.setBlock(x, y, z, Blocks.chest, 0, 2);
      require(!PetroleumWorldFluids.bucket("crudeoil").tryPlaceContainedLiquid(world, x, y, z) && world.getTileEntity(x, y, z) != null, "bucket replaced inventory");
      world.setBlockToAir(x, y, z);
   }

   private static void verifyContact(WorldServer world) {
      EntityCow cow = new EntityCow(world);
      cow.motionX = cow.motionY = cow.motionZ = 1.0;
      BlockPetroleumFluid crude = PetroleumWorldFluids.block("crudeoil");

      for (int i = 0; i < 8; i++) {
         crude.onEntityCollidedWithBlock(world, 102400, 100, 102400, cow);
      }

      require(Math.abs(cow.motionX - 0.5) < 1.0E-10 && Math.abs(cow.motionY - 0.5) < 1.0E-10, "overlapping cells multiplied drag");
      require(cow.getActivePotionEffect(IEPotions.flammable).getAmplifier() == 1 && cow.getActivePotionEffect(IEPotions.flammable).getDuration() == 100, "crude effect");
      cow.ticksExisted++;
      cow.motionX = 1.0;
      PetroleumWorldFluids.block("napalm").onEntityCollidedWithBlock(world, 102400, 100, 102400, cow);
      require(Math.abs(cow.motionX - 0.875) < 1.0E-10 && cow.getActivePotionEffect(IEPotions.flammable).getAmplifier() == 2, "napalm contact");
      PetroleumWorldFluids.block("lubricant").onEntityCollidedWithBlock(world, 102400, 100, 102400, cow);
      ImmersivePetroleum.logger
         .info(
            "WORLD_FLUID_CONTACT_DIAGNOSTIC flammableId={} slipperyId={} flammableDuration={} slipperyDuration={} sameInstance={}",
            new Object[]{
               IEPotions.flammable.id,
               IEPotions.slippery.id,
               cow.getActivePotionEffect(IEPotions.flammable).getDuration(),
               cow.getActivePotionEffect(IEPotions.slippery).getDuration(),
               IEPotions.flammable == IEPotions.slippery
            }
         );
      require(cow.getActivePotionEffect(IEPotions.slippery).getDuration() == 100, "lubricant contact");
   }

   private static void verifyFlow(WorldServer world) {
      int x = 102424;
      int y = 104;
      int z = 102416;
      BlockPetroleumFluid fluid = PetroleumWorldFluids.block("diesel");

      for (int dx = -2; dx <= 2; dx++) {
         for (int dz = -2; dz <= 2; dz++) {
            world.setBlock(x + dx, y - 1, z + dz, Blocks.stone, 0, 2);
            world.setBlockToAir(x + dx, y, z + dz);
         }
      }

      world.setBlock(x - 1, y, z, fluid, 0, 2);
      world.setBlock(x + 1, y, z, fluid, 0, 2);
      world.setBlock(x, y, z, fluid, 1, 2);
      fluid.updateTick(world, x, y, z, world.rand);
      require(world.getBlock(x, y, z) == fluid && world.getBlockMetadata(x, y, z) != 0, "infinite source regeneration");
      world.setBlock(x, y + 2, z, fluid, 0, 2);
      fluid.updateTick(world, x, y + 2, z, world.rand);
      require(world.getBlock(x, y + 1, z) == fluid, "downward flow");
      int edge = 103424;
      world.getChunkFromChunkCoords(edge >> 4, 6400);
      world.setBlock(edge, y, 102400, fluid, 0, 2);
      int chunks = world.theChunkProviderServer.getLoadedChunkCount();
      fluid.updateTick(world, edge, y, 102400, world.rand);
      require(world.theChunkProviderServer.getLoadedChunkCount() == chunks, "fluid forced adjacent chunk");
      BlockPetroleumFluid napalm = PetroleumWorldFluids.block("napalm");

      for (int i = 0; i < 5; i++) {
         world.setBlock(x + i, y + 4, z, Blocks.netherrack, 0, 2);
         world.setBlockToAir(x + i, y + 5, z);
      }

      for (int i = 1; i < 5; i++) {
         world.setBlock(x + i, y + 5, z, napalm, 0, 2);
      }

      world.setBlock(x, y + 5, z, Blocks.fire, 0, 2);

      for (int i = 1; i < 5; i++) {
         napalm.updateTick(world, x + i, y + 5, z, world.rand);
         require(world.getBlock(x + i, y + 5, z) == Blocks.fire, "napalm propagation cell " + i);
      }
   }

   private static void verifyDispenser(WorldServer world) {
      int x = 102448;
      int y = 104;
      int z = 102408;
      require(world.setBlock(x, y, z, Blocks.dispenser, 5, 2), "dispenser fixture placement");
      int placedFacing = world.getBlockMetadata(x, y, z);
      world.setBlockMetadataWithNotify(x, y, z, 5, 2);
      require(world.getBlockMetadata(x, y, z) == 5, "dispenser fixture facing");
      ImmersivePetroleum.logger.info("WORLD_FLUID_DISPENSER_ORIENTATION before={} configured=5", new Object[]{placedFacing});
      world.setBlockToAir(x + 1, y, z);
      TileEntityDispenser inventory = (TileEntityDispenser)world.getTileEntity(x, y, z);
      BlockSourceImpl source = new BlockSourceImpl(world, x, y, z);
      ItemStack full = new ItemStack(PetroleumWorldFluids.bucket("gasoline"));
      IBehaviorDispenseItem behavior = (IBehaviorDispenseItem)BlockDispenser.dispenseBehaviorRegistry.getObject(full.getItem());
      ImmersivePetroleum.logger
         .info(
            "WORLD_FLUID_DISPENSER_DIAGNOSTIC requestedFacing=5 actualFacing={} behavior={}",
            new Object[]{source.getBlockMetadata(), behavior.getClass().getName()}
         );
      ItemStack empty = behavior.dispense(source, full);
      require(
         empty.getItem() == Items.bucket && world.getBlock(x + 1, y, z) == PetroleumWorldFluids.block("gasoline"), "dispenser placement"
      );
      inventory.setInventorySlotContents(0, empty);
      behavior = (IBehaviorDispenseItem)BlockDispenser.dispenseBehaviorRegistry.getObject(Items.bucket);
      ItemStack collected = behavior.dispense(source, empty);
      require(collected.getItem() == full.getItem() && world.isAirBlock(x + 1, y, z), "dispenser collection identity");
      world.setBlock(x + 1, y, z, PetroleumWorldFluids.block("gasoline"), 0, 2);

      for (int slot = 0; slot < 9; slot++) {
         inventory.setInventorySlotContents(slot, new ItemStack(Blocks.stone, 64));
      }

      ItemStack two = new ItemStack(Items.bucket, 2);
      inventory.setInventorySlotContents(0, two);
      require(
         behavior.dispense(source, two) == two && two.stackSize == 2 && world.getBlock(x + 1, y, z) == PetroleumWorldFluids.block("gasoline"),
         "full dispenser consumed source"
      );
      inventory.setInventorySlotContents(1, null);
      require(
         behavior.dispense(source, two) == two && two.stackSize == 1 && inventory.getStackInSlot(1).getItem() == full.getItem(),
         "stacked dispenser collection"
      );
   }

   private static void basin(WorldServer world, int x, int y, int z) {
      world.setBlock(x, y - 1, z, Blocks.stone, 0, 2);
      world.setBlock(x - 1, y, z, Blocks.stone, 0, 2);
      world.setBlock(x + 1, y, z, Blocks.stone, 0, 2);
      world.setBlock(x, y, z - 1, Blocks.stone, 0, 2);
      world.setBlock(x, y, z + 1, Blocks.stone, 0, 2);
      world.setBlockToAir(x, y, z);
   }

   private static void require(boolean condition, String message) {
      if (!condition) {
         throw new IllegalStateException("World fluid probe: " + message);
      }
   }
}
