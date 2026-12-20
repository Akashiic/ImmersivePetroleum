package flaxbeard.immersivepetroleum.common.tile;

import flaxbeard.immersivepetroleum.common.blocks.BlockWellPipe;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickDrillingEngine;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickFluidState;
import flaxbeard.immersivepetroleum.common.well.WellColumn;
import flaxbeard.immersivepetroleum.common.well.WellState;
import flaxbeard.immersivepetroleum.common.well.WellStateCodec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;

public final class TileEntityWell extends TileEntity {
   private static final String STATE_KEY = "wellState";
   private WellState state = new WellState();
   private boolean stateValid = true;
   private String stateError = "";
   private NBTBase rawInvalidState;
   private long topologyRevision;

   public boolean isStateValid() {
      return this.stateValid;
   }

   public String getStateError() {
      return this.stateError;
   }

   public List<WellColumn> getTappedColumns() {
      return this.requireState().getTappedColumns();
   }

   public long getTopologyRevision() {
      return this.topologyRevision;
   }

   public List<Integer> getPhysicalPipeYs() {
      return this.requireState().getPhysicalPipeYs();
   }

   public int getPipeUnits() {
      return this.requireState().getPipeUnits();
   }

   public int getWellPipeLength() {
      return this.requireState().getWellPipeLength();
   }

   public int getAdditionalPipes() {
      return this.requireState().getAdditionalPipes();
   }

   public int getMaxPipeLength() {
      return this.requireState().getMaxPipeLength();
   }

   public boolean isDrillingCompleted() {
      return this.requireState().isDrillingCompleted();
   }

   public boolean isPastPhysicalPart() {
      return this.requireState().isPastPhysicalPart();
   }

   public boolean isSelfDestruct() {
      return this.requireState().isSelfDestruct();
   }

   public int getSelfDestructTimer() {
      return this.requireState().getSelfDestructTimer();
   }

   public void configureTopology(List<WellColumn> columns, int additionalPipes) {
      WellState current = this.requireState();
      if (columns == null) {
         throw new IllegalArgumentException("columns");
      } else if (columns.size() > 4761) {
         throw new IllegalArgumentException("too many tapped columns");
      } else {
         WellState validation = new WellState();
         validation.setAdditionalPipes(additionalPipes);

         for (WellColumn column : columns) {
            if (column == null) {
               throw new IllegalArgumentException("column");
            }

            validation.addTappedColumn(column);
         }

         current.clearTappedColumns();
         current.setAdditionalPipes(additionalPipes);

         for (WellColumn column : columns) {
            current.addTappedColumn(column);
         }

         this.topologyRevision++;
         this.markDirty();
      }
   }

   public void replaceTappedColumns(List<WellColumn> columns) {
      this.configureTopology(columns, this.getAdditionalPipes());
   }

   public void addPhysicalPipeY(int y) {
      WellState current = this.requireState();
      int before = current.getPhysicalPipeYs().size();
      current.addPhysicalPipeY(y);
      if (current.getPhysicalPipeYs().size() != before) {
         this.markDirty();
      }
   }

   public void setAdditionalPipes(int additionalPipes) {
      WellState current = this.requireState();
      if (current.getAdditionalPipes() != additionalPipes) {
         current.setAdditionalPipes(additionalPipes);
         this.markDirty();
      }
   }

   public void loadPipeItem() {
      this.requireState().loadPipeItem();
      this.markDirty();
   }

   public boolean usePipeUnit() {
      boolean completed = this.requireState().usePipeUnit();
      this.markDirty();
      return completed;
   }

   public void setPastPhysicalPart(boolean pastPhysicalPart) {
      WellState current = this.requireState();
      if (current.isPastPhysicalPart() != pastPhysicalPart) {
         current.setPastPhysicalPart(pastPhysicalPart);
         this.markDirty();
      }
   }

   public void startSelfDestructSequence() {
      this.requireState().startSelfDestructSequence();
      this.markDirty();
   }

   public void abortSelfDestructSequence() {
      WellState current = this.requireState();
      if (current.isSelfDestruct()) {
         current.abortSelfDestructSequence();
         this.markDirty();
      }
   }

   public boolean advanceSelfDestructTimer() {
      WellState current = this.requireState();
      if (!current.isSelfDestruct()) {
         return false;
      } else {
         boolean triggered = current.advanceSelfDestructTimer();
         this.persistOwnerChunk();
         return triggered;
      }
   }

