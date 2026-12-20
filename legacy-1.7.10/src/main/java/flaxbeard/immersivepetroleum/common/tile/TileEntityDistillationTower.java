package flaxbeard.immersivepetroleum.common.tile;

import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMultiblockPart;
import blusunrize.immersiveengineering.common.util.Utils;
import cofh.api.energy.EnergyStorage;
import cofh.api.energy.IEnergyReceiver;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.compat.recipes.PetroleumRecipeCompatibility;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationCoFHEnergyAccount;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationDeliveryCodec;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationDeliveryLedger;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationFluidState;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationItemDelivery;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationMaterials;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecipeBook;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecipeSpec;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecoveryRecord;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStateCodec;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStructure;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationTransactionEngine;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;

public final class TileEntityDistillationTower extends TileEntityMultiblockPart implements IEnergyReceiver, IFluidHandler {
   private static final DistillationRecipeBook RECIPES = PetroleumRecipeCompatibility.distillation();
   private static final int ENERGY_INDEX = DistillationStructure.canonicalIndex(DistillationStructure.ENERGY_IN);
   private static final int INPUT_INDEX = DistillationStructure.canonicalIndex(DistillationStructure.FLUID_IN);
   private static final int OUTPUT_INDEX = DistillationStructure.canonicalIndex(DistillationStructure.FLUID_OUT);
   public final EnergyStorage energyStorage = new EnergyStorage(16000, 16000, 16000);
   public int facing = ForgeDirection.NORTH.ordinal();
   public boolean active;
   public int cooldownTicks;
   private DistillationFluidState fluidState = new DistillationFluidState();
   private DistillationTransactionEngine.MachineState machineState = new DistillationTransactionEngine.MachineState(this.fluidState);
   private boolean transactionQuarantined;
   private String quarantineReason = "";
   private NBTTagCompound originalTileNbt;
   private boolean disassembling;
   private boolean working;
   private String recoveryRecord = "";
   private DistillationDeliveryLedger deliveries = new DistillationDeliveryLedger();
   private NBTBase quarantinedDeliveryNbt;
   private NBTBase quarantinedMachineStateNbt;
   private boolean quarantinedMachineStateMissing;

   public void configureFormed(
      DistillationStructure.Entry entry, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored, NBTTagCompound originalTileNbt
   ) {
      if (entry == null) {
         throw new IllegalArgumentException("entry");
      } else if (!isHorizontal(facing)) {
         throw new IllegalArgumentException("facing");
      } else {
         this.formed = true;
         this.pos = entry.getCanonicalIndex();
         this.offset = new int[]{this.xCoord - masterX, this.yCoord - masterY, this.zCoord - masterZ};
         this.facing = facing.ordinal();
         this.mirrored = mirrored;
         this.originalTileNbt = originalTileNbt == null ? null : (NBTTagCompound)originalTileNbt.copy();
         this.transactionQuarantined = false;
         this.quarantineReason = "";
         this.disassembling = false;
         this.markDirty();
      }
   }

   public ForgeDirection getFacing() {
      ForgeDirection value = ForgeDirection.getOrientation(this.facing);
      return isHorizontal(value) ? value : ForgeDirection.NORTH;
   }

   private static boolean isHorizontal(ForgeDirection value) {
      return value == ForgeDirection.NORTH || value == ForgeDirection.SOUTH || value == ForgeDirection.EAST || value == ForgeDirection.WEST;
   }

   public boolean isMasterPart() {
      return this.offset != null && this.offset.length >= 3 && this.offset[0] == 0 && this.offset[1] == 0 && this.offset[2] == 0;
   }

   public TileEntityDistillationTower master() {
      if (this.worldObj == null || this.offset == null || this.offset.length < 3) {
         return null;
      } else if (this.isMasterPart()) {
         return this;
      } else if (!this.worldObj
         .blockExists(this.xCoord - this.offset[0], this.yCoord - this.offset[1], this.zCoord - this.offset[2])) {
         return null;
      } else {
         TileEntity tile = this.worldObj
            .getTileEntity(this.xCoord - this.offset[0], this.yCoord - this.offset[1], this.zCoord - this.offset[2]);
         return tile instanceof TileEntityDistillationTower ? (TileEntityDistillationTower)tile : null;
      }
   }

   public ItemStack getOriginalBlock() {
      if (this.pos < 0) {
         return null;
      } else {
         ItemStack stack = DistillationMaterials.stackForCanonicalIndex(this.pos);
         return stack == null ? null : stack.copy();
      }
   }

