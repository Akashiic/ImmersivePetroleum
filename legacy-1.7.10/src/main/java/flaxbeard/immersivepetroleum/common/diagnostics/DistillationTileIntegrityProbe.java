package flaxbeard.immersivepetroleum.common.diagnostics;

import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class DistillationTileIntegrityProbe {
   private DistillationTileIntegrityProbe() {
   }

   public static void verify(WorldServer world, TileEntityDistillationTower master) {
      NBTTagCompound original = new NBTTagCompound();
      master.writeCustomNBT(original, false);
      TileEntityDistillationTower input = part(
         world,
         DistillationStructure.toWorld(
            master.xCoord, master.yCoord, master.zCoord, master.getFacing(), master.mirrored, DistillationStructure.FLUID_IN
         )
      );
      TileEntityDistillationTower output = part(
         world,
         DistillationStructure.toWorld(
            master.xCoord, master.yCoord, master.zCoord, master.getFacing(), master.mirrored, DistillationStructure.FLUID_OUT
         )
      );
      TileEntityDistillationTower energy = part(
         world,
         DistillationStructure.toWorld(
            master.xCoord, master.yCoord, master.zCoord, master.getFacing(), master.mirrored, DistillationStructure.ENERGY_IN
         )
      );

      try {
         for (int variant = 0; variant < 4; variant++) {
            NBTTagCompound bad = (NBTTagCompound)original.copy();
            bad.setBoolean("active", true);
            if (variant == 0) {
               bad.setString("machineState", "opaque-server-fixture");
            }

            if (variant == 1) {
               bad.setByteArray("machineState", new byte[]{9, 8, 7});
            }

            if (variant == 2) {
               NBTTagCompound future = new NBTTagCompound();
               future.setInteger("schema", 999);
               future.setString("future", "retained");
               bad.setTag("machineState", future);
            }

            if (variant == 3) {
               bad.removeTag("machineState");
            }

            NBTBase expected = bad.hasKey("machineState") ? bad.getTag("machineState").copy() : null;

            for (int cycle = 0; cycle < 3; cycle++) {
               master.readCustomNBT(bad, false);
               require(master.isTransactionQuarantined() && !master.active, "quarantine/activity");
               int stored = master.energyStorage.getEnergyStored();
               require(energy.receiveEnergy(ForgeDirection.UP, 100, false) == 0, "energy admitted");
               require(!energy.canConnectEnergy(ForgeDirection.UP), "energy advertised");
               require(master.energyStorage.getEnergyStored() == stored, "energy changed");
               ForgeDirection face = DistillationStructure.relativeLeft(master.getFacing(), master.mirrored);
               require(input.fill(face, new FluidStack(FluidRegistry.getFluid("water"), 100), true) == 0, "fluid admitted");
               require(!input.canFill(face, FluidRegistry.getFluid("water")), "fill advertised");
               face = master.getFacing().getOpposite();
               require(output.drain(face, 100, true) == null, "fluid drained");
               require(!output.canDrain(face, null), "drain advertised");
               NBTTagCompound saved = new NBTTagCompound();
               master.writeCustomNBT(saved, false);
               require(expected == null ? !saved.hasKey("machineState") : expected.equals(saved.getTag("machineState")), "opaque payload changed");
               bad = saved;
            }
         }
      } finally {
         master.readCustomNBT(original, false);
         master.markDirty();
      }

      NBTTagCompound var16 = new NBTTagCompound();
      master.writeCustomNBT(var16, false);
      require(original.equals(var16), "fixture did not restore the original state");
      ImmersivePetroleum.logger.info("DISTILLATION_TILE_NBT_PORTS_PASS variants=4 reloads=3 energyBlocked=true fluidBlocked=true restored=true");
   }

   private static TileEntityDistillationTower part(WorldServer world, DistillationStructure.WorldPos pos) {
      require(world.blockExists(pos.x, pos.y, pos.z), "fixture chunk missing");
      TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
      require(tile instanceof TileEntityDistillationTower, "fixture port missing");
      return (TileEntityDistillationTower)tile;
   }

   private static void require(boolean condition, String reason) {
      if (!condition) {
         throw new IllegalStateException("Distillation tile integrity: " + reason);
      }
   }
}
