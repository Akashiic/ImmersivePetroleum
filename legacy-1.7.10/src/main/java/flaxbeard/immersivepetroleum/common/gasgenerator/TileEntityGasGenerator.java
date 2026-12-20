package flaxbeard.immersivepetroleum.common.gasgenerator;

import blusunrize.immersiveengineering.api.TargetingInfo;
import blusunrize.immersiveengineering.api.energy.IImmersiveConnectable;
import blusunrize.immersiveengineering.api.energy.ImmersiveNetHandler;
import blusunrize.immersiveengineering.api.energy.WireType;
import blusunrize.immersiveengineering.api.energy.ImmersiveNetHandler.AbstractConnection;
import blusunrize.immersiveengineering.api.energy.ImmersiveNetHandler.Connection;
import blusunrize.immersiveengineering.common.Config;
import blusunrize.immersiveengineering.common.blocks.TileEntityImmersiveConnectable;
import blusunrize.immersiveengineering.common.blocks.IEBlockInterfaces.IBlockOverlayText;
import cofh.api.energy.IEnergyHandler;
import cofh.api.energy.IEnergyReceiver;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.client.gasgenerator.GasGeneratorClient;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import java.util.Set;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraft.util.Vec3;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidContainerItem;
import net.minecraftforge.fluids.IFluidHandler;

public final class TileEntityGasGenerator extends TileEntityImmersiveConnectable implements IEnergyHandler, IFluidHandler, IBlockOverlayText {
   private GasGeneratorState state = new GasGeneratorState(storageCapacity());
   private NBTBase invalidState;
   private NBTTagCompound invalidEnvelope;
   private int facing = ForgeDirection.NORTH.ordinal();
   private boolean published;
   private boolean publicationUncertain;
   private boolean clientActive;
   private transient boolean busy;
   private transient boolean dirty;
   private boolean placementPending;
   private transient long outputTick = Long.MIN_VALUE;
   private transient int outputSpent;
   private final transient GasGeneratorWireNetwork wires = new GasGeneratorWireNetwork();
   private final transient Runnable checkpoint = new Runnable() {
      @Override
      public void run() {
         TileEntityGasGenerator.this.markDirty();
         TileEntityGasGenerator.this.dirty = true;
      }
   };

   public static int storageCapacity() {
      return Math.max(1, Config.getInt("capacitorLV_storage"));
   }

   public static int maxOutput() {
      return Math.max(1, Config.getInt("capacitorLV_output"));
   }

   public ForgeDirection getFacing() {
      return ForgeDirection.getOrientation(this.facing);
   }

   public int getFuelAmount() {
      return this.state.getAmount();
   }

   public int getStoredEnergy() {
      return this.state.getEnergy();
   }

   public int getPaidTicks() {
      return this.state.getRemainingTicks();
   }

   public boolean isActive() {
      return this.worldObj != null && this.worldObj.isRemote ? this.clientActive : this.state.isActive();
   }

   public boolean isQuarantined() {
      return this.invalidEnvelope != null || this.invalidState != null || this.state.isQuarantined() || this.publicationUncertain;
   }

   public boolean isPublished() {
      return this.published;
   }

   public boolean isBusy() {
      return this.busy || this.placementPending || this.state.isDispatching();
   }

   public String getStatus() {
      return this.isQuarantined() ? "quarantined" : (this.isActive() ? "active" : (this.state.getRemainingTicks() > 0 ? "paused" : "idle"));
   }

   private boolean owned() {
      return this.worldObj != null
         && !this.isInvalid()
         && this.worldObj.blockExists(this.xCoord, this.yCoord, this.zCoord)
         && this.worldObj.getTileEntity(this.xCoord, this.yCoord, this.zCoord) == this
         && this.worldObj.getBlock(this.xCoord, this.yCoord, this.zCoord)
            == PetroleumGasGeneratorContent.BLOCK_GAS_GENERATOR;
   }