   public float[] getBlockBounds() {
      if (this.formed && this.pos >= 0) {
         DistillationStructure.Entry entry = entryForIndex(this.pos);
         if (entry != null && entry.getComponent() == DistillationStructure.Component.STEEL_GRATING_SLAB_TOP) {
            return new float[]{0.0F, 0.5F, 0.0F, 1.0F, 1.0F, 1.0F};
         }

         if (entry != null && entry.getComponent() == DistillationStructure.Component.FLUID_PIPE) {
            return new float[]{0.1875F, 0.0F, 0.1875F, 0.8125F, 1.0F, 0.8125F};
         }
      }

      return new float[]{0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F};
   }

   private static DistillationStructure.Entry entryForIndex(int index) {
      for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
         if (entry.getCanonicalIndex() == index) {
            return entry;
         }
      }

      return null;
   }

   public NBTTagCompound getOriginalTileNbtCopy() {
      return this.originalTileNbt == null ? null : (NBTTagCompound)this.originalTileNbt.copy();
   }

   public void prepareFormationRollback() {
      this.formed = false;
      this.disassembling = true;
   }

   public void readCustomNBT(NBTTagCompound tag, boolean descPacket) {
      super.readCustomNBT(tag, descPacket);
      this.facing = tag.getInteger("facing");
      this.active = tag.getBoolean("active");
      this.cooldownTicks = tag.getInteger("cooldownTicks");
      this.transactionQuarantined = tag.getBoolean("transactionQuarantined");
      this.quarantineReason = tag.getString("quarantineReason");
      if (!descPacket) {
         this.recoveryRecord = tag.getString("recoveryRecord");
         if (tag.hasKey("recoveryRecord")) {
            this.transactionQuarantined = true;
            this.active = false;
            this.quarantineReason = "retired recovery owner";
         }

         this.energyStorage.readFromNBT(tag);
         this.originalTileNbt = tag.hasKey("originalTile", 10) ? tag.getCompoundTag("originalTile") : null;
         this.deliveries = new DistillationDeliveryLedger();
         this.quarantinedDeliveryNbt = null;
         if (tag.hasKey("deliveryState")) {
            NBTBase rawDelivery = tag.getTag("deliveryState");

            try {
               if (!(rawDelivery instanceof NBTTagCompound)) {
                  throw new IllegalArgumentException("deliveryState type");
               }

               this.deliveries = DistillationDeliveryCodec.read((NBTTagCompound)rawDelivery);
               if (!this.isMasterPart() && !this.deliveries.canAdmit()) {
                  throw new IllegalArgumentException("delivery on dummy");
               }

               if (this.deliveries.getPhase() == DistillationDeliveryLedger.Phase.UNCERTAIN) {
                  this.transactionQuarantined = true;
                  this.active = false;
                  this.quarantineReason = "unresolved persisted byproduct publication";
               }
            } catch (RuntimeException var6) {
               this.quarantinedDeliveryNbt = rawDelivery.copy();
               this.deliveries = new DistillationDeliveryLedger();
               this.transactionQuarantined = true;
               this.active = false;
               this.quarantineReason = "invalid persisted delivery state: " + var6.getMessage();
            }
         }

         this.quarantinedMachineStateNbt = null;
         this.quarantinedMachineStateMissing = false;
         if (!tag.hasKey("machineState")) {
            this.fluidState = new DistillationFluidState();
            this.machineState = new DistillationTransactionEngine.MachineState(this.fluidState);
            if (this.formed && this.isMasterPart()) {
               this.quarantinedMachineStateMissing = true;
               this.transactionQuarantined = true;
               this.active = false;
               this.quarantineReason = "missing persisted distillation state";
            }
         } else {
            NBTBase rawState = tag.getTag("machineState");

            try {
               if (!(rawState instanceof NBTTagCompound)) {
                  throw new IllegalArgumentException("machineState type");
               }

               this.machineState = DistillationStateCodec.read((NBTTagCompound)rawState, RECIPES);
               this.fluidState = this.machineState.getFluids();
            } catch (RuntimeException var5) {
               this.quarantinedMachineStateNbt = rawState.copy();
               this.fluidState = new DistillationFluidState();
               this.machineState = new DistillationTransactionEngine.MachineState(this.fluidState);
               this.transactionQuarantined = true;
               this.active = false;
               this.quarantineReason = "invalid persisted distillation state: " + var5.getMessage();
            }
         }
      }
   }

   public void writeCustomNBT(NBTTagCompound tag, boolean descPacket) {
      super.writeCustomNBT(tag, descPacket);
      tag.setInteger("facing", this.facing);
      tag.setBoolean("active", this.active);
      tag.setInteger("cooldownTicks", this.cooldownTicks);
      tag.setBoolean("transactionQuarantined", this.transactionQuarantined);
      tag.setString("quarantineReason", this.quarantineReason == null ? "" : this.quarantineReason);
      if (!descPacket) {
         this.energyStorage.writeToNBT(tag);
         if (!this.recoveryRecord.isEmpty()) {
            tag.setString("recoveryRecord", this.recoveryRecord);
         }

         if (this.quarantinedDeliveryNbt != null) {
            tag.setTag("deliveryState", this.quarantinedDeliveryNbt.copy());
         } else if (!this.deliveries.canAdmit()) {
            tag.setTag("deliveryState", DistillationDeliveryCodec.write(this.deliveries));
         } else {
            tag.removeTag("deliveryState");
         }

         if (this.originalTileNbt != null) {
            tag.setTag("originalTile", this.originalTileNbt.copy());
         }

         if (this.quarantinedMachineStateMissing) {
            tag.removeTag("machineState");
         } else if (this.quarantinedMachineStateNbt != null) {
            tag.setTag("machineState", this.quarantinedMachineStateNbt.copy());
         } else {
            tag.setTag("machineState", DistillationStateCodec.write(this.machineState));
         }
      }
   }

   public boolean isTransactionQuarantined() {
      TileEntityDistillationTower master = this.master();
      return master != null && master.transactionQuarantined;
   }

   public String getQuarantineReason() {
      TileEntityDistillationTower master = this.master();
      return master == null ? "missing master" : master.quarantineReason;
   }

   public boolean isUseableByPlayer(net.minecraft.entity.player.EntityPlayer player) {
      TileEntityDistillationTower m = this.master();
      if (m == null || player == null || player.worldObj != this.worldObj || player.isDead) {
         return false;
      }
      // The server decides reach; the client opens whatever screen the server opened.
      return this.worldObj.isRemote || m.formed && player.getDistanceSq(m.xCoord + 0.5, m.yCoord + 0.5, m.zCoord + 0.5) <= 64.0;
   }

   public DistillationFluidState getFluidState() {
      TileEntityDistillationTower master = this.master();
      return master == null ? null : master.fluidState;
   }

   public void updateEntity() {
      if (this.formed && this.isMasterPart() && this.worldObj != null) {
         if (this.worldObj.isRemote) {
            if (this.cooldownTicks > 0) {
               this.cooldownTicks--;
            }
         } else if (!this.working && !this.disassembling && this.liveOwner()) {
            if (!this.transactionQuarantined && PetroleumConfig.enableDistillation) {
               this.working = true;

               try {
                  this.tickOwned();
               } finally {
                  this.working = false;
               }
            } else {
               this.setActive(false);
            }
         }
      }
   }

   private void tickOwned() {
      DistillationStructure.WorldPos redstone = DistillationStructure.toWorld(
         this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, DistillationStructure.REDSTONE_IN
      );
      boolean enabled = !this.worldObj.isBlockIndirectlyGettingPowered(redstone.x, redstone.y, redstone.z);
      if (!this.deliveries.canAdmit()) {
         if (!enabled || this.flushByproducts()) {
            TileEntityDistillationTower.OutputPushResult pushed = enabled ? this.pushOutputFluids() : TileEntityDistillationTower.OutputPushResult.clean(false);
            if (pushed.uncertain) {
               this.quarantine("fluid output protocol: " + pushed.detail);
            } else {
               this.setActive(false);
               this.markMasterDirtyAndSync();
            }
         }
      } else {
         DistillationTransactionEngine.Result result = DistillationTransactionEngine.runTick(
            enabled, RECIPES, new DistillationCoFHEnergyAccount(this.energyStorage), this.machineState, new DistillationTransactionEngine.ChanceSource() {
               @Override
               public double nextUnit() {
                  return TileEntityDistillationTower.this.worldObj.rand.nextFloat();
               }
            }
         );
         if (this.shouldQuarantine(result)) {
            this.quarantine(result.getStatus() + (result.getDetail() == null ? "" : ": " + result.getDetail()));
         } else {
            boolean changed = result.didStart() || result.didComplete() || result.getEnergyConsumed() > 0;
            if (!result.didComplete() || this.admitByproducts(result.getByproducts())) {
               TileEntityDistillationTower.OutputPushResult pushed = enabled
                  ? this.pushOutputFluids()
                  : TileEntityDistillationTower.OutputPushResult.clean(false);
               if (pushed.uncertain) {
                  this.quarantine("fluid output protocol: " + pushed.detail);
               } else {
                  changed |= pushed.changed;
                  boolean processing = result.getStatus() == DistillationTransactionEngine.Status.ACTIVE
                     || result.getStatus() == DistillationTransactionEngine.Status.COMPLETED;
                  if (processing) {
                     this.cooldownTicks = 20;
                  } else if (this.cooldownTicks > 0) {
                     this.cooldownTicks--;
                  }

                  this.setActive(processing);
                  if (changed) {
                     this.markMasterDirtyAndSync();
                  }
               }
            }
         }
      }
   }

   private boolean shouldQuarantine(DistillationTransactionEngine.Result result) {
      if (result.hasUncertainMutation()) {
         return true;
      } else {
         DistillationTransactionEngine.Status status = result.getStatus();
         return status == DistillationTransactionEngine.Status.ENERGY_PROTOCOL_ERROR
            || status == DistillationTransactionEngine.Status.ENERGY_RESTORE_FAILED
            || status == DistillationTransactionEngine.Status.ENERGY_COMMIT_FAILED
            || status == DistillationTransactionEngine.Status.RNG_PROTOCOL_ERROR
            || status == DistillationTransactionEngine.Status.RECIPE_MISSING;
      }
   }

   private void quarantine(String reason) {
      this.transactionQuarantined = true;
      this.quarantineReason = reason == null ? "unknown" : reason;
      this.active = false;
      this.markMasterDirtyAndSync();
      ImmersivePetroleum.logger
         .error(
            "Distillation Tower quarantined at {},{},{}: {}",
            new Object[]{this.xCoord, this.yCoord, this.zCoord, this.quarantineReason}
         );
   }

   private void setActive(boolean next) {
      if (this.active != next) {
         this.active = next;
         this.markMasterDirtyAndSync();
      }
   }

   /** Fills the input tank from a bucket slot in the GUI. Returns the amount accepted. */
   public int fillFromGui(String fluidName, int amount, boolean simulate) {
      TileEntityDistillationTower master = this.master();
      if (master == null || fluidName == null || !allowsResourceMutation(master)) {
         return 0;
      }
      int accepted = master.fluidState.fillInput(fluidName, amount, simulate);
      if (accepted > 0 && !simulate) {
         master.markMasterDirtyAndSync();
      }
      return accepted;
   }

   /** Drains an output fluid into a container in the GUI. Returns the amount drained. */
   public int drainFromGui(String fluidName, int amount, boolean simulate) {
      TileEntityDistillationTower master = this.master();
      if (master == null || fluidName == null || !allowsResourceMutation(master)) {
         return 0;
      }
      int drained = master.fluidState.drainOutput(fluidName, amount, simulate);
      if (drained > 0 && !simulate) {
         master.markMasterDirtyAndSync();
      }
      return drained;
   }

   private void markMasterDirtyAndSync() {
      this.markDirty();
      if (this.worldObj != null) {
         this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
      }
   }

   private boolean admitByproducts(List<DistillationTransactionEngine.ProducedItem> produced) {
      List<DistillationDeliveryLedger.Entry> entries = new ArrayList<>();

      for (DistillationTransactionEngine.ProducedItem product : produced) {
         entries.add(new DistillationDeliveryLedger.Entry(product.getItemId(), product.getCount()));
      }

      this.deliveries.admit(entries);
      this.markDirty();
      return this.flushByproducts();
   }

   private boolean flushByproducts() {
      if (this.deliveries.canAdmit()) {
         return true;
      } else {
         ForgeDirection out = DistillationStructure.relativeLeft(this.getFacing(), this.mirrored).getOpposite();
         DistillationStructure.WorldPos port = DistillationStructure.toWorld(
            this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, DistillationStructure.ITEM_OUT
         );
         String failure = DistillationItemDelivery.flush(
            this.worldObj,
            port.x + out.offsetX,
            port.y + out.offsetY,
            port.z + out.offsetZ,
            out,
            this.deliveries,
            new DistillationItemDelivery.Owner() {
               @Override
               public boolean live() {
                  return TileEntityDistillationTower.this.liveOwner()
                     && !TileEntityDistillationTower.this.transactionQuarantined
                     && !TileEntityDistillationTower.this.disassembling;
               }

               @Override
               public void checkpoint() {
                  TileEntityDistillationTower.this.markDirty();
               }
            }
         );
         if (failure != null) {
            this.quarantine("byproduct publication: " + failure);
            return false;
         } else {
            return true;
         }
      }
   }

   private boolean liveOwner() {
      return this.formed
         && this.isMasterPart()
         && !this.isInvalid()
         && this.worldObj != null
         && this.worldObj.blockExists(this.xCoord, this.yCoord, this.zCoord)
         && this.worldObj.getBlock(this.xCoord, this.yCoord, this.zCoord) == PetroleumBlocks.DISTILLATION_TOWER_MULTIBLOCK
         && this.worldObj.getTileEntity(this.xCoord, this.yCoord, this.zCoord) == this;
   }

   private TileEntityDistillationTower.OutputPushResult pushOutputFluids() {
      if (this.fluidState.getOutputAmount() <= 0) {
         return TileEntityDistillationTower.OutputPushResult.clean(false);
      } else {
         ForgeDirection machineOut = this.getFacing().getOpposite();
         DistillationStructure.WorldPos port = DistillationStructure.toWorld(
            this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, DistillationStructure.FLUID_OUT
         );
         int outX = port.x + machineOut.offsetX;
         int outY = port.y + machineOut.offsetY;
         int outZ = port.z + machineOut.offsetZ;
         TileEntity tile = Utils.getExistingTileEntity(this.worldObj, outX, outY, outZ);
         if (!(tile instanceof IFluidHandler)) {
            return TileEntityDistillationTower.OutputPushResult.clean(false);
         } else {
            IFluidHandler target = (IFluidHandler)tile;
            ForgeDirection targetSide = machineOut.getOpposite();
            boolean changed = false;

            for (Entry<String, Integer> entry : this.fluidState.getOutputsSnapshot().entrySet()) {
               String fluidName = entry.getKey();
               int offered = Math.min(entry.getValue(), 100);
               if (offered > 0) {
                  Fluid fluid = FluidRegistry.getFluid(fluidName);
                  if (fluid == null) {
                     return TileEntityDistillationTower.OutputPushResult.uncertain(changed, "missing registered output fluid " + fluidName);
                  }

                  int accepted;
                  try {
                     accepted = target.fill(targetSide, new FluidStack(fluid, offered), false);
                  } catch (RuntimeException var19) {
                     return TileEntityDistillationTower.OutputPushResult.uncertain(changed, "simulate threw " + var19.getClass().getSimpleName());
                  }

                  if (accepted >= 0 && accepted <= offered) {
                     if (accepted == 0) {
                        continue;
                     }

                     int reserved = this.fluidState.drainOutput(fluidName, accepted, false);
                     if (reserved != accepted) {
                        return TileEntityDistillationTower.OutputPushResult.uncertain(changed, "internal output reserve mismatch");
                     }

                     int executed;
                     try {
                        executed = target.fill(targetSide, new FluidStack(fluid, reserved), true);
                     } catch (RuntimeException var20) {
                        return TileEntityDistillationTower.OutputPushResult.uncertain(true, "execute threw after reserving " + reserved + " mB");
                     }

                     if (executed >= 0 && executed <= reserved) {
                        if (executed < reserved) {
                           this.fluidState.addOutputs(Collections.singletonList(new DistillationRecipeSpec.FluidOutput(fluidName, reserved - executed)));
                        }

                        if (executed > 0) {
                           changed = true;
                        }
                        continue;
                     }

                     return TileEntityDistillationTower.OutputPushResult.uncertain(true, "execute returned impossible amount " + executed);
                  }

                  return TileEntityDistillationTower.OutputPushResult.uncertain(changed, "simulate returned impossible amount " + accepted);
               }
            }

            return TileEntityDistillationTower.OutputPushResult.clean(changed);
         }
      }
   }

   private boolean livePort(TileEntityDistillationTower owner) {
      return owner != null
         && owner.liveOwner()
         && this.formed
         && !this.isInvalid()
         && this.offset != null
         && this.offset.length >= 3
         && this.worldObj == owner.worldObj
         && this.worldObj.blockExists(this.xCoord, this.yCoord, this.zCoord)
         && this.worldObj.getBlock(this.xCoord, this.yCoord, this.zCoord) == PetroleumBlocks.DISTILLATION_TOWER_MULTIBLOCK
         && this.worldObj.getTileEntity(this.xCoord, this.yCoord, this.zCoord) == this
         && this.xCoord - this.offset[0] == owner.xCoord
         && this.yCoord - this.offset[1] == owner.yCoord
         && this.zCoord - this.offset[2] == owner.zCoord
         && this.facing == owner.facing
         && this.mirrored == owner.mirrored;
   }

   private static boolean allowsResourceMutation(TileEntityDistillationTower master) {
      return master != null && !master.transactionQuarantined && !master.disassembling && !master.working;
   }

   public boolean canConnectEnergy(ForgeDirection from) {
      return this.formed
         && this.pos == ENERGY_INDEX
         && sideMatches(from, ForgeDirection.UP)
         && allowsResourceMutation(this.master())
         && this.livePort(this.master());
   }

   public int receiveEnergy(ForgeDirection from, int maxReceive, boolean simulate) {
      if (this.canConnectEnergy(from) && maxReceive > 0) {
         TileEntityDistillationTower master = this.master();
         if (allowsResourceMutation(master) && this.livePort(master)) {
            int received = master.energyStorage.receiveEnergy(maxReceive, simulate);
            if (received > 0 && !simulate) {
               master.markMasterDirtyAndSync();
            }

            return received;
         } else {
            return 0;
         }
      } else {
         return 0;
      }
   }

   public int getEnergyStored(ForgeDirection from) {
      TileEntityDistillationTower master = this.master();
      return master == null ? 0 : master.energyStorage.getEnergyStored();
   }

   public int getMaxEnergyStored(ForgeDirection from) {
      TileEntityDistillationTower master = this.master();
      return master == null ? 0 : master.energyStorage.getMaxEnergyStored();
   }

   private ForgeDirection inputFace() {
      return DistillationStructure.relativeLeft(this.getFacing(), this.mirrored);
   }

   private ForgeDirection outputFace() {
      return this.getFacing().getOpposite();
   }

   private static boolean sideMatches(ForgeDirection actual, ForgeDirection expected) {
      return actual == null || actual == ForgeDirection.UNKNOWN || actual == expected;
   }

   private boolean isInputPort() {
      return this.formed && this.pos == INPUT_INDEX;
   }

   private boolean isOutputPort() {
      return this.formed && this.pos == OUTPUT_INDEX;
   }

   public int fill(ForgeDirection from, FluidStack resource, boolean doFill) {
      if (resource != null && resource.getFluid() != null && resource.amount > 0) {
         TileEntityDistillationTower master = this.master();
         if (allowsResourceMutation(master) && this.livePort(master) && this.isInputPort() && sideMatches(from, this.inputFace())) {
            int accepted = master.fluidState.fillInput(resource.getFluid().getName(), resource.amount, !doFill);
            if (accepted > 0 && doFill) {
               master.markMasterDirtyAndSync();
            }

            return accepted;
         } else {
            return 0;
         }
      } else {
         return 0;
      }
   }

   public boolean canFill(ForgeDirection from, Fluid fluid) {
      return fluid != null
         && allowsResourceMutation(this.master())
         && this.livePort(this.master())
         && this.isInputPort()
         && sideMatches(from, this.inputFace());
   }

   public boolean canDrain(ForgeDirection from, Fluid fluid) {
      TileEntityDistillationTower master = this.master();
      return allowsResourceMutation(master) && this.livePort(master) && this.isOutputPort() && sideMatches(from, this.outputFace())
         ? fluid == null || master.fluidState.getOutputAmount(fluid.getName()) > 0
         : false;
   }

   public FluidStack drain(ForgeDirection from, FluidStack resource, boolean doDrain) {
      if (resource != null && resource.getFluid() != null && resource.amount > 0) {
         TileEntityDistillationTower master = this.master();
         if (allowsResourceMutation(master) && this.livePort(master) && this.isOutputPort() && sideMatches(from, this.outputFace())) {
            String name = resource.getFluid().getName();
            int drained = master.fluidState.drainOutput(name, resource.amount, !doDrain);
            if (drained <= 0) {
               return null;
            } else {
               if (doDrain) {
                  master.markMasterDirtyAndSync();
               }

               return new FluidStack(resource.getFluid(), drained);
            }
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   public FluidStack drain(ForgeDirection from, int maxDrain, boolean doDrain) {
      if (maxDrain <= 0) {
         return null;
      } else {
         TileEntityDistillationTower master = this.master();
         if (allowsResourceMutation(master) && this.livePort(master) && this.isOutputPort() && sideMatches(from, this.outputFace())) {
            for (Entry<String, Integer> entry : master.fluidState.getOutputsSnapshot().entrySet()) {
               Fluid fluid = FluidRegistry.getFluid(entry.getKey());
               if (fluid != null) {
                  int drained = master.fluidState.drainOutput(entry.getKey(), maxDrain, !doDrain);
                  if (drained > 0) {
                     if (doDrain) {
                        master.markMasterDirtyAndSync();
                     }

                     return new FluidStack(fluid, drained);
                  }
               }
            }

            return null;
         } else {
            return null;
         }
      }
   }

   public FluidTankInfo[] getTankInfo(ForgeDirection from) {
      TileEntityDistillationTower master = this.master();
      if (master == null) {
         return new FluidTankInfo[0];
      } else if (this.isInputPort() && sideMatches(from, this.inputFace())) {
         String name = master.fluidState.getInputFluid();
         FluidStack stack = null;
         if (name != null) {
            Fluid fluid = FluidRegistry.getFluid(name);
            if (fluid != null) {
               stack = new FluidStack(fluid, master.fluidState.getInputAmount());
            }
         }

         return new FluidTankInfo[]{new FluidTankInfo(stack, master.fluidState.getInputCapacity())};
      } else if (this.isOutputPort() && sideMatches(from, this.outputFace())) {
         Map<String, Integer> snapshot = master.fluidState.getOutputsSnapshot();
         if (snapshot.isEmpty()) {
            return new FluidTankInfo[]{new FluidTankInfo(null, master.fluidState.getOutputCapacity())};
         } else {
            int free = master.fluidState.getOutputCapacity() - master.fluidState.getOutputAmount();
            List<FluidTankInfo> infos = new ArrayList<>(snapshot.size());

            for (Entry<String, Integer> entry : snapshot.entrySet()) {
               Fluid fluid = FluidRegistry.getFluid(entry.getKey());
               if (fluid != null) {
                  int amount = entry.getValue();
                  infos.add(new FluidTankInfo(new FluidStack(fluid, amount), amount + free));
               }
            }

            return infos.toArray(new FluidTankInfo[infos.size()]);
         }
      } else {
         return new FluidTankInfo[0];
      }
   }

   @SideOnly(Side.CLIENT)
   public double getMaxRenderDistanceSquared() {
      return this.formed && this.isMasterPart() ? 16384.0 : 0.0;
   }

   @SideOnly(Side.CLIENT)
   public AxisAlignedBB getRenderBoundingBox() {
      return this.formed && this.isMasterPart()
         ? AxisAlignedBB.getBoundingBox(
            this.xCoord - 4.0,
            this.yCoord - 1.0,
            this.zCoord - 4.0,
            this.xCoord + 5.0,
            this.yCoord + 18.0,
            this.zCoord + 5.0
         )
         : AxisAlignedBB.getBoundingBox(
            this.xCoord, this.yCoord, this.zCoord, this.xCoord + 1.0, this.yCoord + 1.0, this.zCoord + 1.0
         );
   }

   public boolean canRemoveByPlayer() {
      TileEntityDistillationTower owner = this.master();
      return owner != null
         && this.livePort(owner)
         && !owner.working
         && !owner.disassembling
         && !owner.transactionQuarantined
         && owner.deliveries.canAdmit()
         && owner.quarantinedDeliveryNbt == null;
   }

   public String getRecoveryRecordName() {
      return this.recoveryRecord;
   }

   private void preserveRecovery(NBTTagCompound state, String reason) {
      if (this.recoveryRecord.isEmpty()) {
         this.recoveryRecord = DistillationRecoveryRecord.preserve(this.worldObj, state, reason);
         this.markDirty();
         ImmersivePetroleum.logger.warn("Distillation recovery record preserved: {} reason={}", new Object[]{this.recoveryRecord, reason});
      }
   }

   public void invalidate() {
      if (this.formed && this.worldObj != null && !this.worldObj.isRemote && !this.disassembling) {
         this.disassembleStructure();
      }

      super.invalidate();
   }

   private void disassembleStructure() {
      int masterX = this.xCoord - this.offset[0];
      int masterY = this.yCoord - this.offset[1];
      int masterZ = this.zCoord - this.offset[2];
      ForgeDirection machineFacing = this.getFacing();
      TileEntityDistillationTower owner = this.master();
      if (owner == null) {
         owner = this;
      }

      NBTTagCompound recovery = new NBTTagCompound();
      owner.writeCustomNBT(recovery, false);
      recovery.setInteger("x", masterX);
      recovery.setInteger("y", masterY);
      recovery.setInteger("z", masterZ);
      if (owner.transactionQuarantined || !owner.deliveries.canAdmit() || owner.quarantinedDeliveryNbt != null) {
         owner.preserveRecovery(recovery, "external removal with unresolved state");
      }

      List<TileEntityDistillationTower.RestorePart> parts = new ArrayList<>(DistillationStructure.getEntries().size());

      for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
         DistillationStructure.WorldPos world = DistillationStructure.toWorld(masterX, masterY, masterZ, machineFacing, this.mirrored, entry.getPos());
         if (this.worldObj.blockExists(world.x, world.y, world.z)) {
            TileEntity tile = (TileEntity)(world.x == this.xCoord && world.y == this.yCoord && world.z == this.zCoord
               ? this
               : this.worldObj.getTileEntity(world.x, world.y, world.z));
            if (tile instanceof TileEntityDistillationTower) {
               TileEntityDistillationTower formedPart = (TileEntityDistillationTower)tile;
               if (formedPart.formed
                  && formedPart.pos == entry.getCanonicalIndex()
                  && formedPart.offset != null
                  && formedPart.offset.length >= 3
                  && formedPart.xCoord - formedPart.offset[0] == masterX
                  && formedPart.yCoord - formedPart.offset[1] == masterY
                  && formedPart.zCoord - formedPart.offset[2] == masterZ
                  && formedPart.facing == this.facing
                  && formedPart.mirrored == this.mirrored) {
                  NBTTagCompound original = formedPart.getOriginalTileNbtCopy();
                  parts.add(new TileEntityDistillationTower.RestorePart(entry, world, original, formedPart));
               }
            }
         }
      }

      for (TileEntityDistillationTower.RestorePart part : parts) {
         part.owner.formed = false;
         part.owner.disassembling = true;
      }

      for (TileEntityDistillationTower.RestorePart part : parts) {
         if (part.world.x == this.xCoord && part.world.y == this.yCoord && part.world.z == this.zCoord) {
            this.spawnOriginalDrop(part.entry);
         } else {
            this.restorePart(part);
         }
      }
   }

   private void restorePart(TileEntityDistillationTower.RestorePart part) {
      if (this.worldObj.blockExists(part.world.x, part.world.y, part.world.z)
         && this.worldObj.getBlock(part.world.x, part.world.y, part.world.z) == PetroleumBlocks.DISTILLATION_TOWER_MULTIBLOCK
         && this.worldObj.getTileEntity(part.world.x, part.world.y, part.world.z) == part.owner) {
         this.worldObj
            .setBlock(
               part.world.x,
               part.world.y,
               part.world.z,
               DistillationMaterials.getBlock(part.entry.getComponent()),
               DistillationMaterials.getWorldMeta(part.entry.getComponent()),
               3
            );
         if (part.originalTileNbt != null) {
            TileEntity restored = this.worldObj.getTileEntity(part.world.x, part.world.y, part.world.z);
            if (restored != null) {
               NBTTagCompound tag = (NBTTagCompound)part.originalTileNbt.copy();
               tag.setInteger("x", part.world.x);
               tag.setInteger("y", part.world.y);
               tag.setInteger("z", part.world.z);
               restored.readFromNBT(tag);
               restored.markDirty();
            }
         }

         this.worldObj.markBlockForUpdate(part.world.x, part.world.y, part.world.z);
      }
   }

   private void spawnOriginalDrop(DistillationStructure.Entry entry) {
      if (this.worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops")) {
         ItemStack stack = DistillationMaterials.stackFor(entry.getComponent());
         if (stack != null) {
            EntityItem item = new EntityItem(
               this.worldObj, this.xCoord + 0.5, this.yCoord + 0.5, this.zCoord + 0.5, stack.copy()
            );
            this.worldObj.spawnEntityInWorld(item);
         }
      }
   }

   private static final class OutputPushResult {
      private final boolean changed;
      private final boolean uncertain;
      private final String detail;

      private OutputPushResult(boolean changed, boolean uncertain, String detail) {
         this.changed = changed;
         this.uncertain = uncertain;
         this.detail = detail;
      }

      static TileEntityDistillationTower.OutputPushResult clean(boolean changed) {
         return new TileEntityDistillationTower.OutputPushResult(changed, false, null);
      }

      static TileEntityDistillationTower.OutputPushResult uncertain(boolean changed, String detail) {
         return new TileEntityDistillationTower.OutputPushResult(changed, true, detail);
      }
   }

   private static final class RestorePart {
      private final DistillationStructure.Entry entry;
      private final DistillationStructure.WorldPos world;
      private final NBTTagCompound originalTileNbt;
      private final TileEntityDistillationTower owner;

      private RestorePart(
         DistillationStructure.Entry entry, DistillationStructure.WorldPos world, NBTTagCompound originalTileNbt, TileEntityDistillationTower owner
      ) {
         this.owner = owner;
         this.entry = entry;
         this.world = world;
         this.originalTileNbt = originalTileNbt;
      }
   }
}
