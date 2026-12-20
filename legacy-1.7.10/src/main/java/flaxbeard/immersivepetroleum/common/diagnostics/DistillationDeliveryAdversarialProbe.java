package flaxbeard.immersivepetroleum.common.diagnostics;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.compat.recipes.PetroleumRecipeCompatibility;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationFluidState;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecipeBook;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecipeSpec;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStateCodec;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStructure;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationTransactionEngine;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;
import java.util.Arrays;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;

public final class DistillationDeliveryAdversarialProbe {
   private DistillationDeliveryAdversarialProbe() {
   }

   public static void verify(WorldServer world, TileEntityDistillationTower master) {
      NBTTagCompound original = save(master);
      DistillationRecipeBook book = PetroleumRecipeCompatibility.distillation();
      DistillationRecipeSpec recipe = new DistillationRecipeSpec(
         "probe:delivery_adversarial",
         Arrays.asList("water"),
         100,
         Arrays.asList(new DistillationRecipeSpec.FluidOutput("water", 40)),
         Arrays.asList(new DistillationRecipeSpec.Byproduct("minecraft:stone", 5, 1.0)),
         100,
         5
      );
      book.register(recipe);

      try {
         DistillationDeliveryAdversarialProbe.NativeObserver observer = new DistillationDeliveryAdversarialProbe.NativeObserver(world, master);
         prepare(master, original);
         MinecraftForge.EVENT_BUS.register(observer);

         try {
            finish(master);
            require(observer.calls == 1 && observer.saved != null, "cancel/snapshot event");
            NBTTagCompound ready = save(master);
            require(ready.getCompoundTag("deliveryState").getString("phase").equals("READY"), "canceled phase");
            require(!master.canRemoveByPlayer(), "pending break accepted");
            master.readCustomNBT(observer.saved, false);
            master.updateEntity();
            require(master.isTransactionQuarantined() && observer.calls == 1, "in-flight save replay");
            master.readCustomNBT(ready, false);
         } finally {
            MinecraftForge.EVENT_BUS.unregister(observer);
         }

         master.updateEntity();
         require(!save(master).hasKey("deliveryState"), "ready reload not delivered");
         observer = new DistillationDeliveryAdversarialProbe.NativeObserver(world, master);
         observer.publishThenThrow = true;
         prepare(master, original);
         MinecraftForge.EVENT_BUS.register(observer);

         try {
            finish(master);
            require(master.isTransactionQuarantined(), "throw did not quarantine");
            require(observer.published != null && world.loadedEntityList.contains(observer.published), "side effect absent");
            NBTTagCompound uncertain = save(master);
            master.readCustomNBT(uncertain, false);
            master.updateEntity();
            require(observer.calls == 1, "uncertain spawn repeated");
            require(uncertain.getCompoundTag("deliveryState").getString("phase").equals("UNCERTAIN"), "uncertainty not persisted");
         } finally {
            MinecraftForge.EVENT_BUS.unregister(observer);
         }

         verifyInventory(world, master, original);
      } finally {
         book.deactivate(recipe.getRecipeId());
         master.readCustomNBT(original, false);
         master.markDirty();
      }

      require(original.equals(save(master)), "baseline not restored");
      ImmersivePetroleum.logger
         .info(
            "DISTILLATION_DELIVERY_ADVERSARIAL_PASS cancel=true inFlightSave=true reentry=true sideEffectThrow=true inventoryThrow=true originalRestored=true"
         );
   }

