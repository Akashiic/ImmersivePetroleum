package flaxbeard.immersivepetroleum.common.diagnostics;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.compat.recipes.PetroleumRecipeCompatibility;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationFluidState;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecipeBook;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecipeSpec;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStateCodec;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationTransactionEngine;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;
import java.util.Arrays;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;

public final class DistillationDeliveryProbe {
   private DistillationDeliveryProbe() {
   }

   public static void verify(WorldServer world, TileEntityDistillationTower master) {
      NBTTagCompound original = new NBTTagCompound();
      master.writeCustomNBT(original, false);
      DistillationRecipeBook book = PetroleumRecipeCompatibility.distillation();
      DistillationRecipeSpec recipe = new DistillationRecipeSpec(
         "probe:delivery",
         Arrays.asList("water"),
         100,
         Arrays.asList(new DistillationRecipeSpec.FluidOutput("water", 40)),
         Arrays.asList(new DistillationRecipeSpec.Byproduct("minecraft:stone", 5, 1.0)),
         100,
         5
      );
      book.register(recipe);
      DistillationDeliveryProbe.CancelOutput listener = new DistillationDeliveryProbe.CancelOutput(world, master);
      int before = count(world, master);

      try {
         DistillationFluidState fluids = new DistillationFluidState();
         fluids.fillInput("water", 100, false);
         NBTTagCompound fixture = (NBTTagCompound)original.copy();
         fixture.setTag("machineState", DistillationStateCodec.write(new DistillationTransactionEngine.MachineState(fluids)));
         master.readCustomNBT(fixture, false);
         master.energyStorage.setEnergyStored(100);
         MinecraftForge.EVENT_BUS.register(listener);

         for (int i = 0; i < 5; i++) {
            master.updateEntity();
         }

         require(listener.attempts == 1, "expected one canceled publication");
         require(count(world, master) == before, "canceled output became visible");
         MinecraftForge.EVENT_BUS.unregister(listener);
         master.updateEntity();
         require(count(world, master) == before + 5, "canceled output was not retained for retry");
         require(master.energyStorage.getEnergyStored() == 0, "retry changed paid energy");
         require(master.getFluidState().getInputAmount() == 0, "retry changed input");
         require(master.getFluidState().getOutputAmount("water") == 40, "retry changed fluid output");
         master.updateEntity();
         require(count(world, master) == before + 5, "confirmed output was repeated");
      } finally {
         MinecraftForge.EVENT_BUS.unregister(listener);
         book.deactivate(recipe.getRecipeId());
         master.readCustomNBT(original, false);
         master.markDirty();
      }

      ImmersivePetroleum.logger.info("DISTILLATION_DELIVERY_CANCEL_PASS items=5 energy=100 waterIn=100 waterOut=40 retry=true exactlyOnce=true");
   }

   private static int count(WorldServer world, TileEntityDistillationTower master) {
      int result = 0;

      for (Object raw : world.getEntitiesWithinAABB(
         EntityItem.class,
         AxisAlignedBB.getBoundingBox(
            master.xCoord - 6,
            master.yCoord - 2,
            master.zCoord - 6,
            master.xCoord + 6,
            master.yCoord + 5,
            master.zCoord + 6
         )
      )) {
         EntityItem item = (EntityItem)raw;
         if (!item.isDead && isStone(item)) {
            result += item.getEntityItem().stackSize;
         }
      }

      return result;
   }

   private static boolean isStone(EntityItem item) {
      return item.getEntityItem() != null && item.getEntityItem().getItem() == Item.getItemFromBlock(Blocks.stone);
   }

   private static void require(boolean condition, String reason) {
      if (!condition) {
         throw new IllegalStateException("Distillation delivery probe: " + reason);
      }
   }

   public static final class CancelOutput {
      private final WorldServer world;
      private final TileEntityDistillationTower master;
      int attempts;

      CancelOutput(WorldServer world, TileEntityDistillationTower master) {
         this.world = world;
         this.master = master;
      }

      @SubscribeEvent
      public void onJoin(EntityJoinWorldEvent event) {
         if (event.world == this.world && event.entity instanceof EntityItem) {
            EntityItem item = (EntityItem)event.entity;
            if (DistillationDeliveryProbe.isStone(item)
               && Math.abs(item.posX - this.master.xCoord) < 6.0
               && Math.abs(item.posZ - this.master.zCoord) < 6.0) {
               this.attempts++;
               event.setCanceled(true);
            }
         }
      }
   }
}