   private boolean usable() {
      return this.owned()
         && !this.worldObj.isRemote
         && !this.isBusy()
         && !this.published
         && !this.isQuarantined()
         && PetroleumConfig.enableGasGenerator;
   }

   private boolean near(EntityPlayer player) {
      return this.owned()
         && player != null
         && player.worldObj == this.worldObj
         && player.getDistanceSq(this.xCoord + 0.5, this.yCoord + 0.5, this.zCoord + 0.5) <= 64.0;
   }

   public boolean rotate() {
      if (!this.usable()) {
         return false;
      } else {
         this.facing = this.getFacing().getRotation(ForgeDirection.UP).ordinal();
         Set<Connection> attached = ImmersiveNetHandler.INSTANCE
            .getConnections(this.worldObj, new ChunkCoordinates(this.xCoord, this.yCoord, this.zCoord));
         if (attached != null) {
            for (Connection edge : attached) {
               edge.catenaryVertices = null;
               Set<Connection> reverse = ImmersiveNetHandler.INSTANCE.getConnections(this.worldObj, edge.end);
               if (reverse != null) {
                  for (Connection other : reverse) {
                     if (other.hasSameConnectors(edge)) {
                        other.catenaryVertices = null;
                     }
                  }
               }
            }
         }

         this.checkpoint.run();
         this.sync();
         return true;
      }
   }

   public void setPlacementFacing(ForgeDirection side) {
      if (side != null && side.offsetY == 0 && side != ForgeDirection.UNKNOWN) {
         this.facing = side.ordinal();
      } else {
         throw new IllegalArgumentException("facing");
      }
   }

   private void sync() {
      if (this.worldObj != null && !this.worldObj.isRemote) {
         this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
      }
   }

   private int remainingOutput() {
      if (this.worldObj == null) {
         return 0;
      } else {
         long now = this.worldObj.getTotalWorldTime();
         if (now != this.outputTick) {
            this.outputTick = now;
            this.outputSpent = 0;
         }

         return Math.max(0, maxOutput() - this.outputSpent);
      }
   }

   public void updateEntity() {
      if (this.worldObj != null) {
         if (this.worldObj.isRemote) {
            this.clientTick();
         } else if (this.owned() && !this.isBusy() && !this.published && !this.isQuarantined()) {
            GasGeneratorFuels.Fuel fuel = GasGeneratorFuels.get(FluidRegistry.getFluid(this.state.getFluid()));
            if (this.state
               .tick(
                  PetroleumConfig.enableGasGenerator,
                  this.worldObj.isBlockIndirectlyGettingPowered(this.xCoord, this.yCoord, this.zCoord),
                  fuel == null ? 0 : fuel.batchUse,
                  fuel == null ? 0 : fuel.flux
               )) {
               this.checkpoint.run();
            }

            if (PetroleumConfig.enableGasGenerator && this.state.getEnergy() > 0) {
               this.busy = true;

               try {
                  if (this.limitType != null && this.remainingOutput() > 0) {
                     Set<AbstractConnection> routes = this.wires
                        .routes(this.worldObj, new ChunkCoordinates(this.xCoord, this.yCoord, this.zCoord));
                     if (routes != null) {
                        for (AbstractConnection route : routes) {
                           if (this.remainingOutput() <= 0 || this.state.isQuarantined() || !this.owned()) {
                              break;
                           }

                           this.outputSpent = this.outputSpent
                              + this.state
                                 .push(this.remainingOutput(), GasGeneratorWireNetwork.output(this.worldObj, route, maxOutput()), this.checkpoint);
                        }
                     }
                  }

                  final ForgeDirection side = this.getFacing();
                  int x = this.xCoord + side.offsetX;
                  int z = this.zCoord + side.offsetZ;
                  final TileEntity raw = this.worldObj.blockExists(x, this.yCoord, z)
                     ? this.worldObj.getTileEntity(x, this.yCoord, z)
                     : null;
                  if (this.remainingOutput() > 0 && raw instanceof IEnergyReceiver) {
                     this.outputSpent = this.outputSpent
                        + this.state
                           .push(
                              this.remainingOutput(),
                              new GasGeneratorState.Output() {
                                 @Override
                                 public int accept(int amount, boolean simulate) {
                                    int xx = TileEntityGasGenerator.this.xCoord + side.offsetX;
                                    int zx = TileEntityGasGenerator.this.zCoord + side.offsetZ;
                                    if (TileEntityGasGenerator.this.owned()
                                       && TileEntityGasGenerator.this.worldObj.blockExists(xx, TileEntityGasGenerator.this.yCoord, zx)
                                       && TileEntityGasGenerator.this.worldObj.getTileEntity(xx, TileEntityGasGenerator.this.yCoord, zx) == raw) {
                                       IEnergyReceiver receiver = (IEnergyReceiver)raw;
                                       return receiver.canConnectEnergy(side.getOpposite()) ? receiver.receiveEnergy(side.getOpposite(), amount, simulate) : 0;
                                    } else {
                                       return 0;
                                    }
                                 }
                              },
                              this.checkpoint
                           );
                  }
               } catch (RuntimeException var9) {
                  this.state.quarantine("wire lookup failed: " + var9.getClass().getSimpleName());
                  this.checkpoint.run();
               } finally {
                  this.busy = false;
               }
            }

            if (this.dirty && (this.worldObj.getTotalWorldTime() % 10L == 0L || this.clientActive != this.state.isActive())) {
               this.dirty = false;
               this.clientActive = this.state.isActive();
               this.sync();
            }
         }
      }
   }

