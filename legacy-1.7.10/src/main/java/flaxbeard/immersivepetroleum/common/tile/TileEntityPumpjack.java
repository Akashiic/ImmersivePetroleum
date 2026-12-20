package flaxbeard.immersivepetroleum.common.tile;

import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMultiblockPart;
import cofh.api.energy.EnergyStorage;
import cofh.api.energy.IEnergyReceiver;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.CoFHEnergyAccount;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.ForgeFluidOutputPort;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackMaterials;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackStructure;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackTransactionEngine;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRecordPumpjackTap;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirResolver;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRuntime;
import flaxbeard.immersivepetroleum.common.well.WellColumn;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;

public final class TileEntityPumpjack extends TileEntityMultiblockPart implements IEnergyReceiver, IFluidHandler {
   private static final FluidTankInfo[] EMPTY_PORT = new FluidTankInfo[]{new FluidTankInfo(null, 0)};
   private static final int ENERGY_INDEX = PumpjackStructure.canonicalIndex(PumpjackStructure.ENERGY_IN);
   private static final int WEST_INDEX = PumpjackStructure.canonicalIndex(PumpjackStructure.WEST_PORT);
   private static final int EAST_INDEX = PumpjackStructure.canonicalIndex(PumpjackStructure.EAST_PORT);
   public final EnergyStorage energyStorage = new EnergyStorage(16000, 16000, 16000);
   public int facing = ForgeDirection.NORTH.ordinal();
   public boolean active;
   public float activeTicks;
   private boolean transactionQuarantined;
   private String quarantineReason = "";
   private NBTTagCompound originalTileNbt;
   private boolean disassembling;
   private transient TileEntityWell cachedTapWell;
   private transient long cachedTapTopologyRevision = Long.MIN_VALUE;
   private transient boolean tapCacheInitialized;
   private transient List<ReservoirRecordPumpjackTap> cachedTaps = Collections.emptyList();
   private transient int tapCacheBuildCount;