   // $VF: Could not verify finally blocks. A semaphore variable has been added to preserve control flow.
   // Please report this to the Vineflower issue tracker, at https://github.com/Vineflower/vineflower/issues with a copy of the class file (if you have the rights to distribute it!)
   private static void verifyInventory(WorldServer world, TileEntityDistillationTower master, NBTTagCompound original) {
      ForgeDirection direction = DistillationStructure.relativeLeft(master.getFacing(), master.mirrored).getOpposite();
      DistillationStructure.WorldPos port = DistillationStructure.toWorld(
         master.xCoord, master.yCoord, master.zCoord, master.getFacing(), master.mirrored, DistillationStructure.ITEM_OUT
      );
      int x = port.x + direction.offsetX;
      int y = port.y;
      int z = port.z + direction.offsetZ;
      require(world.blockExists(x, y, z) && world.isAirBlock(x, y, z), "chest fixture occupied");
      require(world.setBlock(x, y, z, Blocks.chest, 0, 2), "chest fixture placement");
      DistillationDeliveryAdversarialProbe.ThrowingChest chest = new DistillationDeliveryAdversarialProbe.ThrowingChest();
      world.setTileEntity(x, y, z, chest);
      boolean var13 = false /* VF: Semaphore variable */;

      try {
         var13 = true;
         prepare(master, original);
         finish(master);
         require(chest.calls == 1 && chest.getStackInSlot(0).stackSize == 5, "inventory side effect");
         require(master.isTransactionQuarantined(), "inventory uncertainty not quarantined");
         master.readCustomNBT(save(master), false);
         master.updateEntity();
         require(chest.calls == 1 && chest.getStackInSlot(0).stackSize == 5, "inventory retry duplicated");
         var13 = false;
      } finally {
         if (var13) {
            chest.armed = false;

            for (int i = 0; i < chest.getSizeInventory(); i++) {
               chest.setInventorySlotContents(i, null);
            }

            require(world.getTileEntity(x, y, z) == chest, "fixture owner changed");
            world.setBlockToAir(x, y, z);
         }
      }

      chest.armed = false;

      for (int i = 0; i < chest.getSizeInventory(); i++) {
         chest.setInventorySlotContents(i, null);
      }

      require(world.getTileEntity(x, y, z) == chest, "fixture owner changed");
      world.setBlockToAir(x, y, z);
   }

   private static void prepare(TileEntityDistillationTower master, NBTTagCompound original) {
      DistillationFluidState fluids = new DistillationFluidState();
      fluids.fillInput("water", 100, false);
      NBTTagCompound fixture = (NBTTagCompound)original.copy();
      fixture.setTag("machineState", DistillationStateCodec.write(new DistillationTransactionEngine.MachineState(fluids)));
      master.readCustomNBT(fixture, false);
      master.energyStorage.setEnergyStored(100);
   }

   private static NBTTagCompound save(TileEntityDistillationTower master) {
      NBTTagCompound saved = new NBTTagCompound();
      master.writeCustomNBT(saved, false);
      return saved;
   }

   private static void finish(TileEntityDistillationTower master) {
      for (int i = 0; i < 5; i++) {
         master.updateEntity();
      }
   }

   private static void require(boolean condition, String reason) {
      if (!condition) {
         throw new IllegalStateException("Distillation adversarial delivery: " + reason);
      }
   }

   public static final class NativeObserver {
      final WorldServer world;
      final TileEntityDistillationTower master;
      int calls;
      boolean handling;
      boolean publishThenThrow;
      NBTTagCompound saved;
      EntityItem published;

      NativeObserver(WorldServer world, TileEntityDistillationTower master) {
         this.world = world;
         this.master = master;
      }

      @SubscribeEvent
      public void onJoin(EntityJoinWorldEvent event) {
         if (!this.handling && event.world == this.world && event.entity instanceof EntityItem) {
            EntityItem item = (EntityItem)event.entity;
            if (item.getEntityItem().getItem() == Item.getItemFromBlock(Blocks.stone)
               && !(Math.abs(item.posX - this.master.xCoord) > 6.0)
               && !(Math.abs(item.posZ - this.master.zCoord) > 6.0)) {
               this.handling = true;
               this.calls++;
               this.saved = DistillationDeliveryAdversarialProbe.save(this.master);
               DistillationDeliveryAdversarialProbe.require(!this.master.canRemoveByPlayer(), "callback allowed removal");
               DistillationDeliveryAdversarialProbe.require(
                  !PetroleumBlocks.DISTILLATION_TOWER_MULTIBLOCK
                     .removedByPlayer(this.world, null, this.master.xCoord, this.master.yCoord, this.master.zCoord, true),
                  "native removal reentered"
               );
               this.master.updateEntity();
               DistillationDeliveryAdversarialProbe.require(
                  this.calls == 1 && this.saved.equals(DistillationDeliveryAdversarialProbe.save(this.master)), "tick reentered publication"
               );
               if (this.publishThenThrow) {
                  this.published = item;
                  DistillationDeliveryAdversarialProbe.require(this.world.spawnEntityInWorld(item), "nested publication refused");
                  throw new IllegalStateException("probe after actual entity publication");
               } else {
                  event.setCanceled(true);
                  this.handling = false;
               }
            }
         }
      }
   }

   public static final class ThrowingChest extends TileEntityChest {
      boolean armed = true;
      int calls;

      public void setInventorySlotContents(int slot, ItemStack stack) {
         super.setInventorySlotContents(slot, stack);
         if (this.armed && stack != null) {
            this.armed = false;
            this.calls++;
            throw new IllegalStateException("probe after native insertion");
         }
      }
   }
}