   @SideOnly(Side.CLIENT)
   private void clientTick() {
      GasGeneratorClient.tick(this);
   }

   public boolean canConnectEnergy(ForgeDirection side) {
      return side == ForgeDirection.UNKNOWN || side == this.getFacing();
   }

   public int receiveEnergy(ForgeDirection side, int amount, boolean simulate) {
      if (this.usable() && this.canConnectEnergy(side)) {
         int accepted = this.state.receive(amount, simulate);
         if (!simulate && accepted > 0) {
            this.checkpoint.run();
         }

         return accepted;
      } else {
         return 0;
      }
   }

   public int extractEnergy(ForgeDirection side, int amount, boolean simulate) {
      if (this.usable() && this.canConnectEnergy(side)) {
         int taken = this.state.extract(Math.min(Math.max(0, amount), this.remainingOutput()), simulate);
         if (!simulate && taken > 0) {
            this.outputSpent += taken;
            this.checkpoint.run();
         }

         return taken;
      } else {
         return 0;
      }
   }

   public int getEnergyStored(ForgeDirection side) {
      return this.canConnectEnergy(side) ? this.state.getEnergy() : 0;
   }

   public int getMaxEnergyStored(ForgeDirection side) {
      return this.canConnectEnergy(side) ? this.state.getCapacity() : 0;
   }

   private boolean fluidSide(ForgeDirection side) {
      return side == ForgeDirection.UP || side == ForgeDirection.UNKNOWN;
   }

   public int fill(ForgeDirection side, FluidStack resource, boolean execute) {
      if (this.usable() && this.fluidSide(side) && resource != null && GasGeneratorFuels.get(resource.getFluid()) != null) {
         int accepted = this.state.fill(resource.getFluid().getName(), resource.tag, resource.amount, !execute);
         if (execute && accepted > 0) {
            this.checkpoint.run();
         }

         return accepted;
      } else {
         return 0;
      }
   }

   private FluidStack fluidSnapshot(int amount) {
      Fluid fluid = FluidRegistry.getFluid(this.state.getFluid());
      if (fluid != null && amount > 0) {
         FluidStack result = new FluidStack(fluid, amount);
         result.tag = this.state.getFluidTag();
         return result;
      } else {
         return null;
      }
   }

