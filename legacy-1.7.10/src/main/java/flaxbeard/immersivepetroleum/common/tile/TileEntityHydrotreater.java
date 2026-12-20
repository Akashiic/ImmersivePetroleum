package flaxbeard.immersivepetroleum.common.tile;

import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMultiblockPart;
import blusunrize.immersiveengineering.common.util.Utils;
import cofh.api.energy.IEnergyReceiver;
import cpw.mods.fml.common.registry.GameRegistry;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.compat.recipes.PetroleumRecipeCompatibility;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterMaterials;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterRecipe;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterRecipes;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterState;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterStructure;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;
import net.minecraftforge.oredict.OreDictionary;

public final class TileEntityHydrotreater extends TileEntityMultiblockPart implements IFluidHandler, IEnergyReceiver {
   private static final int MASTER_INDEX = HydrotreaterStructure.canonicalIndex(HydrotreaterStructure.MASTER);
   private int facing = ForgeDirection.NORTH.ordinal();
   private HydrotreaterState state = new HydrotreaterState();
   private NBTTagCompound invalidEnvelope;
   private NBTTagCompound originalTile;
   private boolean disassembling;
   private boolean recoveryPublished;
   private boolean recoveryUncertain;
   private transient boolean publishingRecovery;
   private transient boolean lifecycleBusy;
   private transient boolean syncPending;
   private transient boolean dispatching;
   private boolean quarantined;
   private String quarantineReason = "";
   private String status = "no_recipe";
   private boolean active;
   private int cooldown;
   private boolean redstoneInverted;
   private int fluidReserved;
   private String reservedFluid;
   private int itemReserved;
   private String reservedItem;
   private static final HydrotreaterRecipes RECIPES = PetroleumRecipeCompatibility.hydrotreater();

