package flaxbeard.immersivepetroleum.common.compat.refinery;

import blusunrize.immersiveengineering.api.energy.DieselHandler;
import blusunrize.immersiveengineering.api.energy.DieselHandler.RefineryRecipe;
import blusunrize.immersiveengineering.common.Config;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityRefinery;
import blusunrize.immersiveengineering.common.gui.ContainerRefinery;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluids;
import flaxbeard.immersivepetroleum.common.fluids.world.BlockPetroleumFluid;
import flaxbeard.immersivepetroleum.common.fluids.world.PetroleumWorldFluids;
import java.util.List;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.init.Items;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

public final class CatalystRefineryProbe {
   public static final String PROPERTY = "immersivepetroleum.catalystRefineryProbe";
   private static final int X = 181200;
   private static final int Y = 90;
   private static final int Z = 181200;
   private static final String DATA = "immersivepetroleum_catalyst_refinery_probe";

   private CatalystRefineryProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.catalystRefineryProbe", "").trim();
      if (!mode.isEmpty()) {
         WorldServer world = server.worldServerForDimension(0);
         world.getChunkFromBlockCoords(181200, 181200);
         if ("write".equals(mode)) {
            write(world);
         } else {
            if (!"verify".equals(mode)) {
               throw new IllegalArgumentException("Unknown catalyst Refinery probe mode: " + mode);
            }

            verify(world);
         }

         world.perWorldStorage.saveAllData();
         ImmersivePetroleum.logger.info("CATALYST_REFINERY_PROBE_PASS mode={}", new Object[]{mode});
         server.initiateShutdown();
      }
   }

   private static void write(WorldServer world) {
      PetroleumCatalystRefinery.registerRecipes();
      verifyFluid(world);
      verifyCatalog();
      TileEntityRefinery tile = tile(world, 181200);
      verifyContainer(world, tile);
      ItemStack redstone = new ItemStack(Items.redstone, 3);
      ItemStack constantan = constantanPlate();
      processGasoline(tile);
      processPhenol(tile, redstone);
      processAcetaldehyde(tile, constantan, true);
      processAcetaldehyde(tile, constantan, false);
      verifyNativeRecipe(tile);
      clear(tile);
      tile.inventory[6] = constantan.copy();
      tile.tank0.setFluid(new FluidStack(required("petroleum_gas"), 7));
      tile.energyStorage.setEnergyStored(1234);
      NBTTagCompound snapshot = new NBTTagCompound();
      tile.writeCustomNBT(snapshot, false);
      CatalystRefineryProbe.Journal journal = new CatalystRefineryProbe.Journal("immersivepetroleum_catalyst_refinery_probe");
      journal.snapshot = (NBTTagCompound)snapshot.copy();
      world.perWorldStorage.setData("immersivepetroleum_catalyst_refinery_probe", journal);
      journal.markDirty();
      remove(world, tile);
      ImmersivePetroleum.logger.info("CATALYST_REFINERY_WRITE_PASS recipes=3 slot=7 gasoline=80 phenol=240 acetaldehyde=120 catalystPersistent=true");
   }

   private static void verify(WorldServer world) {
      PetroleumCatalystRefinery.registerRecipes();
      verifyCatalog();
      CatalystRefineryProbe.Journal journal = (CatalystRefineryProbe.Journal)world.perWorldStorage
         .loadData(CatalystRefineryProbe.Journal.class, "immersivepetroleum_catalyst_refinery_probe");
      require(journal != null && journal.snapshot != null, "persisted Refinery journal missing");
      TileEntityRefinery restored = tile(world, 181208);
      restored.readCustomNBT((NBTTagCompound)journal.snapshot.copy(), false);
      require(restored.inventory.length == 7, "seventh inventory cell lost on reload");
      require(sameItem(restored.inventory[6], constantanPlate()), "catalyst stack lost on reload");
      require(restored.energyStorage.getEnergyStored() == 1234, "energy lost on reload");
      require(restored.tank0.getFluidAmount() == 7 && "petroleum_gas".equals(restored.tank0.getFluid().getFluid().getName()), "input tank lost on reload");
      processAcetaldehyde(restored, constantanPlate(), false);
      remove(world, restored);
      ImmersivePetroleum.logger.info("CATALYST_REFINERY_RESTART_PASS slot=7 energy=1234 tank=7 recipeCatalogStable=true oppositeTank=true");
   }

   private static void verifyFluid(WorldServer world) {
      Fluid fluid = required("acetaldehyde");
      require(fluid.getDensity() == 788 && fluid.getViscosity() == 210, "Acetaldehyde physical properties");
      require(PetroleumFluids.getByRegistryName("acetaldehyde") != null, "Acetaldehyde proxy registry ownership");
      BlockPetroleumFluid block = PetroleumWorldFluids.block("acetaldehyde");
      require(block != null && PetroleumWorldFluids.bucket("acetaldehyde") != null, "Acetaldehyde block/bucket registration");
      EntityPig pig = new EntityPig(world);
      pig.setPosition(181200.5, 90.0, 181200.5);
      block.onEntityCollidedWithBlock(world, 181200, 90, 181200, pig);
      PotionEffect effect = pig.getActivePotionEffect(Potion.confusion);
      require(effect != null && effect.getDuration() == 70 && effect.getAmplifier() == 0, "Acetaldehyde confusion effect");
      ImmersivePetroleum.logger.info("CATALYST_REFINERY_FLUID_PASS name=acetaldehyde density=788 viscosity=210 confusion=70 bucket=true");
   }

   private static void verifyCatalog() {
      RefineryRecipe gasoline = PetroleumCatalystRefinery.gasolineRecipe();
      RefineryRecipe phenol = PetroleumCatalystRefinery.phenolRecipe();
      RefineryRecipe acetaldehyde = PetroleumCatalystRefinery.acetaldehydeRecipe();
      require(gasoline != null && phenol != null && acetaldehyde != null, "modern Refinery catalog not registered");
      require(signatureCount(gasoline) == 1 && signatureCount(phenol) == 1 && signatureCount(acetaldehyde) == 1, "duplicate modern Refinery recipe");
      require(!OreDictionary.getOres("plateConstantan").isEmpty(), "plateConstantan missing");
   }

   private static void verifyContainer(WorldServer world, TileEntityRefinery tile) {
      require(tile.inventory.length == 7, "Refinery inventory was not expanded to seven slots");
      FakePlayer player = FakePlayerFactory.getMinecraft(world);
      ContainerRefinery container = new ContainerRefinery(player.inventory, tile);
      require(container.inventorySlots.size() == 43, "Refinery container slot count");
      Slot catalyst = container.getSlot(6);
      require(catalyst.getSlotIndex() == 6 && catalyst.xDisplayPosition == 73 && catalyst.yDisplayPosition == 26, "catalyst slot geometry");
      require(
         catalyst.isItemValid(new ItemStack(Items.stick)) && catalyst.isItemValid(new ItemStack(Items.redstone)),
         "catalyst GUI slot filtered items"
      );
      ImmersivePetroleum.logger.info("CATALYST_REFINERY_GUI_PASS slots=7 catalystIndex=6 x=73 y=26 unrestricted=true");
   }

   private static void processGasoline(TileEntityRefinery tile) {
      clear(tile);
      tile.inventory[6] = new ItemStack(Items.stick);
      tile.tank0.setFluid(stack("naphtha", 15));
      tile.tank1.setFluid(stack("benzol", 10));
      tile.energyStorage.setEnergyStored(1000);
      require(tile.getRecipe(true) == PetroleumCatalystRefinery.gasolineRecipe(), "Gasoline recipe lookup");
      tile.updateEntity();
      require(tile.energyStorage.getEnergyStored() == 920, "Gasoline energy cost");
      require(emptyInputs(tile) && output(tile, "gasoline", 25), "Gasoline material accounting");
      require(tile.inventory[6] != null && tile.inventory[6].getItem() == Items.stick, "Gasoline changed irrelevant catalyst slot");
   }

   private static void processPhenol(TileEntityRefinery tile, ItemStack catalyst) {
      clear(tile);
      tile.tank0.setFluid(stack("benzol", 5));
      tile.tank1.setFluid(stack("petroleum_gas", 5));
      tile.energyStorage.setEnergyStored(1000);
      require(tile.getRecipe(true) == null, "Phenol accepted without catalyst");
      tile.inventory[6] = new ItemStack(Items.stick);
      require(tile.getRecipe(true) == null, "Phenol accepted wrong catalyst");
      tile.inventory[6] = catalyst.copy();
      ItemStack before = tile.inventory[6].copy();
      require(tile.getRecipe(true) == PetroleumCatalystRefinery.phenolRecipe(), "Phenol recipe lookup");
      tile.updateEntity();
      require(tile.energyStorage.getEnergyStored() == 760, "Phenol energy cost");
      require(emptyInputs(tile) && output(tile, "creosote", 10), "Phenol material accounting");
      require(sameItem(before, tile.inventory[6]), "Phenol catalyst was consumed or mutated");
   }

   private static void processAcetaldehyde(TileEntityRefinery tile, ItemStack catalyst, boolean left) {
      clear(tile);
      tile.tank0.setFluid(stack("petroleum_gas", 15));
      tile.tank1.setFluid(stack("petroleum_gas", 15));
      tile.inventory[6] = catalyst.copy();
      require(tile.getRecipe(true) == null, "single-input recipe accepted two occupied tanks");
      clear(tile);
      if (left) {
         tile.tank0.setFluid(stack("petroleum_gas", 15));
      } else {
         tile.tank1.setFluid(stack("petroleum_gas", 15));
      }

      tile.inventory[6] = new ItemStack(Items.redstone);
      require(tile.getRecipe(true) == null, "Acetaldehyde accepted wrong catalyst");
      tile.inventory[6] = catalyst.copy();
      tile.energyStorage.setEnergyStored(1000);
      ItemStack before = tile.inventory[6].copy();
      require(tile.getRecipe(true) == PetroleumCatalystRefinery.acetaldehydeRecipe(), "Acetaldehyde recipe lookup side=" + left);
      tile.updateEntity();
      require(tile.energyStorage.getEnergyStored() == 880, "Acetaldehyde energy cost");
      require(emptyInputs(tile) && output(tile, "acetaldehyde", 15), "Acetaldehyde material accounting side=" + left);
      require(sameItem(before, tile.inventory[6]), "Acetaldehyde catalyst was consumed or mutated");
   }

   private static void verifyNativeRecipe(TileEntityRefinery tile) {
      RefineryRecipe nativeRecipe = null;

      for (RefineryRecipe candidate : DieselHandler.refineryList) {
         if (candidate != PetroleumCatalystRefinery.gasolineRecipe()
            && candidate != PetroleumCatalystRefinery.phenolRecipe()
            && candidate != PetroleumCatalystRefinery.acetaldehydeRecipe()
            && candidate.input0 != null
            && candidate.input1 != null
            && candidate.input0.amount > 0
            && candidate.input1.amount > 0) {
            nativeRecipe = candidate;
            break;
         }
      }

      require(nativeRecipe != null, "no native IE Refinery recipe available");
      clear(tile);
      tile.tank0.setFluid(nativeRecipe.input0.copy());
      tile.tank1.setFluid(nativeRecipe.input1.copy());
      tile.inventory[6] = new ItemStack(Items.stick);
      tile.energyStorage.setEnergyStored(1000);
      ItemStack before = tile.inventory[6].copy();
      require(tile.getRecipe(true) == nativeRecipe, "native IE Refinery recipe was shadowed");
      int cost = Config.getInt("refinery_consumption");
      tile.updateEntity();
      require(tile.energyStorage.getEnergyStored() == 1000 - cost, "native IE Refinery energy contract changed");
      require(emptyInputs(tile) && sameFluidAmount(tile.tank2.getFluid(), nativeRecipe.output), "native IE Refinery material accounting changed");
      require(sameItem(before, tile.inventory[6]), "native recipe mutated catalyst slot");
      ImmersivePetroleum.logger.info("CATALYST_REFINERY_NATIVE_PASS energy={} catalystIgnored=true", new Object[]{cost});
   }

   private static TileEntityRefinery tile(WorldServer world, int x) {
      world.getChunkFromBlockCoords(x, 181200);
      TileEntityRefinery tile = new TileEntityRefinery();
      tile.formed = true;
      tile.pos = 17;
      tile.facing = 3;
      tile.computerControlled = true;
      tile.computerOn = true;
      world.setTileEntity(x, 90, 181200, tile);
      require(tile.inventory != null && tile.inventory.length == 7, "runtime Refinery constructor was not transformed");
      return tile;
   }

   private static void remove(WorldServer world, TileEntityRefinery tile) {
      world.removeTileEntity(tile.xCoord, tile.yCoord, tile.zCoord);
      tile.invalidate();
   }

   private static void clear(TileEntityRefinery tile) {
      tile.tank0.setFluid(null);
      tile.tank1.setFluid(null);
      tile.tank2.setFluid(null);
      tile.energyStorage.setEnergyStored(0);

      for (int i = 0; i < tile.inventory.length; i++) {
         tile.inventory[i] = null;
      }
   }

   private static boolean emptyInputs(TileEntityRefinery tile) {
      return tile.tank0.getFluidAmount() == 0 && tile.tank1.getFluidAmount() == 0;
   }

   private static boolean output(TileEntityRefinery tile, String fluid, int amount) {
      FluidStack output = tile.tank2.getFluid();
      return output != null && output.amount == amount && fluid.equals(output.getFluid().getName());
   }

   private static FluidStack stack(String fluid, int amount) {
      return new FluidStack(required(fluid), amount);
   }

   private static Fluid required(String name) {
      Fluid fluid = FluidRegistry.getFluid(name);
      if (fluid == null) {
         throw new IllegalStateException("Probe fluid missing: " + name);
      } else {
         return fluid;
      }
   }

   private static ItemStack constantanPlate() {
      List<ItemStack> plates = OreDictionary.getOres("plateConstantan");
      require(!plates.isEmpty(), "plateConstantan OreDictionary entry missing");
      ItemStack stack = plates.get(0).copy();
      stack.stackSize = 2;
      return stack;
   }

   private static int signatureCount(RefineryRecipe expected) {
      int count = 0;

      for (RefineryRecipe candidate : DieselHandler.refineryList) {
         if (sameSignature(candidate, expected)) {
            count++;
         }
      }

      return count;
   }

   private static boolean sameSignature(RefineryRecipe left, RefineryRecipe right) {
      return left != null && right != null && sameFluidAmount(left.output, right.output)
         ? sameFluidAmount(left.input0, right.input0) && sameFluidAmount(left.input1, right.input1)
            || sameFluidAmount(left.input0, right.input1) && sameFluidAmount(left.input1, right.input0)
         : false;
   }

   private static boolean sameFluidAmount(FluidStack left, FluidStack right) {
      return left != null && right != null ? left.amount == right.amount && left.isFluidEqual(right) : left == right;
   }

   private static boolean sameItem(ItemStack left, ItemStack right) {
      return left != null && right != null && ItemStack.areItemStacksEqual(left, right);
   }

   private static void require(boolean condition, String reason) {
      if (!condition) {
         throw new IllegalStateException("Catalyst Refinery probe: " + reason);
      }
   }

   public static final class Journal extends WorldSavedData {
      NBTTagCompound snapshot;

      public Journal(String name) {
         super(name);
      }

      public void readFromNBT(NBTTagCompound tag) {
         this.snapshot = tag.hasKey("snapshot", 10) ? (NBTTagCompound)tag.getCompoundTag("snapshot").copy() : null;
      }

      public void writeToNBT(NBTTagCompound tag) {
         if (this.snapshot != null) {
            tag.setTag("snapshot", this.snapshot.copy());
         }
      }
   }
}
