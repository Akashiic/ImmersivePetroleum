package flaxbeard.immersivepetroleum.common.well;

import flaxbeard.immersivepetroleum.common.WorldHeight;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class WellState {
   public static final int PIPE_WORTH = 6;
   public static final int DEFAULT_PIPE_LENGTH = 384;
   public static final int SELF_DESTRUCT_TICKS = 6000;
   public static final int DERRICK_GRID_CELLS = 4761;
   public static final int MAX_TAPPED_COLUMNS = 4761;
   public static final int MAX_ADDITIONAL_PIPES = 4761;
   public static final int MIN_WORLD_Y = WorldHeight.MIN_Y;
   public static final int MAX_WORLD_Y = WorldHeight.MAX_Y;
   private final List<WellColumn> tappedColumns = new ArrayList<>();
   private final List<Integer> physicalPipeYs = new ArrayList<>();
   private int pipeUnits;
   private int wellPipeLength;
   private int additionalPipes;
   private boolean drillingCompleted;
   private boolean pastPhysicalPart;
   private boolean selfDestruct;
   private int selfDestructTimer;

   public List<WellColumn> getTappedColumns() {
      return Collections.unmodifiableList(this.tappedColumns);
   }

   public List<Integer> getPhysicalPipeYs() {
      return Collections.unmodifiableList(this.physicalPipeYs);
   }

   public int getPipeUnits() {
      return this.pipeUnits;
   }

   public int getWellPipeLength() {
      return this.wellPipeLength;
   }

   public int getAdditionalPipes() {
      return this.additionalPipes;
   }

   public boolean isDrillingCompleted() {
      return this.drillingCompleted;
   }

   public boolean isPastPhysicalPart() {
      return this.pastPhysicalPart;
   }

   public boolean isSelfDestruct() {
      return this.selfDestruct;
   }

   public int getSelfDestructTimer() {
      return this.selfDestructTimer;
   }

   public int getMaxPipeLength() {
      return safeMaxPipeLength(this.additionalPipes);
   }

   public void addTappedColumn(WellColumn column) {
      this.ensureTopologyMutable();
      if (column == null) {
         throw new IllegalArgumentException("column");
      } else if (this.tappedColumns.size() >= 4761) {
         throw new IllegalStateException("too many tapped columns");
      } else {
         this.tappedColumns.add(column);
      }
   }

   public void clearTappedColumns() {
      this.ensureTopologyMutable();
      this.tappedColumns.clear();
   }

   public void addPhysicalPipeY(int y) {
      if (WorldHeight.isValid(y)) {
         if (!this.physicalPipeYs.contains(y)) {
            this.physicalPipeYs.add(y);
         }
      } else {
         throw new IllegalArgumentException("physical pipe Y");
      }
   }

   public void clearPhysicalPipeYs() {
      this.physicalPipeYs.clear();
   }

   public boolean removePhysicalPipeBeforeVirtualPhase(int y) {
      if (this.pastPhysicalPart) {
         return false;
      } else if (WorldHeight.isValid(y)) {
         this.physicalPipeYs.remove(Integer.valueOf(y));
         if (this.wellPipeLength > 0) {
            this.wellPipeLength--;
         }

         this.drillingCompleted = false;
         return true;
      } else {
         throw new IllegalArgumentException("physical pipe Y");
      }
   }

   public void setAdditionalPipes(int additionalPipes) {
      safeMaxPipeLength(additionalPipes);
      if (this.additionalPipes != additionalPipes) {
         this.ensureTopologyMutable();
         this.additionalPipes = additionalPipes;
         this.reconcileCompletion();
      }
   }

   public void loadPipeItem() {
      if (this.drillingCompleted) {
         throw new IllegalStateException("well already complete");
      } else if (this.pipeUnits > 0) {
         throw new IllegalStateException("pipe units already buffered");
      } else {
         this.pipeUnits = 6;
      }
   }

   public boolean usePipeUnit() {
      if (this.drillingCompleted) {
         return true;
      } else if (this.pipeUnits <= 0) {
         throw new IllegalStateException("no pipe units buffered");
      } else if (this.wellPipeLength >= this.getMaxPipeLength()) {
         this.drillingCompleted = true;
         return true;
      } else {
         this.pipeUnits--;
         this.wellPipeLength++;
         this.reconcileCompletion();
         return this.drillingCompleted;
      }
   }

   public void setPastPhysicalPart(boolean pastPhysicalPart) {
      this.pastPhysicalPart = pastPhysicalPart;
   }

   public void startSelfDestructSequence() {
      if (!this.drillingCompleted) {
         this.selfDestruct = true;
         this.selfDestructTimer = 6000;
      }
   }

   public void abortSelfDestructSequence() {
      this.selfDestruct = false;
   }

   public boolean advanceSelfDestructTimer() {
      return !this.selfDestruct ? false : this.selfDestructTimer-- <= 0;
   }

   void restorePersistedScalars(
      int pipeUnits, int wellPipeLength, int additionalPipes, boolean drillingCompleted, boolean pastPhysicalPart, boolean selfDestruct, int selfDestructTimer
   ) {
      int maxLength = safeMaxPipeLength(additionalPipes);
      if (pipeUnits < 0 || pipeUnits > 6) {
         throw new IllegalArgumentException("pipeUnits");
      } else if (wellPipeLength < 0 || wellPipeLength > maxLength) {
         throw new IllegalArgumentException("wellPipeLength");
      } else if (drillingCompleted != wellPipeLength >= maxLength) {
         throw new IllegalArgumentException("drillingCompleted inconsistent with pipe length");
      } else if (selfDestructTimer >= -1 && selfDestructTimer <= 6000) {
         this.pipeUnits = pipeUnits;
         this.wellPipeLength = wellPipeLength;
         this.additionalPipes = additionalPipes;
         this.drillingCompleted = drillingCompleted;
         this.pastPhysicalPart = pastPhysicalPart;
         this.selfDestruct = selfDestruct;
         this.selfDestructTimer = selfDestructTimer;
      } else {
         throw new IllegalArgumentException("selfDestructTimer");
      }
   }

   private void ensureTopologyMutable() {
      if (this.pipeUnits > 0 || this.wellPipeLength > 0 || this.drillingCompleted) {
         throw new IllegalStateException("well topology locked after drilling begins");
      }
   }

   private void reconcileCompletion() {
      this.drillingCompleted = this.wellPipeLength >= this.getMaxPipeLength();
      if (this.drillingCompleted) {
         this.selfDestruct = false;
      }
   }

   private static int safeMaxPipeLength(int additionalPipes) {
      if (additionalPipes >= 0 && additionalPipes <= 4761) {
         return 384 + additionalPipes;
      } else {
         throw new IllegalArgumentException("additionalPipes");
      }
   }
}
