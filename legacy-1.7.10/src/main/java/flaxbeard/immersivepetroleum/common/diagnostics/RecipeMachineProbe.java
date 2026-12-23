package flaxbeard.immersivepetroleum.common.diagnostics;

import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.compat.recipes.PetroleumRecipeCompatibility;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationMaterials;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStructure;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterMaterials;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterStructure;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockDistillationTower;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockHydrotreater;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;
import flaxbeard.immersivepetroleum.common.tile.TileEntityHydrotreater;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class RecipeMachineProbe {
   private static final int DX = 112064;
   private static final int HX = 112096;
   private static final int Y = 80;
   private static final int Z = 112064;
   private static final ForgeDirection NORTH = ForgeDirection.NORTH;

   private RecipeMachineProbe() {
   }

   public static void write(WorldServer world) {
      load(world);
      require(PetroleumRecipeCompatibility.distillation().findForInput("water") != null, "script tower recipe missing");
      require(PetroleumRecipeCompatibility.hydrotreater().find("water") != null, "script hydro recipe missing");

      for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
         DistillationStructure.WorldPos p = d(entry.getPos());
         require(world.isAirBlock(p.x, p.y, p.z), "tower fixture occupied");
         require(
            IEParts.place(world, p.x, p.y, p.z, DistillationMaterials.getBlock(entry.getComponent()), DistillationMaterials.getWorldMeta(entry.getComponent()), 3
            ),
            "tower material placement"
         );
      }

      for (HydrotreaterStructure.Entry entry : HydrotreaterStructure.getEntries()) {
         HydrotreaterStructure.WorldPos p = h(entry.getPos());
         require(world.isAirBlock(p.x, p.y, p.z), "hydro fixture occupied");
         require(
            IEParts.place(world, p.x, p.y, p.z, HydrotreaterMaterials.getBlock(entry.getComponent()), HydrotreaterMaterials.getWorldMeta(entry.getComponent()), 3
            ),
            "hydro material placement"
         );
      }

      DistillationStructure.WorldPos dt = d(DistillationStructure.TRIGGER);
      HydrotreaterStructure.WorldPos ht = h(HydrotreaterStructure.TRIGGER);
      require(MultiblockDistillationTower.INSTANCE.createStructure(world, dt.x, dt.y, dt.z, 0, null), "tower formation");
      require(MultiblockHydrotreater.INSTANCE.createStructure(world, ht.x, ht.y, ht.z, 0, null), "hydro formation");
      verifyOwnership(world);
      putChest(world, true);
      putChest(world, false);
      require(
         dp(world, DistillationStructure.FLUID_IN)
               .fill(DistillationStructure.relativeLeft(NORTH, false), new FluidStack(FluidRegistry.getFluid("water"), 100), true)
            == 100,
         "tower scripted input"
      );
      require(
         hp(world, HydrotreaterStructure.FLUID_IN).fill(ForgeDirection.SOUTH, new FluidStack(FluidRegistry.getFluid("water"), 100), true) == 100,
         "hydro scripted input"
      );
      require(dp(world, DistillationStructure.ENERGY_IN).receiveEnergy(ForgeDirection.UP, 100, false) == 100, "tower RF");
      require(hp(world, HydrotreaterStructure.ENERGY_IN).receiveEnergy(ForgeDirection.UP, 100, false) == 100, "hydro RF");
      TileEntityDistillationTower tower = dp(world, DistillationStructure.MASTER);
      TileEntityHydrotreater hydro = hp(world, HydrotreaterStructure.MASTER);

      for (int i = 0; i < 2; i++) {
         tower.updateEntity();
         hydro.updateEntity();
      }

      assertHalf(tower, hydro);
      require(countItems(chest(world, true)) == 0 && countItems(chest(world, false)) == 0, "premature outputs");
      ImmersivePetroleum.logger.info("RECIPE_MACHINE_WRITE_PASS formed=2 progress=2 inputWater=200 RFremaining=120 snapshots=true");
   }

   public static void finishWithoutScript(WorldServer world) {
      load(world);
      verifyOwnership(world);
      require(PetroleumRecipeCompatibility.distillation().findForInput("water") == null, "tower script unexpectedly active after restart");
      require(PetroleumRecipeCompatibility.hydrotreater().find("water") == null, "hydro script unexpectedly active after restart");
      TileEntityDistillationTower tower = dp(world, DistillationStructure.MASTER);
      TileEntityHydrotreater hydro = hp(world, HydrotreaterStructure.MASTER);
      assertHalf(tower, hydro);
      require(hydro.getTarget() == 5, "GUI lost admitted snapshot duration");

      for (int i = 0; i < 3; i++) {
         tower.updateEntity();
         hydro.updateEntity();
      }

      require(!tower.isTransactionQuarantined() && !hydro.isTransactionQuarantined(), "completed process quarantined");
      require(tower.energyStorage.getEnergyStored() == 0 && hydro.getEnergyStored() == 0, "script process energy differs");
      require(tower.getFluidState().getInputAmount() == 0 && hydro.getTankAmount(0) == 0, "script input not consumed exactly");
      require(tower.getFluidState().getOutputAmount("water") == 40 && hydro.getTankAmount(2) == 40, "script outputs differ");
      require(countItems(chest(world, true)) == 1 && countItems(chest(world, false)) == 2, "script byproduct accounting");
      require(hydro.getPendingItemCount() == 0, "hydro pending output not delivered");
      ImmersivePetroleum.logger.info("RECIPE_MACHINE_RESTART_PASS formed=2 inputWater=200 outputWater=80 stone=3 energy=200 snapshots=true scriptsAbsent=true");
   }

   public static void verifyAfterRecipeReplacement(WorldServer world) {
      verifyOwnership(world);
      TileEntityDistillationTower tower = dp(world, DistillationStructure.MASTER);
      TileEntityHydrotreater hydro = hp(world, HydrotreaterStructure.MASTER);
      assertHalf(tower, hydro);
      require(
         PetroleumRecipeCompatibility.distillation().findForInput("water").getTotalFluidOutput() == 70
            && PetroleumRecipeCompatibility.hydrotreater().find("water").outputAmount == 70,
         "replacement catalogs not active"
      );
      NBTTagCompound t = new NBTTagCompound();
      NBTTagCompound h = new NBTTagCompound();
      tower.writeToNBT(t);
      hydro.writeToNBT(h);
      NBTTagCompound tc = t.getCompoundTag("machineState").getCompoundTag("process").getCompoundTag("contract");
      NBTTagCompound hc = h.getCompoundTag("machineState").getCompoundTag("core").getCompoundTag("recipeContract");
      require(
         tc.getInteger("ticks") == 5
            && tc.getInteger("energy") == 100
            && tc.getTagList("outputs", 10).getCompoundTagAt(0).getInteger("amount") == 40
            && "minecraft:stone".equals(tc.getTagList("items", 10).getCompoundTagAt(0).getString("item")),
         "tower admitted contract changed"
      );
      require(
         hc.getInteger("ticks") == 5
            && hc.getInteger("energy") == 100
            && hc.getInteger("outputAmount") == 40
            && hc.getInteger("itemCount") == 2
            && "minecraft:stone".equals(hc.getString("item")),
         "hydro admitted contract changed"
      );
      ImmersivePetroleum.logger.info("RECIPE_REPLACEMENT_SNAPSHOT_PASS catalogOutput=70 queuedOutput=40 queuedTicks=5 progress=2");
   }

   private static void assertHalf(TileEntityDistillationTower tower, TileEntityHydrotreater hydro) {
      NBTTagCompound saved = new NBTTagCompound();
      tower.writeToNBT(saved);
      NBTTagCompound state = saved.getCompoundTag("machineState");
      require(
         state.getInteger("schema") == 2
            && state.getCompoundTag("process").getInteger("tick") == 2
            && state.getCompoundTag("process").hasKey("contract", 10),
         "tower queued contract missing"
      );
      require(hydro.getProgress() == 2 && hydro.getTarget() == 5, "hydro queued contract missing");
      require(tower.energyStorage.getEnergyStored() == 60 && hydro.getEnergyStored() == 60, "half process RF");
      require(tower.getFluidState().getInputAmount() == 100 && hydro.getTankAmount(0) == 100, "half process inputs");
      require(!tower.isTransactionQuarantined() && !hydro.isTransactionQuarantined(), "half process quarantined");
   }

   private static void load(WorldServer world) {
      require(world != null, "missing world");

      for (int x = 7003; x <= 7006; x++) {
         for (int z = 7003; z <= 7004; z++) {
            world.getChunkFromChunkCoords(x, z);
         }
      }
   }

   private static DistillationStructure.WorldPos d(DistillationStructure.LocalPos pos) {
      return DistillationStructure.toWorld(112064, 80, 112064, NORTH, false, pos);
   }

   private static HydrotreaterStructure.WorldPos h(HydrotreaterStructure.LocalPos pos) {
      return HydrotreaterStructure.toWorld(112096, 80, 112064, NORTH, false, pos);
   }

   private static TileEntityDistillationTower dp(WorldServer world, DistillationStructure.LocalPos local) {
      DistillationStructure.WorldPos p = d(local);
      TileEntity tile = world.getTileEntity(p.x, p.y, p.z);
      require(tile instanceof TileEntityDistillationTower, "missing tower part");
      return (TileEntityDistillationTower)tile;
   }

   private static TileEntityHydrotreater hp(WorldServer world, HydrotreaterStructure.LocalPos local) {
      HydrotreaterStructure.WorldPos p = h(local);
      TileEntity tile = world.getTileEntity(p.x, p.y, p.z);
      require(tile instanceof TileEntityHydrotreater, "missing hydro part");
      return (TileEntityHydrotreater)tile;
   }

   private static void verifyOwnership(WorldServer world) {
      TileEntityDistillationTower tower = dp(world, DistillationStructure.MASTER);
      TileEntityHydrotreater hydro = hp(world, HydrotreaterStructure.MASTER);

      for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
         TileEntityDistillationTower tile = dp(world, entry.getPos());
         require(tile.formed && tile.master() == tower && tile.getFacing() == NORTH && !tile.mirrored, "tower ownership");
      }

      for (HydrotreaterStructure.Entry entry : HydrotreaterStructure.getEntries()) {
         TileEntityHydrotreater tile = hp(world, entry.getPos());
         require(tile.isFormed() && tile.master() == hydro && tile.getFacing() == NORTH && !tile.isMirrored(), "hydro ownership");
      }
   }

   private static int[] outputPosition(boolean tower) {
      ForgeDirection side = DistillationStructure.relativeLeft(NORTH, false).getOpposite();
      if (tower) {
         DistillationStructure.WorldPos p = d(DistillationStructure.ITEM_OUT);
         return new int[]{p.x + side.offsetX, p.y, p.z + side.offsetZ};
      } else {
         HydrotreaterStructure.WorldPos p = h(HydrotreaterStructure.ITEM_OUT);
         return new int[]{p.x + side.offsetX, p.y, p.z + side.offsetZ};
      }
   }

   private static void putChest(WorldServer world, boolean tower) {
      int[] p = outputPosition(tower);
      require(world.isAirBlock(p[0], p[1], p[2]), "output occupied");
      require(world.setBlock(p[0], p[1], p[2], Blocks.chest, 0, 3), "output chest placement");
   }

   private static TileEntityChest chest(WorldServer world, boolean tower) {
      int[] p = outputPosition(tower);
      TileEntity tile = world.getTileEntity(p[0], p[1], p[2]);
      require(tile instanceof TileEntityChest, "output chest missing");
      return (TileEntityChest)tile;
   }

   private static int countItems(TileEntityChest chest) {
      int count = 0;

      for (int i = 0; i < chest.getSizeInventory(); i++) {
         ItemStack item = chest.getStackInSlot(i);
         if (item != null) {
            require(item.getItem() == Item.getItemFromBlock(Blocks.stone) && item.getItemDamage() == 0, "unexpected output item");
            count += item.stackSize;
         }
      }

      return count;
   }

   private static void require(boolean valid, String message) {
      if (!valid) {
         throw new IllegalStateException("Recipe machine probe: " + message);
      }
   }
}
