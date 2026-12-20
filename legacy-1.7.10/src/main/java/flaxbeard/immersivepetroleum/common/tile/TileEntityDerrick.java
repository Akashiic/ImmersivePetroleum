package flaxbeard.immersivepetroleum.common.tile;

import blusunrize.immersiveengineering.common.IEContent;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMultiblockPart;
import cofh.api.energy.EnergyStorage;
import cofh.api.energy.IEnergyReceiver;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickDrillingEngine;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickFluidBufferAdapter;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickFluidState;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickGrid;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickMaterials;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickPhysicalWorldAdapter;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickPressureEngine;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickPressureTapAdapter;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickStateCodec;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickStructure;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirResolver;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRuntime;
import flaxbeard.immersivepetroleum.common.well.WellColumn;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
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

public final class TileEntityDerrick extends TileEntityMultiblockPart implements IEnergyReceiver, IFluidHandler, IInventory {
   private static final int ENERGY_INDEX = DerrickStructure.canonicalIndex(DerrickStructure.ENERGY_IN);
   private static final int INPUT_INDEX = DerrickStructure.canonicalIndex(DerrickStructure.FLUID_IN);
   private static final int OUTPUT_INDEX = DerrickStructure.canonicalIndex(DerrickStructure.FLUID_OUT);
   private static final int MASTER_INDEX = DerrickStructure.canonicalIndex(DerrickStructure.MASTER);
   private static final int SAVE_SCHEMA = 1;
   public final EnergyStorage energyStorage = new EnergyStorage(16000, 16000, 16000);
   public int facing = ForgeDirection.NORTH.ordinal();
   public boolean active;
   public int rotation;
   private boolean spilling;
   private String spilledFluid;
   private boolean redstoned;
   private String status = "idle";
   private boolean transactionQuarantined;
   private String quarantineReason = "";
   private NBTTagCompound originalTileNbt;
   private NBTBase invalidOriginalTile;
   private NBTBase invalidMachineState;
   private NBTTagCompound invalidRuntimeEnvelope;
   private boolean missingMachineState;
   private boolean disassembling;
   private boolean recoveryPublished;
   private boolean recoveryPublicationUncertain;
   private boolean pipeDropUncertain;
   private transient boolean publishingInventory;
   private transient boolean publishingRecovery;
   private DerrickFluidState fluidState = new DerrickFluidState();
   private DerrickGrid grid;
   private final DerrickDrillingEngine.State timer = new DerrickDrillingEngine.State();
   private ItemStack pipeStack;
   private transient TileEntityWell cachedWell;
   private transient long tapRevision = Long.MIN_VALUE;
   private transient List<DerrickPressureEngine.PressureTap> cachedTaps;
   private transient boolean dispatching;
   private int syncedProgress;
   private int syncedTarget = 384;
   private int syncedTankAmount;
   private String syncedTankFluid = "";

   public void configureFormed(
      DerrickStructure.Entry entry, int masterX, int masterY, int masterZ, ForgeDirection direction, boolean mirror, NBTTagCompound original
   ) {
      if (entry != null && horizontal(direction)) {
         DerrickStructure.WorldPos expected = DerrickStructure.toWorld(masterX, masterY, masterZ, direction, mirror, entry.getPos());
         if (this.xCoord == expected.x && this.yCoord == expected.y && this.zCoord == expected.z) {
            this.formed = true;
            this.pos = entry.getCanonicalIndex();
            this.offset = new int[]{this.xCoord - masterX, this.yCoord - masterY, this.zCoord - masterZ};
            this.facing = direction.ordinal();
            this.mirrored = mirror;
            this.originalTileNbt = original == null ? null : (NBTTagCompound)original.copy();
            this.invalidOriginalTile = null;
            this.disassembling = false;
            this.markDirty();
         } else {
            throw new IllegalArgumentException("part offset");
         }
      } else {
         throw new IllegalArgumentException("entry/facing");
      }
   }

   public boolean isFormed() {
      return this.formed;
   }

   public boolean isMirrored() {
      return this.mirrored;
   }

   public ForgeDirection getFacing() {
      return horizontal(ForgeDirection.getOrientation(this.facing)) ? ForgeDirection.getOrientation(this.facing) : ForgeDirection.NORTH;
   }

   private static boolean horizontal(ForgeDirection d) {
      return d == ForgeDirection.NORTH || d == ForgeDirection.SOUTH || d == ForgeDirection.WEST || d == ForgeDirection.EAST;
   }

   public DerrickStructure.Entry getEntry() {
      return DerrickStructure.getEntryByIndex(this.pos);
   }

   public boolean isMasterPart() {
      return this.pos == MASTER_INDEX && this.offset != null && this.offset.length == 3 && this.offset[0] == 0 && this.offset[1] == 0 && this.offset[2] == 0;
   }

