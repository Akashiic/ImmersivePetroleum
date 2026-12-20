package flaxbeard.immersivepetroleum.common.diagnostics;

import blusunrize.immersiveengineering.api.crafting.ArcFurnaceRecipe;
import blusunrize.immersiveengineering.api.energy.DieselHandler;
import blusunrize.immersiveengineering.api.energy.DieselHandler.RefineryRecipe;
import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntitySqueezer;
import com.mojang.authlib.GameProfile;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.PetroleumMaterialContent;
import flaxbeard.immersivepetroleum.common.PetroleumSurfaceMovement;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class PetroleumMaterialProbe {
   private PetroleumMaterialProbe() {
   }

   public static void verify(WorldServer world, int x, int y, int z) {
      world.getChunkFromChunkCoords(x >> 4, z >> 4);
      require(world.getTileEntity(x, y, z) == null, "material fixture would replace a tile");
      Block previous = world.getBlock(x, y, z);
      int previousMeta = world.getBlockMetadata(x, y, z);
      FakePlayer player = FakePlayerFactory.get(world, new GameProfile(UUID.fromString("2561139d-3e79-4a19-9519-9a76e371e8d1"), "[IPMaterialProbe]"));
      boolean oldConfig = PetroleumConfig.asphaltSpeed;

      try {
         IAttributeInstance speed = player.getEntityAttribute(SharedMonsterAttributes.movementSpeed);
         player.onGround = false;
         PetroleumSurfaceMovement.update(player);
         double baseline = speed.getAttributeValue();
         PetroleumConfig.asphaltSpeed = true;
         Block[] roads = new Block[]{
            PetroleumMaterialContent.ASPHALT,
            PetroleumMaterialContent.ASPHALT_SLAB,
            PetroleumMaterialContent.ASPHALT_DOUBLE_SLAB,
            PetroleumMaterialContent.ASPHALT_STAIRS
         };

         for (Block road : roads) {
            world.setBlock(x, y, z, road, 0, 3);
            double surfaceY = y + (road == PetroleumMaterialContent.ASPHALT_SLAB ? 0.5 : 1.0);
            player.setPosition(x + 0.5, surfaceY + player.yOffset, z + 0.5);
            player.onGround = true;

            for (int repeat = 0; repeat < 1000; repeat++) {
               PetroleumSurfaceMovement.update(player);
            }

            require(Math.abs(speed.getAttributeValue() / baseline - 1.2) < 1.0E-8, "road boost missing or accumulated");
         }

         PetroleumConfig.asphaltSpeed = false;
         PetroleumSurfaceMovement.update(player);
         require(Math.abs(speed.getAttributeValue() - baseline) < 1.0E-8, "disabled road retained modifier");
         world.setBlock(x, y, z, PetroleumMaterialContent.PARAFFIN_WAX_BLOCK, 0, 3);
         PetroleumSurfaceMovement.update(player);
         require(Math.abs(speed.getAttributeValue() / baseline - 0.95) < 1.0E-8, "wax slowdown missing");
         require(PetroleumMaterialContent.PARAFFIN_WAX_BLOCK.slipperiness == 1.05F, "wax friction drift");
         player.onGround = false;
         PetroleumSurfaceMovement.update(player);
         require(Math.abs(speed.getAttributeValue() - baseline) < 1.0E-8, "leaving surface retained modifier");
         ArcFurnaceRecipe steel = ArcFurnaceRecipe.findRecipe(new ItemStack(Items.iron_ingot), new ItemStack[]{new ItemStack(PetroleumItems.PETCOKE_DUST)});
         require(
            steel != null
               && steel.time == 400
               && steel.energyPerTick == 512
               && steel.output.isItemEqual(new ItemStack(IEContent.itemMetal, 1, 7))
               && steel.slag.isItemEqual(new ItemStack(IEContent.itemMaterial, 1, 13)),
            "petcoke steel recipe drift"
         );
         RefineryRecipe gasoline = DieselHandler.findRefineryRecipe(
            new FluidStack(FluidRegistry.getFluid("naphtha"), 15), new FluidStack(FluidRegistry.getFluid("benzol"), 10)
         );
         require(
            gasoline != null
               && gasoline.input0.amount == 15
               && gasoline.input1.amount == 10
               && gasoline.output.amount == 25
               && gasoline.output.getFluid() == FluidRegistry.getFluid("gasoline"),
            "gasoline refinery recipe absent or quantities inverted"
         );
         world.setBlock(x, y, z, IEContent.blockMetalMultiblocks, 2, 3);
         require(world.getTileEntity(x, y, z) instanceof TileEntitySqueezer, "native IE squeezer tile not installed");
         TileEntitySqueezer squeezer = (TileEntitySqueezer)world.getTileEntity(x, y, z);
         squeezer.formed = true;
         squeezer.pos = 13;
         squeezer.facing = 2;
         squeezer.setInventorySlotContents(0, new ItemStack(PetroleumItems.PETCOKE_DUST, 7));

         for (int tick = 0; tick < 240; tick++) {
            squeezer.energyStorage.receiveEnergy(squeezer.energyStorage.getMaxEnergyStored(), false);
            squeezer.updateEntity();
         }

         require(squeezer.getStackInSlot(11) == null && squeezer.getStackInSlot(0).stackSize == 7, "IE squeezer converted an undersized petcoke batch");
         squeezer.tick = 0;
         squeezer.setInventorySlotContents(0, new ItemStack(PetroleumItems.PETCOKE_DUST, 8));

         for (int tick = 0; tick < 240; tick++) {
            squeezer.energyStorage.receiveEnergy(squeezer.energyStorage.getMaxEnergyStored(), false);
            squeezer.updateEntity();
         }

         ItemStack graphite = squeezer.getStackInSlot(11);
         require(
            squeezer.getStackInSlot(0) == null
               && graphite != null
               && graphite.stackSize == 1
               && graphite.isItemEqual(new ItemStack(IEContent.itemMetal, 1, 19)),
            "IE squeezer petcoke balance failed"
         );
         squeezer.setInventorySlotContents(11, null);
         squeezer.formed = false;
         ImmersivePetroleum.logger
            .info("PETROLEUM_MATERIAL_RUNTIME_PASS roadForms=4 stableUpdates=4000 wax=.95 graphite=8:1 undersized=0 steel=400x512 gasoline=15+10:25");
      } finally {
         player.onGround = false;
         PetroleumSurfaceMovement.update(player);
         PetroleumConfig.asphaltSpeed = oldConfig;
         world.removeTileEntity(x, y, z);
         world.setBlock(x, y, z, previous, previousMeta, 3);
      }
   }

   private static void require(boolean value, String message) {
      if (!value) {
         throw new IllegalStateException(message);
      }
   }
}
