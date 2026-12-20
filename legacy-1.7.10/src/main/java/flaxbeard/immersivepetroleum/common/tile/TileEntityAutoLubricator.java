package flaxbeard.immersivepetroleum.common.tile;

import flaxbeard.immersivepetroleum.api.crafting.LubricantHandler;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.lubrication.LubricationCycle;
import flaxbeard.immersivepetroleum.common.lubrication.LubricationMachines;
import flaxbeard.immersivepetroleum.common.lubrication.LubricationWorldData;
import flaxbeard.immersivepetroleum.common.lubrication.PetroleumLubricationContent;
import java.util.UUID;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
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

public final class TileEntityAutoLubricator extends TileEntity implements IFluidHandler {
   public static final int CAPACITY = 8000;
   private boolean upper;
   private boolean busy;
   private boolean published;
   private boolean uncertain;
   private boolean active;
   private boolean publicationUncertain;
   private boolean placementPending;
   private int facing = ForgeDirection.NORTH.ordinal();
   private String token = "";
   private String quarantine = "";
   private FluidStack fluid;
   private LubricationCycle cycle = new LubricationCycle();
   private NBTTagCompound invalidEnvelope;
   private NBTTagCompound invalidTileEnvelope;
   private NBTTagCompound invalidUpperSnapshot;
   private NBTTagCompound tileRecovery;

   public boolean isUpper() {
      return this.upper;
   }

   public ForgeDirection getFacing() {
      return ForgeDirection.getOrientation(this.facing);
   }

   public boolean isActive() {
      return this.active;
   }

   public boolean isPublished() {
      return this.published;
   }

   public String getToken() {
      return this.token;
   }

   public boolean isQuarantined() {
      return this.invalidEnvelope != null || !this.quarantine.isEmpty() || this.uncertain || this.publicationUncertain;
   }

   public int getPhase() {
      return this.cycle.getPhase();
   }

   public int getFluidAmount() {
      TileEntityAutoLubricator m = this.upper ? this.master() : this;
      return m != null && m.fluid != null ? m.fluid.amount : 0;
   }

   public FluidStack getFluidCopy() {
      TileEntityAutoLubricator m = this.upper ? this.master() : this;
      return m != null && m.fluid != null ? m.fluid.copy() : null;
   }

   public void configure(boolean upper, ForgeDirection facing, String token) {
      if (facing != null && facing.offsetY == 0 && facing != ForgeDirection.UNKNOWN && token != null && !token.isEmpty()) {
         this.upper = upper;
         this.facing = facing.ordinal();
         this.token = token;
         this.markDirty();
      } else {
         throw new IllegalArgumentException("lubricator orientation/owner");
      }
   }

   public static String newToken() {
      return UUID.randomUUID().toString();
   }

   public TileEntityAutoLubricator master() {
      if (this.worldObj != null && !this.token.isEmpty()) {
         TileEntity raw = LubricationMachines.loadedTile(
            this.worldObj, this.xCoord, this.yCoord - (this.upper ? 1 : 0), this.zCoord
         );
         if (!(raw instanceof TileEntityAutoLubricator)) {
            return null;
         } else {
            TileEntityAutoLubricator owner = (TileEntityAutoLubricator)raw;
            return !owner.upper && !owner.isInvalid() && this.token.equals(owner.token) && this.facing == owner.facing ? owner : null;
         }
      } else {
         return null;
      }
   }

   private boolean validPair() {
      if (!this.upper
         && this.master() == this
         && this.worldObj.getBlock(this.xCoord, this.yCoord, this.zCoord)
            == PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR
         && this.worldObj.getBlockMetadata(this.xCoord, this.yCoord, this.zCoord) == 0) {
         TileEntity top = LubricationMachines.loadedTile(this.worldObj, this.xCoord, this.yCoord + 1, this.zCoord);
         return this.captureInvalidUpper()
            ? false
            : top instanceof TileEntityAutoLubricator
               && ((TileEntityAutoLubricator)top).upper
               && ((TileEntityAutoLubricator)top).master() == this
               && !((TileEntityAutoLubricator)top).isQuarantined()
               && this.worldObj.getBlock(this.xCoord, this.yCoord + 1, this.zCoord)
                  == PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR
               && this.worldObj.getBlockMetadata(this.xCoord, this.yCoord + 1, this.zCoord) == 1;
      } else {
         return false;
      }
   }