   public FluidStack drain(ForgeDirection side, int amount, boolean execute) {
      if (this.usable() && this.fluidSide(side)) {
         FluidStack result = this.fluidSnapshot(Math.min(Math.max(0, amount), this.state.getAmount()));
         if (result != null && execute) {
            this.state.drain(result.amount, false);
            this.checkpoint.run();
         }

         return result;
      } else {
         return null;
      }
   }

   public FluidStack drain(ForgeDirection side, FluidStack resource, boolean execute) {
      return resource != null && this.state.matches(resource.getFluid().getName(), resource.tag) ? this.drain(side, resource.amount, execute) : null;
   }

   public boolean canFill(ForgeDirection side, Fluid fluid) {
      return this.usable() && this.fluidSide(side) && GasGeneratorFuels.get(fluid) != null;
   }

   public boolean canDrain(ForgeDirection side, Fluid fluid) {
      return this.usable() && this.fluidSide(side) && (fluid == null || fluid.getName().equals(this.state.getFluid()));
   }

   public FluidTankInfo[] getTankInfo(ForgeDirection side) {
      return this.fluidSide(side) ? new FluidTankInfo[]{new FluidTankInfo(this.fluidSnapshot(this.state.getAmount()), 8000)} : new FluidTankInfo[0];
   }

