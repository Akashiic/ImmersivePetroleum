package flaxbeard.immersivepetroleum.common.tile;

import blusunrize.immersiveengineering.common.blocks.metal.TileEntityFluidPipe;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMultiblockPart;
import cofh.api.energy.IEnergyReceiver;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.compat.recipes.PetroleumRecipeCompatibility;
import flaxbeard.immersivepetroleum.common.gui.CokerGuiFields;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerItems;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerMaterials;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerRecipeSpec;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerRecipes;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerState;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerStructure;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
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

public final class TileEntityCokerUnit extends TileEntityMultiblockPart implements IEnergyReceiver, IFluidHandler, ISidedInventory {
   private static final int MASTER = CokerStructure.canonicalIndex(CokerStructure.MASTER);
   private static final int INPUT = CokerStructure.canonicalIndex(CokerStructure.FLUID_IN);
   private static final int OUTPUT = CokerStructure.canonicalIndex(CokerStructure.FLUID_OUT);
   private static final int ITEM_INPUT = CokerStructure.canonicalIndex(CokerStructure.ITEM_IN);
   private static final int ENERGY_A = CokerStructure.canonicalIndex(CokerStructure.ENERGY_IN);
   private static final int ENERGY_B = CokerStructure.canonicalIndex(CokerStructure.ENERGY_IN_SECONDARY);
   private static final int[] INPUT_SLOTS = new int[]{0};
   private static final int[] NO_SLOTS = new int[0];
   private int facing = ForgeDirection.NORTH.ordinal();
   private static final CokerRecipes RECIPES = PetroleumRecipeCompatibility.coker();
   private CokerState state = new CokerState();
   private final ItemStack[] inventory = new ItemStack[5];
   private NBTTagCompound originalTileNbt;
   private NBTTagCompound invalidEnvelope;
   private boolean dispatching;
   private boolean disassembling;
   private boolean recoveryPublished;
   private boolean recoveryUncertain;
   private boolean dismantlingRequested;
   private ItemStack pendingDismantleItem;
   private boolean active;
   private boolean redstoned;
   private boolean clientEnabled = true;
   private int compared;
   private int[] syncedChambers = new int[2];