   private boolean captureInvalidUpper() {
      if (!this.upper && this.worldObj != null) {
         TileEntity top = LubricationMachines.loadedTile(this.worldObj, this.xCoord, this.yCoord + 1, this.zCoord);
         if (top instanceof TileEntityAutoLubricator
            && ((TileEntityAutoLubricator)top).isQuarantined()
            && this.token.equals(((TileEntityAutoLubricator)top).token)) {
            if (this.invalidUpperSnapshot == null) {
               this.invalidUpperSnapshot = new NBTTagCompound();
               top.writeToNBT(this.invalidUpperSnapshot);
               this.quarantine = "invalid upper tile state";
               this.markDirty();
            }

            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private boolean available() {
      return !this.busy && !this.placementPending && !this.published && !this.isQuarantined() && PetroleumConfig.enableAutoLubricator && this.validPair();
   }

   private void changed() {
      this.markDirty();
      if (this.worldObj != null && !this.worldObj.isRemote) {
         this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
      }
   }

   private void quarantine(String reason) {
      this.quarantine = reason;
      this.active = false;
      this.changed();
   }

   public void updateEntity() {
      if (!this.upper && this.worldObj != null && !this.busy && !this.placementPending && !this.published) {
         if (!this.available()) {
            if (this.active) {
               this.active = false;
               this.changed();
            }
         } else {
            int cost = this.fluid == null ? 0 : LubricantHandler.getLubeAmount(this.fluid.getFluid());
            LubricationMachines.Target target = cost > 0 && this.fluid.amount >= cost
               ? LubricationMachines.adjacent(this.worldObj, this.xCoord, this.yCoord, this.zCoord, this.getFacing())
               : null;
            boolean running = target != null && LubricationMachines.isActive(target);
            if (this.worldObj.isRemote) {
               if (running) {
                  LubricationMachines.animate(target);
                  if ((this.worldObj.getTotalWorldTime() + this.xCoord + this.zCoord) % 50L == 0L) {
                     PetroleumLubricationContent.particles
                        .drips(
                           this.worldObj,
                           this.xCoord + 0.5 + this.getFacing().offsetX * 2,
                           this.yCoord + 1.4,
                           this.zCoord + 0.5 + this.getFacing().offsetZ * 2
                        );
                  }
               }
            } else {
               if (this.active != running) {
                  this.active = running;
                  this.changed();
               }

               if (running) {
                  this.busy = true;

                  try {
                     boolean due = this.cycle.isDue();
                     if (due) {
                        FluidStack reserved = this.drainInternal(cost, true);
                        this.uncertain = true;
                        this.markDirty();

                        try {
                           boolean invoked = LubricationMachines.boost(target);
                           this.uncertain = false;
                           if (!invoked) {
                              this.fillInternal(reserved, true);
                              this.active = false;
                              this.changed();
                              return;
                           }
                        } catch (RuntimeException var10) {
                           this.quarantine("native machine callback exception");
                           return;
                        }
                     }

                     this.cycle.advance();
                     this.markDirty();
                     if (due) {
                        this.changed();
                     }
                  } finally {
                     this.busy = false;
                  }
               }
            }
         }
      }
   }

   private TileEntityAutoLubricator port(ForgeDirection from) {
      if (this.upper && (from == null || from == ForgeDirection.UNKNOWN || from == ForgeDirection.UP) && !this.isQuarantined()) {
         TileEntityAutoLubricator owner = this.master();
         return owner != null && owner.available() ? owner : null;
      } else {
         return null;
      }
   }

   private int fillInternal(FluidStack offered, boolean commit) {
      if (offered != null && offered.amount > 0 && LubricantHandler.isValidLube(offered.getFluid()) && (this.fluid == null || this.fluid.isFluidEqual(offered))
         )
       {
         int accepted = Math.min(offered.amount, 8000 - (this.fluid == null ? 0 : this.fluid.amount));
         if (accepted > 0 && commit) {
            if (this.fluid == null) {
               this.fluid = offered.copy();
               this.fluid.amount = 0;
            }

            this.fluid.amount += accepted;
         }

         return accepted;
      } else {
         return 0;
      }
   }

   private FluidStack drainInternal(int amount, boolean commit) {
      if (this.fluid != null && amount > 0) {
         FluidStack result = this.fluid.copy();
         result.amount = Math.min(amount, this.fluid.amount);
         if (commit) {
            this.fluid.amount = this.fluid.amount - result.amount;
            if (this.fluid.amount == 0) {
               this.fluid = null;
            }
         }

         return result;
      } else {
         return null;
      }
   }

   public int fill(ForgeDirection from, FluidStack offered, boolean commit) {
      TileEntityAutoLubricator owner = this.port(from);
      if (owner == null) {
         return 0;
      } else {
         int accepted = owner.fillInternal(offered, commit && !this.worldObj.isRemote);
         if (accepted > 0 && commit && !this.worldObj.isRemote) {
            owner.changed();
         }

         return accepted;
      }
   }

   public FluidStack drain(ForgeDirection from, FluidStack offered, boolean commit) {
      TileEntityAutoLubricator owner = this.port(from);
      return owner != null && offered != null && owner.fluid != null && owner.fluid.isFluidEqual(offered) ? this.drain(from, offered.amount, commit) : null;
   }

   public FluidStack drain(ForgeDirection from, int amount, boolean commit) {
      TileEntityAutoLubricator owner = this.port(from);
      if (owner == null) {
         return null;
      } else {
         FluidStack result = owner.drainInternal(amount, commit && !this.worldObj.isRemote);
         if (result != null && commit && !this.worldObj.isRemote) {
            owner.changed();
         }

         return result;
      }
   }

   public boolean canFill(ForgeDirection from, Fluid offered) {
      TileEntityAutoLubricator owner = this.port(from);
      return owner != null && LubricantHandler.isValidLube(offered) && (owner.fluid == null || owner.fluid.getFluid() == offered);
   }

   public boolean canDrain(ForgeDirection from, Fluid offered) {
      TileEntityAutoLubricator owner = this.port(from);
      return owner != null && owner.fluid != null && (offered == null || owner.fluid.getFluid() == offered);
   }

   public FluidTankInfo[] getTankInfo(ForgeDirection from) {
      TileEntityAutoLubricator owner = this.port(from);
      return owner == null ? new FluidTankInfo[0] : new FluidTankInfo[]{new FluidTankInfo(owner.getFluidCopy(), 8000)};
   }

   public boolean interact(EntityPlayer player) {
      TileEntityAutoLubricator owner = this.master();
      if (player != null
         && owner != null
         && !this.isQuarantined()
         && owner.available()
         && !(player.getDistanceSq(this.xCoord + 0.5, this.yCoord + 0.5, this.zCoord + 0.5) > 64.0)) {
         ItemStack held = player.getCurrentEquippedItem();
         if (held == null || held.stackSize <= 0) {
            return false;
         } else if (this.worldObj.isRemote) {
            return true;
         } else {
            owner.busy = true;

            boolean var5;
            try {
               return owner.interactLocked(player, held, held.copy(), this);
            } catch (RuntimeException var9) {
               owner.quarantine("container callback exception");
               var5 = false;
            } finally {
               owner.busy = false;
            }

            return var5;
         }
      } else {
         return false;
      }
   }

   private boolean interactLocked(EntityPlayer player, ItemStack held, ItemStack before, TileEntityAutoLubricator clicked) {
      ItemStack one = held.copy();
      one.stackSize = 1;
      IFluidContainerItem handler = one.getItem() instanceof IFluidContainerItem ? (IFluidContainerItem)one.getItem() : null;
      FluidStack offered = handler == null ? FluidContainerRegistry.getFluidForFilledItem(one) : handler.getFluid(one);
      boolean filling = offered != null;
      ItemStack result;
      int amount;
      if (filling) {
         int accepted = this.fillInternal(offered, false);
         if (accepted <= 0 || handler == null && accepted != offered.amount) {
            return false;
         }

         FluidStack original = offered.copy();
         if (handler == null) {
            result = FluidContainerRegistry.drainFluidContainer(one);
            amount = accepted;
         } else {
            label182: {
               FluidStack drained = handler.drain(one, accepted, true);
               if (drained != null && drained.amount == accepted && drained.isFluidEqual(original)) {
                  FluidStack after = handler.getFluid(one);
                  int remaining = original.amount - accepted;
                  if (remaining == 0 ? after == null || after.amount == 0 : after != null && after.amount == remaining && after.isFluidEqual(original)) {
                     result = one;
                     amount = accepted;
                     offered = drained;
                     break label182;
                  }

                  return false;
               }

               return false;
            }
         }
      } else {
         FluidStack available = this.getFluidCopy();
         if (available == null) {
            return false;
         }

         FluidStack original = available.copy();
         if (handler == null) {
            result = FluidContainerRegistry.fillFluidContainer(available, one);
            FluidStack received = result == null ? null : FluidContainerRegistry.getFluidForFilledItem(result);
            if (received == null || received.amount <= 0 || received.amount > original.amount || !received.isFluidEqual(original)) {
               return false;
            }

            amount = received.amount;
         } else {
            amount = handler.fill(one, available, true);
            result = one;
            FluidStack received = handler.getFluid(one);
            if (amount <= 0 || amount > original.amount || received == null || received.amount != amount || !received.isFluidEqual(original)) {
               return false;
            }
         }
      }

      if (result != null && result.stackSize != 1) {
         return false;
      } else {
         int destination = destination(player, held, result);
         if (!player.capabilities.isCreativeMode && destination == -2) {
            return false;
         } else if (this.validPair()
            && clicked.master() == this
            && !clicked.isInvalid()
            && !clicked.isQuarantined()
            && !this.isQuarantined()
            && !this.published
            && PetroleumConfig.enableAutoLubricator
            && player.getCurrentEquippedItem() == held
            && ItemStack.areItemStacksEqual(held, before)) {
            int committed;
            if (filling) {
               committed = this.fillInternal(offered, true);
            } else {
               FluidStack removed = this.drainInternal(amount, true);
               committed = removed == null ? 0 : removed.amount;
            }

            if (committed != amount) {
               this.quarantine("container admission changed");
               return false;
            } else {
               if (!player.capabilities.isCreativeMode) {
                  if (held.stackSize == 1) {
                     player.inventory.setInventorySlotContents(player.inventory.currentItem, result);
                  } else {
                     held.stackSize--;
                     if (result != null) {
                        ItemStack existing = player.inventory.getStackInSlot(destination);
                        if (existing == null) {
                           player.inventory.setInventorySlotContents(destination, result);
                        } else {
                           existing.stackSize++;
                        }
                     }
                  }

                  player.inventory.markDirty();
               }

               this.changed();
               return true;
            }
         } else {
            return false;
         }
      }
   }

   private static int destination(EntityPlayer player, ItemStack held, ItemStack result) {
      if (held.stackSize != 1 && result != null) {
         for (int i = 0; i < 36; i++) {
            if (i != player.inventory.currentItem) {
               ItemStack current = player.inventory.getStackInSlot(i);
               if (current == null
                  || current.isItemEqual(result)
                     && ItemStack.areItemStackTagsEqual(current, result)
                     && current.stackSize < Math.min(current.getMaxStackSize(), player.inventory.getInventoryStackLimit())) {
                  return i;
               }
            }
         }

         return -2;
      } else {
         return -1;
      }
   }

   public ItemStack packedStack() {
      if (!this.upper && this.worldObj != null) {
         this.captureInvalidUpper();
      }

      ItemStack stack = new ItemStack(PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR);
      NBTTagCompound tag = new NBTTagCompound();
      tag.setTag("lubricatorState", this.writeState());
      if (this.invalidTileEnvelope != null) {
         tag.setTag("tileRecovery", this.invalidTileEnvelope.copy());
      } else if (this.tileRecovery != null) {
         tag.setTag("tileRecovery", this.tileRecovery.copy());
      }

      if (this.invalidUpperSnapshot != null) {
         tag.setTag("upperRecovery", this.invalidUpperSnapshot.copy());
      }

      stack.setTagCompound(tag);
      return stack;
   }

   public void restorePackedExtras(NBTTagCompound packed) {
      if (packed.hasKey("tileRecovery", 10)) {
         this.tileRecovery = (NBTTagCompound)packed.getCompoundTag("tileRecovery").copy();
         this.quarantine = "packed invalid tile retained";
      }

      if (packed.hasKey("upperRecovery", 10)) {
         this.invalidUpperSnapshot = (NBTTagCompound)packed.getCompoundTag("upperRecovery").copy();
         this.quarantine = "packed invalid upper retained";
      }
   }

   public boolean preparePlayerBreak(EntityPlayer player) {
      TileEntityAutoLubricator owner = this.master();
      if (owner == null || owner.busy || owner.placementPending || owner.publicationUncertain) {
         return false;
      } else if (owner.published) {
         return true;
      } else if ((player == null || !player.capabilities.isCreativeMode) && this.worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops")) {
         owner.busy = true;
         ItemStack packed = owner.packedStack();
         owner.published = true;
         owner.publicationUncertain = true;
         owner.markDirty();

         boolean spawned;
         try {
            EntityItem entity = new EntityItem(this.worldObj, owner.xCoord + 0.5, owner.yCoord + 0.5, owner.zCoord + 0.5, packed);
            spawned = this.worldObj.spawnEntityInWorld(entity);
            owner.publicationUncertain = false;
            if (!spawned) {
               owner.published = false;
            }

            owner.changed();
            return spawned;
         } catch (RuntimeException var10) {
            owner.quarantine("packed block publication exception");
            spawned = false;
         } finally {
            owner.busy = false;
         }

         return spawned;
      } else {
         owner.published = true;
         owner.markDirty();
         return true;
      }
   }

   public void escrowExternalBreak() {
      if (!this.upper && !this.placementPending && !this.published && this.worldObj != null && !this.worldObj.isRemote) {
         if (!this.worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops")) {
            this.published = true;
         } else {
            ItemStack packed = this.packedStack();
            this.published = true;
            this.markDirty();
            LubricationWorldData.get(this.worldObj).escrow(this.token, this.xCoord, this.yCoord, this.zCoord, packed);
         }
      }
   }

   public void beginPlacement() {
      this.placementPending = true;
   }

   public void endPlacement() {
      this.placementPending = false;
      this.markDirty();
   }

   public void abortPlacement() {
      this.published = true;
      this.placementPending = false;
      this.markDirty();
   }

   public NBTTagCompound writeState() {
      if (this.invalidEnvelope != null) {
         return (NBTTagCompound)this.invalidEnvelope.copy();
      } else {
         NBTTagCompound state = new NBTTagCompound();
         state.setInteger("schema", 1);
         state.setInteger("phase", this.cycle.getPhase());
         if (this.fluid != null) {
            state.setTag("fluid", this.fluid.writeToNBT(new NBTTagCompound()));
         }

         state.setString("quarantine", this.quarantine);
         state.setBoolean("uncertain", this.uncertain);
         if (this.invalidUpperSnapshot != null) {
            state.setTag("upperRecovery", this.invalidUpperSnapshot.copy());
         }

         if (this.tileRecovery != null) {
            state.setTag("tileRecovery", this.tileRecovery.copy());
         }

         return state;
      }
   }

   public void readState(NBTTagCompound state) {
      this.fluid = null;
      this.cycle = new LubricationCycle();
      this.invalidEnvelope = null;
      this.quarantine = "";
      this.uncertain = false;
      this.invalidUpperSnapshot = null;
      this.tileRecovery = null;

      try {
         if (!state.hasKey("schema", 3)
            || state.getInteger("schema") != 1
            || !state.hasKey("phase", 3)
            || !state.hasKey("quarantine", 8)
            || !state.hasKey("uncertain", 1)) {
            throw new IllegalArgumentException("lubricator schema");
         }

         this.cycle = new LubricationCycle(state.getInteger("phase"));
         this.quarantine = state.getString("quarantine");
         this.uncertain = state.getBoolean("uncertain");
         this.restorePackedExtras(state);
         if (state.hasKey("fluid")) {
            if (state.hasKey("fluid", 10) && state.getCompoundTag("fluid").hasKey("Amount", 3)) {
               NBTTagCompound savedFluid = state.getCompoundTag("fluid");
               if (savedFluid.hasKey("Tag") && !savedFluid.hasKey("Tag", 10)) {
                  throw new IllegalArgumentException("fluid tag identity type");
               }

               this.fluid = FluidStack.loadFluidStackFromNBT(state.getCompoundTag("fluid"));
               if (this.fluid != null
                  && this.fluid.amount > 0
                  && this.fluid.amount <= 8000
                  && LubricantHandler.isValidLube(this.fluid.getFluid())
                  && FluidRegistry.getFluid(this.fluid.getFluid().getName()) == this.fluid.getFluid()) {
                  return;
               }

               throw new IllegalArgumentException("invalid lubricant");
            }

            throw new IllegalArgumentException("fluid envelope");
         }
      } catch (RuntimeException var3) {
         this.fluid = null;
         this.quarantine = "invalid saved state";
         this.invalidEnvelope = (NBTTagCompound)state.copy();
      }
   }

   public void writeToNBT(NBTTagCompound tag) {
      super.writeToNBT(tag);
      tag.setBoolean("upper", this.upper);
      tag.setInteger("facing", this.facing);
      tag.setString("owner", this.token);
      tag.setBoolean("placementPending", this.placementPending);
      tag.setBoolean("published", this.published);
      tag.setBoolean("active", this.active);
      tag.setBoolean("publicationUncertain", this.publicationUncertain);
      if (this.invalidTileEnvelope != null) {
         tag.setTag("invalidTileOriginal", this.invalidTileEnvelope.copy());
      }

      if (!this.upper) {
         tag.setTag("lubricatorState", this.writeState());
      } else if (this.isQuarantined()) {
         tag.setString("invalidUpper", this.quarantine.isEmpty() ? "invalid upper" : this.quarantine);
      }
   }

   public void readFromNBT(NBTTagCompound tag) {
      this.fluid = null;
      this.cycle = new LubricationCycle();
      this.invalidEnvelope = null;
      this.quarantine = "";
      this.uncertain = false;
      this.invalidUpperSnapshot = null;
      this.tileRecovery = null;
      this.invalidTileEnvelope = tag.hasKey("invalidTileOriginal", 10) ? (NBTTagCompound)tag.getCompoundTag("invalidTileOriginal").copy() : null;
      super.readFromNBT(tag);
      this.upper = tag.getBoolean("upper");
      this.facing = tag.getInteger("facing");
      this.token = tag.getString("owner");
      this.placementPending = this.placementPending
         | (tag.hasKey("placementPending") && (!tag.hasKey("placementPending", 1) || tag.getBoolean("placementPending")));
      this.published = tag.getBoolean("published");
      this.active = tag.getBoolean("active");
      this.publicationUncertain = tag.getBoolean("publicationUncertain");
      if (!this.upper) {
         this.readState(tag.getCompoundTag("lubricatorState"));
      }

      if (!tag.hasKey("upper", 1)
         || !tag.hasKey("facing", 3)
         || !tag.hasKey("owner", 8)
         || this.token.isEmpty()
         || !tag.hasKey("published", 1)
         || !tag.hasKey("active", 1)
         || !tag.hasKey("publicationUncertain", 1)
         || this.facing < 2
         || this.facing > 5
         || this.upper && tag.hasKey("lubricatorState")
         || tag.hasKey("invalidUpper")) {
         this.quarantine = "invalid tile owner envelope";
         if (this.invalidTileEnvelope == null) {
            this.invalidTileEnvelope = (NBTTagCompound)tag.copy();
         }
      }

      if (this.invalidTileEnvelope != null) {
         this.quarantine = "invalid tile owner envelope";
      }

      if (!tag.hasKey("published", 1) || !tag.hasKey("publicationUncertain", 1)) {
         this.publicationUncertain = true;
      }
   }

   public Packet getDescriptionPacket() {
      NBTTagCompound tag = new NBTTagCompound();
      this.writeToNBT(tag);
      return new S35PacketUpdateTileEntity(this.xCoord, this.yCoord, this.zCoord, 0, tag);
   }

   public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity packet) {
      this.readFromNBT(packet.func_148857_g());
   }

   public AxisAlignedBB getRenderBoundingBox() {
      return AxisAlignedBB.getBoundingBox(
         this.xCoord - 2.5,
         this.yCoord,
         this.zCoord - 2.5,
         this.xCoord + 3.5,
         this.yCoord + 2.6,
         this.zCoord + 3.5
      );
   }

   public double getMaxRenderDistanceSquared() {
      return this.upper ? 0.0 : 4096.0;
   }
}