   public boolean interactContainer(EntityPlayer player) {
      if (this.near(player) && this.usable()) {
         ItemStack held = player.getCurrentEquippedItem();
         if (held != null && held.stackSize > 0) {
            ItemStack before = held.copy();
            ItemStack one = held.copy();
            one.stackSize = 1;
            int heldSlot = player.inventory.currentItem;
            this.busy = true;

            try {
               IFluidContainerItem container = one.getItem() instanceof IFluidContainerItem ? (IFluidContainerItem)one.getItem() : null;
               FluidStack offered = container == null ? FluidContainerRegistry.getFluidForFilledItem(one) : container.getFluid(one);
               if (offered != null) {
                  offered = offered.copy();
               }

               boolean filling = offered != null;
               ItemStack result;
               int amount;
               if (filling) {
                  if (GasGeneratorFuels.get(offered.getFluid()) == null) {
                     return false;
                  }

                  int accepted = this.state.fill(offered.getFluid().getName(), offered.tag, offered.amount, true);
                  if (accepted <= 0 || container == null && accepted != offered.amount) {
                     return false;
                  }

                  amount = accepted;
                  if (container == null) {
                     result = FluidContainerRegistry.drainFluidContainer(one);
                  } else {
                     label503: {
                        FluidStack original = offered.copy();
                        FluidStack drained = container.drain(one, accepted, true);
                        FluidStack rest = container.getFluid(one);
                        if (drained != null && drained.amount == accepted && drained.isFluidEqual(original)) {
                           int expected = original.amount - accepted;
                           if (expected == 0 ? rest == null || rest.amount == 0 : rest != null && rest.amount == expected && rest.isFluidEqual(original)) {
                              result = one;
                              break label503;
                           }

                           return false;
                        }

                        return false;
                     }
                  }
               } else {
                  FluidStack available = this.fluidSnapshot(this.state.getAmount());
                  if (available == null) {
                     return false;
                  }

                  result = container == null ? FluidContainerRegistry.fillFluidContainer(available, one) : one;
                  amount = container == null ? 0 : container.fill(one, available.copy(), true);
                  FluidStack contained = container == null ? FluidContainerRegistry.getFluidForFilledItem(result) : container.getFluid(one);
                  if (contained == null || contained.amount <= 0 || contained.amount > available.amount || !contained.isFluidEqual(available)) {
                     return false;
                  }

                  if (container != null && amount != contained.amount) {
                     return false;
                  }

                  amount = contained.amount;
               }

               if (result != null && result.stackSize != 1) {
                  return false;
               } else if (this.owned()
                  && !this.published
                  && !this.isQuarantined()
                  && player.inventory.currentItem == heldSlot
                  && player.getCurrentEquippedItem() == held
                  && ItemStack.areItemStacksEqual(before, held)) {
                  int destination = -1;
                  if (held.stackSize > 1 && result != null) {
                     for (int i = 0; i < 36; i++) {
                        if (i != heldSlot) {
                           ItemStack at = player.inventory.getStackInSlot(i);
                           if (at == null
                              || at.isItemEqual(result)
                                 && ItemStack.areItemStackTagsEqual(at, result)
                                 && at.stackSize + result.stackSize
                                    <= Math.min(at.copy().getMaxStackSize(), player.inventory.getInventoryStackLimit())) {
                              destination = i;
                              break;
                           }
                        }
                     }
                  }

                  if (!player.capabilities.isCreativeMode && held.stackSize > 1 && result != null && destination < 0) {
                     return false;
                  } else {
                     int changed = filling ? this.state.fill(offered.getFluid().getName(), offered.tag, amount, false) : this.state.drain(amount, false);
                     if (changed != amount) {
                        this.state.quarantine("container commit changed");
                        this.checkpoint.run();
                        return false;
                     } else {
                        if (!player.capabilities.isCreativeMode) {
                           if (held.stackSize == 1) {
                              player.inventory.setInventorySlotContents(heldSlot, result);
                           } else {
                              held.stackSize--;
                              if (result != null) {
                                 ItemStack at = player.inventory.getStackInSlot(destination);
                                 if (at == null) {
                                    player.inventory.setInventorySlotContents(destination, result);
                                 } else {
                                    at.stackSize = at.stackSize + result.stackSize;
                                 }
                              }
                           }

                           player.inventory.markDirty();
                        }

                        this.checkpoint.run();
                        return true;
                     }
                  }
               } else {
                  return false;
               }
            } catch (RuntimeException var20) {
               this.state.quarantine("container callback failed");
               this.checkpoint.run();
               return false;
            } finally {
               this.busy = false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public ItemStack packedStack() {
      ItemStack stack = new ItemStack(PetroleumGasGeneratorContent.BLOCK_GAS_GENERATOR);
      NBTTagCompound tag = new NBTTagCompound();
      NBTBase portable = (NBTBase)(this.invalidEnvelope != null
         ? this.invalidEnvelope.copy()
         : (this.invalidState == null ? this.state.write() : this.invalidState.copy()));
      tag.setTag("gasGenerator", portable);
      stack.setTagCompound(tag);
      return stack;
   }

   public void readPacked(NBTBase raw) {
      this.invalidEnvelope = null;
      this.invalidState = null;
      this.state = new GasGeneratorState(storageCapacity());

      try {
         if (!(raw instanceof NBTTagCompound)) {
            throw new IllegalArgumentException("payload type");
         }

         this.state = GasGeneratorState.read((NBTTagCompound)raw, storageCapacity());
         if (this.state.getAmount() > 0 && GasGeneratorFuels.get(FluidRegistry.getFluid(this.state.getFluid())) == null) {
            throw new IllegalArgumentException("saved fuel unavailable");
         }
      } catch (RuntimeException var3) {
         this.invalidState = (NBTBase)(raw == null ? new NBTTagCompound() : raw.copy());
         this.state.quarantine("invalid saved generator");
      }
   }

   public boolean pickup(EntityPlayer player) {
      if (this.near(player) && !this.worldObj.isRemote && !this.isBusy() && !this.published && !this.publicationUncertain) {
         int empty = -1;

         for (int i = 0; i < 36; i++) {
            if (player.inventory.getStackInSlot(i) == null) {
               empty = i;
               break;
            }
         }

         if (empty < 0) {
            return false;
         } else {
            this.busy = true;

            label61: {
               boolean var4;
               try {
                  player.inventory.setInventorySlotContents(empty, this.packedStack());
                  this.published = true;
                  this.checkpoint.run();
                  player.inventory.markDirty();
                  break label61;
               } catch (RuntimeException var8) {
                  this.publicationUncertain = true;
                  this.state.quarantine("pickup publication uncertain");
                  this.checkpoint.run();
                  var4 = false;
               } finally {
                  this.busy = false;
               }

               return var4;
            }

            this.worldObj.setBlockToAir(this.xCoord, this.yCoord, this.zCoord);
            return true;
         }
      } else {
         return false;
      }
   }

   public boolean prepareBreak(EntityPlayer player) {
      if (this.worldObj == null || this.worldObj.isRemote) {
         return true;
      } else if (this.isBusy() || this.publicationUncertain) {
         return false;
      } else if (this.published) {
         return true;
      } else if ((player == null || !player.capabilities.isCreativeMode) && this.worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops")) {
         this.busy = true;

         boolean ex;
         try {
            if (this.worldObj
               .spawnEntityInWorld(
                  new EntityItem(this.worldObj, this.xCoord + 0.5, this.yCoord + 0.5, this.zCoord + 0.5, this.packedStack())
               )) {
               this.published = true;
               this.checkpoint.run();
               return true;
            }

            ex = false;
         } catch (RuntimeException var7) {
            this.publicationUncertain = true;
            this.state.quarantine("drop publication uncertain");
            this.checkpoint.run();
            return false;
         } finally {
            this.busy = false;
         }

         return ex;
      } else {
         this.published = true;
         this.checkpoint.run();
         return true;
      }
   }

   protected boolean canTakeLV() {
      return true;
   }

   protected boolean canTakeMV() {
      return true;
   }

   public boolean canConnectCable(WireType cable, TargetingInfo target) {
      return !this.isBusy() && !this.published && !this.isQuarantined() && this.limitType == null && (cable == WireType.COPPER || cable == WireType.ELECTRUM);
   }

   public void connectCable(WireType cable, TargetingInfo target) {
      if (this.canConnectCable(cable, target)) {
         super.connectCable(cable, target);
         this.wires.reset();
         this.checkpoint.run();
      }
   }

   public void removeCable(Connection connection) {
      super.removeCable(connection);
      this.wires.reset();
      this.checkpoint.run();
   }

   public boolean isEnergyOutput() {
      return false;
   }

   public boolean allowEnergyToPass(Connection connection) {
      return false;
   }

   public Vec3 getRaytraceOffset(IImmersiveConnectable other) {
      return this.getConnectionOffset(null);
   }

   public Vec3 getConnectionOffset(Connection connection) {
      return Vec3.createVectorHelper(0.5 + this.getFacing().offsetX * 0.5, 0.5, 0.5 + this.getFacing().offsetZ * 0.5);
   }

   public void invalidate() {
      if (this.isBusy()) {
         this.state.quarantine("removal during callback");
         this.checkpoint.run();
      }

      this.wires.reset();
      super.invalidate();
   }

   public void onChunkUnload() {
      this.wires.reset();
      super.onChunkUnload();
   }

   void beginPlacement() {
      this.placementPending = true;
   }

   void endPlacement() {
      this.placementPending = false;
      this.markDirty();
   }

   void cancelPlacement() {
      this.published = true;
      this.placementPending = false;
      this.markDirty();
   }

   public void writeCustomNBT(NBTTagCompound tag, boolean description) {
      super.writeCustomNBT(tag, description);
      tag.setBoolean("placementPending", this.placementPending);
      tag.setInteger("facing", this.facing);
      tag.setBoolean("published", this.published);
      tag.setBoolean("publicationUncertain", this.publicationUncertain);
      tag.setTag("generatorState", (NBTBase)(this.invalidState == null ? this.state.write() : this.invalidState.copy()));
      tag.setBoolean("active", this.state.isActive());
      if (this.invalidEnvelope != null) {
         tag.setTag("invalidEnvelope", this.invalidEnvelope.copy());
      }
   }

   public void readCustomNBT(NBTTagCompound tag, boolean description) {
      this.limitType = null;
      super.readCustomNBT(tag, description);
      this.invalidEnvelope = tag.hasKey("invalidEnvelope", 10) ? (NBTTagCompound)tag.getCompoundTag("invalidEnvelope").copy() : null;
      this.invalidState = null;
      this.state = new GasGeneratorState(storageCapacity());

      try {
         GasGeneratorState.strictKeys(
            tag,
            "id",
            "x",
            "y",
            "z",
            "limitType",
            "prevPos",
            "connectionList",
            "placementPending",
            "facing",
            "published",
            "publicationUncertain",
            "generatorState",
            "active",
            "invalidEnvelope"
         );
         if (tag.hasKey("invalidEnvelope") && !tag.hasKey("invalidEnvelope", 10)) {
            throw new IllegalArgumentException("invalid envelope type");
         }

         if (this.invalidEnvelope != null) {
            throw new IllegalArgumentException("preserved invalid envelope");
         }

         if (tag.hasKey("id") && !tag.hasKey("id", 8)) {
            throw new IllegalArgumentException("tile id");
         }

         for (String key : new String[]{"x", "y", "z"}) {
            if (tag.hasKey(key) && !tag.hasKey(key, 3)) {
               throw new IllegalArgumentException("tile coordinate");
            }
         }

         if (tag.hasKey("prevPos") && (!tag.hasKey("prevPos", 11) || tag.getIntArray("prevPos").length != 4)) {
            throw new IllegalArgumentException("previous wire position");
         }

         if (tag.hasKey("connectionList") && !tag.hasKey("connectionList", 9)) {
            throw new IllegalArgumentException("connection list");
         }

         if (tag.hasKey("placementPending")) {
            GasGeneratorState.strictBoolean(tag, "placementPending");
         }

         if (tag.hasKey("active")) {
            GasGeneratorState.strictBoolean(tag, "active");
         }

         if (!tag.hasKey("facing", 3) || tag.getInteger("facing") < 2 || tag.getInteger("facing") > 5) {
            throw new IllegalArgumentException("facing");
         }

         GasGeneratorState.strictBoolean(tag, "published");
         GasGeneratorState.strictBoolean(tag, "publicationUncertain");
         if (tag.hasKey("limitType") && (!tag.hasKey("limitType", 8) || this.limitType != WireType.COPPER && this.limitType != WireType.ELECTRUM)) {
            throw new IllegalArgumentException("wire");
         }

         if (!tag.hasKey("generatorState")) {
            throw new IllegalArgumentException("generator state missing");
         }

         this.readPacked(tag.getTag("generatorState"));
         this.placementPending = this.placementPending | (tag.hasKey("placementPending") && tag.getBoolean("placementPending"));
         this.facing = tag.getInteger("facing");
         this.published = tag.getBoolean("published");
         this.publicationUncertain = tag.getBoolean("publicationUncertain");
         this.clientActive = tag.hasKey("active") && tag.getBoolean("active");
      } catch (RuntimeException var7) {
         if (this.invalidEnvelope == null) {
            this.invalidEnvelope = (NBTTagCompound)tag.copy();
         }

         this.invalidState = null;
         this.state = new GasGeneratorState(storageCapacity());
         this.state.quarantine("invalid generator envelope");
         this.publicationUncertain = true;
         this.clientActive = false;
      }

      this.wires.reset();
   }

   public String[] getOverlayText(EntityPlayer player, MovingObjectPosition hit, boolean hammer) {
      return new String[]{
         this.state.getEnergy() + " / " + this.state.getCapacity() + " RF",
         this.state.getAmount() + " / 8000 mB",
         StatCollector.translateToLocal("gasgenerator.immersivepetroleum." + this.getStatus())
      };
   }

   public boolean useNixieFont(EntityPlayer player, MovingObjectPosition hit) {
      return false;
   }
}
