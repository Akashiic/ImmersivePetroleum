package flaxbeard.immersivepetroleum.common.tile;

import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMultiblockPart;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankMaterials;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankState;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankStructure;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidContainerItem;
import net.minecraftforge.fluids.IFluidHandler;

public final class TileEntityOilTank extends TileEntityMultiblockPart implements IFluidHandler {
   private static final int MASTER_INDEX = OilTankStructure.canonicalIndex(OilTankStructure.MASTER);
   private int facing = ForgeDirection.NORTH.ordinal();
   private OilTankState state = new OilTankState();
   private NBTTagCompound invalidEnvelope;
   private NBTTagCompound originalTile;
   private boolean disassembling;
   private boolean recoveryPublished;
   private boolean recoveryUncertain;
   private transient boolean publishingRecovery;
   private transient boolean lifecycleBusy;
   private transient boolean syncPending;
   private transient int previousComparator = -1;
   private transient int[] previousLayers = new int[]{-1, -1, -1};

   public void configureFormed(OilTankStructure.Entry entry, int mx, int my, int mz, ForgeDirection direction, boolean mirror, NBTTagCompound original) {
      OilTankStructure.WorldPos at = OilTankStructure.toWorld(mx, my, mz, direction, mirror, entry.getPos());
      if (at.x == this.xCoord && at.y == this.yCoord && at.z == this.zCoord) {
         this.formed = true;
         this.pos = entry.getCanonicalIndex();
         this.offset = new int[]{this.xCoord - mx, this.yCoord - my, this.zCoord - mz};
         this.facing = direction.ordinal();
         this.mirrored = mirror;
         this.originalTile = original == null ? null : (NBTTagCompound)original.copy();
         this.disassembling = false;
         this.markDirty();
      } else {
         throw new IllegalArgumentException("part position");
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

   public OilTankStructure.Entry getEntry() {
      return OilTankStructure.getEntryByIndex(this.pos);
   }

   public boolean isMasterPart() {
      return this.pos == MASTER_INDEX && this.offset != null && this.offset.length == 3 && this.offset[0] == 0 && this.offset[1] == 0 && this.offset[2] == 0;
   }

   private static boolean horizontal(ForgeDirection side) {
      return side == ForgeDirection.NORTH || side == ForgeDirection.SOUTH || side == ForgeDirection.EAST || side == ForgeDirection.WEST;
   }

   private boolean validPlacement() {
      if (this.offset != null
         && this.offset.length == 3
         && this.getEntry() != null
         && horizontal(ForgeDirection.getOrientation(this.facing))
         && Math.abs((long)this.offset[0]) <= 5L
         && Math.abs((long)this.offset[2]) <= 5L
         && this.offset[1] >= 0
         && this.offset[1] < 4) {
         OilTankStructure.WorldPos at = OilTankStructure.toWorld(
            this.xCoord - this.offset[0],
            this.yCoord - this.offset[1],
            this.zCoord - this.offset[2],
            this.getFacing(),
            this.mirrored,
            this.getEntry().getPos()
         );
         return at.x == this.xCoord && at.y == this.yCoord && at.z == this.zCoord;
      } else {
         return false;
      }
   }

   public TileEntityOilTank master() {
      return this.formed && this.validPlacement() && this.boundToWorld() ? this.masterAtStructure() : null;
   }

   private TileEntityOilTank masterAtStructure() {
      if (this.formed && this.validPlacement() && this.worldObj != null) {
         int mx = this.xCoord - this.offset[0];
         int my = this.yCoord - this.offset[1];
         int mz = this.zCoord - this.offset[2];
         if (this.worldObj.blockExists(mx, my, mz) && this.worldObj.getBlock(mx, my, mz) == PetroleumBlocks.OIL_TANK_MULTIBLOCK) {
            TileEntity raw = this.worldObj.getTileEntity(mx, my, mz);
            if (!(raw instanceof TileEntityOilTank)) {
               return null;
            } else {
               TileEntityOilTank other = (TileEntityOilTank)raw;
               return other.formed && other.boundToWorld() && other.isMasterPart() && other.facing == this.facing && other.mirrored == this.mirrored
                  ? other
                  : null;
            }
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private boolean boundToWorld() {
      return !this.isInvalid()
         && this.worldObj != null
         && this.worldObj.blockExists(this.xCoord, this.yCoord, this.zCoord)
         && this.worldObj.getBlock(this.xCoord, this.yCoord, this.zCoord) == PetroleumBlocks.OIL_TANK_MULTIBLOCK
         && this.worldObj.getTileEntity(this.xCoord, this.yCoord, this.zCoord) == this;
   }

   private boolean usable() {
      return this.formed
         && this.boundToWorld()
         && !this.disassembling
         && !this.lifecycleBusy
         && !this.worldObj.isRemote
         && PetroleumConfig.enableOilTank
         && this.invalidEnvelope == null
         && !this.state.isQuarantined()
         && !this.state.isDispatching();
   }

   private boolean localHealthy(TileEntityOilTank master) {
      if (this.invalidEnvelope == null && !this.state.isQuarantined()) {
         return true;
      } else {
         if (master != null && this.worldObj != null && !this.worldObj.isRemote) {
            master.state.quarantine("quarantined part interaction: " + this.state.getReason());
            master.changed();
         }

         return false;
      }
   }

   private boolean validateLoadedParts() {
      for (OilTankStructure.Entry entry : OilTankStructure.getEntries()) {
         OilTankStructure.WorldPos at = OilTankStructure.toWorld(
            this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, entry.getPos()
         );
         if (!this.worldObj.blockExists(at.x, at.y, at.z)) {
            return false;
         }

         TileEntity raw = this.worldObj.getTileEntity(at.x, at.y, at.z);
         if (raw instanceof TileEntityOilTank && this.owns((TileEntityOilTank)raw, entry, this.xCoord, this.yCoord, this.zCoord)) {
            TileEntityOilTank part = (TileEntityOilTank)raw;
            if (part.invalidEnvelope == null && !part.state.isQuarantined()) {
               continue;
            }

            this.state.quarantine("quarantined structure part: " + part.state.getReason());
            this.changed();
            return false;
         }

         this.state.quarantine("formed structure ownership changed");
         this.changed();
         return false;
      }

      return true;
   }

   public int getTankAmount() {
      TileEntityOilTank m = this.master();
      return m == null ? 0 : m.state.getAmount();
   }

   public String getTankFluidName() {
      TileEntityOilTank m = this.master();
      return m == null ? null : m.state.getFluid();
   }

   public boolean isTransactionQuarantined() {
      TileEntityOilTank m = this.master();
      return this.invalidEnvelope != null || this.state.isQuarantined() || m != null && m.state.isQuarantined();
   }

   public String getQuarantineReason() {
      TileEntityOilTank m = this.master();
      return m == null ? this.state.getReason() : m.state.getReason();
   }

   public int getPendingOutput() {
      TileEntityOilTank m = this.master();
      return m == null ? 0 : m.state.getPendingOutput();
   }

   public boolean isOutput(OilTankState.Port port) {
      TileEntityOilTank m = this.master();
      return m != null && m.state.isOutput(port);
   }

   public boolean isRedstoneInverted() {
      TileEntityOilTank m = this.master();
      return m != null && m.state.isRedstoneInverted();
   }

   public NBTTagCompound getOriginalTileNbtCopy() {
      return this.originalTile == null ? null : (NBTTagCompound)this.originalTile.copy();
   }

   public ItemStack getOriginalBlock() {
      return OilTankMaterials.stackForCanonicalIndex(this.pos);
   }

   public void prepareFormationRollback() {
      this.formed = false;
      this.disassembling = true;
   }

   public float[] getBlockBounds() {
      OilTankStructure.Entry entry = this.getEntry();
      return entry != null && entry.getComponent() == OilTankStructure.Component.STEEL_GRATING_SLAB_TOP
         ? new float[]{0.0F, 0.5F, 0.0F, 1.0F, 1.0F, 1.0F}
         : new float[]{0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F};
   }

   public AxisAlignedBB getRenderBoundingBox() {
      return AxisAlignedBB.getBoundingBox(
         this.xCoord - 3.5,
         this.yCoord,
         this.zCoord - 3.5,
         this.xCoord + 4.5,
         this.yCoord + 4.5,
         this.zCoord + 4.5
      );
   }

   public double getMaxRenderDistanceSquared() {
      return this.formed && this.isMasterPart() ? 16384.0 : 0.0;
   }

   private OilTankState.Port ownPort() {
      return this.getEntry() == null ? null : OilTankState.Port.at(this.getEntry().getPos());
   }

   private TileEntityOilTank fluidMaster(ForgeDirection side, boolean output) {
      OilTankState.Port port = this.ownPort();
      TileEntityOilTank m = this.master();
      return this.invalidEnvelope == null
            && !this.state.isQuarantined()
            && m != null
            && m.usable()
            && port != null
            && port.direction(this.getFacing(), this.mirrored) == side
            && m.state.isOutput(port) == output
         ? m
         : null;
   }

   private static boolean liquid(Fluid fluid) {
      return fluid != null && !fluid.isGaseous();
   }

   public boolean canFill(ForgeDirection side, Fluid fluid) {
      return liquid(fluid) && this.fluidMaster(side, false) != null;
   }

   public boolean canDrain(ForgeDirection side, Fluid fluid) {
      TileEntityOilTank m = this.fluidMaster(side, true);
      return m != null && m.state.getAmount() > 0 && (fluid == null || fluid.getName().equals(m.state.getFluid()));
   }

   public int fill(ForgeDirection side, FluidStack resource, boolean execute) {
      TileEntityOilTank m = this.fluidMaster(side, false);
      if (m != null && resource != null && liquid(resource.getFluid())) {
         int accepted = m.state.fill(resource.getFluid().getName(), resource.tag, resource.amount, !execute);
         if (execute && accepted > 0) {
            m.changed();
         }

         return accepted;
      } else {
         return 0;
      }
   }

   private FluidStack snapshot(int amount) {
      Fluid fluid = FluidRegistry.getFluid(this.state.getFluid());
      if (fluid != null && amount > 0) {
         FluidStack stack = new FluidStack(fluid, amount);
         stack.tag = this.state.getFluidTag();
         return stack;
      } else {
         return null;
      }
   }

   public FluidStack drain(ForgeDirection side, int amount, boolean execute) {
      TileEntityOilTank m = this.fluidMaster(side, true);
      if (m == null) {
         return null;
      } else {
         FluidStack out = m.snapshot(Math.min(Math.max(0, amount), m.state.getAmount()));
         if (out != null && execute) {
            m.state.drain(out.amount, false);
            m.changed();
         }

         return out;
      }
   }

   public FluidStack drain(ForgeDirection side, FluidStack resource, boolean execute) {
      TileEntityOilTank m = this.fluidMaster(side, true);
      return m != null && resource != null && m.state.matches(resource.getFluid().getName(), resource.tag) ? this.drain(side, resource.amount, execute) : null;
   }

   public FluidTankInfo[] getTankInfo(ForgeDirection side) {
      OilTankState.Port port = this.ownPort();
      TileEntityOilTank m = this.master();
      return m != null && port != null && port.direction(this.getFacing(), this.mirrored) == side
         ? new FluidTankInfo[]{new FluidTankInfo(m.snapshot(m.state.getAmount()), 1024000)}
         : new FluidTankInfo[0];
   }

   public boolean togglePort() {
      TileEntityOilTank m = this.master();
      if (m != null && this.localHealthy(m) && m.usable() && m.state.toggle(this.ownPort())) {
         m.changed();
         return true;
      } else {
         return false;
      }
   }

   public boolean toggleRedstone() {
      TileEntityOilTank m = this.master();
      if (m != null && this.localHealthy(m) && m.usable() && this.getEntry() != null) {
         OilTankStructure.LocalPos p = this.getEntry().getPos();
         if (!p.equals(OilTankStructure.REDSTONE_A) && !p.equals(OilTankStructure.REDSTONE_B)) {
            return false;
         } else {
            m.state.invertRedstone();
            m.changed();
            return true;
         }
      } else {
         return false;
      }
   }

   public int getComparatorOutput() {
      TileEntityOilTank m = this.master();
      if (m != null && this.getEntry() != null) {
         OilTankStructure.LocalPos p = this.getEntry().getPos();
         return !this.isMasterPart() && !p.equals(OilTankStructure.REDSTONE_A) && !p.equals(OilTankStructure.REDSTONE_B)
            ? m.state.comparator(p.y)
            : m.state.comparator(-1);
      } else {
         return 0;
      }
   }

   private void changed() {
      this.markDirty();
      this.syncPending = true;
   }

   private boolean powered() {
      for (OilTankStructure.LocalPos local : new OilTankStructure.LocalPos[]{OilTankStructure.REDSTONE_A, OilTankStructure.REDSTONE_B}) {
         OilTankStructure.WorldPos p = OilTankStructure.toWorld(
            this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, local
         );
         if (this.worldObj.blockExists(p.x, p.y, p.z) && this.worldObj.isBlockIndirectlyGettingPowered(p.x, p.y, p.z)) {
            return true;
         }
      }

      return false;
   }

   private TileEntity adjacent(OilTankState.Port port) {
      OilTankStructure.WorldPos at = OilTankStructure.toWorld(
         this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, port.pos
      );
      ForgeDirection dir = port.direction(this.getFacing(), this.mirrored);
      int x = at.x + dir.offsetX;
      int y = at.y + dir.offsetY;
      int z = at.z + dir.offsetZ;
      return this.worldObj.blockExists(x, y, z) ? this.worldObj.getTileEntity(x, y, z) : null;
   }

   private boolean equalize(OilTankState.Port first, OilTankState.Port second) {
      if (this.state.isOutput(first) == this.state.isOutput(second)) {
         return false;
      } else {
         TileEntity raw = this.adjacent(first);
         if (!(raw instanceof TileEntityOilTank)) {
            return false;
         } else {
            TileEntityOilTank other = ((TileEntityOilTank)raw).master();
            if (other != null && other != this && other.usable() && other.validateLoadedParts()) {
               int moved = OilTankState.equalize(this.state, other.state);
               if (moved == 0) {
                  return false;
               } else {
                  this.changed();
                  other.changed();
                  return true;
               }
            } else {
               return false;
            }
         }
      }
   }

   public void updateEntity() {
      if (this.formed && this.isMasterPart() && this.worldObj != null && !this.worldObj.isRemote) {
         if (this.usable() && this.validateLoadedParts()) {
            boolean balancing = this.equalize(OilTankState.Port.A, OilTankState.Port.C);
            balancing = this.equalize(OilTankState.Port.B, OilTankState.Port.D) || balancing;
            if (this.state.isRedstoneEnabled(this.powered()) && this.state.getAmount() > 0) {
               for (OilTankState.Port port : OilTankState.Port.values()) {
                  if (!this.usable() || this.state.getAmount() == 0) {
                     break;
                  }

                  if (!balancing && this.state.isOutput(port) || balancing && port == OilTankState.Port.BOTTOM) {
                     final TileEntity raw = this.adjacent(port);
                     if (raw instanceof IFluidHandler && (!(raw instanceof TileEntityOilTank) || ((TileEntityOilTank)raw).master() != this)) {
                        final ForgeDirection side = port.direction(this.getFacing(), this.mirrored).getOpposite();
                        int before = this.state.getAmount();
                        this.state.push(new OilTankState.Output() {
                           @Override
                           public int fill(String fluid, NBTTagCompound tag, int amount, boolean simulate) {
                              Fluid resolved = FluidRegistry.getFluid(fluid);
                              if (resolved == null) {
                                 throw new IllegalStateException("fluid registration disappeared");
                              } else {
                                 FluidStack offer = new FluidStack(resolved, amount);
                                 offer.tag = tag;
                                 return ((IFluidHandler)raw).fill(side, offer, !simulate);
                              }
                           }
                        });
                        if (before != this.state.getAmount() || this.state.isQuarantined()) {
                           this.changed();
                        }
                     }
                  }
               }
            }
         }

         if (this.syncPending) {
            this.syncPending = false;
            this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
            int full = this.state.comparator(-1);
            boolean comparator = full != this.previousComparator;
            this.previousComparator = full;

            for (int layer = 0; layer < 3; layer++) {
               int value = this.state.comparator(layer);
               comparator |= value != this.previousLayers[layer];
               this.previousLayers[layer] = value;
            }

            if (comparator) {
               for (OilTankStructure.Entry entry : OilTankStructure.getEntries()) {
                  OilTankStructure.WorldPos at = OilTankStructure.toWorld(
                     this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, entry.getPos()
                  );
                  if (this.worldObj.blockExists(at.x, at.y, at.z)) {
                     this.worldObj.notifyBlocksOfNeighborChange(at.x, at.y, at.z, PetroleumBlocks.OIL_TANK_MULTIBLOCK);
                  }
               }
            }
         }
      }
   }

   public boolean interactContainer(EntityPlayer player) {
      TileEntityOilTank m = this.master();
      if (m != null
         && player != null
         && player.worldObj == this.worldObj
         && !player.isDead
         && !(player.getDistanceSq(this.xCoord + 0.5, this.yCoord + 0.5, this.zCoord + 0.5) > 64.0)
         && this.localHealthy(m)
         && !m.lifecycleBusy
         && !m.state.isDispatching()
         && (this.worldObj.isRemote || m.usable())) {
         ItemStack held = player.getCurrentEquippedItem();
         if (held != null && held.stackSize > 0) {
            ItemStack before = held.copy();
            m.lifecycleBusy = true;

            boolean var6;
            try {
               return this.interactContainerLocked(player, m, held, before);
            } catch (RuntimeException var10) {
               if (!this.worldObj.isRemote) {
                  m.state.quarantine("container callback failed: " + var10.getClass().getSimpleName());
                  m.changed();
               }

               var6 = false;
            } finally {
               m.lifecycleBusy = false;
            }

            return var6;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private boolean interactContainerLocked(EntityPlayer player, TileEntityOilTank m, ItemStack held, ItemStack before) {
      ItemStack one = held.copy();
      one.stackSize = 1;
      IFluidContainerItem container = one.getItem() instanceof IFluidContainerItem ? (IFluidContainerItem)one.getItem() : null;
      FluidStack offered = container == null ? FluidContainerRegistry.getFluidForFilledItem(one) : container.getFluid(one);
      boolean filling = offered != null;
      ItemStack result;
      int amount;
      if (filling) {
         offered = offered.copy();
         if (!liquid(offered.getFluid())) {
            return false;
         }

         int admission = m.state.fill(offered.getFluid().getName(), offered.tag, offered.amount, true);
         if (admission <= 0 || container == null && admission != offered.amount) {
            return false;
         }

         if (container == null) {
            amount = offered.amount;
            result = FluidContainerRegistry.drainFluidContainer(one);
         } else {
            label200: {
               FluidStack original = offered.copy();
               FluidStack drained = container.drain(one, admission, true);
               if (drained != null && drained.amount == admission && drained.isFluidEqual(original)) {
                  FluidStack remainder = container.getFluid(one);
                  int expected = original.amount - admission;
                  if (expected == 0
                     ? remainder == null || remainder.amount == 0
                     : remainder != null && remainder.amount == expected && remainder.isFluidEqual(original)) {
                     amount = admission;
                     result = one;
                     break label200;
                  }

                  return false;
               }

               return false;
            }
         }
      } else {
         FluidStack available = m.snapshot(m.state.getAmount());
         if (available == null) {
            return false;
         }

         FluidStack original = available.copy();
         if (container == null) {
            result = FluidContainerRegistry.fillFluidContainer(available, one);
            FluidStack contained = result == null ? null : FluidContainerRegistry.getFluidForFilledItem(result);
            if (contained == null || contained.amount <= 0 || contained.amount > original.amount || !contained.isFluidEqual(original)) {
               return false;
            }

            amount = contained.amount;
         } else {
            amount = container.fill(one, available, true);
            result = one;
            FluidStack contained = container.getFluid(one);
            if (amount <= 0 || amount > original.amount || contained == null || contained.amount != amount || !contained.isFluidEqual(original)) {
               return false;
            }
         }
      }

      if (result == null || result.getMaxStackSize() >= 1 && result.stackSize == 1) {
         int slot = containerDestination(player, held, result);
         if (result != null && result.stackSize != 1) {
            return false;
         } else if (!player.capabilities.isCreativeMode && slot == -2) {
            return false;
         } else if (this.worldObj.isRemote) {
            return true;
         } else if (m.master() == m
            && this.formed
            && !this.isInvalid()
            && this.invalidEnvelope == null
            && !this.state.isQuarantined()
            && m.invalidEnvelope == null
            && !m.state.isQuarantined()
            && PetroleumConfig.enableOilTank
            && player.getCurrentEquippedItem() == held
            && ItemStack.areItemStacksEqual(held, before)) {
            int committed = filling ? m.state.fill(offered.getFluid().getName(), offered.tag, amount, false) : m.state.drain(amount, false);
            if (committed != amount) {
               m.state.quarantine("container admission changed before commit");
               m.changed();
               return false;
            } else {
               if (!player.capabilities.isCreativeMode) {
                  if (held.stackSize == 1) {
                     player.inventory.setInventorySlotContents(player.inventory.currentItem, result);
                  } else {
                     held.stackSize--;
                     if (result != null) {
                        ItemStack target = player.inventory.getStackInSlot(slot);
                        if (target == null) {
                           player.inventory.setInventorySlotContents(slot, result);
                        } else {
                           target.stackSize = target.stackSize + result.stackSize;
                        }
                     }
                  }

                  player.inventory.markDirty();
               }

               m.changed();
               return true;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private static int containerDestination(EntityPlayer player, ItemStack held, ItemStack result) {
      if (held.stackSize != 1 && result != null) {
         for (int i = 0; i < 36; i++) {
            if (i != player.inventory.currentItem) {
               ItemStack target = player.inventory.getStackInSlot(i);
               if (target == null
                  || target.isItemEqual(result)
                     && ItemStack.areItemStackTagsEqual(target, result)
                     && target.stackSize + result.stackSize <= Math.min(target.getMaxStackSize(), player.inventory.getInventoryStackLimit())) {
                  return i;
               }
            }
         }

         return -2;
      } else {
         return -1;
      }
   }

   public void readCustomNBT(NBTTagCompound tag, boolean descPacket) {
      super.readCustomNBT(tag, descPacket);
      this.facing = tag.getInteger("facing");
      this.recoveryPublished = tag.getBoolean("recoveryPublished");
      this.recoveryUncertain = tag.getBoolean("recoveryUncertain");
      this.originalTile = tag.hasKey("originalTile", 10) ? (NBTTagCompound)tag.getCompoundTag("originalTile").copy() : null;
      this.invalidEnvelope = tag.hasKey("invalidEnvelope", 10) ? (NBTTagCompound)tag.getCompoundTag("invalidEnvelope").copy() : null;
      this.state = new OilTankState();

      try {
         if (this.formed && !this.validPlacement()) {
            throw new IllegalArgumentException("formed placement");
         }

         if (this.invalidEnvelope != null) {
            throw new IllegalArgumentException("preserved invalid envelope");
         }

         if (tag.hasKey("originalTile") && !tag.hasKey("originalTile", 10)) {
            throw new IllegalArgumentException("original tile type");
         }

         if (!tag.hasKey("facing", 3) || !validBoolean(tag, "recoveryPublished") || !validBoolean(tag, "recoveryUncertain")) {
            throw new IllegalArgumentException("runtime envelope types");
         }

         if (this.isMasterPart()) {
            if (!tag.hasKey("machineState", 10)) {
               throw new IllegalArgumentException("missing machine state");
            }

            this.state = OilTankState.read(tag.getCompoundTag("machineState"));
            if (this.state.getAmount() > 0 && !liquid(FluidRegistry.getFluid(this.state.getFluid()))) {
               throw new IllegalArgumentException("unknown or gaseous persisted fluid");
            }
         } else if (tag.hasKey("machineState")) {
            throw new IllegalArgumentException("dummy owns machine state");
         }
      } catch (RuntimeException var4) {
         if (!descPacket && this.invalidEnvelope == null) {
            this.invalidEnvelope = (NBTTagCompound)tag.copy();
         }

         this.state.quarantine("persisted Oil Tank: " + var4.getMessage());
      }

      this.syncPending = true;
   }

   private static boolean validBoolean(NBTTagCompound tag, String key) {
      return tag.hasKey(key, 1) && (tag.getByte(key) == 0 || tag.getByte(key) == 1);
   }

   public void writeCustomNBT(NBTTagCompound tag, boolean descPacket) {
      super.writeCustomNBT(tag, descPacket);
      tag.setInteger("facing", this.facing);
      tag.setBoolean("recoveryPublished", this.recoveryPublished);
      tag.setBoolean("recoveryUncertain", this.recoveryUncertain);
      if (this.isMasterPart()) {
         tag.setTag("machineState", this.state.write());
      }

      if (!descPacket) {
         if (this.originalTile != null) {
            tag.setTag("originalTile", this.originalTile.copy());
         }

         if (this.invalidEnvelope != null) {
            tag.setTag("invalidEnvelope", this.invalidEnvelope.copy());
         }
      }
   }

   private boolean owns(TileEntityOilTank part, OilTankStructure.Entry entry, int mx, int my, int mz) {
      return part.formed
         && part.validPlacement()
         && part.pos == entry.getCanonicalIndex()
         && part.facing == this.facing
         && part.mirrored == this.mirrored
         && part.xCoord - part.offset[0] == mx
         && part.yCoord - part.offset[1] == my
         && part.zCoord - part.offset[2] == mz;
   }

   private List<TileEntityOilTank> collectParts() {
      if (!this.validPlacement()) {
         return null;
      } else {
         int mx = this.xCoord - this.offset[0];
         int my = this.yCoord - this.offset[1];
         int mz = this.zCoord - this.offset[2];
         List<TileEntityOilTank> parts = new ArrayList<>();

         for (OilTankStructure.Entry entry : OilTankStructure.getEntries()) {
            OilTankStructure.WorldPos at = OilTankStructure.toWorld(mx, my, mz, this.getFacing(), this.mirrored, entry.getPos());
            if (!this.worldObj.blockExists(at.x, at.y, at.z)) {
               return null;
            }

            TileEntity raw = this.worldObj.getTileEntity(at.x, at.y, at.z);
            if (raw instanceof TileEntityOilTank && this.owns((TileEntityOilTank)raw, entry, mx, my, mz)) {
               parts.add((TileEntityOilTank)raw);
            }
         }

         return parts;
      }
   }

   public boolean prepareForBreak() {
      if (this.worldObj == null || this.worldObj.isRemote) {
         return true;
      } else if (!this.boundToWorld()) {
         return false;
      } else {
         TileEntityOilTank m = this.master();
         if (!this.publishingRecovery && !this.lifecycleBusy && !this.state.isDispatching() && (m == null || !m.state.isDispatching() && !m.lifecycleBusy)) {
            if (this.formed && this.validPlacement()) {
               List<TileEntityOilTank> parts = this.collectParts();
               if (parts == null) {
                  return false;
               } else {
                  for (TileEntityOilTank part : parts) {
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
            return false;
         }
      }
   }

   private boolean publishRecovery() {
      if (!this.recoveryUncertain && !this.publishingRecovery) {
         if (!this.recoveryPublished && (this.invalidEnvelope != null || this.state.isQuarantined())) {
            if (PetroleumItems.OIL_TANK_RECOVERY != null && this.worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops")) {
               NBTTagCompound raw = new NBTTagCompound();
               this.writeToNBT(raw);
               ItemStack capsule = new ItemStack(PetroleumItems.OIL_TANK_RECOVERY);
               NBTTagCompound payload = new NBTTagCompound();
               payload.setTag("immersivepetroleumOilTankRecovery", raw);
               capsule.setTagCompound(payload);
               this.publishingRecovery = true;

               try {
                  if (!this.worldObj
                     .spawnEntityInWorld(
                        new EntityItem(this.worldObj, this.xCoord + 0.5, this.yCoord + 0.5, this.zCoord + 0.5, capsule)
                     )) {
                     return false;
                  }
               } catch (RuntimeException var9) {
                  this.recoveryUncertain = true;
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

   public boolean breakByPlayer() {
      return this.boundToWorld() && this.prepareForBreak() ? !this.formed || this.disassembleInternal(true) : false;
   }

   public void invalidate() {
      if (this.formed && !this.isInvalid() && this.worldObj != null && !this.worldObj.isRemote && !this.disassembling) {
         this.disassembleInternal(true);
      }

      super.invalidate();
   }

   public void disassemble() {
      this.disassembleInternal(false);
   }

   private boolean disassembleInternal(boolean breaking) {
      if (!this.formed || this.disassembling || this.worldObj == null || this.worldObj.isRemote || !this.validPlacement()) {
         return false;
      } else if (!breaking && !this.boundToWorld()) {
         return false;
      } else {
         TileEntityOilTank m = this.isMasterPart() ? this : this.masterAtStructure();
         if (!this.lifecycleBusy && (m == null || !m.lifecycleBusy)) {
            if (!this.state.isDispatching() && (m == null || !m.state.isDispatching())) {
               List<TileEntityOilTank> parts = this.collectParts();
               if (parts == null) {
                  this.state.quarantine("disassembly deferred: unloaded structure");
                  if (m != null) {
                     m.state.quarantine("disassembly deferred: unloaded structure");
                     m.changed();
                  }

                  this.publishRecovery();
                  return false;
               } else {
                  if (breaking && !parts.contains(this)) {
                     TileEntity replacement = this.worldObj.getTileEntity(this.xCoord, this.yCoord, this.zCoord);
                     if (replacement instanceof TileEntityOilTank && ((TileEntityOilTank)replacement).formed) {
                        return false;
                     }

                     parts.add(this);
                  }

                  for (TileEntityOilTank part : parts) {
                     if (!part.publishRecovery()) {
                        return false;
                     }
                  }

                  if (breaking) {
                     for (TileEntityOilTank partx : parts) {
                        partx.lifecycleBusy = true;
                     }

                     boolean published = false;

                     try {
                        published = !this.worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops")
                           || this.worldObj
                              .spawnEntityInWorld(
                                 new EntityItem(
                                    this.worldObj,
                                    this.xCoord + 0.5,
                                    this.yCoord + 0.5,
                                    this.zCoord + 0.5,
                                    OilTankMaterials.stackFor(this.getEntry().getComponent())
                                 )
                              );
                     } catch (RuntimeException var16) {
                        this.recoveryUncertain = true;
                        this.state.quarantine("structural material publication uncertain: " + var16.getClass().getSimpleName());
                        this.changed();
                     } finally {
                        for (TileEntityOilTank partx : parts) {
                           partx.lifecycleBusy = false;
                        }
                     }

                     if (!published) {
                        if (!this.boundToWorld()) {
                           this.state.quarantine("external removal lost structural publication gate");
                           this.changed();
                           this.publishRecovery();
                        }

                        return false;
                     }
                  }

                  for (TileEntityOilTank partx : parts) {
                     partx.disassembling = true;
                     partx.lifecycleBusy = true;
                  }

                  boolean restored = true;

                  for (TileEntityOilTank partx : parts) {
                     OilTankStructure.Entry entry = partx.getEntry();
                     if (!breaking || partx != this) {
                        Block original = OilTankMaterials.getBlock(entry.getComponent());
                        int meta = OilTankMaterials.getWorldMeta(entry.getComponent());

                        try {
                           if (this.worldObj.getBlock(partx.xCoord, partx.yCoord, partx.zCoord)
                                 == PetroleumBlocks.OIL_TANK_MULTIBLOCK
                              && this.worldObj.getTileEntity(partx.xCoord, partx.yCoord, partx.zCoord) == partx) {
                              if (this.worldObj.setBlock(partx.xCoord, partx.yCoord, partx.zCoord, original, meta, 3)
                                 && this.worldObj.getBlock(partx.xCoord, partx.yCoord, partx.zCoord) == original
                                 && this.worldObj.getBlockMetadata(partx.xCoord, partx.yCoord, partx.zCoord) == meta) {
                                 if (partx.originalTile != null) {
                                    TileEntity tile = this.worldObj.getTileEntity(partx.xCoord, partx.yCoord, partx.zCoord);
                                    if (tile == null) {
                                       throw new IllegalStateException("original tile missing");
                                    }

                                    NBTTagCompound originalNbt = (NBTTagCompound)partx.originalTile.copy();
                                    originalNbt.setInteger("x", partx.xCoord);
                                    originalNbt.setInteger("y", partx.yCoord);
                                    originalNbt.setInteger("z", partx.zCoord);
                                    tile.readFromNBT(originalNbt);
                                    tile.markDirty();
                                 }

                                 partx.formed = false;
                                 continue;
                              }

                              throw new IllegalStateException("original restoration rejected");
                           }

                           throw new IllegalStateException("part replaced before restoration");
                        } catch (RuntimeException var15) {
                           restored = false;
                           partx.disassembling = false;
                           partx.lifecycleBusy = false;
                           partx.state.quarantine("original restoration failed: " + var15.getMessage());
                           partx.publishRecovery();
                        }
                     } else {
                        partx.formed = false;
                        partx.markDirty();
                     }
                  }

                  if (!restored) {
                     this.disassembling = false;
                     this.lifecycleBusy = false;
                  }

                  return restored;
               }
            } else {
               this.state.quarantine("removal during external fluid dispatch");
               if (m != null) {
                  m.state.quarantine("removal during external fluid dispatch");
               }

               this.publishRecovery();
               return false;
            }
         } else {
            return false;
         }
      }
   }
}
