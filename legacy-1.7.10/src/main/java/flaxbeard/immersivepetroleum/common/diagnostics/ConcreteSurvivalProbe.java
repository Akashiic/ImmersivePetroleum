package flaxbeard.immersivepetroleum.common.diagnostics;

import blusunrize.immersiveengineering.api.crafting.BottlingMachineRecipe;
import blusunrize.immersiveengineering.common.Config;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityBottlingMachine;
import com.mojang.authlib.GameProfile;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.compat.materials.MaterialChainProbe;
import flaxbeard.immersivepetroleum.common.crafting.ConcreteMixRecipe;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDerrick;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class ConcreteSurvivalProbe {
   private ConcreteSurvivalProbe() {
   }

   public static void verifyAndSupply(WorldServer world, TileEntityDerrick derrick) {
      PetroleumMaterialProbe.verify(world, derrick.xCoord + 64, derrick.yCoord, derrick.zCoord + 64);
      MaterialChainProbe.verifyWrite(world, derrick.xCoord + 80, derrick.yCoord, derrick.zCoord + 64);
      InventoryCrafting grid = new InventoryCrafting(new Container() {
         public boolean canInteractWith(EntityPlayer player) {
            return true;
         }
      }, 3, 3);

      for (int i = 0; i < 4; i++) {
         grid.setInventorySlotContents(i, new ItemStack(Blocks.sand));
      }

      for (int i = 4; i < 6; i++) {
         grid.setInventorySlotContents(i, new ItemStack(Blocks.gravel));
      }

      for (int i = 6; i < 8; i++) {
         grid.setInventorySlotContents(i, new ItemStack(Items.clay_ball));
      }

      grid.setInventorySlotContents(8, new ItemStack(Items.bucket));
      ConcreteMixRecipe dry = new ConcreteMixRecipe();
      require(dry.matches(grid, world), "dry concrete recipe rejected valid inputs");
      ItemStack dryBucket = dry.getCraftingResult(grid);
      require(dryBucket.getItem() == PetroleumItems.CONCRETE_DRY_BUCKET, "dry bucket result missing");
      require(!dryBucket.getItem().hasContainerItem(dryBucket), "dry bucket would duplicate its container");
      BottlingMachineRecipe wet = BottlingMachineRecipe.findRecipe(dryBucket, new FluidStack(FluidRegistry.WATER, 1000));
      require(wet != null && wet.fluidInput.amount == 1000, "wet concrete bottling recipe missing");
      require(BottlingMachineRecipe.findRecipe(dryBucket, new FluidStack(FluidRegistry.WATER, 999)) == null, "wet concrete accepted insufficient water");
      ItemStack filled = verifyNativeBottler(world, dryBucket, derrick.xCoord + 72, derrick.yCoord, derrick.zCoord + 64);
      FluidStack concrete = PetroleumItems.CONCRETE_BUCKET.getFluid(filled);
      require(
         concrete != null && concrete.amount == 1000 && concrete.getFluid() == FluidRegistry.getFluid("concrete"),
         "wet concrete bucket fluid identity/amount drifted"
      );
      grid.setInventorySlotContents(8, filled);
      require(!dry.matches(grid, world), "dry recipe accepted a nonempty bucket");
      ItemStack invalid = filled.copy();
      invalid.getTagCompound().getCompoundTag("Fluid").setInteger("Amount", 2000);
      NBTTagCompound invalidBefore = (NBTTagCompound)invalid.getTagCompound().copy();
      require(
         PetroleumItems.CONCRETE_BUCKET.getFluid(invalid) == null
            && PetroleumItems.CONCRETE_BUCKET.fill(invalid, new FluidStack(FluidRegistry.WATER, 1000), true) == 0
            && PetroleumItems.CONCRETE_BUCKET.drain(invalid, 1000, true) == null
            && invalidBefore.equals(invalid.getTagCompound()),
         "invalid bucket was normalized or transferred"
      );
      grid.setInventorySlotContents(8, invalid);
      require(!dry.matches(grid, world), "dry recipe discarded a malformed fluid payload");
      require(
         PetroleumItems.CONCRETE_BUCKET.fill(filled, new FluidStack(FluidRegistry.WATER, -1), true) == 0
            && PetroleumItems.CONCRETE_BUCKET.drain(filled, -1, true) == null
            && PetroleumItems.CONCRETE_BUCKET.getFluid(filled).amount == 1000,
         "negative bucket transfer mutated contents"
      );
      FakePlayer player = FakePlayerFactory.get(world, new GameProfile(UUID.fromString("3ad53d00-032b-45ce-91d0-e0a60e3bfd09"), "[IPConcreteProbe]"));
      player.capabilities.isCreativeMode = false;
      player.inventory.currentItem = 0;
      player.inventory.setInventorySlotContents(0, filled);
      player.setPosition(derrick.xCoord + 100, derrick.yCoord, derrick.zCoord);
      require(!derrick.fillFromHeldContainer(player) && derrick.getTankAmount() == 0, "remote player filled the tank");
      player.setPosition(derrick.xCoord + 0.5, derrick.yCoord, derrick.zCoord + 0.5);
      require(derrick.fillFromHeldContainer(player), "concrete bucket admission failed");
      require(derrick.getTankAmount() == 250, "partial concrete pour did not meet exact physical requirement");
      FluidStack remainder = PetroleumItems.CONCRETE_BUCKET.getFluid(player.getCurrentEquippedItem());
      require(remainder != null && remainder.amount == 750, "partial pour lost or duplicated residual concrete");
      require(!derrick.fillFromHeldContainer(player) && derrick.getTankAmount() == 250, "repeated bucket use overfilled the concrete requirement");
      require(PetroleumItems.CONCRETE_BUCKET.getFluid(player.getCurrentEquippedItem()).amount == 750, "rejected repeated pour consumed concrete");
      player.inventory.setInventorySlotContents(0, null);
      ImmersivePetroleum.logger.info("CONCRETE_SURVIVAL_RECIPE_BUCKET_PASS dryRecipe=true bottlingRecipe=true partialPour=250 retained=750 duplicate=0");
   }

   private static ItemStack verifyNativeBottler(WorldServer world, ItemStack dry, int x, int y, int z) {
      world.getChunkFromChunkCoords(x >> 4, z >> 4);
      require(world.getTileEntity(x, y, z) == null, "bottler fixture would replace a tile");
      Block previous = world.getBlock(x, y, z);
      int previousMeta = world.getBlockMetadata(x, y, z);

      ItemStack var12;
      try {
         require(world.setBlock(x, y, z, IEContent.blockMetalMultiblocks, 12, 3), "native bottler block placement");
         require(world.getTileEntity(x, y, z) instanceof TileEntityBottlingMachine, "native bottler tile mapping");
         TileEntityBottlingMachine master = (TileEntityBottlingMachine)world.getTileEntity(x, y, z);
         master.formed = true;
         master.pos = 4;
         master.offset = new int[]{0, 0, 0};
         master.facing = 2;
         master.mirrored = false;
         require(master.tank.fill(new FluidStack(FluidRegistry.WATER, 1000), true) == 1000, "native bottler water admission");
         int consumption = Config.getInt("bottlingMachine_consumption");
         require(consumption > 0 && master.energyStorage.getMaxEnergyStored() >= consumption * 73, "native bottler energy contract");
         master.energyStorage.receiveEnergy(master.energyStorage.getMaxEnergyStored(), false);
         int energyBefore = master.energyStorage.getEnergyStored();
         master.setInventorySlotContents(0, dry.copy());

         for (int tick = 0; tick < 73; tick++) {
            master.updateEntity();
         }

         ItemStack output = master.getStackInSlot(0);
         FluidStack concrete = PetroleumItems.CONCRETE_BUCKET.getFluid(output);
         require(master.process[0] == 73, "native bottler progress drift");
         require(
            concrete != null && concrete.amount == 1000 && concrete.getFluid() == FluidRegistry.getFluid("concrete"),
            "native bottler did not publish concrete bucket"
         );
         require(master.tank.getFluidAmount() == 0, "native bottler water not consumed");
         require(energyBefore - master.energyStorage.getEnergyStored() == consumption * 73, "native bottler RF accounting");
         ImmersivePetroleum.logger.info("CONCRETE_NATIVE_BOTTLER_PASS ticks=73 water=1000 output=1000 rf={}", new Object[]{consumption * 73});
         var12 = output.copy();
      } finally {
         world.removeTileEntity(x, y, z);
         if (previous == Blocks.air) {
            world.setBlockToAir(x, y, z);
         } else {
            world.setBlock(x, y, z, previous, previousMeta, 3);
         }
      }

      return var12;
   }

   private static void require(boolean condition, String message) {
      if (!condition) {
         throw new IllegalStateException(message);
      }
   }
}