   public void configureFormed(CokerStructure.Entry entry, int mx, int my, int mz, ForgeDirection direction, boolean mirror, NBTTagCompound original) {
      if (entry != null && horizontal(direction)) {
         CokerStructure.WorldPos expected = CokerStructure.toWorld(mx, my, mz, direction, mirror, entry.getPos());
         if (this.xCoord == expected.x && this.yCoord == expected.y && this.zCoord == expected.z) {
            this.formed = true;
            this.pos = entry.getCanonicalIndex();
            this.offset = new int[]{this.xCoord - mx, this.yCoord - my, this.zCoord - mz};
            this.facing = direction.ordinal();
            this.mirrored = mirror;
            this.originalTileNbt = original == null ? null : (NBTTagCompound)original.copy();
            this.disassembling = false;
            this.markDirty();
         } else {
            throw new IllegalArgumentException("part placement");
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

   public boolean isMasterPart() {
      return this.pos == MASTER && this.offset != null && this.offset.length == 3 && this.offset[0] == 0 && this.offset[1] == 0 && this.offset[2] == 0;
   }

   public CokerStructure.Entry getEntry() {
      return CokerStructure.getEntryByIndex(this.pos);
   }

   private static boolean horizontal(ForgeDirection d) {
      return d == ForgeDirection.NORTH || d == ForgeDirection.SOUTH || d == ForgeDirection.EAST || d == ForgeDirection.WEST;
   }

   public ForgeDirection getFacing() {
      ForgeDirection d = ForgeDirection.getOrientation(this.facing);
      return horizontal(d) ? d : ForgeDirection.NORTH;
   }

   private boolean validPlacement() {
      if (this.offset == null || this.offset.length != 3 || this.getEntry() == null || !horizontal(ForgeDirection.getOrientation(this.facing))) {
         return false;
      } else if (Math.abs((long)this.offset[0]) <= 8L && Math.abs((long)this.offset[2]) <= 8L && this.offset[1] >= 0 && this.offset[1] < 23) {
         CokerStructure.WorldPos p = CokerStructure.toWorld(0, 0, 0, this.getFacing(), this.mirrored, this.getEntry().getPos());
         return this.offset[0] == p.x && this.offset[1] == p.y && this.offset[2] == p.z;
      } else {
         return false;
      }
   }

   public TileEntityCokerUnit master() {
      return this.formed && this.validPlacement() && this.boundToWorld() ? this.masterAtStructure() : null;
   }

   private TileEntityCokerUnit masterAtStructure() {
      if (!this.formed || !this.validPlacement() || this.worldObj == null) {
         return null;
      } else if (this.isMasterPart()) {
         return this;
      } else {
         int mx = this.xCoord - this.offset[0];
         int my = this.yCoord - this.offset[1];
         int mz = this.zCoord - this.offset[2];
         if (this.worldObj != null && this.worldObj.blockExists(mx, my, mz)) {
            TileEntity t = this.worldObj.getTileEntity(mx, my, mz);
            if (!(t instanceof TileEntityCokerUnit)) {
               return null;
            } else {
               TileEntityCokerUnit m = (TileEntityCokerUnit)t;
               return m.formed && m.validPlacement() && m.boundToWorld() && m.isMasterPart() && m.facing == this.facing && m.mirrored == this.mirrored
                  ? m
                  : null;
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
      return CokerMaterials.stackForCanonicalIndex(this.pos);
   }

   public float[] getBlockBounds() {
      CokerStructure.Entry e = this.getEntry();
      if (e != null && e.getComponent() == CokerStructure.Component.STEEL_GRATING_SLAB_TOP) {
         return new float[]{0.0F, 0.5F, 0.0F, 1.0F, 1.0F, 1.0F};
      } else {
         return e != null && e.getComponent() == CokerStructure.Component.STEEL_SLAB_BOTTOM
            ? new float[]{0.0F, 0.0F, 0.0F, 1.0F, 0.5F, 1.0F}
            : new float[]{0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F};
      }
   }

   public AxisAlignedBB getRenderBoundingBox() {
      return AxisAlignedBB.getBoundingBox(
         this.xCoord - 4.5,
         this.yCoord - 1,
         this.zCoord - 4.5,
         this.xCoord + 5.5,
         this.yCoord + 23.5,
         this.zCoord + 5.5
      );
   }

   public double getMaxRenderDistanceSquared() {
      return this.formed && this.isMasterPart() ? 16384.0 : 0.0;
   }

   public boolean isActive() {
      TileEntityCokerUnit m = this.master();
      return m != null && m.active;
   }

   public int getChamberPhase(int id) {
      if (id < 0 || id > 1) {
         return 0;
      } else if (this.isMasterPart() && this.worldObj != null && this.worldObj.isRemote) {
         return this.syncedChambers[id];
      } else {
         TileEntityCokerUnit m = this.master();
         return m == null ? 0 : (m.worldObj.isRemote ? m.syncedChambers[id] : m.state.chambers[id].phase.ordinal());
      }
   }

   public int getEnergyStored() {
      TileEntityCokerUnit m = this.master();
      return m == null ? 0 : m.state.energy;
   }

   public int getInputFluidAmount() {
      TileEntityCokerUnit m = this.master();
      return m == null ? 0 : m.state.water;
   }

   public int getOutputFluidAmount() {
      TileEntityCokerUnit m = this.master();
      return m == null ? 0 : m.state.residue;
   }

   public NBTTagCompound getStateSnapshot() {
      TileEntityCokerUnit m = this.master();
      return (m == null ? this.state : m.state).write();
   }

   public int getGuiValue(int id) {
      TileEntityCokerUnit m = this.master();
      if (m == null) {
         return 0;
      } else if (id == 13) {
         return m.isTransactionQuarantined() ? 1 : 0;
      } else if (id >= 22 && id <= 25) {
         int fluidId = flaxbeard.immersivepetroleum.common.fluids.FluidIds.of(id <= 23 ? m.state.inputFluidName() : m.state.outputFluidName());
         return id % 2 == 0 ? fluidId & 65535 : fluidId >>> 16;
      } else {
         return CokerGuiFields.value(m.state, id);
      }
   }

   public boolean isTransactionQuarantined() {
      TileEntityCokerUnit m = this.master();
      return this.state.quarantined || this.invalidEnvelope != null || m != null && (m.state.quarantined || m.invalidEnvelope != null);
   }

   public String getQuarantineReason() {
      TileEntityCokerUnit m = this.master();
      return m == null ? this.state.reason : m.state.reason;
   }

   private boolean boundToWorld() {
      return !this.isInvalid()
         && this.worldObj != null
         && this.worldObj.blockExists(this.xCoord, this.yCoord, this.zCoord)
         && this.worldObj.getBlock(this.xCoord, this.yCoord, this.zCoord) == PetroleumBlocks.COKER_UNIT_MULTIBLOCK
         && this.worldObj.getTileEntity(this.xCoord, this.yCoord, this.zCoord) == this;
   }

   private boolean available() {
      return PetroleumConfig.enableCokerUnit
         && this.formed
         && this.boundToWorld()
         && !this.state.quarantined
         && this.invalidEnvelope == null
         && !this.dispatching
         && !this.disassembling
         && !this.worldObj.isRemote;
   }

   private void sync() {
      this.markDirty();
      if (this.worldObj != null && !this.worldObj.isRemote) {
         this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
      }
   }

   private void quarantine(String detail) {
      this.state.quarantine(detail);
      this.active = false;
      this.clientEnabled = false;
      this.sync();
      if (ImmersivePetroleum.logger != null) {
         ImmersivePetroleum.logger
            .error("Coker Unit quarantined at {},{},{}: {}", new Object[]{this.xCoord, this.yCoord, this.zCoord, detail});
      }
   }

   private CokerStructure.WorldPos at(CokerStructure.LocalPos p) {
      return CokerStructure.toWorld(this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, p);
   }

   private boolean owns(TileEntityCokerUnit t, CokerStructure.Entry e, int mx, int my, int mz) {
      return t.formed
         && t.validPlacement()
         && t.pos == e.getCanonicalIndex()
         && t.facing == this.facing
         && t.mirrored == this.mirrored
         && t.xCoord - t.offset[0] == mx
         && t.yCoord - t.offset[1] == my
         && t.zCoord - t.offset[2] == mz;
   }

   private boolean allPartsLoaded() {
      for (CokerStructure.Entry e : CokerStructure.getEntries()) {
         CokerStructure.WorldPos p = this.at(e.getPos());
         if (!this.worldObj.blockExists(p.x, p.y, p.z)) {
            return false;
         }

         TileEntity t = this.worldObj.getTileEntity(p.x, p.y, p.z);
         if (t instanceof TileEntityCokerUnit && this.owns((TileEntityCokerUnit)t, e, this.xCoord, this.yCoord, this.zCoord)) {
            if (!((TileEntityCokerUnit)t).state.quarantined && ((TileEntityCokerUnit)t).invalidEnvelope == null) {
               continue;
            }

            this.quarantine("invalid multiblock part " + p);
            return false;
         }

         return false;
      }

      return true;
   }

   public void updateEntity() {
      if (this.formed && this.isMasterPart() && this.worldObj != null) {
         if (this.worldObj.isRemote) {
            this.clientParticles();
         } else if (!PetroleumConfig.enableCokerUnit) {
            if (this.clientEnabled || this.active) {
               this.clientEnabled = false;
               this.active = false;
               this.sync();
            }
         } else if (this.available()) {
            try {
               if (!this.allPartsLoaded()) {
                  if (this.active || this.clientEnabled) {
                     this.active = false;
                     this.clientEnabled = false;
                     this.sync();
                  }

                  return;
               }
            } catch (RuntimeException var15) {
               this.quarantine("structure inspection failed: " + var15.toString());
               return;
            }

            if (!this.clientEnabled) {
               this.clientEnabled = true;
               this.sync();
            }

            CokerStructure.WorldPos rs = this.at(CokerStructure.REDSTONE_IN);
            boolean beforeActive = this.active;
            boolean beforeRs = this.redstoned;
            long before = this.state.getRevision();
            this.redstoned = this.worldObj.isBlockIndirectlyGettingPowered(rs.x, rs.y, rs.z);
            this.dispatching = true;

            try {
               if (!this.redstoned) {
                  ItemStack input = this.inventory[0];
                  if (validInput(input)) {
                     CokerRecipeSpec recipe = RECIPES.find(CokerItems.identity(input), input.getItemDamage(), this.state.inputFluidName());
                     int consumed = this.state.feed(recipe, input.stackSize);
                     if (consumed > 0) {
                        input.stackSize -= consumed;
                        if (input.stackSize == 0) {
                           this.inventory[0] = null;
                        }
                     }
                  }

                  this.state.tick(true, new CokerState.ItemOutput() {
                     @Override
                     public boolean publish(int chamber, int count) {
                        return TileEntityCokerUnit.this.publishChamberItem(chamber, count);
                     }
                  });
               }

               if (!this.state.quarantined) {
                  this.processContainers();
                  this.pushFluid();
               }
            } catch (RuntimeException var13) {
               this.quarantine("runtime transaction: " + var13.toString());
            } finally {
               this.dispatching = false;
            }

            if (this.state.quarantined && this.clientEnabled) {
               this.clientEnabled = false;
               this.sync();
            }

            this.active = !this.state.quarantined
               && !this.redstoned
               && (
                  this.state.chambers[0].phase == CokerState.Phase.PROCESSING && this.state.chambers[0].input > 0
                     || this.state.chambers[1].phase == CokerState.Phase.PROCESSING && this.state.chambers[1].input > 0
               );
            int next = this.inventory[0] == null ? 0 : (int)Math.floor(this.inventory[0].stackSize / 64.0 * 15.0);
            if (next != this.compared) {
               this.compared = next;
               this.worldObj.notifyBlocksOfNeighborChange(rs.x, rs.y, rs.z, this.getBlockType());
            }

            if (before != this.state.getRevision()) {
               this.markDirty();
            }

            if (beforeActive != this.active
               || beforeRs != this.redstoned
               || this.syncedChambers[0] != this.state.chambers[0].phase.ordinal()
               || this.syncedChambers[1] != this.state.chambers[1].phase.ordinal()) {
               this.syncedChambers[0] = this.state.chambers[0].phase.ordinal();
               this.syncedChambers[1] = this.state.chambers[1].phase.ordinal();
               this.sync();
            }
         }
      }
   }

   private void clientParticles() {
      if (!this.redstoned && this.clientEnabled) {
         for (int i = 0; i < 2; i++) {
            if (this.syncedChambers[i] == CokerState.Phase.DUMPING.ordinal()) {
               CokerStructure.WorldPos p = this.at(i == 0 ? CokerStructure.ITEM_OUT_A : CokerStructure.ITEM_OUT_B);

               for (int j = 0; j < 10; j++) {
                  this.worldObj
                     .spawnParticle(
                        "smoke",
                        p.x + 0.5 + (this.worldObj.rand.nextDouble() - 0.5) * 0.4,
                        p.y + 2.125,
                        p.z + 0.5 + (this.worldObj.rand.nextDouble() - 0.5) * 0.5,
                        (this.worldObj.rand.nextDouble() - 0.5) * 0.1,
                        -(this.worldObj.rand.nextDouble() * 0.06 + 0.11),
                        (this.worldObj.rand.nextDouble() - 0.5) * 0.1
                     );
               }
            }
         }
      }
   }

   private boolean publishChamberItem(int chamber, int count) {
      CokerRecipeSpec recipe = this.state.chambers[chamber].recipe;
      if (recipe == null) {
         throw new IllegalStateException("Coker output contract missing");
      } else {
         ItemStack output = CokerItems.stack(recipe.outputItem, recipe.outputMeta, count);
         if (!this.state.quarantined && this.boundToWorld() && this.state.chambers[chamber].recipe == recipe) {
            CokerStructure.WorldPos p = this.at(chamber == 0 ? CokerStructure.ITEM_OUT_A : CokerStructure.ITEM_OUT_B);
            if (!this.worldObj.blockExists(p.x, p.y - 1, p.z)) {
               return false;
            } else {
               EntityItem entity = new EntityItem(this.worldObj, p.x + 0.5, p.y - 0.5, p.z + 0.5, output.copy());
               entity.motionX = entity.motionY = entity.motionZ = 0.0;
               boolean accepted = this.worldObj.spawnEntityInWorld(entity);
               if (this.boundToWorld()
                  && !this.state.quarantined
                  && entity.worldObj == this.worldObj
                  && !entity.isDead
                  && ItemStack.areItemStacksEqual(entity.getEntityItem(), output)
                  && accepted == this.worldObj.loadedEntityList.contains(entity)
                  && accepted == entity.addedToChunk) {
                  return accepted;
               } else {
                  throw new IllegalStateException("Coker publication acknowledgement changed");
               }
            }
         } else {
            throw new IllegalStateException("Coker output ownership changed");
         }
      }
   }

   private void pushFluid() {
      if (this.state.residue > 0) {
         CokerStructure.WorldPos p = this.at(CokerStructure.FLUID_OUT);
         ForgeDirection out = this.getFacing().getOpposite();
         int x = p.x + out.offsetX;
         int z = p.z + out.offsetZ;
         if (this.worldObj.blockExists(x, p.y, z)) {
            TileEntity t = this.worldObj.getTileEntity(x, p.y, z);
            if (t instanceof IFluidHandler && !(t instanceof TileEntityCokerUnit)) {
               Fluid fluid = FluidRegistry.getFluid(this.state.outputFluidName());
               if (fluid == null) {
                  throw new IllegalStateException("output fluid missing");
               } else {
                  IFluidHandler target = (IFluidHandler)t;
                  int offer = Math.min(250, this.state.residue);
                  int accepted = target.fill(out.getOpposite(), new FluidStack(fluid, offer), false);
                  if (!this.state.quarantined && this.boundToWorld()) {
                     if (accepted < 0 || accepted > offer) {
                        throw new IllegalStateException("fluid simulation amount " + accepted);
                     } else if (accepted != 0) {
                        this.state.residue -= accepted;
                        this.state.pendingFluid = accepted;
                        this.state.changed();
                        FluidStack committed = new FluidStack(fluid, accepted);
                        if (target instanceof TileEntityFluidPipe && accepted > 50) {
                           committed.tag = new NBTTagCompound();
                           committed.tag.setBoolean("pressurized", true);
                        }

                        int executed = target.fill(out.getOpposite(), committed, true);
                        if (!this.state.quarantined && this.boundToWorld()) {
                           if (executed >= 0 && executed <= accepted) {
                              this.state.residue += accepted - executed;
                              this.state.pendingFluid = 0;
                              this.state.changed();
                           } else {
                              throw new IllegalStateException("fluid commit amount " + executed);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean validInput(ItemStack stack) {
      String id = CokerItems.identity(stack);
      return id != null && RECIPES.acceptsItem(id, stack.getItemDamage());
   }

   private boolean validStoredInput(ItemStack stack) {
      return CokerItems.identity(stack) != null;
   }

   private static ItemStack single(ItemStack stack) {
      ItemStack copy = stack.copy();
      copy.stackSize = 1;
      return copy;
   }

   private static FluidStack contained(ItemStack s) {
      if (s == null) {
         return null;
      } else {
         FluidStack fluid = s.getItem() instanceof IFluidContainerItem
            ? ((IFluidContainerItem)s.getItem()).getFluid(single(s))
            : FluidContainerRegistry.getFluidForFilledItem(single(s));
         return fluid == null ? null : fluid.copy();
      }
   }

   private static boolean cleanFluid(FluidStack s, String name) {
      return s != null
         && s.amount > 0
         && s.tag == null
         && s.getFluid() != null
         && name.equals(s.getFluid().getName())
         && FluidRegistry.getFluid(name) == s.getFluid();
   }

   private static ItemStack checkedContainerResult(ItemStack stack, ItemStack old) {
      if (stack == null) {
         return null;
      } else if (stack.stackSize != 1) {
         throw new IllegalStateException("container returned more than one item");
      } else {
         ItemStack result = stack.copy();
         ItemStack limitArgument = result.copy();
         int limit = limitArgument.getMaxStackSize();
         if (!ItemStack.areItemStacksEqual(result, limitArgument)) {
            throw new IllegalStateException("container limit mutated result");
         } else if (limit < 1) {
            return null;
         } else if (old == null) {
            return result;
         } else {
            limitArgument = old.copy();
            int oldLimit = limitArgument.getMaxStackSize();
            if (!ItemStack.areItemStacksEqual(old, limitArgument)) {
               throw new IllegalStateException("container limit mutated destination");
            } else {
               return old.isItemEqual(result) && ItemStack.areItemStackTagsEqual(old, result) && old.stackSize + 1 <= Math.min(64, oldLimit) ? result : null;
            }
         }
      }
   }

   private ItemStack[] inventoryCopies() {
      ItemStack[] copies = new ItemStack[this.inventory.length];

      for (int i = 0; i < copies.length; i++) {
         copies[i] = this.inventory[i] == null ? null : this.inventory[i].copy();
      }

      return copies;
   }

   private void checkContainerCommit(ItemStack[] references, ItemStack[] copies, int water, int residue, String inputFluid, String outputFluid) {
      if (this.boundToWorld()
         && PetroleumConfig.enableCokerUnit
         && this.formed
         && !this.state.quarantined
         && this.invalidEnvelope == null
         && !this.disassembling
         && this.state.water == water
         && this.state.residue == residue
         && inputFluid.equals(this.state.inputFluidName())
         && outputFluid.equals(this.state.outputFluidName())) {
         for (int i = 0; i < this.inventory.length; i++) {
            if (this.inventory[i] != references[i] || !ItemStack.areItemStacksEqual(this.inventory[i], copies[i])) {
               throw new IllegalStateException("container inventory changed during callback at slot " + i);
            }
         }
      } else {
         throw new IllegalStateException("container lifecycle changed during callback");
      }
   }

   private void moveContainer(int inputSlot, int outputSlot, ItemStack result) {
      if (--this.inventory[inputSlot].stackSize == 0) {
         this.inventory[inputSlot] = null;
      }

      if (this.inventory[outputSlot] == null) {
         this.inventory[outputSlot] = result;
      } else {
         this.inventory[outputSlot].stackSize = this.inventory[outputSlot].stackSize + result.stackSize;
      }

      this.state.changed();
   }

   private void processContainers() {
      ItemStack[] references = (ItemStack[])this.inventory.clone();
      ItemStack[] copies = this.inventoryCopies();
      int water = this.state.water;
      int residue = this.state.residue;
      String inputFluid = this.state.inputFluidName();
      String outputFluid = this.state.outputFluidName();
      ItemStack filled = copies[1];
      FluidStack content = contained(filled);
      this.checkContainerCommit(references, copies, water, residue, inputFluid, outputFluid);
      if (content != null
         && content.getFluid() != null
         && cleanFluid(content, content.getFluid().getName())
         && this.state.canFillInput(content.getFluid().getName(), RECIPES)
         && this.state.water < 16000) {
         String candidateFluid = content.getFluid().getName();
         int amount = Math.min(content.amount, 16000 - this.state.water);
         ItemStack result = null;
         if (filled.getItem() instanceof IFluidContainerItem) {
            result = single(filled);
            FluidStack drained = ((IFluidContainerItem)result.getItem()).drain(result, amount, true);
            FluidStack remaining = contained(result);
            if (!cleanFluid(drained, candidateFluid)
               || drained.amount != amount
               || (remaining == null ? 0 : remaining.amount) != content.amount - amount
               || remaining != null && !cleanFluid(remaining, candidateFluid)) {
               throw new IllegalStateException("container drain mismatch");
            }
         } else if (amount == content.amount) {
            result = FluidContainerRegistry.drainFluidContainer(single(filled));
         }

         result = checkedContainerResult(result, copies[2]);
         this.checkContainerCommit(references, copies, water, residue, inputFluid, outputFluid);
         if (result != null) {
            if (this.state.fillInput(candidateFluid, amount, false, RECIPES) != amount) {
               throw new IllegalStateException("washing fluid admission changed");
            }

            this.moveContainer(1, 2, result);
         }
      }

      references = (ItemStack[])this.inventory.clone();
      copies = this.inventoryCopies();
      water = this.state.water;
      residue = this.state.residue;
      inputFluid = this.state.inputFluidName();
      outputFluid = this.state.outputFluidName();
      ItemStack empty = copies[3];
      if (empty != null && this.state.residue > 0) {
         Fluid fluid = FluidRegistry.getFluid(outputFluid);
         if (fluid == null) {
            throw new IllegalStateException("output fluid missing");
         }

         ItemStack resultx = null;
         int amountx = 0;
         if (empty.getItem() instanceof IFluidContainerItem) {
            resultx = single(empty);
            FluidStack before = contained(resultx);
            int previous = before == null ? 0 : before.amount;
            if (before == null || cleanFluid(before, outputFluid)) {
               amountx = ((IFluidContainerItem)resultx.getItem()).fill(resultx, new FluidStack(fluid, this.state.residue), true);
               FluidStack after = contained(resultx);
               if (amountx < 0 || amountx > this.state.residue || amountx > 0 && (!cleanFluid(after, outputFluid) || after.amount != previous + amountx)) {
                  throw new IllegalStateException("container fill mismatch");
               }
            }
         } else {
            resultx = FluidContainerRegistry.fillFluidContainer(new FluidStack(fluid, this.state.residue), single(empty));
            FluidStack after = contained(resultx);
            if (cleanFluid(after, outputFluid)) {
               amountx = after.amount;
            }
         }

         resultx = checkedContainerResult(resultx, copies[4]);
         this.checkContainerCommit(references, copies, water, residue, inputFluid, outputFluid);
         if (amountx > 0 && amountx <= residue && resultx != null) {
            this.state.residue -= amountx;
            this.moveContainer(3, 4, resultx);
         }
      }
   }

   private boolean portAvailable() {
      TileEntityCokerUnit m = this.master();
      return this.boundToWorld() && !this.state.quarantined && this.invalidEnvelope == null && m != null && m.available();
   }

   private boolean face(ForgeDirection from) {
      return from == null || from == ForgeDirection.UNKNOWN || from == this.getFacing().getOpposite();
   }

   public boolean canConnectEnergy(ForgeDirection from) {
      return this.portAvailable() && (this.pos == ENERGY_A || this.pos == ENERGY_B) && this.face(from);
   }

   public int receiveEnergy(ForgeDirection from, int amount, boolean simulate) {
      if (this.portAvailable() && this.canConnectEnergy(from) && amount > 0) {
         TileEntityCokerUnit m = this.master();
         int accepted = Math.min(amount, 24000 - m.state.energy);
         if (!simulate && accepted > 0) {
            m.state.energy += accepted;
            m.markDirty();
         }

         return accepted;
      } else {
         return 0;
      }
   }

   public int getEnergyStored(ForgeDirection from) {
      return this.getEnergyStored();
   }

   public int getMaxEnergyStored(ForgeDirection from) {
      return this.master() == null ? 0 : 24000;
   }

   public int fill(ForgeDirection from, FluidStack resource, boolean commit) {
      if (this.pos == INPUT
         && this.face(from)
         && this.portAvailable()
         && resource != null
         && resource.getFluid() != null
         && cleanFluid(resource, resource.getFluid().getName())) {
         TileEntityCokerUnit m = this.master();
         int accepted = m.state.fillInput(resource.getFluid().getName(), resource.amount, !commit, RECIPES);
         if (commit && accepted > 0) {
            m.markDirty();
         }

         return accepted;
      } else {
         return 0;
      }
   }

   public boolean canFill(ForgeDirection from, Fluid fluid) {
      return this.pos == INPUT && this.face(from) && this.portAvailable() && fluid != null && this.master().state.canFillInput(fluid.getName(), RECIPES);
   }

   public boolean canDrain(ForgeDirection from, Fluid fluid) {
      return this.pos == OUTPUT && this.face(from) && this.portAvailable() && (fluid == null || this.master().state.outputFluidName().equals(fluid.getName()));
   }

   public FluidStack drain(ForgeDirection from, int amount, boolean commit) {
      if (amount > 0 && this.canDrain(from, null) && this.portAvailable()) {
         TileEntityCokerUnit m = this.master();
         int moved = Math.min(amount, m.state.residue);
         Fluid fluid = FluidRegistry.getFluid(m.state.outputFluidName());
         if (moved > 0 && fluid != null) {
            if (commit) {
               m.state.residue -= moved;
               m.markDirty();
            }

            return new FluidStack(fluid, moved);
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   public FluidStack drain(ForgeDirection from, FluidStack resource, boolean commit) {
      return this.portAvailable() && cleanFluid(resource, this.master().state.outputFluidName()) ? this.drain(from, resource.amount, commit) : null;
   }

   public FluidTankInfo[] getTankInfo(ForgeDirection from) {
      TileEntityCokerUnit m = this.master();
      if (m != null && !this.isTransactionQuarantined() && this.face(from) && (this.pos == INPUT || this.pos == OUTPUT)) {
         int amount = this.pos == INPUT ? m.state.water : m.state.residue;
         Fluid fluid = FluidRegistry.getFluid(this.pos == INPUT ? m.state.inputFluidName() : m.state.outputFluidName());
         return new FluidTankInfo[]{new FluidTankInfo(amount != 0 && fluid != null ? new FluidStack(fluid, amount) : null, 16000)};
      } else {
         return new FluidTankInfo[0];
      }
   }

   public int getSizeInventory() {
      return 5;
   }

   public ItemStack getStackInSlot(int slot) {
      TileEntityCokerUnit m = this.master();
      return slot >= 0 && slot < 5 && m != null && !this.isTransactionQuarantined() && !m.dispatching ? m.inventory[slot] : null;
   }

   public ItemStack decrStackSize(int slot, int amount) {
      if (slot >= 0 && slot < 5 && amount > 0 && this.portAvailable()) {
         TileEntityCokerUnit m = this.master();
         ItemStack s = m.inventory[slot];
         if (s == null) {
            return null;
         } else {
            ItemStack taken = s.splitStack(Math.min(amount, s.stackSize));
            if (s.stackSize <= 0) {
               m.inventory[slot] = null;
            }

            m.markDirty();
            return taken;
         }
      } else {
         return null;
      }
   }

   public ItemStack getStackInSlotOnClosing(int slot) {
      return null;
   }

   public void setInventorySlotContents(int slot, ItemStack stack) {
      TileEntityCokerUnit m = this.master();
      if (slot >= 0 && slot < 5 && m != null && PetroleumConfig.enableCokerUnit && !this.isTransactionQuarantined() && !m.dispatching && !m.disassembling) {
         if (stack == null || stack.stackSize > 0 && stack.stackSize <= Math.min(64, stack.getMaxStackSize())) {
            if (stack == null || slot != 0 || validInput(stack)) {
               m.inventory[slot] = stack;
               m.markDirty();
            }
         }
      }
   }

   public String getInventoryName() {
      return "container.immersivepetroleum.cokerUnit";
   }

   public boolean hasCustomInventoryName() {
      return false;
   }

   public int getInventoryStackLimit() {
      return 64;
   }

   public boolean isUseableByPlayer(EntityPlayer player) {
      TileEntityCokerUnit m = this.master();
      return player != null
         && m != null
         && !this.isTransactionQuarantined()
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
      if (stack == null) {
         return false;
      } else if (slot == 0) {
         return validInput(stack);
      } else {
         try {
            if (slot == 1) {
               FluidStack fluid = contained(stack);
               TileEntityCokerUnit m = this.master();
               return m != null
                  && fluid != null
                  && fluid.getFluid() != null
                  && cleanFluid(fluid, fluid.getFluid().getName())
                  && m.state.canFillInput(fluid.getFluid().getName(), RECIPES);
            } else if (slot != 3) {
               return false;
            } else {
               FluidStack content = contained(stack);
               return content == null && (FluidContainerRegistry.isEmptyContainer(stack) || stack.getItem() instanceof IFluidContainerItem);
            }
         } catch (RuntimeException var5) {
            return false;
         }
      }
   }

   public int[] getAccessibleSlotsFromSide(int side) {
      return this.pos == ITEM_INPUT && side == this.getFacing().getOpposite().ordinal() && this.portAvailable() ? INPUT_SLOTS : NO_SLOTS;
   }

   public boolean canInsertItem(int slot, ItemStack stack, int side) {
      return slot == 0 && this.pos == ITEM_INPUT && side == this.getFacing().getOpposite().ordinal() && this.portAvailable() && validInput(stack);
   }

   public boolean canExtractItem(int slot, ItemStack stack, int side) {
      return false;
   }

   public int getComparatorValue() {
      TileEntityCokerUnit m = this.master();
      return m == null ? 0 : m.compared;
   }

   public void writeCustomNBT(NBTTagCompound tag, boolean desc) {
      super.writeCustomNBT(tag, desc);
      tag.setInteger("facing", this.facing);
      tag.setBoolean("active", this.active);
      tag.setBoolean("redstoned", this.redstoned);
      tag.setBoolean("clientEnabled", this.clientEnabled);
      tag.setInteger("phaseA", this.state.chambers[0].phase.ordinal());
      tag.setInteger("phaseB", this.state.chambers[1].phase.ordinal());
      if (!desc) {
         if (this.invalidEnvelope != null) {
            for (Object raw : this.invalidEnvelope.func_150296_c()) {
               String key = (String)raw;
               if (!key.equals("x") && !key.equals("y") && !key.equals("z") && !key.equals("id")) {
                  tag.setTag(key, this.invalidEnvelope.getTag(key).copy());
               }
            }
         } else {
            tag.setInteger("cokerSchema", 1);
            if (this.originalTileNbt != null) {
               tag.setTag("originalTile", this.originalTileNbt.copy());
            }

            if (this.isMasterPart()) {
               tag.setTag("cokerState", this.state.write());
               NBTTagList list = new NBTTagList();

               for (int i = 0; i < 5; i++) {
                  if (this.inventory[i] != null) {
                     NBTTagCompound n = new NBTTagCompound();
                     n.setInteger("slot", i);
                     this.inventory[i].writeToNBT(n);
                     list.appendTag(n);
                  }
               }

               tag.setTag("inventory", list);
            } else if (this.state.quarantined) {
               tag.setBoolean("partQuarantined", true);
               tag.setString("partReason", this.state.reason);
            }
         }

         tag.setBoolean("recoveryPublished", this.recoveryPublished);
         tag.setBoolean("recoveryUncertain", this.recoveryUncertain);
         tag.setBoolean("dismantlingRequested", this.dismantlingRequested);
         if (this.pendingDismantleItem != null) {
            tag.setTag("pendingDismantleItem", this.pendingDismantleItem.writeToNBT(new NBTTagCompound()));
         }
      }
   }

   public void readCustomNBT(NBTTagCompound tag, boolean desc) {
      super.readCustomNBT(tag, desc);
      this.facing = tag.getInteger("facing");
      this.active = tag.getBoolean("active");
      this.redstoned = tag.getBoolean("redstoned");
      this.clientEnabled = tag.getBoolean("clientEnabled");
      this.syncedChambers[0] = Math.max(0, Math.min(4, tag.getInteger("phaseA")));
      this.syncedChambers[1] = Math.max(0, Math.min(4, tag.getInteger("phaseB")));
      if (!desc) {
         this.invalidEnvelope = null;
         this.originalTileNbt = null;
         this.state = new CokerState();

         for (int i = 0; i < 5; i++) {
            this.inventory[i] = null;
         }

         this.recoveryPublished = tag.getBoolean("recoveryPublished");
         this.recoveryUncertain = tag.getBoolean("recoveryUncertain");
         this.dismantlingRequested = tag.getBoolean("dismantlingRequested");
         this.pendingDismantleItem = null;

         try {
            requireType(tag, "cokerSchema", 3);
            if (tag.getInteger("cokerSchema") != 1) {
               throw new IllegalArgumentException("unknown schema");
            }

            requireType(tag, "facing", 3);
            requireBoolean(tag, "formed");
            requireBoolean(tag, "mirrored");
            requireType(tag, "pos", 3);
            requireType(tag, "offset", 11);
            requireBoolean(tag, "active");
            requireBoolean(tag, "redstoned");
            requireType(tag, "phaseA", 3);
            requireType(tag, "phaseB", 3);
            requireBoolean(tag, "clientEnabled");
            requireBoolean(tag, "recoveryPublished");
            requireBoolean(tag, "recoveryUncertain");
            requireBoolean(tag, "dismantlingRequested");
            if (this.formed && !this.validPlacement()) {
               throw new IllegalArgumentException("formed placement");
            }

            if (tag.hasKey("originalTile")) {
               requireType(tag, "originalTile", 10);
               this.originalTileNbt = (NBTTagCompound)tag.getCompoundTag("originalTile").copy();
            }

            if (this.formed
               && (
                  this.getEntry().getComponent() == CokerStructure.Component.FLUID_PIPE
                     || this.getEntry().getComponent() == CokerStructure.Component.STEEL_SLAB_BOTTOM
               )
               && this.originalTileNbt == null) {
               throw new IllegalArgumentException("original tile payload missing");
            }

            if (this.isMasterPart()) {
               requireType(tag, "cokerState", 10);
               this.state = CokerState.read(tag.getCompoundTag("cokerState"));
               requireType(tag, "inventory", 9);
               NBTTagList list = tag.getTagList("inventory", 10);
               if (list.tagCount() > 5 || list.tagCount() != ((NBTTagList)tag.getTag("inventory")).tagCount()) {
                  throw new IllegalArgumentException("inventory list");
               }

               for (int i = 0; i < list.tagCount(); i++) {
                  NBTTagCompound n = list.getCompoundTagAt(i);
                  requireType(n, "slot", 3);
                  int slot = n.getInteger("slot");
                  if (slot < 0 || slot >= 5 || this.inventory[slot] != null) {
                     throw new IllegalArgumentException("inventory slot");
                  }

                  requireStackTypes(n);
                  ItemStack stack = ItemStack.loadItemStackFromNBT(n);
                  if (stack == null
                     || stack.stackSize <= 0
                     || stack.stackSize > Math.min(64, stack.getMaxStackSize())
                     || slot == 0 && !this.validStoredInput(stack)) {
                     throw new IllegalArgumentException("inventory stack");
                  }

                  this.inventory[slot] = stack;
               }
            } else if (tag.hasKey("cokerState") || tag.hasKey("inventory")) {
               throw new IllegalArgumentException("machine resources on dummy");
            }

            if (tag.hasKey("partQuarantined")) {
               requireBoolean(tag, "partQuarantined");
               requireType(tag, "partReason", 8);
               if (tag.getBoolean("partQuarantined")) {
                  this.state.quarantine(tag.getString("partReason"));
               }
            }

            if (tag.hasKey("pendingDismantleItem")) {
               requireType(tag, "pendingDismantleItem", 10);
               requireStackTypes(tag.getCompoundTag("pendingDismantleItem"));
               this.pendingDismantleItem = ItemStack.loadItemStackFromNBT(tag.getCompoundTag("pendingDismantleItem"));
               if (this.pendingDismantleItem == null
                  || this.pendingDismantleItem.stackSize <= 0
                  || this.pendingDismantleItem.stackSize > 64
                  || !this.state.quarantined
                  || !this.dismantlingRequested) {
                  throw new IllegalArgumentException("dismantling reservation");
               }
            }
         } catch (RuntimeException var8) {
            this.invalidEnvelope = (NBTTagCompound)tag.copy();
            this.state.quarantine("invalid persisted Coker Unit: " + var8.toString());
            this.active = false;
            if (!validBoolean(tag, "recoveryPublished") || !validBoolean(tag, "recoveryUncertain")) {
               this.recoveryUncertain = true;
            }
         }
      }
   }

   private static void requireType(NBTTagCompound t, String k, int type) {
      if (!t.hasKey(k, type)) {
         throw new IllegalArgumentException(k + " type");
      }
   }

   private static void requireStackTypes(NBTTagCompound t) {
      requireType(t, "id", 2);
      requireType(t, "Count", 1);
      requireType(t, "Damage", 2);
      if (t.getShort("Damage") < 0) {
         throw new IllegalArgumentException("negative item damage");
      } else {
         if (t.hasKey("tag")) {
            requireType(t, "tag", 10);
         }
      }
   }

   private static boolean validBoolean(NBTTagCompound t, String k) {
      return t.hasKey(k, 1) && t.getByte(k) >= 0 && t.getByte(k) <= 1;
   }

   private static void requireBoolean(NBTTagCompound t, String k) {
      if (!validBoolean(t, k)) {
         throw new IllegalArgumentException(k + " boolean");
      }
   }

   public boolean prepareForBreak() {
      if (this.worldObj == null || this.worldObj.isRemote) {
         return true;
      } else if (!this.boundToWorld()) {
         return false;
      } else if (!this.formed) {
         return this.publishRecovery();
      } else if (!this.dispatching && !this.disassembling) {
         List<TileEntityCokerUnit> parts = this.ownedParts();
         if (parts == null) {
            return false;
         } else {
            TileEntityCokerUnit m = this.master();
            if (m != null && !m.publishDismantleContents()) {
               return false;
            } else {
               for (TileEntityCokerUnit t : parts) {
                  if (!t.publishRecovery()) {
                     return false;
                  }
               }

               return true;
            }
         }
      } else {
         return false;
      }
   }

   public boolean breakByPlayer() {
      return this.boundToWorld() && this.prepareForBreak() ? !this.formed || this.disassembleInternal(true) : false;
   }

   private List<TileEntityCokerUnit> ownedParts() {
      if (this.formed && this.validPlacement()) {
         int mx = this.xCoord - this.offset[0];
         int my = this.yCoord - this.offset[1];
         int mz = this.zCoord - this.offset[2];
         List<TileEntityCokerUnit> parts = new ArrayList<>();

         for (CokerStructure.Entry e : CokerStructure.getEntries()) {
            CokerStructure.WorldPos p = CokerStructure.toWorld(mx, my, mz, this.getFacing(), this.mirrored, e.getPos());
            if (!this.worldObj.blockExists(p.x, p.y, p.z)) {
               return null;
            }

            TileEntity t = this.worldObj.getTileEntity(p.x, p.y, p.z);
            if (t instanceof TileEntityCokerUnit && this.owns((TileEntityCokerUnit)t, e, mx, my, mz)) {
               parts.add((TileEntityCokerUnit)t);
            }
         }

         return parts;
      } else {
         return null;
      }
   }

   private boolean hasStoredResources() {
      if (this.state.energy <= 0 && this.state.water <= 0 && this.state.residue <= 0 && this.state.pendingFluid <= 0 && this.state.pendingItems <= 0) {
         for (ItemStack s : this.inventory) {
            if (s != null) {
               return true;
            }
         }

         for (CokerState.Chamber c : this.state.chambers) {
            if (c.recipe != null || c.total() > 0 || c.fluid > 0) {
               return true;
            }
         }

         return false;
      } else {
         return true;
      }
   }

   private boolean publishDismantleContents() {
      if (this.recoveryPublished || this.invalidEnvelope != null || this.pendingDismantleItem != null) {
         return true;
      } else if (!this.hasStoredResources()) {
         return true;
      } else if (!this.worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops")) {
         return false;
      } else if (this.state.quarantined && !this.dismantlingRequested) {
         return true;
      } else if (this.dispatching) {
         return false;
      } else {
         this.dismantlingRequested = true;
         this.state.quarantine("dismantling requested");
         this.dispatching = true;

         try {
            for (int slot = 0; slot < 5; slot++) {
               if (this.inventory[slot] != null) {
                  ItemStack reserve = this.inventory[slot].copy();
                  this.inventory[slot] = null;
                  if (!this.publishReservedDismantleItem(reserve)) {
                     this.inventory[slot] = reserve;
                     return false;
                  }

                  if (this.pendingDismantleItem != null) {
                     return true;
                  }
               }
            }

            for (CokerState.Chamber c : this.state.chambers) {
               while (c.input > 0) {
                  CokerRecipeSpec contract = c.recipe;
                  int remaining = c.input;
                  if (contract == null) {
                     throw new IllegalStateException("missing raw Coker contract");
                  }

                  ItemStack reservex = CokerItems.stack(contract.inputItem, contract.inputMeta, contract.inputCount);
                  if (!this.boundToWorld() || c.recipe != contract || c.input != remaining) {
                     throw new IllegalStateException("raw Coker owner changed");
                  }

                  c.input--;
                  if (!this.publishReservedDismantleItem(reservex)) {
                     c.input++;
                     return false;
                  }

                  if (this.pendingDismantleItem != null) {
                     return true;
                  }
               }

               while (c.output > 0) {
                  CokerRecipeSpec contractx = c.recipe;
                  int remainingx = c.output;
                  if (contractx == null) {
                     throw new IllegalStateException("missing processed Coker contract");
                  }

                  ItemStack reservexx = CokerItems.stack(contractx.outputItem, contractx.outputMeta, contractx.outputCount);
                  if (!this.boundToWorld() || c.recipe != contractx || c.output != remainingx) {
                     throw new IllegalStateException("processed Coker owner changed");
                  }

                  CokerState.Phase oldPhase = c.phase;
                  int oldTimer = c.timer;
                  c.output--;
                  if (c.phase == CokerState.Phase.FLOODING) {
                     c.phase = CokerState.Phase.DUMPING;
                     c.timer = 0;
                  }

                  if (!this.publishReservedDismantleItem(reservexx)) {
                     c.output++;
                     c.phase = oldPhase;
                     c.timer = oldTimer;
                     return false;
                  }

                  if (this.pendingDismantleItem != null) {
                     return true;
                  }
               }
            }

            return true;
         } finally {
            this.dispatching = false;
            this.markDirty();
         }
      }
   }

   private boolean publishReservedDismantleItem(ItemStack reserve) {
      if (!this.worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops")) {
         return true;
      } else {
         this.pendingDismantleItem = reserve.copy();
         this.markDirty();

         try {
            boolean accepted = this.worldObj
               .spawnEntityInWorld(
                  new EntityItem(this.worldObj, this.xCoord + 0.5, this.yCoord + 0.5, this.zCoord + 0.5, reserve.copy())
               );
            this.pendingDismantleItem = null;
            return accepted;
         } catch (RuntimeException var3) {
            this.state.quarantine("dismantling item publication uncertain: " + var3.toString());
            return true;
         }
      }
   }

   private boolean publishRecovery() {
      if (this.recoveryUncertain || this.dispatching) {
         return false;
      } else if (this.recoveryPublished) {
         return true;
      } else if (this.invalidEnvelope != null || this.state.quarantined || this.isMasterPart() && this.hasStoredResources()) {
         if (PetroleumItems.COKER_RECOVERY != null && this.worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops")) {
            NBTTagCompound snapshot = new NBTTagCompound();
            this.writeToNBT(snapshot);
            ItemStack capsule = new ItemStack(PetroleumItems.COKER_RECOVERY);
            NBTTagCompound data = new NBTTagCompound();
            data.setTag("immersivepetroleumCokerRecovery", snapshot);
            capsule.setTagCompound(data);
            this.dispatching = true;

            boolean ex;
            try {
               if (this.worldObj
                  .spawnEntityInWorld(new EntityItem(this.worldObj, this.xCoord + 0.5, this.yCoord + 0.5, this.zCoord + 0.5, capsule))) {
                  this.recoveryPublished = true;
                  this.state.quarantine("sealed for disassembly");
                  this.markDirty();
                  return true;
               }

               ex = false;
            } catch (RuntimeException var9) {
               this.recoveryUncertain = true;
               this.quarantine("recovery publication uncertain: " + var9.toString());
               return false;
            } finally {
               this.dispatching = false;
            }

            return ex;
         } else {
            return false;
         }
      } else {
         return true;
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
      if (this.worldObj != null && !this.worldObj.isRemote && !this.disassembling && !this.dispatching && this.formed) {
         if (!breaking && !this.boundToWorld()) {
            return false;
         } else {
            List<TileEntityCokerUnit> parts = this.ownedParts();
            if (parts == null) {
               return false;
            } else {
               if (breaking && !parts.contains(this)) {
                  TileEntity replacement = this.worldObj.getTileEntity(this.xCoord, this.yCoord, this.zCoord);
                  if (replacement instanceof TileEntityCokerUnit && ((TileEntityCokerUnit)replacement).formed) {
                     return false;
                  }

                  parts.add(this);
               }

               TileEntityCokerUnit m = this.isMasterPart() ? this : this.masterAtStructure();
               if (m != null && !m.publishDismantleContents()) {
                  return false;
               } else {
                  for (TileEntityCokerUnit t : parts) {
                     if (!t.publishRecovery()) {
                        return false;
                     }
                  }

                  if (breaking) {
                     for (TileEntityCokerUnit tx : parts) {
                        tx.dispatching = true;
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
                                    CokerMaterials.stackFor(this.getEntry().getComponent())
                                 )
                              );
                     } catch (RuntimeException var16) {
                        this.recoveryUncertain = true;
                        this.quarantine("structural material publication uncertain: " + var16.getClass().getSimpleName());
                     } finally {
                        for (TileEntityCokerUnit tx : parts) {
                           tx.dispatching = false;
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

                  for (TileEntityCokerUnit tx : parts) {
                     tx.disassembling = true;
                  }

                  boolean restored = true;

                  for (TileEntityCokerUnit tx : parts) {
                     CokerStructure.Entry entry = tx.getEntry();
                     if (entry != null) {
                        if (!breaking || tx != this) {
                           try {
                              if (this.worldObj.getBlock(tx.xCoord, tx.yCoord, tx.zCoord)
                                    == PetroleumBlocks.COKER_UNIT_MULTIBLOCK
                                 && this.worldObj.getTileEntity(tx.xCoord, tx.yCoord, tx.zCoord) == tx) {
                                 Block block = CokerMaterials.getBlock(entry.getComponent());
                                 int meta = CokerMaterials.getWorldMeta(entry.getComponent());
                                 if (this.worldObj.setBlock(tx.xCoord, tx.yCoord, tx.zCoord, block, meta, 3)
                                    && this.worldObj.getBlock(tx.xCoord, tx.yCoord, tx.zCoord) == block
                                    && this.worldObj.getBlockMetadata(tx.xCoord, tx.yCoord, tx.zCoord) == meta) {
                                    if (tx.originalTileNbt != null) {
                                       TileEntity original = this.worldObj.getTileEntity(tx.xCoord, tx.yCoord, tx.zCoord);
                                       if (original == null) {
                                          throw new IllegalStateException("original tile missing");
                                       }

                                       NBTTagCompound n = (NBTTagCompound)tx.originalTileNbt.copy();
                                       n.setInteger("x", tx.xCoord);
                                       n.setInteger("y", tx.yCoord);
                                       n.setInteger("z", tx.zCoord);
                                       original.readFromNBT(n);
                                       original.markDirty();
                                    }

                                    tx.formed = false;
                                    continue;
                                 }

                                 throw new IllegalStateException("restoration rejected/replaced");
                              }

                              throw new IllegalStateException("part replaced before restoration");
                           } catch (RuntimeException var15) {
                              restored = false;
                              tx.disassembling = false;
                              tx.quarantine("restoration failed: " + var15.toString());
                              tx.publishRecovery();
                           }
                        } else {
                           tx.formed = false;
                           tx.markDirty();
                        }
                     }
                  }

                  if (!restored) {
                     this.disassembling = false;
                     this.dispatching = false;
                  }

                  return restored;
               }
            }
         }
      } else {
         return false;
      }
   }
}