   private boolean validPlacement() {
      if (this.offset != null && this.offset.length == 3 && horizontal(ForgeDirection.getOrientation(this.facing))) {
         DerrickStructure.Entry entry = this.getEntry();
         if (entry != null && Math.abs((long)this.offset[0]) <= 4L && this.offset[1] >= 0 && this.offset[1] < 8 && Math.abs((long)this.offset[2]) <= 4L) {
            DerrickStructure.WorldPos expected = DerrickStructure.toWorld(
               this.xCoord - this.offset[0],
               this.yCoord - this.offset[1],
               this.zCoord - this.offset[2],
               this.getFacing(),
               this.mirrored,
               entry.getPos()
            );
            return expected.x == this.xCoord && expected.y == this.yCoord && expected.z == this.zCoord;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public TileEntityDerrick master() {
      if (!this.formed || !this.validPlacement()) {
         return null;
      } else if (this.isMasterPart()) {
         return this;
      } else {
         int mx = this.xCoord - this.offset[0];
         int my = this.yCoord - this.offset[1];
         int mz = this.zCoord - this.offset[2];
         if (this.worldObj != null && this.worldObj.blockExists(mx, my, mz)) {
            TileEntity tile = this.worldObj.getTileEntity(mx, my, mz);
            if (!(tile instanceof TileEntityDerrick)) {
               return null;
            } else {
               TileEntityDerrick master = (TileEntityDerrick)tile;
               return master.formed && master.isMasterPart() && master.facing == this.facing && master.mirrored == this.mirrored ? master : null;
            }
         } else {
            return null;
         }
      }
   }

   public NBTTagCompound getOriginalTileNbtCopy() {
      return this.originalTileNbt == null ? null : (NBTTagCompound)this.originalTileNbt.copy();
   }

   public void prepareFormationRollback() {
      this.formed = false;
      this.disassembling = true;
   }

   public ItemStack getOriginalBlock() {
      return DerrickMaterials.stackForCanonicalIndex(this.pos);
   }

   public float[] getBlockBounds() {
      DerrickStructure.Entry entry = this.getEntry();
      return entry != null && entry.getComponent() == DerrickStructure.Component.STEEL_GRATING_SLAB_TOP
         ? new float[]{0.0F, 0.5F, 0.0F, 1.0F, 1.0F, 1.0F}
         : new float[]{0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F};
   }

   public AxisAlignedBB getRenderBoundingBox() {
      return AxisAlignedBB.getBoundingBox(
         this.xCoord - 2.5,
         this.yCoord,
         this.zCoord - 2.5,
         this.xCoord + 3.5,
         this.yCoord + 8.5,
         this.zCoord + 3.5
      );
   }

   public double getMaxRenderDistanceSquared() {
      return this.formed && this.isMasterPart() ? 16384.0 : 0.0;
   }

   public boolean isTransactionQuarantined() {
      TileEntityDerrick m = this.master();
      return this.transactionQuarantined || m != null && m.transactionQuarantined;
   }

   public String getQuarantineReason() {
      TileEntityDerrick m = this.master();
      return !this.transactionQuarantined && m != null ? m.quarantineReason : this.quarantineReason;
   }

   public String getStatusText() {
      TileEntityDerrick m = this.master();
      return "gui.immersivepetroleum.derrick.status." + (m == null ? this.status : m.status);
   }

   public int getEnergyStored() {
      TileEntityDerrick m = this.master();
      return m == null ? 0 : m.energyStorage.getEnergyStored();
   }

   public int getTankAmount() {
      TileEntityDerrick m = this.master();
      return m == null ? 0 : (m.worldObj != null && m.worldObj.isRemote ? m.syncedTankAmount : m.fluidState.getAmount());
   }

   public String getTankFluidName() {
      TileEntityDerrick m = this.master();
      return m == null ? "" : (m.worldObj != null && m.worldObj.isRemote ? m.syncedTankFluid : m.fluidState.getFluidName());
   }

   public int getDrillingProgress() {
      TileEntityDerrick m = this.master();
      return m == null ? 0 : m.syncedProgress;
   }

   public int getCommittedDrillSteps() {
      return this.getDrillingProgress();
   }

   public int getDrillingTarget() {
      TileEntityDerrick m = this.master();
      return m == null ? 384 : m.syncedTarget;
   }

   public boolean isActive() {
      TileEntityDerrick m = this.master();
      return m != null && m.active;
   }

   public boolean isSpilling() {
      TileEntityDerrick m = this.master();
      return m != null && m.spilling;
   }

   public String getSpilledFluidName() {
      TileEntityDerrick m = this.master();
      return m == null ? null : m.spilledFluid;
   }

   public int getPipeCount() {
      ItemStack stack = this.getStackInSlot(0);
      return stack == null ? 0 : stack.stackSize;
   }

   public TileEntityWell getWell() {
      TileEntityDerrick m = this.master();
      return m == null ? null : m.findWell(false);
   }

   public DerrickGrid getConfiguredGrid() {
      TileEntityDerrick m = this.master();
      return m == null ? null : m.grid;
   }

   public boolean canConfigureGrid(EntityPlayer player) {
      TileEntityDerrick m = this.master();
      if (m != null && m.serverAvailable() && PetroleumConfig.enableDerrick && m.isUseableByPlayer(player)) {
         try {
            TileEntityWell well = m.findWell(false);
            return well == null
               || well.isStateValid() && well.getPipeUnits() == 0 && well.getWellPipeLength() == 0 && !well.isDrillingCompleted() && !well.isSelfDestruct();
         } catch (RuntimeException var4) {
            m.quarantine("grid Well lookup failed: " + var4.toString());
            return false;
         }
      } else {
         return false;
      }
   }

   public boolean configureGrid(EntityPlayer player, DerrickGrid next) {
      TileEntityDerrick m = this.master();
      if (next != null && m != null && m.canConfigureGrid(player) && m.allPartsLoaded()) {
         DerrickGrid.Topology topology = next.toTopology(m.xCoord, m.zCoord);

         try {
            TileEntityWell well = m.findWell(false);
            if (well != null) {
               if (next.isEmpty()) {
                  well.configureTopology(Collections.singletonList(new WellColumn(m.xCoord, m.zCoord)), 0);
               } else {
                  well.configureTopology(topology.getTappedColumns(), topology.getAdditionalPipes());
               }

               m.syncedTarget = well.getMaxPipeLength();
            } else {
               m.syncedTarget = 384 + topology.getAdditionalPipes();
            }

            m.grid = next;
            m.cachedTaps = null;
            m.sync();
            return true;
         } catch (RuntimeException var6) {
            m.quarantine("grid topology update failed: " + var6.toString());
            return false;
         }
      } else {
         return false;
      }
   }

   public boolean fillFromHeldContainer(EntityPlayer player) {
      TileEntityDerrick m = this.master();
      if (m != null && m.serverAvailable() && m.isUseableByPlayer(player)) {
         ItemStack held = player.getCurrentEquippedItem();
         if (held != null && held.stackSize == 1) {
            boolean waterBucket = held.getItem() == Items.water_bucket;
            if (!waterBucket && held.getItem() != PetroleumItems.CONCRETE_BUCKET) {
               return false;
            } else {
               FluidStack offered = waterBucket ? new FluidStack(FluidRegistry.WATER, 1000) : PetroleumItems.CONCRETE_BUCKET.getFluid(held);
               if (offered != null && offered.amount > 0 && offered.amount <= 1000) {
                  try {
                     TileEntityWell well = m.findWell(false);
                     if (well != null && well.isStateValid()) {
                        String name = offered.getFluid().getName();
                        int accepted = 0;

                        for (int candidate = offered.amount; candidate > 0; candidate -= Math.min(125, candidate)) {
                           accepted = well.fillDerrickTank(m.fluidState, name, candidate, m.realPipeLength(well), true);
                           if (accepted > 0) {
                              break;
                           }
                        }

                        if (accepted <= 0) {
                           return false;
                        } else {
                           ItemStack remainder = new ItemStack(Items.bucket);
                           if (accepted < offered.amount) {
                              remainder = new ItemStack(PetroleumItems.CONCRETE_BUCKET);
                              FluidStack remaining = offered.copy();
                              remaining.amount -= accepted;
                              if (PetroleumItems.CONCRETE_BUCKET.fill(remainder, remaining, true) != remaining.amount) {
                                 return false;
                              }
                           }

                           int committed = well.fillDerrickTank(m.fluidState, name, accepted, m.realPipeLength(well), false);
                           if (committed != accepted) {
                              if (committed > 0) {
                                 m.fluidState.drain(name, committed, false);
                              }

                              m.quarantine("bucket transaction admission changed");
                              return false;
                           } else {
                              if (!player.capabilities.isCreativeMode) {
                                 player.inventory.setInventorySlotContents(player.inventory.currentItem, remainder);
                                 player.inventory.markDirty();
                              }

                              m.sync();
                              return true;
                           }
                        }
                     } else {
                        return false;
                     }
                  } catch (RuntimeException var11) {
                     m.quarantine("bucket input failed: " + var11.toString());
                     return false;
                  }
               } else {
                  return false;
               }
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public void readCustomNBT(NBTTagCompound tag, boolean descPacket) {
      super.readCustomNBT(tag, descPacket);
      this.facing = tag.getInteger("facing");
      this.active = tag.getBoolean("active");
      this.spilling = tag.getBoolean("spilling");
      this.spilledFluid = tag.getString("spilledFluid");
      this.status = tag.getString("status");
      if (!this.status.matches("[a-z_]{1,64}")) {
         this.status = "idle";
      }

      this.transactionQuarantined = tag.getBoolean("transactionQuarantined");
      this.recoveryPublished = tag.getBoolean("recoveryPublished");
      this.recoveryPublicationUncertain = tag.getBoolean("recoveryPublicationUncertain");
      this.pipeDropUncertain = tag.getBoolean("pipeDropUncertain");
      this.quarantineReason = tag.getString("quarantineReason");
      this.syncedProgress = Math.max(0, tag.getInteger("progress"));
      this.syncedTarget = Math.max(384, tag.getInteger("target"));
      this.cachedWell = null;
      this.cachedTaps = null;
      if (descPacket) {
         this.energyStorage.setEnergyStored(Math.max(0, tag.getInteger("energyView")));
         this.syncedTankAmount = Math.max(0, Math.min(8000, tag.getInteger("tankAmount")));
         this.syncedTankFluid = tag.getString("tankFluid");
      } else {
         this.originalTileNbt = tag.hasKey("originalTile", 10) ? (NBTTagCompound)tag.getCompoundTag("originalTile").copy() : null;
         this.invalidOriginalTile = tag.hasKey("originalTile") && !tag.hasKey("originalTile", 10)
            ? tag.getTag("originalTile").copy()
            : null;
         this.invalidMachineState = null;
         this.invalidRuntimeEnvelope = tag.hasKey("invalidRuntimeEnvelope", 10)
            ? (NBTTagCompound)tag.getCompoundTag("invalidRuntimeEnvelope").copy()
            : null;
         this.missingMachineState = false;
         this.fluidState = new DerrickFluidState();
         this.grid = null;
         this.pipeStack = null;
         this.timer.resetTimer();
         this.energyStorage.setEnergyStored(0);
         NBTBase raw = tag.getTag("machineState");

         try {
            requireBoolean(tag, "transactionQuarantined");
            requireBoolean(tag, "recoveryPublished");
            requireBoolean(tag, "recoveryPublicationUncertain");
            requireBoolean(tag, "pipeDropUncertain");
            if (!tag.hasKey("quarantineReason", 8)) {
               throw new IllegalArgumentException("invalid quarantine reason");
            }

            if (this.invalidRuntimeEnvelope != null) {
               throw new IllegalArgumentException("preserved invalid runtime envelope");
            }

            if (this.invalidOriginalTile != null) {
               throw new IllegalArgumentException("invalid originalTile NBT type");
            }

            if (this.formed && !this.validPlacement()) {
               throw new IllegalArgumentException("invalid formed part placement");
            }

            if (!this.isMasterPart()) {
               if (raw != null) {
                  throw new IllegalArgumentException("dummy part owns machine payload");
               }

               return;
            }

            if (!(raw instanceof NBTTagCompound)) {
               throw new IllegalArgumentException("missing or non-compound machineState");
            }

            NBTTagCompound machine = (NBTTagCompound)raw;
            if (!machine.hasKey("schema", 3) || machine.getInteger("schema") != 1) {
               throw new IllegalArgumentException("unsupported runtime schema");
            }

            if (!machine.hasKey("core", 10) || !machine.hasKey("energy", 3) || !machine.hasKey("timer", 3)) {
               throw new IllegalArgumentException("missing runtime field");
            }

            int energy = machine.getInteger("energy");
            if (energy < 0 || energy > 16000) {
               throw new IllegalArgumentException("invalid energy");
            }

            DerrickStateCodec.Snapshot core = DerrickStateCodec.read(machine.getCompoundTag("core"));
            ItemStack savedPipe = null;
            if (machine.hasKey("pipe")) {
               if (!machine.hasKey("pipe", 10)) {
                  throw new IllegalArgumentException("invalid pipe NBT type");
               }

               savedPipe = ItemStack.loadItemStackFromNBT(machine.getCompoundTag("pipe"));
               if (!validPipe(savedPipe) || savedPipe.stackSize < 1 || savedPipe.stackSize > 64) {
                  throw new IllegalArgumentException("invalid pipe stack");
               }
            }

            this.timer.restoreTimer(machine.getInteger("timer"));
            this.fluidState = core.getFluid();
            this.grid = core.getGrid();
            this.redstoned = core.isRedstoned();
            this.energyStorage.setEnergyStored(energy);
            this.pipeStack = savedPipe;
         } catch (RuntimeException var8) {
            if (this.invalidRuntimeEnvelope == null) {
               this.invalidRuntimeEnvelope = (NBTTagCompound)tag.copy();
            }

            this.invalidMachineState = raw == null ? null : raw.copy();
            this.missingMachineState = raw == null;
            this.transactionQuarantined = true;
            this.quarantineReason = "persisted Derrick state: " + var8.getMessage();
            this.active = false;
            this.spilling = false;
            this.status = "quarantined";
         }
      }
   }

   public void writeCustomNBT(NBTTagCompound tag, boolean descPacket) {
      super.writeCustomNBT(tag, descPacket);
      tag.setInteger("facing", this.facing);
      tag.setBoolean("active", this.active);
      tag.setBoolean("spilling", this.spilling);
      tag.setString("spilledFluid", this.spilledFluid == null ? "" : this.spilledFluid);
      tag.setString("status", this.status);
      tag.setBoolean("transactionQuarantined", this.transactionQuarantined);
      tag.setBoolean("recoveryPublished", this.recoveryPublished);
      tag.setBoolean("recoveryPublicationUncertain", this.recoveryPublicationUncertain);
      tag.setBoolean("pipeDropUncertain", this.pipeDropUncertain);
      tag.setString("quarantineReason", this.quarantineReason);
      tag.setInteger("progress", this.syncedProgress);
      tag.setInteger("target", this.syncedTarget);
      if (descPacket) {
         tag.setInteger("energyView", this.energyStorage.getEnergyStored());
         tag.setInteger("tankAmount", this.fluidState.getAmount());
         tag.setString("tankFluid", this.fluidState.getFluidName() == null ? "" : this.fluidState.getFluidName());
      } else {
         if (this.invalidOriginalTile != null) {
            tag.setTag("originalTile", this.invalidOriginalTile.copy());
         } else if (this.originalTileNbt != null) {
            tag.setTag("originalTile", this.originalTileNbt.copy());
         }

         if (this.invalidRuntimeEnvelope != null) {
            tag.setTag("invalidRuntimeEnvelope", this.invalidRuntimeEnvelope.copy());
         }

         if (this.invalidMachineState != null) {
            tag.setTag("machineState", this.invalidMachineState.copy());
         } else if (this.isMasterPart() && !this.missingMachineState) {
            NBTTagCompound machine = new NBTTagCompound();
            machine.setInteger("schema", 1);
            machine.setInteger("energy", this.energyStorage.getEnergyStored());
            machine.setInteger("timer", this.timer.getTimer());
            machine.setTag(
               "core",
               DerrickStateCodec.write(
                  new DerrickStateCodec.Snapshot(
                     this.grid,
                     this.fluidState,
                     this.active,
                     this.spilling,
                     this.redstoned,
                     this.spilledFluid != null && !this.spilledFluid.isEmpty() ? this.spilledFluid : null
                  )
               )
            );
            if (this.pipeStack != null) {
               machine.setTag("pipe", this.pipeStack.writeToNBT(new NBTTagCompound()));
            }

            tag.setTag("machineState", machine);
         }
      }
   }

   private static void requireBoolean(NBTTagCompound tag, String key) {
      if (!tag.hasKey(key, 1) || tag.getByte(key) != 0 && tag.getByte(key) != 1) {
         throw new IllegalArgumentException("invalid " + key + " flag");
      }
   }

   public void updateEntity() {
      if (this.formed && this.isMasterPart() && this.worldObj != null && this.validPlacement()) {
         if (this.worldObj.isRemote) {
            if (this.active) {
               this.rotation = (this.rotation + 10) % 2160;
            }

            flaxbeard.immersivepetroleum.client.derrick.DerrickClient.tick(this, this.active, this.spilling, this.spilledFluid);
         } else if (!this.dispatching) {
            String oldStatus = this.status;
            boolean oldActive = this.active;
            boolean oldSpilling = this.spilling;
            int oldEnergy = this.energyStorage.getEnergyStored();
            int oldTimer = this.timer.getTimer();
            int oldFluid = this.fluidState.getAmount();
            int oldPipes = this.pipeStack == null ? 0 : this.pipeStack.stackSize;
            int oldProgress = this.syncedProgress;
            int oldTarget = this.syncedTarget;
            boolean oldRedstone = this.redstoned;
            this.active = false;
            this.spilling = false;
            if (this.transactionQuarantined) {
               this.status = "quarantined";
               this.syncIfChanged(oldStatus, oldActive, oldSpilling);
            } else if (!PetroleumConfig.enableDerrick) {
               this.status = "disabled";
               this.syncIfChanged(oldStatus, oldActive, oldSpilling);
            } else if (!this.allPartsLoaded()) {
               this.status = this.transactionQuarantined ? "quarantined" : "structure_unloaded";
               this.syncIfChanged(oldStatus, oldActive, oldSpilling);
            } else {
               this.dispatching = true;

               try {
                  if (this.worldObj.provider.dimensionId != 0 || this.yCoord >= 63) {
                     TileEntityWell well = this.findWell(true);
                     if (well == null) {
                        this.status = "no_well";
                        return;
                     }

                     if (!well.isStateValid()) {
                        this.quarantine("Well state: " + well.getStateError());
                        return;
                     }

                     well.abortSelfDestructSequence();
                     if (well.getTappedColumns().isEmpty() && this.pipeStack != null) {
                        if (this.grid != null && !this.grid.isEmpty()) {
                           DerrickGrid.Topology topology = this.grid.toTopology(this.xCoord, this.zCoord);
                           well.configureTopology(topology.getTappedColumns(), topology.getAdditionalPipes());
                        } else {
                           well.configureTopology(Collections.singletonList(new WellColumn(this.xCoord, this.zCoord)), 0);
                        }
                     }

                     DerrickStructure.WorldPos redstone = DerrickStructure.toWorld(
                        this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, DerrickStructure.REDSTONE_IN
                     );
                     this.redstoned = this.worldObj.isBlockIndirectlyGettingPowered(redstone.x, redstone.y, redstone.z);
                     DerrickDrillingEngine.Result result = well.runDerrickTick(
                        !this.redstoned,
                        this.timer,
                        this.realPipeLength(well),
                        new TileEntityDerrick.EnergyAdapter(),
                        new TileEntityDerrick.PipeAdapter(),
                        new DerrickFluidBufferAdapter(this.fluidState),
                        new DerrickPhysicalWorldAdapter(this.worldObj, well, this.xCoord, this.yCoord, this.zCoord)
                     );
                     this.status = result.getStatus().name().toLowerCase(Locale.ENGLISH);
                     this.active = result.isDrilling();
                     if (!result.hasUncertainMutation()
                        && !this.status.endsWith("protocol_error")
                        && !this.status.startsWith("energy_restore")
                        && !this.status.startsWith("energy_commit")) {
                        if (well.isDrillingCompleted()) {
                           this.releasePressure(well);
                        }

                        return;
                     }

                     this.quarantine(this.status + ": " + result.getDetail());
                     return;
                  }

                  this.spilling = true;
                  this.spilledFluid = "water";
                  this.status = "flooded";
               } catch (RuntimeException var17) {
                  this.quarantine(var17.getClass().getSimpleName() + ": " + var17.getMessage());
                  return;
               } finally {
                  this.dispatching = false;
                  if (this.cachedWell != null && this.cachedWell.isStateValid()) {
                     this.syncedProgress = this.cachedWell.getWellPipeLength();
                     this.syncedTarget = this.cachedWell.getMaxPipeLength();
                  }

                  if (!this.spilling) {
                     this.spilledFluid = null;
                  }

                  if (oldEnergy != this.energyStorage.getEnergyStored()
                     || oldTimer != this.timer.getTimer()
                     || oldFluid != this.fluidState.getAmount()
                     || oldPipes != (this.pipeStack == null ? 0 : this.pipeStack.stackSize)
                     || oldProgress != this.syncedProgress
                     || oldTarget != this.syncedTarget
                     || oldRedstone != this.redstoned) {
                     this.markDirty();
                  }

                  this.syncIfChanged(oldStatus, oldActive, oldSpilling);
               }
            }
         }
      }
   }

   private boolean allPartsLoaded() {
      for (DerrickStructure.Entry entry : DerrickStructure.getEntries()) {
         DerrickStructure.WorldPos at = DerrickStructure.toWorld(
            this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, entry.getPos()
         );
         if (!this.worldObj.blockExists(at.x, at.y, at.z)) {
            return false;
         }

         TileEntity tile = this.worldObj.getTileEntity(at.x, at.y, at.z);
         if (!(tile instanceof TileEntityDerrick) || !this.owns((TileEntityDerrick)tile, entry, this.xCoord, this.yCoord, this.zCoord)) {
            this.quarantine("formed structure missing part " + entry.getCanonicalIndex());
            return false;
         }

         if (((TileEntityDerrick)tile).transactionQuarantined) {
            this.quarantine("formed part " + entry.getCanonicalIndex() + " quarantined: " + ((TileEntityDerrick)tile).quarantineReason);
            return false;
         }
      }

      return true;
   }

   private int realPipeLength(TileEntityWell well) {
      return this.yCoord - 1 - well.yCoord;
   }

   private TileEntityWell findWell(boolean create) {
      if (this.worldObj != null && this.worldObj.blockExists(this.xCoord, this.yCoord, this.zCoord)) {
         if (this.cachedWell != null
            && !this.cachedWell.isInvalid()
            && this.worldObj.getTileEntity(this.cachedWell.xCoord, this.cachedWell.yCoord, this.cachedWell.zCoord)
               == this.cachedWell) {
            return this.cachedWell;
         } else {
            this.cachedWell = null;
            this.cachedTaps = null;

            for (int y = this.yCoord - 1; y >= 0; y--) {
               if (!this.worldObj.blockExists(this.xCoord, y, this.zCoord)) {
                  return null;
               }

               Block block = this.worldObj.getBlock(this.xCoord, y, this.zCoord);
               if (block == PetroleumBlocks.WELL) {
                  TileEntity tile = this.worldObj.getTileEntity(this.xCoord, y, this.zCoord);
                  if (!(tile instanceof TileEntityWell)) {
                     throw new IllegalStateException("Well missing tile");
                  }

                  this.cachedWell = (TileEntityWell)tile;
                  return this.cachedWell;
               }

               if (block == Blocks.bedrock) {
                  if (create && !this.worldObj.isRemote) {
                     if (!this.worldObj.setBlock(this.xCoord, y, this.zCoord, PetroleumBlocks.WELL, 0, 3)) {
                        throw new IllegalStateException("Well placement rejected");
                     }

                     TileEntity tile = this.worldObj.getTileEntity(this.xCoord, y, this.zCoord);
                     if (!(tile instanceof TileEntityWell)) {
                        throw new IllegalStateException("Well placement has no tile");
                     }

                     this.cachedWell = (TileEntityWell)tile;
                     return this.cachedWell;
                  }

                  return null;
               }
            }

            return null;
         }
      } else {
         return null;
      }
   }

   private void releasePressure(TileEntityWell well) {
      if (this.cachedTaps == null || this.tapRevision != well.getTopologyRevision()) {
         List<DerrickPressureEngine.PressureTap> taps = new ArrayList<>();

         for (WellColumn column : well.getTappedColumns()) {
            ReservoirResolver.Result resolved = ReservoirRuntime.getResolver().resolveOrCreate(this.worldObj, column.getX(), column.getZ());
            if (!resolved.isSuccess()) {
               if (resolved.getStatus() != ReservoirResolver.ResultStatus.OUTSIDE && resolved.getStatus() != ReservoirResolver.ResultStatus.NO_ELIGIBLE_TYPE) {
                  throw new IllegalStateException("reservoir resolver " + resolved.getStatus() + ": " + resolved.getReason());
               }
            } else {
               taps.add(new DerrickPressureTapAdapter(resolved.getRecord(), resolved.getType(), resolved.getFieldStrength()));
            }
         }

         this.cachedTaps = Collections.unmodifiableList(taps);
         this.tapRevision = well.getTopologyRevision();
      }

      ForgeDirection outward = DerrickStructure.relativeLeft(this.getFacing(), this.mirrored);
      DerrickStructure.WorldPos port = DerrickStructure.toWorld(
         this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, DerrickStructure.FLUID_OUT
      );
      int ox = port.x + outward.offsetX;
      int oz = port.z + outward.offsetZ;
      if (!this.worldObj.blockExists(ox, port.y, oz)) {
         this.status = "structure_unloaded";
      } else {
         final TileEntity target = this.worldObj.getTileEntity(ox, port.y, oz);
         final ForgeDirection from = outward.getOpposite();
         DerrickPressureEngine.OutputPort output = target instanceof IFluidHandler ? new DerrickPressureEngine.OutputPort() {
            @Override
            public int fill(String name, int amount, boolean simulate) {
               Fluid fluid = FluidRegistry.getFluid(name);
               if (fluid == null) {
                  throw new IllegalStateException("unregistered reservoir fluid " + name);
               } else {
                  return ((IFluidHandler)target).fill(from, new FluidStack(fluid, amount), !simulate);
               }
            }
         } : null;
         DerrickPressureEngine.Result result = DerrickPressureEngine.runTick(this.cachedTaps, output);
         this.status = result.getStatus().name().toLowerCase(Locale.ENGLISH);
         this.spilling = result.getSpilled() > 0;
         this.spilledFluid = this.spilling ? result.getFluidName() : null;
         if (result.hasUncertainMutation()
            || result.getStatus() == DerrickPressureEngine.Status.SOURCE_PROTOCOL_ERROR
            || result.getStatus() == DerrickPressureEngine.Status.OUTPUT_PROTOCOL_ERROR) {
            this.quarantine(this.status + ": " + result.getDetail());
         }
      }
   }

   private void syncIfChanged(String before, boolean wasActive, boolean wasSpilling) {
      if (!before.equals(this.status)
         || wasActive != this.active
         || wasSpilling != this.spilling
         || this.active && this.worldObj.getTotalWorldTime() % 20L == 0L) {
         this.sync();
      }
   }

   private void sync() {
      this.markDirty();
      if (this.worldObj != null && !this.worldObj.isRemote) {
         this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
      }
   }

   private void quarantine(String reason) {
      this.transactionQuarantined = true;
      this.quarantineReason = reason == null ? "unknown" : reason;
      this.status = "quarantined";
      this.active = false;
      this.spilling = false;
      this.sync();
      if (ImmersivePetroleum.logger != null) {
         ImmersivePetroleum.logger
            .error("Derrick quarantined at {},{},{}: {}", new Object[]{this.xCoord, this.yCoord, this.zCoord, this.quarantineReason});
      }
   }

   private boolean serverAvailable() {
      return this.formed && !this.transactionQuarantined && !this.dispatching && this.worldObj != null && !this.worldObj.isRemote;
   }

   public boolean canConnectEnergy(ForgeDirection from) {
      TileEntityDerrick m = this.master();
      return !this.transactionQuarantined && m != null && !m.transactionQuarantined && this.pos == ENERGY_INDEX && from == ForgeDirection.UP;
   }

   public int receiveEnergy(ForgeDirection from, int amount, boolean simulate) {
      TileEntityDerrick m = this.master();
      if (this.canConnectEnergy(from) && m != null && m.serverAvailable() && amount > 0) {
         int received = m.energyStorage.receiveEnergy(amount, simulate);
         if (received > 0 && !simulate) {
            m.markDirty();
         }

         return received;
      } else {
         return 0;
      }
   }

   public int getEnergyStored(ForgeDirection from) {
      return this.getEnergyStored();
   }

   public int getMaxEnergyStored(ForgeDirection from) {
      return this.master() == null ? 0 : 16000;
   }

   public int fill(ForgeDirection from, FluidStack resource, boolean doFill) {
      TileEntityDerrick m = this.master();
      if (!this.transactionQuarantined
         && m != null
         && m.serverAvailable()
         && this.pos == INPUT_INDEX
         && from == this.getFacing().getOpposite()
         && resource != null
         && resource.getFluid() != null
         && resource.amount > 0
         && resource.tag == null) {
         TileEntityWell well;
         try {
            well = m.findWell(false);
         } catch (RuntimeException var7) {
            m.quarantine("fluid input Well lookup failed: " + var7.toString());
            return 0;
         }

         if (well != null && well.isStateValid()) {
            int accepted = well.fillDerrickTank(m.fluidState, resource.getFluid().getName(), resource.amount, m.realPipeLength(well), !doFill);
            if (accepted > 0 && doFill) {
               m.sync();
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
      return fluid != null && this.fill(from, new FluidStack(fluid, 1), false) > 0;
   }

   public FluidStack drain(ForgeDirection from, FluidStack resource, boolean doDrain) {
      return null;
   }

   public FluidStack drain(ForgeDirection from, int maxDrain, boolean doDrain) {
      return null;
   }

   public boolean canDrain(ForgeDirection from, Fluid fluid) {
      return false;
   }

   public FluidTankInfo[] getTankInfo(ForgeDirection from) {
      TileEntityDerrick m = this.master();
      if (!this.transactionQuarantined && m != null && !m.transactionQuarantined) {
         if (this.pos == OUTPUT_INDEX && from == DerrickStructure.relativeLeft(this.getFacing(), this.mirrored)) {
            return new FluidTankInfo[]{new FluidTankInfo(null, 0)};
         } else if (this.pos == INPUT_INDEX && from == this.getFacing().getOpposite()) {
            Fluid fluid = FluidRegistry.getFluid(m.getTankFluidName());
            return new FluidTankInfo[]{new FluidTankInfo(fluid != null && m.getTankAmount() != 0 ? new FluidStack(fluid, m.getTankAmount()) : null, 8000)};
         } else {
            return new FluidTankInfo[0];
         }
      } else {
         return new FluidTankInfo[0];
      }
   }

   private static boolean validPipe(ItemStack stack) {
      return stack != null
         && IEContent.blockMetalDevice2 != null
         && stack.getItem() == Item.getItemFromBlock(IEContent.blockMetalDevice2)
         && stack.getItemDamage() == 5
         && !stack.hasTagCompound();
   }

   public int getSizeInventory() {
      return 1;
   }

   public ItemStack getStackInSlot(int slot) {
      TileEntityDerrick m = this.master();
      return !this.transactionQuarantined && slot == 0 && m != null && !m.transactionQuarantined ? m.pipeStack : null;
   }

   public ItemStack decrStackSize(int slot, int count) {
      TileEntityDerrick m = this.master();
      if (!this.transactionQuarantined && slot == 0 && count > 0 && m != null && m.serverAvailable() && m.pipeStack != null) {
         ItemStack removed = m.pipeStack.splitStack(Math.min(count, m.pipeStack.stackSize));
         if (m.pipeStack.stackSize <= 0) {
            m.pipeStack = null;
         }

         m.sync();
         return removed;
      } else {
         return null;
      }
   }

   public ItemStack getStackInSlotOnClosing(int slot) {
      return null;
   }

   public void setInventorySlotContents(int slot, ItemStack stack) {
      TileEntityDerrick m = this.master();
      if (!this.transactionQuarantined && slot == 0 && m != null && !m.dispatching && !m.transactionQuarantined) {
         if (stack == null || validPipe(stack) && stack.stackSize >= 1 && stack.stackSize <= 64) {
            m.pipeStack = stack;
            m.sync();
         }
      }
   }

   public String getInventoryName() {
      return "container.immersivepetroleum.derrick";
   }

   public boolean hasCustomInventoryName() {
      return false;
   }

   public int getInventoryStackLimit() {
      return 64;
   }

   public boolean isUseableByPlayer(EntityPlayer player) {
      TileEntityDerrick m = this.master();
      return !this.transactionQuarantined
         && player != null
         && m != null
         && !m.transactionQuarantined
         && this.worldObj != null
         && player.worldObj == this.worldObj
         && m.worldObj == this.worldObj
         && this.worldObj.getTileEntity(this.xCoord, this.yCoord, this.zCoord) == this
         && player.getDistanceSq(this.xCoord + 0.5, this.yCoord + 0.5, this.zCoord + 0.5) <= 64.0;
   }

   public void openInventory() {
   }

   public void closeInventory() {
   }

   public boolean isItemValidForSlot(int slot, ItemStack stack) {
      return slot == 0 && validPipe(stack);
   }

   public void invalidate() {
      if (this.formed && this.worldObj != null && !this.worldObj.isRemote && !this.disassembling) {
         this.disassembleInternal(true);
      }

      this.cachedWell = null;
      this.cachedTaps = null;
      super.invalidate();
   }

   public void disassemble() {
      this.disassembleInternal(false);
   }

   public boolean prepareForBreak() {
      if (this.worldObj != null && !this.worldObj.isRemote) {
         if (this.formed && this.validPlacement()) {
            int mx = this.xCoord - this.offset[0];
            int my = this.yCoord - this.offset[1];
            int mz = this.zCoord - this.offset[2];
            List<TileEntityDerrick> parts = new ArrayList<>();

            for (DerrickStructure.Entry entry : DerrickStructure.getEntries()) {
               DerrickStructure.WorldPos at = DerrickStructure.toWorld(mx, my, mz, this.getFacing(), this.mirrored, entry.getPos());
               if (!this.worldObj.blockExists(at.x, at.y, at.z)) {
                  return false;
               }

               TileEntity tile = this.worldObj.getTileEntity(at.x, at.y, at.z);
               if (tile instanceof TileEntityDerrick && this.owns((TileEntityDerrick)tile, entry, mx, my, mz)) {
                  parts.add((TileEntityDerrick)tile);
               }
            }

            TileEntityDerrick m = this.master();
            if (m != null && !m.publishInventoryDrop()) {
               return false;
            } else {
               for (TileEntityDerrick part : parts) {
                  if (!part.publishRecovery()) {
                     return false;
                  }
               }

               return true;
            }
         } else {
            return this.publishRecovery();
         }
      } else {
         return true;
      }
   }

   private boolean publishRecovery() {
      if (!this.recoveryPublicationUncertain && !this.publishingRecovery) {
         if (!this.recoveryPublished
            && (this.transactionQuarantined || this.invalidMachineState != null || this.invalidOriginalTile != null || this.missingMachineState)) {
            if (PetroleumItems.DERRICK_RECOVERY != null && this.worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops")) {
               NBTTagCompound snapshot = new NBTTagCompound();
               this.writeToNBT(snapshot);
               ItemStack capsule = new ItemStack(PetroleumItems.DERRICK_RECOVERY);
               NBTTagCompound capsuleTag = new NBTTagCompound();
               capsuleTag.setTag("immersivepetroleumDerrickRecovery", snapshot);
               capsule.setTagCompound(capsuleTag);
               this.publishingRecovery = true;

               try {
                  if (!this.worldObj
                     .spawnEntityInWorld(
                        new EntityItem(this.worldObj, this.xCoord + 0.5, this.yCoord + 0.5, this.zCoord + 0.5, capsule)
                     )) {
                     return false;
                  }
               } catch (RuntimeException var9) {
                  this.recoveryPublicationUncertain = true;
                  this.markDirty();
                  return false;
               } finally {
                  this.publishingRecovery = false;
               }

               this.recoveryPublished = true;
               this.markDirty();
               return true;
            } else {
               return false;
            }
         } else {
            return true;
         }
      } else {
         return false;
      }
   }

   private boolean publishInventoryDrop() {
      if (this.pipeDropUncertain || this.publishingInventory) {
         return false;
      } else if (this.pipeStack == null) {
         return true;
      } else if (validPipe(this.pipeStack) && this.pipeStack.stackSize > 0 && this.pipeStack.stackSize <= 64) {
         if (!this.worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops")) {
            this.pipeStack = null;
            this.markDirty();
            return true;
         } else {
            this.publishingInventory = true;
            boolean previousDispatch = this.dispatching;
            this.dispatching = true;

            boolean var9;
            try {
               ItemStack offered = this.pipeStack.copy();
               if (this.worldObj
                  .spawnEntityInWorld(new EntityItem(this.worldObj, this.xCoord + 0.5, this.yCoord + 0.5, this.zCoord + 0.5, offered))) {
                  this.pipeStack = null;
                  this.markDirty();
                  return true;
               }

               var9 = false;
            } catch (RuntimeException var7) {
               this.pipeDropUncertain = true;
               this.quarantine("pipe item publication uncertain: " + var7.getMessage());
               return false;
            } finally {
               this.dispatching = previousDispatch;
               this.publishingInventory = false;
            }

            return var9;
         }
      } else {
         this.quarantine("invalid pipe inventory during disassembly");
         return this.publishRecovery();
      }
   }

   private boolean owns(TileEntityDerrick part, DerrickStructure.Entry entry, int mx, int my, int mz) {
      return part.formed
         && part.validPlacement()
         && part.pos == entry.getCanonicalIndex()
         && part.facing == this.facing
         && part.mirrored == this.mirrored
         && part.xCoord - part.offset[0] == mx
         && part.yCoord - part.offset[1] == my
         && part.zCoord - part.offset[2] == mz;
   }

   private void disassembleInternal(boolean breaking) {
      if (this.worldObj != null && !this.worldObj.isRemote && this.formed && !this.disassembling && this.validPlacement()) {
         int mx = this.xCoord - this.offset[0];
         int my = this.yCoord - this.offset[1];
         int mz = this.zCoord - this.offset[2];
         TileEntityDerrick m = this.master();
         List<TileEntityDerrick.RestorePart> parts = new ArrayList<>();

         for (DerrickStructure.Entry entry : DerrickStructure.getEntries()) {
            DerrickStructure.WorldPos at = DerrickStructure.toWorld(mx, my, mz, this.getFacing(), this.mirrored, entry.getPos());
            if (!this.worldObj.blockExists(at.x, at.y, at.z)) {
               if (m != null) {
                  m.quarantine("disassembly deferred: unloaded structure");
               }

               return;
            }

            TileEntity tile = this.worldObj.getTileEntity(at.x, at.y, at.z);
            if (tile instanceof TileEntityDerrick && this.owns((TileEntityDerrick)tile, entry, mx, my, mz)) {
               parts.add(new TileEntityDerrick.RestorePart((TileEntityDerrick)tile, entry, at));
            }
         }

         if (m == null || m.publishInventoryDrop()) {
            for (TileEntityDerrick.RestorePart part : parts) {
               if (!part.tile.publishRecovery()) {
                  return;
               }
            }

            if (m != null) {
               try {
                  TileEntityWell well = m.findWell(false);
                  if (well != null && well.isStateValid() && !well.isDrillingCompleted()) {
                     if (well.getWellPipeLength() > 0) {
                        well.startSelfDestructSequence();
                     } else {
                        this.worldObj.setBlock(well.xCoord, well.yCoord, well.zCoord, Blocks.bedrock, 0, 3);
                     }
                  }
               } catch (RuntimeException var14) {
                  m.quarantine("Well teardown failed: " + var14.getMessage());
                  if (!m.publishRecovery()) {
                     return;
                  }
               }
            }

            for (TileEntityDerrick.RestorePart partx : parts) {
               partx.tile.disassembling = true;
            }

            for (TileEntityDerrick.RestorePart partx : parts) {
               if (!breaking || partx.tile != this) {
                  Block block = DerrickMaterials.getBlock(partx.entry.getComponent());
                  int meta = DerrickMaterials.getWorldMeta(partx.entry.getComponent());

                  try {
                     if (!this.worldObj.setBlock(partx.at.x, partx.at.y, partx.at.z, block, meta, 3)
                        || this.worldObj.getBlock(partx.at.x, partx.at.y, partx.at.z) != block
                        || this.worldObj.getBlockMetadata(partx.at.x, partx.at.y, partx.at.z) != meta) {
                        throw new IllegalStateException("original block restoration rejected/replaced");
                     }

                     if (partx.original != null) {
                        TileEntity restored = this.worldObj.getTileEntity(partx.at.x, partx.at.y, partx.at.z);
                        if (restored == null) {
                           throw new IllegalStateException("original tile missing after restoration");
                        }

                        NBTTagCompound original = (NBTTagCompound)partx.original.copy();
                        original.setInteger("x", partx.at.x);
                        original.setInteger("y", partx.at.y);
                        original.setInteger("z", partx.at.z);
                        restored.readFromNBT(original);
                        restored.markDirty();
                     }

                     partx.tile.formed = false;
                  } catch (RuntimeException var13) {
                     partx.tile.disassembling = false;
                     partx.tile.quarantine("original restoration failed: " + var13.getMessage());
                     partx.tile.publishRecovery();
                  }
               } else {
                  partx.tile.formed = false;
                  this.dropStack(DerrickMaterials.stackFor(partx.entry.getComponent()), this.xCoord, this.yCoord, this.zCoord);
               }
            }
         }
      }
   }

   private void dropStack(ItemStack stack, int x, int y, int z) {
      if (stack != null && this.worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops")) {
         this.worldObj.spawnEntityInWorld(new EntityItem(this.worldObj, x + 0.5, y + 0.5, z + 0.5, stack.copy()));
      }
   }

   private final class EnergyAdapter implements DerrickDrillingEngine.EnergyAccount {
      private EnergyAdapter() {
      }

      @Override
      public int extract(int amount, boolean simulate) {
         return TileEntityDerrick.this.energyStorage.extractEnergy(amount, simulate);
      }

      @Override
      public void restore(int amount) {
         if (amount >= 0 && amount <= TileEntityDerrick.this.energyStorage.getMaxEnergyStored() - TileEntityDerrick.this.energyStorage.getEnergyStored()) {
            TileEntityDerrick.this.energyStorage.setEnergyStored(TileEntityDerrick.this.energyStorage.getEnergyStored() + amount);
         } else {
            throw new IllegalStateException("energy rollback overflow");
         }
      }
   }

   private final class PipeAdapter implements DerrickDrillingEngine.PipeInventory {
      private PipeAdapter() {
      }

      @Override
      public int getCount() {
         return TileEntityDerrick.this.pipeStack == null
            ? 0
            : (TileEntityDerrick.validPipe(TileEntityDerrick.this.pipeStack) ? TileEntityDerrick.this.pipeStack.stackSize : -1);
      }

      @Override
      public boolean consumeOne() {
         if (this.getCount() <= 0) {
            return false;
         } else {
            if (--TileEntityDerrick.this.pipeStack.stackSize == 0) {
               TileEntityDerrick.this.pipeStack = null;
            }

            return true;
         }
      }

      @Override
      public void restoreOne() {
         if (TileEntityDerrick.this.pipeStack == null) {
            TileEntityDerrick.this.pipeStack = new ItemStack(IEContent.blockMetalDevice2, 1, 5);
         } else {
            if (!TileEntityDerrick.validPipe(TileEntityDerrick.this.pipeStack) || TileEntityDerrick.this.pipeStack.stackSize >= 64) {
               throw new IllegalStateException("pipe rollback overflow");
            }

            TileEntityDerrick.this.pipeStack.stackSize++;
         }
      }
   }

   private static final class RestorePart {
      private final TileEntityDerrick tile;
      private final DerrickStructure.Entry entry;
      private final DerrickStructure.WorldPos at;
      private final NBTTagCompound original;

      private RestorePart(TileEntityDerrick tile, DerrickStructure.Entry entry, DerrickStructure.WorldPos at) {
         this.tile = tile;
         this.entry = entry;
         this.at = at;
         this.original = tile.getOriginalTileNbtCopy();
      }
   }
}
