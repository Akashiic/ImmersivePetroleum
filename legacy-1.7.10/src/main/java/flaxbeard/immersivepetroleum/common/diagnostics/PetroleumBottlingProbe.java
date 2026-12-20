package flaxbeard.immersivepetroleum.common.diagnostics;

import blusunrize.immersiveengineering.common.Config;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityBottlingMachine;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.fluids.world.PetroleumWorldFluids;
import flaxbeard.immersivepetroleum.common.molotov.PetroleumMolotovContent;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

public final class PetroleumBottlingProbe {
   private PetroleumBottlingProbe() {
   }

   public static void verify(WorldServer world, int x, int y, int z) {
      List<ItemStack> aluminum = OreDictionary.getOres("dustAluminum");
      require(!aluminum.isEmpty(), "native aluminum dust unavailable");
      InventoryCrafting grid = new InventoryCrafting(new Container() {
         public boolean canInteractWith(EntityPlayer player) {
            return true;
         }
      }, 3, 3);

      for (int slot = 0; slot < 6; slot++) {
         ItemStack dust = aluminum.get(0).copy();
         dust.stackSize = 1;
         grid.setInventorySlotContents(slot, dust);
      }

      grid.setInventorySlotContents(7, new ItemStack(Items.bucket));
      ItemStack dry = CraftingManager.getInstance().findMatchingRecipe(grid, world);
      require(
         dry != null && dry.getItem() == PetroleumItems.NAPALM_DRY_BUCKET && dry.stackSize == 1 && !dry.getItem().hasContainerItem(dry),
         "napalm preparation recipe/container balance"
      );
      run(world, x, y, z, dry, new FluidStack(FluidRegistry.getFluid("gasoline"), 1000), new ItemStack(PetroleumWorldFluids.bucket("napalm")));
      run(
         world,
         x + 8,
         y,
         z,
         new ItemStack(PetroleumItems.CONCRETE_DRY_BUCKET),
         new FluidStack(FluidRegistry.WATER, 1000),
         PetroleumItems.CONCRETE_BUCKET.filledBucket()
      );
      run(
         world,
         x + 16,
         y,
         z,
         new ItemStack(Items.glass_bottle),
         new FluidStack(FluidRegistry.getFluid("gasoline"), 250),
         new ItemStack(PetroleumMolotovContent.GASOLINE_BOTTLE)
      );
      ImmersivePetroleum.logger.info("PETROLEUM_BOTTLING_RUNTIME_PASS recipes=3 ticksPerItem=121 nativeRF=true insufficientFluid=true containerConserved=true");
   }

   private static void run(WorldServer world, int x, int y, int z, ItemStack input, FluidStack fluid, ItemStack expected) {
      require(world.blockExists(x - 1, y, z) && world.blockExists(x + 1, y + 1, z + 1), "bottler fixture chunk missing");
      require(world.getTileEntity(x, y, z) == null && world.getTileEntity(x - 1, y + 1, z + 1) == null, "bottler fixture occupied");
      world.setBlock(x, y, z, IEContent.blockMetalMultiblocks, 12, 2);
      require(world.getTileEntity(x, y, z) instanceof TileEntityBottlingMachine, "native bottler TE absent");
      TileEntityBottlingMachine machine = (TileEntityBottlingMachine)world.getTileEntity(x, y, z);
      world.setBlock(x - 1, y + 1, z + 1, Blocks.chest, 0, 2);
      TileEntityChest output = (TileEntityChest)world.getTileEntity(x - 1, y + 1, z + 1);
      machine.formed = true;
      machine.pos = 4;
      machine.facing = 2;
      machine.mirrored = false;
      machine.tank.setFluid(new FluidStack(fluid, fluid.amount - 1));
      require(
         machine.getFilledItem(input.copy(), false) == null && machine.tank.getFluidAmount() == fluid.amount - 1,
         "undersized fluid charge converted recipe"
      );
      machine.tank.setFluid(fluid.copy());
      require(
         ItemStack.areItemStacksEqual(expected, machine.getFilledItem(input.copy(), false)) && machine.tank.getFluidAmount() == fluid.amount,
         "native bottler simulation mutated fluid or output"
      );
      machine.inventory[0] = input.copy();
      machine.process[0] = 0;
      int cost = Config.getInt("bottlingMachine_consumption");

      for (int tick = 0; tick < 121; tick++) {
         machine.energyStorage.receiveEnergy(machine.energyStorage.getMaxEnergyStored(), false);
         int before = machine.energyStorage.getEnergyStored();
         machine.updateEntity();
         require(before - machine.energyStorage.getEnergyStored() == cost, "native bottler RF debit changed");
      }

      require(machine.inventory[0] == null && machine.tank.getFluidAmount() == 0, "native bottler retained/duplicated charge");
      require(ItemStack.areItemStacksEqual(expected, output.getStackInSlot(0)), "native bottler physical output mismatch");
      output.setInventorySlotContents(0, null);
      machine.formed = false;
      world.setBlockToAir(x, y, z);
      world.setBlockToAir(x - 1, y + 1, z + 1);
   }

   private static void require(boolean value, String message) {
      if (!value) {
         throw new IllegalStateException(message);
      }
   }
}