   public void configureFormed(
      PumpjackStructure.Entry entry, int masterX, int masterY, int masterZ, ForgeDirection facing, boolean mirrored, NBTTagCompound originalTileNbt
   ) {
      if (entry == null) {
         throw new IllegalArgumentException("entry");
      } else if (facing == null) {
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
      return value != ForgeDirection.NORTH && value != ForgeDirection.SOUTH && value != ForgeDirection.EAST && value != ForgeDirection.WEST
         ? ForgeDirection.NORTH
         : value;
   }

   public boolean isMasterPart() {
      return this.offset != null && this.offset.length >= 3 && this.offset[0] == 0 && this.offset[1] == 0 && this.offset[2] == 0;
   }

   public boolean isTransactionQuarantined() {
      TileEntityPumpjack master = this.master();
      return master != null && master.transactionQuarantined;
   }

   public String getQuarantineReason() {
      TileEntityPumpjack master = this.master();
      return master == null ? "missing master" : master.quarantineReason;
   }

   public NBTTagCompound getOriginalTileNbtCopy() {
      return this.originalTileNbt == null ? null : (NBTTagCompound)this.originalTileNbt.copy();
   }

   public int getTapCacheBuildCount() {
      TileEntityPumpjack master = this.master();
      return master == null ? 0 : master.tapCacheBuildCount;
   }

   public void prepareFormationRollback() {
      this.formed = false;
      this.disassembling = true;
   }

   public TileEntityPumpjack master() {
      if (this.worldObj == null || this.offset == null || this.offset.length < 3) {
         return null;
      } else if (this.isMasterPart()) {
         return this;
      } else {
         TileEntity tile = this.worldObj
            .getTileEntity(this.xCoord - this.offset[0], this.yCoord - this.offset[1], this.zCoord - this.offset[2]);
         return tile instanceof TileEntityPumpjack ? (TileEntityPumpjack)tile : null;
      }
   }

   public ItemStack getOriginalBlock() {
      if (this.pos < 0) {
         return null;
      } else {
         ItemStack stack = PumpjackMaterials.stackForCanonicalIndex(this.pos);
         return stack == null ? null : stack.copy();
      }
   }

   public float[] getBlockBounds() {
      return new float[]{0.0F, 0.0F, 0.0F, 1.0F, 1.0F, 1.0F};
   }

   public void readCustomNBT(NBTTagCompound tag, boolean descPacket) {
      super.readCustomNBT(tag, descPacket);
      this.facing = tag.getInteger("facing");
      this.active = tag.getBoolean("active");
      this.activeTicks = tag.getFloat("activeTicks");
      this.transactionQuarantined = tag.getBoolean("transactionQuarantined");
      this.quarantineReason = tag.getString("quarantineReason");
      if (!descPacket) {
         this.energyStorage.readFromNBT(tag);
         this.originalTileNbt = tag.hasKey("originalTile", 10) ? tag.getCompoundTag("originalTile") : null;
      }
   }

   public void writeCustomNBT(NBTTagCompound tag, boolean descPacket) {
      super.writeCustomNBT(tag, descPacket);
      tag.setInteger("facing", this.facing);
      tag.setBoolean("active", this.active);
      tag.setFloat("activeTicks", this.activeTicks);
      tag.setBoolean("transactionQuarantined", this.transactionQuarantined);
      tag.setString("quarantineReason", this.quarantineReason == null ? "" : this.quarantineReason);
      if (!descPacket) {
         this.energyStorage.writeToNBT(tag);
         if (this.originalTileNbt != null) {
            tag.setTag("originalTile", this.originalTileNbt.copy());
         }
      }
   }

   public void updateEntity() {
      if (this.formed && this.isMasterPart() && this.worldObj != null) {
         if (this.worldObj.isRemote) {
            if (this.active) {
               this.activeTicks++;
            }
         } else if (!this.transactionQuarantined && PetroleumConfig.enablePumpjack) {
            PumpjackStructure.WorldPos redstone = PumpjackStructure.toWorld(
               this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, PumpjackStructure.REDSTONE_IN
            );
            boolean enabled = !this.worldObj.isBlockIndirectlyGettingPowered(redstone.x, redstone.y, redstone.z);
            TileEntity below = this.worldObj.getTileEntity(this.xCoord, this.yCoord - 1, this.zCoord);
            if (!(below instanceof TileEntityWellPipe)) {
               this.setActive(false);
            } else {
               TileEntityWell well = ((TileEntityWellPipe)below).getWell();
               if (well != null && well.isStateValid() && well.isDrillingCompleted()) {
                  List<ReservoirRecordPumpjackTap> taps = this.resolveTapsCached(well);
                  if (taps != null) {
                     if (taps.isEmpty()) {
                        this.setActive(false);
                     } else {
                        ForgeDirection right = PumpjackStructure.lateralRight(this.getFacing(), this.mirrored);
                        PumpjackStructure.WorldPos westOutside = PumpjackStructure.toWorldOffset(
                           this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, -1, 0, 2
                        );
                        PumpjackStructure.WorldPos eastOutside = PumpjackStructure.toWorldOffset(
                           this.xCoord, this.yCoord, this.zCoord, this.getFacing(), this.mirrored, 3, 0, 2
                        );
                        ForgeFluidOutputPort westPort = this.outputPortAt(westOutside, right);
                        ForgeFluidOutputPort eastPort = this.outputPortAt(eastOutside, right.getOpposite());
                        PumpjackTransactionEngine.Result result = PumpjackTransactionEngine.runTick(
                           enabled, new PumpjackTransactionEngine.Settings(flaxbeard.immersivepetroleum.common.PetroleumConfig.pumpjackConsumption, flaxbeard.immersivepetroleum.common.PetroleumConfig.pumpjackSpeed), new CoFHEnergyAccount(this.energyStorage), taps, eastPort, westPort
                        );
                        if (this.shouldQuarantine(result)) {
                           this.quarantine(result.getStatus() + (result.getDetail() == null ? "" : ": " + result.getDetail()));
                        } else {
                           this.setActive(result.isActive());
                           if (result.isActive()) {
                              this.activeTicks++;
                           }
                        }
                     }
                  }
               } else {
                  this.setActive(false);
               }
            }
         } else {
            this.setActive(false);
         }
      }
   }

   private List<ReservoirRecordPumpjackTap> resolveTapsCached(TileEntityWell well) {
      long revision = well.getTopologyRevision();
      if (this.tapCacheInitialized && this.cachedTapWell == well && this.cachedTapTopologyRevision == revision) {
         return this.cachedTaps;
      } else {
         List<ReservoirRecordPumpjackTap> rebuilt = new ArrayList<>();

         for (WellColumn column : well.getTappedColumns()) {
            ReservoirResolver.Result resolved = ReservoirRuntime.getResolver().resolveOrCreate(this.worldObj, column.getX(), column.getZ());
            if (!resolved.isSuccess()) {
               if (this.isSevereResolverFailure(resolved.getStatus())) {
                  this.invalidateTapCache();
                  this.quarantine("reservoir resolver " + resolved.getStatus() + (resolved.getReason() == null ? "" : ": " + resolved.getReason()));
                  return null;
               }
            } else {
               rebuilt.add(new ReservoirRecordPumpjackTap(resolved.getRecord(), resolved.getType(), resolved.getFieldStrength()));
            }
         }

         this.cachedTapWell = well;
         this.cachedTapTopologyRevision = revision;
         this.cachedTaps = Collections.unmodifiableList(rebuilt);
         this.tapCacheInitialized = true;
         this.tapCacheBuildCount++;
         return this.cachedTaps;
      }
   }

   private void invalidateTapCache() {
      this.cachedTapWell = null;
      this.cachedTapTopologyRevision = Long.MIN_VALUE;
      this.cachedTaps = Collections.emptyList();
      this.tapCacheInitialized = false;
   }

   private ForgeFluidOutputPort outputPortAt(PumpjackStructure.WorldPos pos, ForgeDirection from) {
      TileEntity tile = this.worldObj.getTileEntity(pos.x, pos.y, pos.z);
      return tile instanceof IFluidHandler ? new ForgeFluidOutputPort((IFluidHandler)tile, from) : null;
   }

   private boolean isSevereResolverFailure(ReservoirResolver.ResultStatus status) {
      return status == ReservoirResolver.ResultStatus.STORAGE_ERROR
         || status == ReservoirResolver.ResultStatus.BIOME_LOOKUP_ERROR
         || status == ReservoirResolver.ResultStatus.LIMIT_EXCEEDED
         || status == ReservoirResolver.ResultStatus.UNSUPPORTED_ALGORITHM
         || status == ReservoirResolver.ResultStatus.ORPHANED_TYPE
         || status == ReservoirResolver.ResultStatus.GENESIS_ERROR
         || status == ReservoirResolver.ResultStatus.INVALID_CONTEXT;
   }

   private boolean shouldQuarantine(PumpjackTransactionEngine.Result result) {
      if (result.hasUncertainMutation()) {
         return true;
      } else {
         PumpjackTransactionEngine.Status status = result.getStatus();
         return status == PumpjackTransactionEngine.Status.SOURCE_PROTOCOL_ERROR
            || status == PumpjackTransactionEngine.Status.OUTPUT_PROTOCOL_ERROR
            || status == PumpjackTransactionEngine.Status.ENERGY_PROTOCOL_ERROR
            || status == PumpjackTransactionEngine.Status.ENERGY_RESTORE_FAILED
            || status == PumpjackTransactionEngine.Status.ENERGY_COMMIT_FAILED;
      }
   }

   private void quarantine(String reason) {
      this.transactionQuarantined = true;
      this.quarantineReason = reason == null ? "unknown" : reason;
      this.active = false;
      this.markDirty();
      this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
      ImmersivePetroleum.logger
         .error("Pumpjack quarantined at {},{},{}: {}", new Object[]{this.xCoord, this.yCoord, this.zCoord, this.quarantineReason});
   }

   private void setActive(boolean next) {
      if (this.active != next) {
         this.active = next;
         this.markDirty();
         this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
      }
   }

   public boolean canConnectEnergy(ForgeDirection from) {
      return this.formed && this.pos == ENERGY_INDEX && from == ForgeDirection.UP && this.master() != null;
   }

   public int receiveEnergy(ForgeDirection from, int maxReceive, boolean simulate) {
      if (this.canConnectEnergy(from) && maxReceive > 0) {
         TileEntityPumpjack master = this.master();
         int received = master.energyStorage.receiveEnergy(maxReceive, simulate);
         if (received > 0 && !simulate) {
            master.markDirty();
            master.worldObj.markBlockForUpdate(master.xCoord, master.yCoord, master.zCoord);
         }

         return received;
      } else {
         return 0;
      }
   }

   public int getEnergyStored(ForgeDirection from) {
      TileEntityPumpjack master = this.master();
      return master == null ? 0 : master.energyStorage.getEnergyStored();
   }

   public int getMaxEnergyStored(ForgeDirection from) {
      TileEntityPumpjack master = this.master();
      return master == null ? 0 : master.energyStorage.getMaxEnergyStored();
   }

   private boolean isOutputPort() {
      return this.formed && (this.pos == WEST_INDEX || this.pos == EAST_INDEX);
   }

   private ForgeDirection outputFace() {
      ForgeDirection right = PumpjackStructure.lateralRight(this.getFacing(), this.mirrored);
      if (this.pos == WEST_INDEX) {
         return right.getOpposite();
      } else {
         return this.pos == EAST_INDEX ? right : ForgeDirection.UNKNOWN;
      }
   }

   public int fill(ForgeDirection from, FluidStack resource, boolean doFill) {
      return 0;
   }

   public FluidStack drain(ForgeDirection from, FluidStack resource, boolean doDrain) {
      return null;
   }

   public FluidStack drain(ForgeDirection from, int maxDrain, boolean doDrain) {
      return null;
   }

   public boolean canFill(ForgeDirection from, Fluid fluid) {
      return false;
   }

   public boolean canDrain(ForgeDirection from, Fluid fluid) {
      return false;
   }

   public FluidTankInfo[] getTankInfo(ForgeDirection from) {
      return this.isOutputPort() && from == this.outputFace() ? EMPTY_PORT : new FluidTankInfo[0];
   }

   @SideOnly(Side.CLIENT)
   public double getMaxRenderDistanceSquared() {
      return this.formed && this.isMasterPart() ? 10000.0 : 0.0;
   }

   @SideOnly(Side.CLIENT)
   public AxisAlignedBB getRenderBoundingBox() {
      return this.formed && this.isMasterPart()
         ? AxisAlignedBB.getBoundingBox(
            this.xCoord - 7,
            this.yCoord - 1,
            this.zCoord - 7,
            this.xCoord + 8,
            this.yCoord + 6,
            this.zCoord + 8
         )
         : AxisAlignedBB.getBoundingBox(
            this.xCoord, this.yCoord, this.zCoord, this.xCoord + 1.0, this.yCoord + 1.0, this.zCoord + 1.0
         );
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
      List<TileEntityPumpjack.RestorePart> parts = new ArrayList<>(32);

      for (PumpjackStructure.Entry entry : PumpjackStructure.getEntries()) {
         PumpjackStructure.WorldPos world = PumpjackStructure.toWorld(masterX, masterY, masterZ, machineFacing, this.mirrored, entry.getPos());
         TileEntity tile = this.worldObj.getTileEntity(world.x, world.y, world.z);
         NBTTagCompound original = null;
         if (tile instanceof TileEntityPumpjack) {
            TileEntityPumpjack formedPart = (TileEntityPumpjack)tile;
            original = formedPart.getOriginalTileNbtCopy();
            formedPart.formed = false;
            formedPart.disassembling = true;
         }

         parts.add(new TileEntityPumpjack.RestorePart(entry, world, original));
      }

      for (TileEntityPumpjack.RestorePart part : parts) {
         if (part.world.x == this.xCoord && part.world.y == this.yCoord && part.world.z == this.zCoord) {
            this.spawnOriginalDrop(part.entry);
         } else {
            this.restorePart(part);
         }
      }
   }

   private void restorePart(TileEntityPumpjack.RestorePart part) {
      ItemStack stack = PumpjackMaterials.stackFor(part.entry.getComponent());
      this.worldObj
         .setBlock(
            part.world.x,
            part.world.y,
            part.world.z,
            PumpjackMaterials.getBlock(part.entry.getComponent()),
            PumpjackMaterials.getMeta(part.entry.getComponent()),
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

   private void spawnOriginalDrop(PumpjackStructure.Entry entry) {
      if (this.worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops")) {
         ItemStack stack = PumpjackMaterials.stackFor(entry.getComponent());
         if (stack != null) {
            EntityItem item = new EntityItem(
               this.worldObj, this.xCoord + 0.5, this.yCoord + 0.5, this.zCoord + 0.5, stack.copy()
            );
            this.worldObj.spawnEntityInWorld(item);
         }
      }
   }

   private static final class RestorePart {
      private final PumpjackStructure.Entry entry;
      private final PumpjackStructure.WorldPos world;
      private final NBTTagCompound originalTileNbt;

      private RestorePart(PumpjackStructure.Entry entry, PumpjackStructure.WorldPos world, NBTTagCompound originalTileNbt) {
         this.entry = entry;
         this.world = world;
         this.originalTileNbt = originalTileNbt;
      }
   }
}
