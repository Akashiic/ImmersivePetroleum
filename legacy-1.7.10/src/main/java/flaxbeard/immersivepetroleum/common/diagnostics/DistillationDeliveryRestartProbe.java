package flaxbeard.immersivepetroleum.common.diagnostics;

import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.compat.recipes.PetroleumRecipeCompatibility;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationMaterials;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecipeBook;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecipeSpec;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecoveryRecord;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStructure;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockDistillationTower;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;
import java.util.Arrays;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class DistillationDeliveryRestartProbe {
   private static final int X = 123200;
   private static final int Y = 180;
   private static final int Z = 123200;
   private static final String KEY = "ip-distillation-delivery-probe";

   private DistillationDeliveryRestartProbe() {
   }

   public static void write(WorldServer world) {
      TileEntityDistillationTower master = fixture(world, 123200, true);
      producePending(world, master, "probe:restart_delivery");
      DistillationDeliveryRestartProbe.Journal journal = new DistillationDeliveryRestartProbe.Journal("ip-distillation-delivery-probe");
      journal.initialized = true;
      world.perWorldStorage.setData("ip-distillation-delivery-probe", journal);
      journal.markDirty();
      require(count(world, master) == 0, "write published canceled output");
      ImmersivePetroleum.logger.info("DISTILLATION_DELIVERY_WRITE_PASS formed=137 pending=5 energy=0 waterOut=40");
   }

   public static void verifyRestart(WorldServer world) {
      TileEntityDistillationTower master = fixture(world, 123200, false);
      NBTTagCompound pending = save(master).getCompoundTag("deliveryState");
      require(pending.getString("phase").equals("READY"), "pending phase did not survive");
      require(pending.getTagList("pending", 10).getCompoundTagAt(0).getInteger("count") == 5, "pending amount");
      require(master.energyStorage.getEnergyStored() == 0 && master.getFluidState().getInputAmount() == 0, "paid state");
      require(master.getFluidState().getOutputAmount("water") == 40 && count(world, master) == 0, "output checkpoint");
      world.getWorldInfo().incrementTotalWorldTime(world.getTotalWorldTime() + 1L);
      master.updateEntity();
      master.updateEntity();
      require(!save(master).hasKey("deliveryState") && count(world, master) == 5, "restart retry not exact");
      DistillationDeliveryRestartProbe.Journal journal = journal(world);

      for (int i = 0; i < 2; i++) {
         verifyForcedRemoval(world, 123200 + 64 * (i + 1), i, journal);
      }

      journal.markDirty();
      ImmersivePetroleum.logger.info("DISTILLATION_DELIVERY_RESTART_PASS pending=5 delivered=5 repeated=0 recoveryRecords=2");
   }

   public static void verifyFinal(WorldServer world) {
      TileEntityDistillationTower master = fixture(world, 123200, false);
      require(count(world, master) == 5 && !save(master).hasKey("deliveryState"), "delivered output checkpoint");
      master.updateEntity();
      require(count(world, master) == 5, "delivered output replayed");
      DistillationDeliveryRestartProbe.Journal journal = journal(world);

      for (int i = 0; i < 2; i++) {
         String name = journal.data.getString("record" + i);
         DistillationRecoveryRecord record = (DistillationRecoveryRecord)world.perWorldStorage.loadData(DistillationRecoveryRecord.class, name);
         require(record != null, "recovery record missing after boot");
         require(
            journal.data.getTag("state" + i).equals(record.snapshot().getCompoundTag("snapshot").getTag("deliveryState")), "recovery payload changed"
         );
      }

      ImmersivePetroleum.logger.info("DISTILLATION_DELIVERY_FINAL_PASS items=5 noReplay=true forensicRecords=2 nativeRestart=true");
   }

   private static void verifyForcedRemoval(WorldServer world, int x, int index, DistillationDeliveryRestartProbe.Journal journal) {
      TileEntityDistillationTower master = fixture(world, x, true);
      producePending(world, master, "probe:forced_delivery_" + index);
      NBTTagCompound expected = save(master).getCompoundTag("deliveryState");
      DistillationStructure.WorldPos target = index == 0 ? at(x, DistillationStructure.MASTER) : at(x, DistillationStructure.TRIGGER);
      require(
         !PetroleumBlocks.DISTILLATION_TOWER_MULTIBLOCK.removedByPlayer(world, null, target.x, target.y, target.z, true), "player removed pending structure"
      );
      require(world.setBlock(target.x, target.y, target.z, Blocks.diamond_block, 0, 3), "external replacement failed");
      require(world.getBlock(target.x, target.y, target.z) == Blocks.diamond_block, "foreign replacement overwritten");
      String name = master.getRecoveryRecordName();
      require(!name.isEmpty(), "forced removal lost record");
      journal.data.setString("record" + index, name);
      journal.data.setTag("state" + index, expected.copy());
      DistillationRecoveryRecord record = (DistillationRecoveryRecord)world.perWorldStorage.loadData(DistillationRecoveryRecord.class, name);
      require(record != null && expected.equals(record.snapshot().getCompoundTag("snapshot").getTag("deliveryState")), "forced removal record not exact");
      master.updateEntity();
      master.invalidate();
      require(count(world, master) == 0 && name.equals(master.getRecoveryRecordName()), "removed owner replayed");
   }

   private static void producePending(WorldServer world, TileEntityDistillationTower master, String id) {
      DistillationRecipeBook book = PetroleumRecipeCompatibility.distillation();
      DistillationRecipeSpec recipe = new DistillationRecipeSpec(
         id,
         Arrays.asList("water"),
         100,
         Arrays.asList(new DistillationRecipeSpec.FluidOutput("water", 40)),
         Arrays.asList(new DistillationRecipeSpec.Byproduct("minecraft:stone", 5, 1.0)),
         100,
         5
      );
      book.register(recipe);
      DistillationDeliveryAdversarialProbe.NativeObserver observer = new DistillationDeliveryAdversarialProbe.NativeObserver(world, master);
      MinecraftForge.EVENT_BUS.register(observer);

      try {
         TileEntityDistillationTower input = part(world, at(master.xCoord, DistillationStructure.FLUID_IN));
         TileEntityDistillationTower power = part(world, at(master.xCoord, DistillationStructure.ENERGY_IN));
         require(
            input.fill(DistillationStructure.relativeLeft(master.getFacing(), false), new FluidStack(FluidRegistry.getFluid("water"), 100), true) == 100,
            "native fluid admission"
         );
         require(power.receiveEnergy(ForgeDirection.UP, 100, false) == 100, "native RF admission");

         for (int i = 0; i < 5; i++) {
            master.updateEntity();
         }

         require(observer.calls == 1 && save(master).hasKey("deliveryState", 10), "native pending production");
         require(!master.isTransactionQuarantined(), "confirmed refusal became uncertainty");
      } finally {
         MinecraftForge.EVENT_BUS.unregister(observer);
         book.deactivate(id);
      }
   }

   private static TileEntityDistillationTower fixture(WorldServer world, int x, boolean create) {
      for (int cx = x - 4 >> 4; cx <= x + 4 >> 4; cx++) {
         for (int cz = 7699; cz <= 7700; cz++) {
            world.getChunkFromChunkCoords(cx, cz);
         }
      }

      if (create) {
         for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
            DistillationStructure.WorldPos pos = at(x, entry.getPos());
            require(world.isAirBlock(pos.x, pos.y, pos.z) && world.getTileEntity(pos.x, pos.y, pos.z) == null, "persistent fixture occupied");
            require(
               IEParts.place(world, pos.x, pos.y, pos.z, DistillationMaterials.getBlock(entry.getComponent()), DistillationMaterials.getWorldMeta(entry.getComponent()), 3
               ),
               "persistent fixture placement"
            );
         }

         DistillationStructure.WorldPos trigger = at(x, DistillationStructure.TRIGGER);
         require(MultiblockDistillationTower.INSTANCE.createStructure(world, trigger.x, trigger.y, trigger.z, 0, null), "persistent fixture formation");
      }

      return part(world, at(x, DistillationStructure.MASTER));
   }

   private static DistillationStructure.WorldPos at(int x, DistillationStructure.LocalPos pos) {
      return DistillationStructure.toWorld(x, 180, 123200, ForgeDirection.NORTH, false, pos);
   }

   private static TileEntityDistillationTower part(WorldServer world, DistillationStructure.WorldPos pos) {
      require(world.blockExists(pos.x, pos.y, pos.z), "fixture chunk absent");
      TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
      require(tile instanceof TileEntityDistillationTower, "fixture tile absent");
      return (TileEntityDistillationTower)tile;
   }

   private static NBTTagCompound save(TileEntityDistillationTower master) {
      NBTTagCompound tag = new NBTTagCompound();
      master.writeCustomNBT(tag, false);
      return tag;
   }

   private static int count(WorldServer world, TileEntityDistillationTower master) {
      int count = 0;

      for (Object raw : world.getEntitiesWithinAABB(
         EntityItem.class, AxisAlignedBB.getBoundingBox(master.xCoord - 6, 178.0, 123194.0, master.xCoord + 6, 185.0, 123206.0)
      )) {
         EntityItem entity = (EntityItem)raw;
         if (!entity.isDead && entity.getEntityItem().getItem() == Item.getItemFromBlock(Blocks.stone)) {
            count += entity.getEntityItem().stackSize;
         }
      }

      return count;
   }

   private static DistillationDeliveryRestartProbe.Journal journal(WorldServer world) {
      DistillationDeliveryRestartProbe.Journal journal = (DistillationDeliveryRestartProbe.Journal)world.perWorldStorage
         .loadData(DistillationDeliveryRestartProbe.Journal.class, "ip-distillation-delivery-probe");
      require(journal != null && journal.initialized, "probe journal missing or unreadable");
      return journal;
   }

   private static void require(boolean condition, String reason) {
      if (!condition) {
         throw new IllegalStateException("Distillation restart delivery: " + reason);
      }
   }

   public static final class Journal extends WorldSavedData {
      NBTTagCompound data = new NBTTagCompound();
      boolean initialized;

      public Journal(String name) {
         super(name);
      }

      public void readFromNBT(NBTTagCompound tag) {
         this.data = (NBTTagCompound)tag.copy();
         this.initialized = true;
      }

      public void writeToNBT(NBTTagCompound tag) {
         for (Object key : this.data.func_150296_c()) {
            tag.setTag((String)key, this.data.getTag((String)key).copy());
         }
      }
   }
}
