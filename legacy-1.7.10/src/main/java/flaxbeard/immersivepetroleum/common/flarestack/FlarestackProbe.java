package flaxbeard.immersivepetroleum.common.flarestack;

import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityFluidPipe;
import com.mojang.authlib.GameProfile;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.placement.OwnedPlacementProbe;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

public final class FlarestackProbe {
   public static final String PROPERTY = "immersivepetroleum.flarestackProbe";
   private static final int X = 100079;
   private static final int Y = 80;
   private static final int Z = 100000;

   private FlarestackProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.flarestackProbe", "").trim();
      if (!mode.isEmpty()) {
         WorldServer world = server.worldServerForDimension(0);
         load(world, 100079, 100000);
         if ("write".equals(mode)) {
            write(world);
         } else if ("verify-break".equals(mode)) {
            verifyBreak(world);
         } else {
            if (!"verify-reform".equals(mode)) {
               throw new IllegalArgumentException("flarestack probe mode");
            }

            verifyReform(world);
         }

         world.perWorldStorage.saveAllData();
         ImmersivePetroleum.logger.info("FLARESTACK_PROBE_PASS mode={} master={},{},{}", new Object[]{mode, 100079, 80, 100000});
         server.initiateShutdown();
      }
   }

   private static void load(WorldServer world, int x, int z) {
      for (int cx = x - 2 >> 4; cx <= x + 2 >> 4; cx++) {
         for (int cz = z - 2 >> 4; cz <= z + 2 >> 4; cz++) {
            world.getChunkFromChunkCoords(cx, cz);
         }
      }
   }

   private static FakePlayer player(WorldServer world) {
      FakePlayer p = FakePlayerFactory.get(world, new GameProfile(new UUID(15L, 2638L), "[IPFlarestackProbe]"));

      for (int i = 0; i < p.inventory.getSizeInventory(); i++) {
         p.inventory.setInventorySlotContents(i, null);
      }

      p.capabilities.isCreativeMode = false;
      p.inventory.currentItem = 0;
      p.setPosition(100079.5, 80.0, 100002.0);
      return p;
   }

   private static void place(WorldServer world, FakePlayer player, ItemStack item, int x, int z) {
      player.setPosition(x + 0.5, 80.5, z + 1.5);
      player.inventory.setInventorySlotContents(player.inventory.currentItem, item);
      require(ForgeHooks.onPlaceItemIntoWorld(item, player, world, x, 80, z, 1, 0.5F, 0.5F, 0.5F) && item.stackSize == 0, "native survival placement");
      if (player.getCurrentEquippedItem() == item) {
         player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
      }
   }

   private static TileEntityFlarestack tile(WorldServer w) {
      return (TileEntityFlarestack)w.getTileEntity(100079, 80, 100000);
   }

   private static FluidStack fuel(int amount) {
      return new FluidStack(FluidRegistry.getFluid("gasoline"), amount);
   }

   private static void step(WorldServer w, TileEntityFlarestack t) {
      w.getWorldInfo().incrementTotalWorldTime(w.getTotalWorldTime() + 1L);
      t.updateEntity();
   }

   private static void write(WorldServer w) {
      require(PetroleumConfig.enableFlarestack, "operational config disabled");
      InventoryCrafting grid = new InventoryCrafting(new Container() {
         public boolean canInteractWith(EntityPlayer p) {
            return true;
         }
      }, 3, 3);
      require(!OreDictionary.getOres("plateIron").isEmpty(), "plateIron missing");

      for (int i : new int[]{0, 2, 6, 8}) {
         grid.setInventorySlotContents(i, ((ItemStack)OreDictionary.getOres("plateIron").get(0)).copy());
      }

      grid.setInventorySlotContents(1, new ItemStack(Items.flint_and_steel));

      for (int i : new int[]{3, 5}) {
         grid.setInventorySlotContents(i, IEParts.stack("component_steel"));
      }

      grid.setInventorySlotContents(4, IEParts.stack("fluid_placer"));
      grid.setInventorySlotContents(7, new ItemStack(IEContent.blockFluidPipe, 1, 0));
      ItemStack recipe = CraftingManager.getInstance().findMatchingRecipe(grid, w);
      require(recipe != null && recipe.getItem() == Item.getItemFromBlock(PetroleumFlarestackContent.BLOCK_FLARESTACK), "survival recipe");
      FakePlayer p = player(w);
      place(w, p, recipe, 100079, 100000);
      TileEntityFlarestack t = tile(w);
      require(t.complete() && w.getTileEntity(100079, 81, 100000) == null, "two-cell ownership");
      require(
         t.fill(ForgeDirection.UP, fuel(250), true) == 0 && t.fill(ForgeDirection.DOWN, new FluidStack(FluidRegistry.WATER, 250), true) == 0,
         "port or whitelist bypass"
      );
      require(t.fill(ForgeDirection.DOWN, fuel(1000), false) == 250 && t.getAmount() == 0, "fill simulation");
      require(w.setBlock(100079, 79, 100000, IEContent.blockFluidPipe, 0, 3), "native pipe placement");
      TileEntityFluidPipe pipe = (TileEntityFluidPipe)w.getTileEntity(100079, 79, 100000);
      int accepted = pipe.fill(ForgeDirection.DOWN, fuel(1000), true);
      require(accepted > 0 && t.getAmount() == accepted, "native pipe exact admission");
      int remaining = 250 - accepted;
      require(t.fill(ForgeDirection.DOWN, fuel(remaining), true) == remaining, "tank completion");
      OwnedPlacementProbe.verify(w, p, t.packedStack(), 2);
      w.setBlockToAir(100079, 79, 100000);
      step(w, t);
      require(t.getAmount() == 250 && !t.isActive(), "default no-signal disposal");
      p.inventory.setInventorySlotContents(0, IEParts.stack("hammer"));
      p.setPosition(100179.0, 80.0, 100000.0);
      require(!PetroleumFlarestackContent.BLOCK_FLARESTACK.onBlockActivated(w, 100079, 81, 100000, p, 1, 0.5F, 0.5F, 0.5F), "distance authority");
      p.setPosition(100079.5, 80.0, 100002.0);
      require(
         PetroleumFlarestackContent.BLOCK_FLARESTACK.onBlockActivated(w, 100079, 81, 100000, p, 1, 0.5F, 0.5F, 0.5F) && t.isInverted(), "upper hammer inversion"
      );
      ImmersivePetroleum.logger.info("FLARESTACK_SURVIVAL_PASS recipe=true twoCells=true pipeAccepted={} retained=250 inverted=true", new Object[]{accepted});
   }

   private static void verifyBreak(WorldServer w) {
      TileEntityFlarestack t = tile(w);
      require(t.complete() && t.getAmount() == 250 && t.isInverted(), "persistent state");
      FakePlayer p = player(w);
      boolean enabled = PetroleumConfig.enableFlarestack;

      try {
         PetroleumConfig.enableFlarestack = false;
         step(w, t);
         require(t.getAmount() == 250 && !t.isActive(), "disabled config consumed fuel");
      } finally {
         PetroleumConfig.enableFlarestack = enabled;
      }

      require(t.invert(p), "analog fixture inversion");
      require(
         w.setBlock(100078, 79, 100000, Blocks.stone, 0, 2) && w.setBlock(100078, 80, 100000, Blocks.redstone_wire, 0, 2),
         "analog fixture"
      );
      NBTTagCompound full = new NBTTagCompound();
      t.writeToNBT(full);
      int[] amounts = new int[]{0, 16, 33, 50, 66, 83, 100, 116, 133, 150, 166, 183, 200, 216, 233, 250};

      for (int strength = 0; strength <= 15; strength++) {
         t.readFromNBT(full);
         w.setBlockMetadataWithNotify(100078, 80, 100000, strength, 2);
         require(w.getStrongestIndirectPower(100079, 80, 100000) == strength, "native analog fixture strength " + strength);
         step(w, t);
         require(t.getAmount() == 250 - amounts[strength] && t.isActive() == strength > 0, "analog amount " + strength);
      }

      w.setBlockToAir(100078, 80, 100000);
      w.setBlockToAir(100078, 79, 100000);
      t.readFromNBT(full);
      require(t.invert(p), "hazard inversion");
      FlarestackProbe.Victim victim = new FlarestackProbe.Victim(w, t, false);
      FlarestackProbe.Victim immune = new FlarestackProbe.Victim(w, t, true);
      victim.setPosition(100079.5, 81.0, 100000.5);
      immune.setPosition(100079.5, 81.0, 100000.5);
      require(w.spawnEntityInWorld(victim) && w.spawnEntityInWorld(immune), "damage fixture spawn");

      try {
         w.getWorldInfo().incrementTotalWorldTime((w.getTotalWorldTime() / 10L + 1L) * 10L);
         t.updateEntity();
         require(t.getAmount() == 0 && victim.damage == 6.0F && victim.reentry == 0 && immune.damage == 0.0F, "damage, immune or reentry mismatch");
      } finally {
         victim.setDead();
         immune.setDead();
         w.removeEntity(victim);
         w.removeEntity(immune);
      }

      t.readFromNBT(full);
      t.fill(ForgeDirection.DOWN, fuel(250), true);
      FlarestackProbe.CancelDrop cancel = new FlarestackProbe.CancelDrop(w);
      MinecraftForge.EVENT_BUS.register(cancel);

      try {
         require(
            !PetroleumFlarestackContent.BLOCK_FLARESTACK.removedByPlayer(w, p, 100079, 81, 100000, true) && t.complete() && t.getAmount() == 250,
            "cancelled upper break lost owner"
         );
      } finally {
         MinecraftForge.EVENT_BUS.unregister(cancel);
      }

      require(PetroleumFlarestackContent.BLOCK_FLARESTACK.removedByPlayer(w, p, 100079, 81, 100000, true), "upper break retry");
      require(w.isAirBlock(100079, 80, 100000) && w.isAirBlock(100079, 81, 100000) && dropped(w) != null, "column restoration");
      require(t.prepareBreak(p) && dropped(w) != null, "duplicate publication");
      ImmersivePetroleum.logger.info("FLARESTACK_DISPOSAL_PASS analogLevels=16 damage=6 immune=true reentry=0 canceledUpperBreak=true packed=250 duplicate=0");
   }

   private static void verifyReform(WorldServer w) {
      EntityItem item = dropped(w);
      require(item != null, "persisted packed item missing");
      ItemStack packed = item.getEntityItem().copy();
      FakePlayer p = player(w);
      place(w, p, packed, 100079, 100000);
      item.setDead();
      w.removeEntity(item);
      TileEntityFlarestack t = tile(w);
      require(t.getAmount() == 250 && !t.isInverted() && t.complete(), "packed state restart");
      FluidStack view = t.getTankInfo(ForgeDirection.DOWN)[0].fluid;
      view.amount = 1;
      require(t.getAmount() == 250, "tank info leaked mutable owner");
      FluidStack simulated = t.drain(ForgeDirection.DOWN, 100, false);
      require(simulated.amount == 100 && t.getAmount() == 250, "drain simulation");
      require(t.drain(ForgeDirection.DOWN, 100, true).amount == 100 && t.getAmount() == 150, "exact external drain");
      NBTTagCompound corrupt = new NBTTagCompound();
      t.writeToNBT(corrupt);
      corrupt.getCompoundTag("flareState").setInteger("schema", 999);
      corrupt.getCompoundTag("flareState").setString("future", "preserve exactly");
      t.readFromNBT(corrupt);
      require(
         t.isQuarantined() && t.fill(ForgeDirection.DOWN, fuel(100), true) == 0 && t.drain(ForgeDirection.DOWN, 100, true) == null,
         "future state capability bypass"
      );
      require(PetroleumFlarestackContent.BLOCK_FLARESTACK.removedByPlayer(w, p, 100079, 80, 100000, true), "quarantine master break");
      EntityItem recovery = dropped(w);
      require(
         recovery != null && recovery.getEntityItem().getTagCompound().getCompoundTag("flarestack").equals(corrupt.getCompoundTag("flareState")),
         "raw payload changed"
      );
      int bx = 140014;
      int bz = 140008;
      w.getChunkFromChunkCoords(bx >> 4, bz >> 4);
      require(!w.getChunkProvider().chunkExists(bx + 2 >> 4, bz >> 4), "boundary preloaded");
      place(w, p, new ItemStack(PetroleumFlarestackContent.BLOCK_FLARESTACK), bx, bz);
      TileEntityFlarestack boundary = (TileEntityFlarestack)w.getTileEntity(bx, 80, bz);
      p.setPosition(bx + 0.5, 80.0, bz + 2);
      require(boundary.fill(ForgeDirection.DOWN, fuel(250), true) == 250 && boundary.invert(p), "boundary fixture");
      step(w, boundary);
      require(boundary.getAmount() == 250 && !w.getChunkProvider().chunkExists(bx + 2 >> 4, bz >> 4), "power query force-loaded chunk");
      w.getChunkFromChunkCoords(bx + 2 >> 4, bz >> 4);
      step(w, boundary);
      require(boundary.getAmount() == 0 && boundary.isActive(), "boundary did not resume");
      NBTTagCompound runtimeEnvelope = new NBTTagCompound();
      boundary.writeToNBT(runtimeEnvelope);
      runtimeEnvelope.setString("futureRuntimeOwner", "opaque-runtime");
      boundary.readFromNBT(runtimeEnvelope);
      require(
         boundary.isQuarantined() && boundary.fill(ForgeDirection.DOWN, fuel(100), true) == 0 && boundary.drain(ForgeDirection.DOWN, 100, true) == null,
         "future runtime envelope capability bypass"
      );
      NBTTagCompound preserved = new NBTTagCompound();
      boundary.writeToNBT(preserved);
      require(
         preserved.hasKey("invalidEnvelope", 10) && preserved.getCompoundTag("invalidEnvelope").equals(runtimeEnvelope),
         "future runtime envelope changed on save"
      );
      ItemStack opaque = boundary.packedStack();
      require(
         opaque.hasTagCompound()
            && opaque.getTagCompound().hasKey("invalidEnvelope", 10)
            && opaque.getTagCompound().getCompoundTag("invalidEnvelope").equals(runtimeEnvelope),
         "future runtime envelope changed in packed item"
      );
      w.setBlockToAir(bx, 81, bz);
      w.setBlockToAir(bx, 80, bz);
      ImmersivePetroleum.logger
         .info(
            "FLARESTACK_RECOVERY_PASS packedRestart=250 drained=100 rawExact=true runtimeEnvelopeExact=true masterBreak=true boundaryChunkLoads=0 resumed=true"
         );
   }

   private static EntityItem dropped(WorldServer w) {
      List<?> list = w.getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(100076.0, 77.0, 99997.0, 100083.0, 84.0, 100004.0));
      EntityItem found = null;

      for (Object raw : list) {
         EntityItem e = (EntityItem)raw;
         if (!e.isDead && e.getEntityItem().getItem() == Item.getItemFromBlock(PetroleumFlarestackContent.BLOCK_FLARESTACK)) {
            require(found == null && e.getEntityItem().stackSize == 1, "duplicate packed items");
            found = e;
         }
      }

      return found;
   }

   private static void require(boolean condition, String message) {
      if (!condition) {
         throw new IllegalStateException("FLARESTACK_PROBE_FAIL " + message);
      }
   }

   public static final class CancelDrop {
      private final World world;

      public CancelDrop(World world) {
         this.world = world;
      }

      @SubscribeEvent
      public void onJoin(EntityJoinWorldEvent event) {
         if (event.world == this.world
            && event.entity instanceof EntityItem
            && ((EntityItem)event.entity).getEntityItem().getItem() == Item.getItemFromBlock(PetroleumFlarestackContent.BLOCK_FLARESTACK)) {
            event.setCanceled(true);
         }
      }
   }

   public static final class Victim extends Entity {
      private final TileEntityFlarestack owner;
      float damage;
      int reentry;

      public Victim(World world, TileEntityFlarestack owner, boolean immune) {
         super(world);
         this.owner = owner;
         this.isImmuneToFire = immune;
         this.setSize(0.5F, 0.5F);
      }

      protected void entityInit() {
      }

      protected void readEntityFromNBT(NBTTagCompound n) {
      }

      protected void writeEntityToNBT(NBTTagCompound n) {
      }

      public boolean attackEntityFrom(DamageSource source, float amount) {
         this.damage += amount;
         FluidStack drained = this.owner.drain(ForgeDirection.DOWN, 250, true);
         if (drained != null) {
            this.reentry = this.reentry + drained.amount;
         }

         this.reentry = this.reentry + this.owner.fill(ForgeDirection.DOWN, FlarestackProbe.fuel(250), true);
         this.owner.updateEntity();
         return true;
      }
   }
}