   private void persistOwnerChunk() {
      if (this.worldObj != null && !this.worldObj.isRemote) {
         this.worldObj.markTileEntityChunkModified(this.xCoord, this.yCoord, this.zCoord, this);
      }
   }

   public boolean removePhysicalPipeBeforeVirtualPhase(int y) {
      boolean changed = this.requireState().removePhysicalPipeBeforeVirtualPhase(y);
      if (changed) {
         this.markDirty();
      }

      return changed;
   }

   public DerrickDrillingEngine.Result runDerrickTick(
      boolean enabled,
      DerrickDrillingEngine.State timer,
      int realPipeLength,
      DerrickDrillingEngine.EnergyAccount energy,
      DerrickDrillingEngine.PipeInventory pipes,
      DerrickDrillingEngine.FluidBuffer fluid,
      DerrickDrillingEngine.PhysicalWorld physicalWorld
   ) {
      if (this.worldObj != null && this.worldObj.isRemote) {
         throw new IllegalStateException("server-only drilling");
      } else {
         WellState current = this.requireState();
         int unitsBefore = current.getPipeUnits();
         int lengthBefore = current.getWellPipeLength();
         int physicalBefore = current.getPhysicalPipeYs().size();
         boolean pastBefore = current.isPastPhysicalPart();
         boolean completedBefore = current.isDrillingCompleted();

         DerrickDrillingEngine.Result var14;
         try {
            var14 = DerrickDrillingEngine.runTick(enabled, timer, current, realPipeLength, energy, pipes, fluid, physicalWorld);
         } finally {
            if (unitsBefore != current.getPipeUnits()
               || lengthBefore != current.getWellPipeLength()
               || physicalBefore != current.getPhysicalPipeYs().size()
               || pastBefore != current.isPastPhysicalPart()
               || completedBefore != current.isDrillingCompleted()) {
               this.markDirty();
            }
         }

         return var14;
      }
   }

   public int fillDerrickTank(DerrickFluidState tank, String fluid, int amount, int realPipeLength, boolean simulate) {
      return this.worldObj != null && this.worldObj.isRemote && !simulate
         ? 0
         : tank.fillForWell(fluid, amount, this.requireState(), realPipeLength, simulate);
   }

   public void updateEntity() {
      if (this.worldObj != null && !this.worldObj.isRemote && this.stateValid) {
         if (!this.state.isDrillingCompleted() && this.state.isSelfDestruct()) {
            if (this.advanceSelfDestructTimer()) {
               for (int y : new ArrayList<>(this.state.getPhysicalPipeYs())) {
                  if (this.worldObj.getBlock(this.xCoord, y, this.zCoord) == PetroleumBlocks.WELL_PIPE) {
                     int meta = this.worldObj.getBlockMetadata(this.xCoord, y, this.zCoord);
                     if (!BlockWellPipe.isBroken(meta)) {
                        this.worldObj.setBlockMetadataWithNotify(this.xCoord, y, this.zCoord, 1, 3);
                     }
                  }
               }

               this.worldObj.setBlock(this.xCoord, this.yCoord, this.zCoord, Blocks.bedrock, 0, 3);
            }
         }
      }
   }

   public void writeToNBT(NBTTagCompound tag) {
      super.writeToNBT(tag);
      if (this.stateValid) {
         tag.setTag("wellState", WellStateCodec.write(this.state));
      } else if (this.rawInvalidState != null) {
         tag.setTag("wellState", this.rawInvalidState.copy());
      }
   }

   public void readFromNBT(NBTTagCompound tag) {
      super.readFromNBT(tag);
      NBTBase raw = tag.getTag("wellState");
      if (raw == null) {
         this.quarantine("missing wellState", null);
      } else if (raw.getId() != 10) {
         this.quarantine("wellState has invalid NBT type " + raw.getId(), raw);
      } else {
         try {
            this.state = WellStateCodec.read((NBTTagCompound)raw);
            this.stateValid = true;
            this.stateError = "";
            this.rawInvalidState = null;
            this.topologyRevision++;
         } catch (RuntimeException var4) {
            this.quarantine(var4.getClass().getSimpleName() + ": " + var4.getMessage(), raw);
         }
      }
   }

   private WellState requireState() {
      if (!this.stateValid) {
         throw new IllegalStateException("Well state quarantined: " + this.stateError);
      } else {
         return this.state;
      }
   }

   private void quarantine(String error, NBTBase raw) {
      this.state = new WellState();
      this.stateValid = false;
      this.stateError = error == null ? "unknown" : error;
      this.rawInvalidState = raw == null ? null : raw.copy();
      this.topologyRevision++;
   }
}