   public void configureFormed(HydrotreaterStructure.Entry entry, int mx, int my, int mz, ForgeDirection direction, boolean mirror, NBTTagCompound original) {
      HydrotreaterStructure.WorldPos at = HydrotreaterStructure.toWorld(mx, my, mz, direction, mirror, entry.getPos());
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

   public HydrotreaterStructure.Entry getEntry() {
      return HydrotreaterStructure.getEntryByIndex(this.pos);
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
         && Math.abs((long)this.offset[0]) <= 3L
         && Math.abs((long)this.offset[2]) <= 3L
         && this.offset[1] >= 0
         && this.offset[1] < 3) {
         HydrotreaterStructure.WorldPos at = HydrotreaterStructure.toWorld(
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

   public TileEntityHydrotreater master() {
      return this.formed && this.validPlacement() && this.boundToWorld() ? this.masterAtStructure() : null;
   }

   private boolean boundToWorld() {
      return !this.isInvalid()
         && this.worldObj != null
         && this.worldObj.blockExists(this.xCoord, this.yCoord, this.zCoord)
         && this.worldObj.getBlock(this.xCoord, this.yCoord, this.zCoord) == PetroleumBlocks.HYDROTREATER_MULTIBLOCK
         && this.worldObj.getTileEntity(this.xCoord, this.yCoord, this.zCoord) == this;
   }

   private TileEntityHydrotreater masterAtStructure() {
      if (this.formed && this.validPlacement() && this.worldObj != null) {
         int mx = this.xCoord - this.offset[0];
         int my = this.yCoord - this.offset[1];
         int mz = this.zCoord - this.offset[2];
         if (this.worldObj.blockExists(mx, my, mz) && this.worldObj.getBlock(mx, my, mz) == PetroleumBlocks.HYDROTREATER_MULTIBLOCK) {
            TileEntity raw = this.worldObj.getTileEntity(mx, my, mz);
            if (!(raw instanceof TileEntityHydrotreater)) {
               return null;
            } else {
               TileEntityHydrotreater other = (TileEntityHydrotreater)raw;
               return other.formed
                     && other.validPlacement()
                     && other.boundToWorld()
                     && other.isMasterPart()
                     && other.facing == this.facing
                     && other.mirrored == this.mirrored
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

   private boolean usable() {
      return this.formed
         && this.boundToWorld()
         && !this.disassembling
         && !this.lifecycleBusy
         && !this.worldObj.isRemote
         && PetroleumConfig.enableHydrotreater
         && this.invalidEnvelope == null
         && !this.quarantined
         && !this.dispatching;
   }

   public boolean isTransactionQuarantined() {
      TileEntityHydrotreater m = this.master();
      return this.quarantined || this.invalidEnvelope != null || m != null && m.quarantined;
   }

   public String getQuarantineReason() {
      TileEntityHydrotreater m = this.master();
      return m == null ? this.quarantineReason : m.quarantineReason;
   }

   public int getTankAmount(int tank) {
      TileEntityHydrotreater m = this.master();
      return m == null ? 0 : m.state.amount(tank);
   }

   public String getTankFluidName(int tank) {
      TileEntityHydrotreater m = this.master();
      return m == null ? null : m.state.fluid(tank);
   }

   public int getEnergyStored() {
      TileEntityHydrotreater m = this.master();
      return m == null ? 0 : m.state.energy();
   }

   public int getProgress() {
      TileEntityHydrotreater m = this.master();
      return m == null ? 0 : m.state.progress();
   }

   public int getTarget() {
      TileEntityHydrotreater m = this.master();
      HydrotreaterRecipe recipe = m == null ? null : m.state.currentRecipe(RECIPES);
      return recipe == null ? 0 : recipe.ticks;
   }

   public int getPendingItemCount() {
      TileEntityHydrotreater m = this.master();
      return m == null ? 0 : m.state.pendingCount();
   }

   public String getPendingItemName() {
      TileEntityHydrotreater m = this.master();
      return m == null ? null : m.state.pendingItem();
   }

   public int getReservedFluidAmount() {
      TileEntityHydrotreater m = this.master();
      return m == null ? 0 : m.fluidReserved;
   }

   public int getReservedItemCount() {
      TileEntityHydrotreater m = this.master();
      return m == null ? 0 : m.itemReserved;
   }

   public boolean isActive() {
      TileEntityHydrotreater m = this.isMasterPart() ? this : this.master();
      return m != null && (m.active || m.cooldown > 0);
   }

   public String getStatusText() {
      TileEntityHydrotreater m = this.master();
      return "gui.immersivepetroleum.hydrotreater.status." + (m == null ? "missing" : m.status);
   }

   public boolean isRedstoneInverted() {
      TileEntityHydrotreater m = this.master();
      return m != null && m.redstoneInverted;
   }

   public boolean isUseableByPlayer(EntityPlayer player) {
      TileEntityHydrotreater m = this.master();
      return m != null
         && player != null
         && player.worldObj == this.worldObj
         && !player.isDead
         && player.getDistanceSq(m.xCoord + 0.5, m.yCoord + 0.5, m.zCoord + 0.5) <= 64.0;
   }

   public NBTTagCompound getOriginalTileNbtCopy() {
      return this.originalTile == null ? null : (NBTTagCompound)this.originalTile.copy();
   }

   public ItemStack getOriginalBlock() {
      return HydrotreaterMaterials.stackForCanonicalIndex(this.pos);
   }

   public void prepareFormationRollback() {
      this.formed = false;
      this.disassembling = true;
   }

   public float[] getBlockBounds() {
      return new float[]{0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F};
   }

   public AxisAlignedBB getRenderBoundingBox() {
      return AxisAlignedBB.getBoundingBox(
         this.xCoord - 3, this.yCoord, this.zCoord - 3, this.xCoord + 4, this.yCoord + 4, this.zCoord + 4
      );
   }

   public double getMaxRenderDistanceSquared() {
      return this.formed && this.isMasterPart() ? 16384.0 : 0.0;
   }

   private boolean at(HydrotreaterStructure.LocalPos local) {
      return this.getEntry() != null && this.getEntry().getPos().equals(local);
   }

   private TileEntityHydrotreater portMaster(HydrotreaterStructure.LocalPos local, ForgeDirection expected, ForgeDirection side) {
      TileEntityHydrotreater m = this.master();
      return !this.quarantined && this.invalidEnvelope == null && m != null && m.usable() && this.at(local) && side == expected ? m : null;
   }

   private int inputTank(ForgeDirection side) {
      if (this.at(HydrotreaterStructure.FLUID_IN) && side == this.getFacing().getOpposite()) {
         return 0;
      } else {
         return this.at(HydrotreaterStructure.FLUID_IN_SECONDARY) && side == ForgeDirection.UP ? 1 : -1;
      }
   }

   public boolean canConnectEnergy(ForgeDirection side) {
      return this.portMaster(HydrotreaterStructure.ENERGY_IN, ForgeDirection.UP, side) != null;
   }

   public int receiveEnergy(ForgeDirection side, int offered, boolean simulate) {
      TileEntityHydrotreater m = this.portMaster(HydrotreaterStructure.ENERGY_IN, ForgeDirection.UP, side);
      if (m == null) {
         return 0;
      } else {
         int received = m.state.receiveEnergy(offered, simulate);
         if (!simulate && received > 0) {
            m.changed();
         }

         return received;
      }
   }

   public int getEnergyStored(ForgeDirection side) {
      return this.canConnectEnergy(side) ? this.getEnergyStored() : 0;
   }

   public int getMaxEnergyStored(ForgeDirection side) {
      return this.canConnectEnergy(side) ? 8000 : 0;
   }

   public boolean canFill(ForgeDirection side, Fluid fluid) {
      TileEntityHydrotreater m = this.master();
      int tank = this.inputTank(side);
      return m != null
         && m.usable()
         && !this.quarantined
         && this.invalidEnvelope == null
         && tank >= 0
         && fluid != null
         && RECIPES.accepts(tank, fluid.getName());
   }

   public int fill(ForgeDirection side, FluidStack resource, boolean execute) {
      if (resource != null && (resource.tag == null || resource.tag.hasNoTags()) && this.canFill(side, resource.getFluid())) {
         TileEntityHydrotreater m = this.master();
         int accepted = m.state.fillInput(this.inputTank(side), resource.getFluid().getName(), resource.amount, !execute, RECIPES);
         if (execute && accepted > 0) {
            m.changed();
         }

         return accepted;
      } else {
         return 0;
      }
   }

   private FluidStack snapshot(int tank, int amount) {
      Fluid fluid = FluidRegistry.getFluid(this.state.fluid(tank));
      return fluid != null && amount > 0 ? new FluidStack(fluid, amount) : null;
   }

   public boolean canDrain(ForgeDirection side, Fluid fluid) {
      TileEntityHydrotreater m = this.portMaster(HydrotreaterStructure.FLUID_OUT, ForgeDirection.UP, side);
      return m != null && m.state.amount(2) > 0 && (fluid == null || fluid.getName().equals(m.state.fluid(2)));
   }

   public FluidStack drain(ForgeDirection side, int requested, boolean execute) {
      TileEntityHydrotreater m = this.portMaster(HydrotreaterStructure.FLUID_OUT, ForgeDirection.UP, side);
      if (m == null) {
         return null;
      } else {
         FluidStack out = m.snapshot(2, Math.min(Math.max(0, requested), m.state.amount(2)));
         if (out != null && execute) {
            m.state.drainOutput(out.amount, false);
            m.changed();
         }

         return out;
      }
   }

   public FluidStack drain(ForgeDirection side, FluidStack resource, boolean execute) {
      return resource != null && (resource.tag == null || resource.tag.hasNoTags()) && this.canDrain(side, resource.getFluid())
         ? this.drain(side, resource.amount, execute)
         : null;
   }

   public FluidTankInfo[] getTankInfo(ForgeDirection side) {
      TileEntityHydrotreater m = this.master();
      if (m == null) {
         return new FluidTankInfo[0];
      } else {
         int tank = this.inputTank(side);
         if (this.at(HydrotreaterStructure.FLUID_OUT) && side == ForgeDirection.UP) {
            tank = 2;
         }

         return tank < 0 ? new FluidTankInfo[0] : new FluidTankInfo[]{new FluidTankInfo(m.snapshot(tank, m.state.amount(tank)), 12000)};
      }
   }

   public boolean toggleRedstone(EntityPlayer player) {
      TileEntityHydrotreater m = this.master();
      if (m == null || !this.quarantined && this.invalidEnvelope == null) {
         if (m != null && m.usable() && this.isUseableByPlayer(player) && this.at(HydrotreaterStructure.REDSTONE_IN)) {
            m.redstoneInverted = !m.redstoneInverted;
            m.changed();
            return true;
         } else {
            return false;
         }
      } else {
         m.quarantine("quarantined redstone part");
         return false;
      }
   }

   private boolean powered() {
      HydrotreaterStructure.WorldPos at = HydrotreaterStructure.toWorld(
         this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, HydrotreaterStructure.REDSTONE_IN
      );
      return this.worldObj.blockExists(at.x, at.y, at.z) && this.worldObj.isBlockIndirectlyGettingPowered(at.x, at.y, at.z);
   }

   private void changed() {
      this.markDirty();
      this.syncPending = true;
   }

   private void quarantine(String reason) {
      this.quarantined = true;
      this.quarantineReason = reason;
      this.active = false;
      this.cooldown = 0;
      this.status = "quarantined";
      this.changed();
   }

   private boolean validateLoadedParts() {
      for (HydrotreaterStructure.Entry entry : HydrotreaterStructure.getEntries()) {
         HydrotreaterStructure.WorldPos at = HydrotreaterStructure.toWorld(
            this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, entry.getPos()
         );
         if (!this.worldObj.blockExists(at.x, at.y, at.z)) {
            return false;
         }

         TileEntity raw = this.worldObj.getTileEntity(at.x, at.y, at.z);
         if (raw instanceof TileEntityHydrotreater
            && this.owns((TileEntityHydrotreater)raw, entry, this.xCoord, this.yCoord, this.zCoord)) {
            TileEntityHydrotreater part = (TileEntityHydrotreater)raw;
            if (part.invalidEnvelope == null && !part.quarantined) {
               continue;
            }

            this.quarantine("quarantined structure part: " + part.quarantineReason);
            return false;
         }

         this.quarantine("formed structure ownership changed");
         return false;
      }

      return true;
   }

   public void updateEntity() {
      if (this.formed && this.isMasterPart() && this.worldObj != null) {
         if (this.worldObj.isRemote) {
            if (this.cooldown > 0) {
               this.cooldown--;
            }
         } else {
            boolean before = this.active;
            this.active = false;
            if (this.usable() && this.validateLoadedParts()) {
               if (this.publishPending(false) && this.usable()) {
                  HydrotreaterState.Status result = this.state.tick(this.powered() == this.redstoneInverted, RECIPES);
                  this.status = result.name().toLowerCase(Locale.ENGLISH);
                  this.active = result == HydrotreaterState.Status.ACTIVE || result == HydrotreaterState.Status.COMPLETED;
                  if (this.active) {
                     this.cooldown = 20;
                     this.changed();
                  }

                  this.publishPending(false);
                  this.pushFluid();
               }
            } else if (!PetroleumConfig.enableHydrotreater && !this.quarantined) {
               this.status = "disabled";
            }

            if (!this.active && this.cooldown > 0) {
               this.cooldown--;
            }

            if (before != this.active) {
               this.changed();
            }

            if (this.syncPending && (before != this.active || this.quarantined || this.worldObj.getTotalWorldTime() % 10L == 0L)) {
               this.syncPending = false;
               this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
            }
         }
      }
   }

   private void pushFluid() {
      if (this.usable() && this.state.amount(2) > 0) {
         HydrotreaterStructure.WorldPos at = HydrotreaterStructure.toWorld(
            this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, HydrotreaterStructure.FLUID_OUT
         );
         if (this.worldObj.blockExists(at.x, at.y + 1, at.z)) {
            TileEntity raw = this.worldObj.getTileEntity(at.x, at.y + 1, at.z);
            if (raw instanceof IFluidHandler && (!(raw instanceof TileEntityHydrotreater) || ((TileEntityHydrotreater)raw).master() != this)) {
               IFluidHandler output = (IFluidHandler)raw;
               this.dispatching = true;

               try {
                  FluidStack offer = this.snapshot(2, Math.min(this.state.amount(2), 1000));
                  if (offer == null) {
                     this.quarantine("output fluid unavailable");
                     return;
                  }

                  int accepted;
                  try {
                     accepted = output.fill(ForgeDirection.DOWN, offer.copy(), false);
                  } catch (RuntimeException var12) {
                     this.quarantine("output simulation threw: " + var12.getClass().getSimpleName());
                     return;
                  }

                  if (this.quarantined) {
                     return;
                  }

                  if (accepted < 0 || accepted > offer.amount) {
                     this.quarantine("invalid output simulation acknowledgement");
                     return;
                  }

                  if (accepted == 0) {
                     return;
                  }

                  this.reservedFluid = this.state.fluid(2);
                  this.fluidReserved = accepted;
                  this.state.drainOutput(accepted, false);
                  this.changed();

                  int delivered;
                  try {
                     offer.amount = accepted;
                     delivered = output.fill(ForgeDirection.DOWN, offer, true);
                  } catch (RuntimeException var13) {
                     this.quarantine("output execute uncertain: " + var13.getClass().getSimpleName());
                     return;
                  }

                  if (this.quarantined) {
                     return;
                  }

                  if (delivered >= 0 && delivered <= accepted) {
                     this.state.restoreOutput(this.reservedFluid, accepted - delivered);
                     this.fluidReserved = 0;
                     this.reservedFluid = null;
                     this.changed();
                     return;
                  }

                  this.quarantine("output acknowledgement uncertain");
               } finally {
                  this.dispatching = false;
               }
            }
         }
      }
   }

   private static ItemStack resolveItem(String name, int amount) {
      if (name != null && amount > 0) {
         ItemStack stack = null;
         if ("immersiveengineering:dust_sulfur".equals(name)) {
            for (ItemStack candidate : OreDictionary.getOres("dustSulfur")) {
               if (candidate != null && candidate.getItem() != null) {
                  stack = candidate.copy();
                  break;
               }
            }

            if (stack == null) {
               stack = new ItemStack(PetroleumItems.SULFUR_DUST);
            }
         } else if ("immersivepetroleum:paraffin_wax".equals(name)) {
            stack = new ItemStack(PetroleumItems.PARAFFIN_WAX);
         } else {
            int colon = name.indexOf(58);
            if (colon > 0) {
               stack = GameRegistry.findItemStack(name.substring(0, colon), name.substring(colon + 1), amount);
            }
         }

         if (stack != null) {
            stack.stackSize = amount;
         }

         return stack;
      } else {
         return null;
      }
   }

   private boolean publishPending(boolean breaking) {
      if (this.dispatching) {
         return false;
      } else if (this.quarantined || this.invalidEnvelope != null) {
         return this.publishRecovery();
      } else if (this.state.pendingCount() <= 0) {
         return true;
      } else if (!breaking && !this.usable()) {
         return false;
      } else {
         ItemStack offer = resolveItem(this.state.pendingItem(), this.state.pendingCount());
         if (offer == null) {
            this.quarantine("unregistered pending item");
            return false;
         } else {
            HydrotreaterStructure.WorldPos port = HydrotreaterStructure.toWorld(
               this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, HydrotreaterStructure.ITEM_OUT
            );
            ForgeDirection direction = HydrotreaterStructure.relativeLeft(this.getFacing(), this.mirrored).getOpposite();
            int x = port.x + direction.offsetX;
            int y = port.y;
            int z = port.z + direction.offsetZ;
            if (!this.worldObj.blockExists(x, y, z)) {
               return false;
            } else {
               TileEntity raw = this.worldObj.getTileEntity(x, y, z);
               this.dispatching = true;

               try {
                  if (!breaking && raw instanceof IInventory) {
                     this.reservedItem = this.state.pendingItem();
                     this.itemReserved = offer.stackSize;
                     this.state.consumePending(this.itemReserved);
                     this.changed();

                     ItemStack remainder;
                     try {
                        remainder = Utils.insertStackIntoInventory((IInventory)raw, offer.copy(), direction.getOpposite().ordinal());
                     } catch (RuntimeException var18) {
                        this.quarantine("inventory output uncertain: " + var18.getClass().getSimpleName());
                        return false;
                     }

                     if (this.quarantined) {
                        return false;
                     }

                     if (remainder != null
                        && (
                           remainder.stackSize < 0
                              || remainder.stackSize > this.itemReserved
                              || !remainder.isItemEqual(offer)
                              || !ItemStack.areItemStackTagsEqual(remainder, offer)
                        )) {
                        this.quarantine("inventory remainder acknowledgement uncertain");
                        return false;
                     }

                     int rejected = remainder == null ? 0 : remainder.stackSize;
                     this.state.restorePending(this.reservedItem, rejected);
                     this.itemReserved = 0;
                     this.reservedItem = null;
                     this.changed();
                     if (this.state.pendingCount() <= 0) {
                        return true;
                     }

                     offer = resolveItem(this.state.pendingItem(), this.state.pendingCount());
                  }

                  this.reservedItem = this.state.pendingItem();
                  this.itemReserved = offer.stackSize;
                  this.state.consumePending(this.itemReserved);
                  this.changed();
                  EntityItem entity = new EntityItem(this.worldObj, x + 0.5, y + 0.25, z + 0.5, offer.copy());
                  entity.motionX = 0.075 * direction.offsetX;
                  entity.motionY = 0.025;
                  entity.motionZ = 0.075 * direction.offsetZ;

                  boolean spawned;
                  try {
                     spawned = this.worldObj.spawnEntityInWorld(entity);
                  } catch (RuntimeException var17) {
                     this.quarantine("item spawn uncertain: " + var17.getClass().getSimpleName());
                     return false;
                  }

                  if (!this.quarantined) {
                     if (!spawned) {
                        this.state.restorePending(this.reservedItem, this.itemReserved);
                     }

                     this.itemReserved = 0;
                     this.reservedItem = null;
                     this.changed();
                     return spawned;
                  } else {
                     return false;
                  }
               } finally {
                  this.dispatching = false;
               }
            }
         }
      }
   }

   public void readCustomNBT(NBTTagCompound tag, boolean descPacket) {
      super.readCustomNBT(tag, descPacket);
      this.facing = tag.getInteger("facing");
      this.recoveryPublished = tag.getBoolean("recoveryPublished");
      this.recoveryUncertain = tag.getBoolean("recoveryUncertain");
      this.quarantined = tag.getBoolean("quarantined");
      this.quarantineReason = tag.getString("quarantineReason");
      this.active = tag.getBoolean("active");
      this.cooldown = Math.max(0, Math.min(20, tag.getInteger("cooldown")));
      this.status = tag.getString("status");
      if (!this.status.matches("[a-z_]{1,64}")) {
         this.status = "no_recipe";
      }

      this.redstoneInverted = tag.getBoolean("redstoneInverted");
      this.originalTile = tag.hasKey("originalTile", 10) ? (NBTTagCompound)tag.getCompoundTag("originalTile").copy() : null;
      this.invalidEnvelope = tag.hasKey("invalidEnvelope", 10) ? (NBTTagCompound)tag.getCompoundTag("invalidEnvelope").copy() : null;
      this.state = new HydrotreaterState();
      this.fluidReserved = 0;
      this.itemReserved = 0;
      this.reservedFluid = null;
      this.reservedItem = null;

      try {
         if (this.formed && !this.validPlacement()) {
            throw new IllegalArgumentException("formed placement");
         }

         if (this.invalidEnvelope != null) {
            throw new IllegalArgumentException("preserved invalid envelope");
         }

         strictKeys(
            tag,
            "id",
            "x",
            "y",
            "z",
            "formed",
            "pos",
            "offset",
            "mirrored",
            "facing",
            "recoveryPublished",
            "recoveryUncertain",
            "quarantined",
            "quarantineReason",
            "redstoneInverted",
            "active",
            "cooldown",
            "status",
            "machineState",
            "originalTile",
            "invalidEnvelope"
         );
         if (!tag.hasKey("facing", 3)
            || !validBoolean(tag, "recoveryPublished")
            || !validBoolean(tag, "recoveryUncertain")
            || !validBoolean(tag, "quarantined")
            || !validBoolean(tag, "redstoneInverted")
            || !tag.hasKey("quarantineReason", 8)) {
            throw new IllegalArgumentException("runtime envelope types");
         }

         if (tag.hasKey("originalTile") && !tag.hasKey("originalTile", 10)) {
            throw new IllegalArgumentException("original tile type");
         }

         label137:
         if (this.isMasterPart()) {
            if (!tag.hasKey("machineState", 10)) {
               throw new IllegalArgumentException("missing machine state");
            }

            NBTTagCompound machine = tag.getCompoundTag("machineState");
            strictKeys(machine, "schema", "core", "fluidReserved", "itemReserved", "reservedFluid", "reservedItem");
            if (machine.hasKey("schema", 3) && machine.getInteger("schema") == 1 && machine.hasKey("core", 10)) {
               this.state = HydrotreaterState.read(machine.getCompoundTag("core"), RECIPES);

               for (int i = 0; i < 3; i++) {
                  if (this.state.amount(i) > 0 && FluidRegistry.getFluid(this.state.fluid(i)) == null) {
                     throw new IllegalArgumentException("unknown fluid");
                  }
               }

               this.fluidReserved = boundedInt(machine, "fluidReserved", 0, 1000);
               this.itemReserved = boundedInt(machine, "itemReserved", 0, 64);
               this.reservedFluid = reservationName(machine, "reservedFluid", this.fluidReserved);
               this.reservedItem = reservationName(machine, "reservedItem", this.itemReserved);
               if (this.fluidReserved <= 0
                  || FluidRegistry.getFluid(this.reservedFluid) != null
                     && this.state.amount(2) + this.fluidReserved <= 12000
                     && (this.state.amount(2) <= 0 || this.reservedFluid.equals(this.state.fluid(2)))) {
                  if (this.itemReserved <= 0
                     || resolveItem(this.reservedItem, 1) != null
                        && this.state.pendingCount() + this.itemReserved <= 64
                        && (this.state.pendingCount() <= 0 || this.reservedItem.equals(this.state.pendingItem()))) {
                     if (this.fluidReserved > 0 || this.itemReserved > 0) {
                        this.quarantine("unresolved persisted output reservation");
                     }
                     break label137;
                  }

                  throw new IllegalArgumentException("reserved item identity/capacity");
               }

               throw new IllegalArgumentException("reserved fluid identity/capacity");
            }

            throw new IllegalArgumentException("runtime schema");
         } else if (tag.hasKey("machineState")) {
            throw new IllegalArgumentException("dummy owns process state");
         }
      } catch (RuntimeException var5) {
         if (!descPacket && this.invalidEnvelope == null) {
            this.invalidEnvelope = (NBTTagCompound)tag.copy();
         }

         this.quarantine("persisted Hydrotreater: " + var5.getMessage());
      }

      this.syncPending = true;
   }

   private static void strictKeys(NBTTagCompound tag, String... allowed) {
      for (Object raw : tag.func_150296_c()) {
         String name = (String)raw;
         boolean known = false;

         for (String expected : allowed) {
            if (expected.equals(name)) {
               known = true;
               break;
            }
         }

         if (!known) {
            throw new IllegalArgumentException("unknown runtime field " + name);
         }
      }
   }

   private static boolean validBoolean(NBTTagCompound tag, String key) {
      return tag.hasKey(key, 1) && (tag.getByte(key) == 0 || tag.getByte(key) == 1);
   }

   private static int boundedInt(NBTTagCompound tag, String key, int min, int max) {
      if (tag.hasKey(key, 3) && tag.getInteger(key) >= min && tag.getInteger(key) <= max) {
         return tag.getInteger(key);
      } else {
         throw new IllegalArgumentException(key);
      }
   }

   private static String reservationName(NBTTagCompound tag, String key, int count) {
      if (count == 0) {
         if (tag.hasKey(key)) {
            throw new IllegalArgumentException(key);
         } else {
            return null;
         }
      } else if (tag.hasKey(key, 8) && !tag.getString(key).isEmpty()) {
         return tag.getString(key);
      } else {
         throw new IllegalArgumentException(key);
      }
   }

   public void writeCustomNBT(NBTTagCompound tag, boolean descPacket) {
      super.writeCustomNBT(tag, descPacket);
      tag.setInteger("facing", this.facing);
      tag.setBoolean("recoveryPublished", this.recoveryPublished);
      tag.setBoolean("recoveryUncertain", this.recoveryUncertain);
      tag.setBoolean("quarantined", this.quarantined);
      tag.setString("quarantineReason", this.quarantineReason);
      tag.setBoolean("redstoneInverted", this.redstoneInverted);
      tag.setBoolean("active", this.active);
      tag.setInteger("cooldown", this.cooldown);
      tag.setString("status", this.status);
      if (this.isMasterPart()) {
         NBTTagCompound machine = new NBTTagCompound();
         machine.setInteger("schema", 1);
         machine.setTag("core", this.state.write());
         machine.setInteger("fluidReserved", this.fluidReserved);
         machine.setInteger("itemReserved", this.itemReserved);
         if (this.reservedFluid != null) {
            machine.setString("reservedFluid", this.reservedFluid);
         }

         if (this.reservedItem != null) {
            machine.setString("reservedItem", this.reservedItem);
         }

         tag.setTag("machineState", machine);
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

   private boolean owns(TileEntityHydrotreater part, HydrotreaterStructure.Entry entry, int mx, int my, int mz) {
      return part.formed
         && part.validPlacement()
         && part.pos == entry.getCanonicalIndex()
         && part.facing == this.facing
         && part.mirrored == this.mirrored
         && part.xCoord - part.offset[0] == mx
         && part.yCoord - part.offset[1] == my
         && part.zCoord - part.offset[2] == mz;
   }

   private List<TileEntityHydrotreater> collectParts() {
      if (!this.validPlacement()) {
         return null;
      } else {
         int mx = this.xCoord - this.offset[0];
         int my = this.yCoord - this.offset[1];
         int mz = this.zCoord - this.offset[2];
         List<TileEntityHydrotreater> parts = new ArrayList<>();

         for (HydrotreaterStructure.Entry entry : HydrotreaterStructure.getEntries()) {
            HydrotreaterStructure.WorldPos at = HydrotreaterStructure.toWorld(mx, my, mz, this.getFacing(), this.mirrored, entry.getPos());
            if (!this.worldObj.blockExists(at.x, at.y, at.z)) {
               return null;
            }

            TileEntity raw = this.worldObj.getTileEntity(at.x, at.y, at.z);
            if (raw instanceof TileEntityHydrotreater && this.owns((TileEntityHydrotreater)raw, entry, mx, my, mz)) {
               parts.add((TileEntityHydrotreater)raw);
            }
         }

         return parts;
      }
   }

   public boolean prepareForBreak() {
      if (this.worldObj != null && !this.worldObj.isRemote) {
         TileEntityHydrotreater m = this.master();
         if (!this.publishingRecovery && !this.lifecycleBusy && !this.dispatching && (m == null || !m.dispatching && !m.lifecycleBusy)) {
            if (this.formed && this.validPlacement()) {
               List<TileEntityHydrotreater> parts = this.collectParts();
               if (parts == null) {
                  return false;
               } else if (m != null && !m.publishPending(true)) {
                  return false;
               } else {
                  for (TileEntityHydrotreater part : parts) {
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
      } else {
         return true;
      }
   }

   public boolean breakByPlayer() {
      return this.boundToWorld() && this.prepareForBreak() ? !this.formed || this.disassembleInternal(true) : false;
   }

   private boolean publishRecovery() {
      if (!this.recoveryUncertain && !this.publishingRecovery) {
         if (!this.recoveryPublished && (this.invalidEnvelope != null || this.quarantined)) {
            if (PetroleumItems.HYDROTREATER_RECOVERY != null && this.worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops")) {
               NBTTagCompound raw = new NBTTagCompound();
               this.writeToNBT(raw);
               ItemStack capsule = new ItemStack(PetroleumItems.HYDROTREATER_RECOVERY);
               NBTTagCompound payload = new NBTTagCompound();
               payload.setTag("immersivepetroleumHydrotreaterRecovery", raw);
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

   public void invalidate() {
      if (this.formed && this.worldObj != null && !this.worldObj.isRemote && !this.disassembling) {
         this.disassembleInternal(true);
      }

      super.invalidate();
   }

   public void disassemble() {
      this.disassembleInternal(false);
   }

   private boolean disassembleInternal(boolean breaking) {
      if (!this.formed
         || this.disassembling
         || this.lifecycleBusy
         || this.worldObj == null
         || this.worldObj.isRemote
         || !this.validPlacement()) {
         return false;
      } else if (!breaking && !this.boundToWorld()) {
         return false;
      } else {
         TileEntityHydrotreater m = this.isMasterPart() ? this : this.masterAtStructure();
         if (!this.dispatching && (m == null || !m.dispatching)) {
            List<TileEntityHydrotreater> parts = this.collectParts();
            if (parts == null) {
               this.quarantine("disassembly deferred: unloaded structure");
               if (m != null) {
                  m.quarantine("disassembly deferred: unloaded structure");
                  m.changed();
               }

               this.publishRecovery();
               return false;
            } else {
               if (breaking && !parts.contains(this)) {
                  TileEntity replacement = this.worldObj.getTileEntity(this.xCoord, this.yCoord, this.zCoord);
                  if (replacement instanceof TileEntityHydrotreater && ((TileEntityHydrotreater)replacement).formed) {
                     return false;
                  }

                  parts.add(this);
               }

               if (m != null && !m.publishPending(true)) {
                  return false;
               } else {
                  for (TileEntityHydrotreater part : parts) {
                     if (!part.publishRecovery()) {
                        return false;
                     }
                  }

                  if (breaking) {
                     for (TileEntityHydrotreater partx : parts) {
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
                                    HydrotreaterMaterials.stackFor(this.getEntry().getComponent())
                                 )
                              );
                     } catch (RuntimeException var16) {
                        this.recoveryUncertain = true;
                        this.quarantine("structural material publication uncertain: " + var16.getClass().getSimpleName());
                     } finally {
                        for (TileEntityHydrotreater partx : parts) {
                           partx.lifecycleBusy = false;
                        }
                     }

                     if (!published) {
                        if (!this.boundToWorld()) {
                           this.quarantine("external removal lost structural publication gate");
                           this.publishRecovery();
                        }

                        return false;
                     }
                  }

                  for (TileEntityHydrotreater partx : parts) {
                     partx.disassembling = true;
                     partx.lifecycleBusy = true;
                  }

                  boolean restored = true;

                  for (TileEntityHydrotreater partx : parts) {
                     HydrotreaterStructure.Entry entry = partx.getEntry();
                     if (!breaking || partx != this) {
                        Block original = HydrotreaterMaterials.getBlock(entry.getComponent());
                        int meta = HydrotreaterMaterials.getWorldMeta(entry.getComponent());

                        try {
                           if (this.worldObj.getBlock(partx.xCoord, partx.yCoord, partx.zCoord)
                                 == PetroleumBlocks.HYDROTREATER_MULTIBLOCK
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
                           partx.quarantine("original restoration failed: " + var15.getMessage());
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
            }
         } else {
            this.quarantine("removal during external fluid dispatch");
            if (m != null) {
               m.quarantine("removal during external fluid dispatch");
            }

            this.publishRecovery();
            return false;
         }
      }
   }
}
