package flaxbeard.immersivepetroleum.common.diagnostics;

import blusunrize.immersiveengineering.api.energy.DieselHandler;
import blusunrize.immersiveengineering.common.Config;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityCapacitorHV;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityDieselGenerator;
import blusunrize.immersiveengineering.common.items.ItemDrill;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import net.minecraft.item.ItemStack;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class PetroleumNativeFuelProbe {
   private PetroleumNativeFuelProbe() {
   }

   public static void verify(WorldServer world, int x, int y, int z) {
      String[] names = new String[]{"diesel", "diesel_sulfur", "kerosene"};
      int[] durations = new int[]{322, 285, 208};

      for (int index = 0; index < names.length; index++) {
         Fluid fluid = FluidRegistry.getFluid(names[index]);
         require(DieselHandler.getBurnTime(fluid) == durations[index] && DieselHandler.isValidDrillFuel(fluid), "native fuel registry mismatch");
         ItemDrill drill = (ItemDrill)IEContent.itemDrill;
         ItemStack tool = new ItemStack(drill);
         require(
            drill.fill(tool, new FluidStack(fluid, 1000), true) == 1000 && drill.drain(tool, 1, true).amount == 1 && drill.getFluid(tool).amount == 999,
            "native drill rejected Petroleum fuel"
         );
         require(world.blockExists(x - 1, y, z - 1) && world.blockExists(x + 1, y + 1, z + 1), "generator fixture chunk missing");
         require(world.getTileEntity(x, y, z) == null && world.getTileEntity(x, y + 1, z - 1) == null, "native fuel fixture occupied");
         world.setBlock(x, y, z, IEContent.blockMetalMultiblocks, 1, 2);
         world.setBlock(x, y + 1, z - 1, IEContent.blockMetalDevice, 7, 2);
         TileEntityDieselGenerator generator = (TileEntityDieselGenerator)world.getTileEntity(x, y, z);
         TileEntityCapacitorHV capacitor = (TileEntityCapacitorHV)world.getTileEntity(x, y + 1, z - 1);
         generator.formed = true;
         generator.pos = 31;
         generator.facing = 2;
         generator.computerControlled = true;
         generator.computerActivated = true;
         capacitor.sideConfig[0] = 0;
         generator.tank.setFluid(new FluidStack(fluid, 1000));

         for (int tick = 0; tick < 3; tick++) {
            generator.updateEntity();
         }

         int paid = 3 * (1000 / durations[index]);
         require(
            generator.active
               && generator.tank.getFluidAmount() == 1000 - paid
               && capacitor.getEnergyStored(ForgeDirection.DOWN) == 3 * Config.getInt("dieselGen_output"),
            "native generator fluid/RF accounting"
         );
         generator.computerActivated = false;
         generator.updateEntity();
         require(!generator.active && generator.tank.getFluidAmount() == 1000 - paid, "disabled native generator burned fuel");
         generator.computerActivated = true;
         capacitor.sideConfig[0] = -1;
         generator.updateEntity();
         require(!generator.active && generator.tank.getFluidAmount() == 1000 - paid, "blocked native output burned fuel");
         generator.formed = false;
         world.setBlockToAir(x, y, z);
         world.setBlockToAir(x, y + 1, z - 1);
      }

      ImmersivePetroleum.logger.info("PETROLEUM_NATIVE_FUEL_PASS fuels=3 drill=true generator=true nativeCapacitor=true disabled=true outputBlocked=true");
   }

   private static void require(boolean value, String reason) {
      if (!value) {
         throw new IllegalStateException(reason);
      }
   }
}
