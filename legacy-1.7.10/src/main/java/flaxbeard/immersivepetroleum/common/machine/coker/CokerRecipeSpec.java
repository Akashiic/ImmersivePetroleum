package flaxbeard.immersivepetroleum.common.machine.coker;

import java.util.Objects;

public final class CokerRecipeSpec {
   public final String id;
   public final String inputItem;
   public final String outputItem;
   public final String washFluid;
   public final String residueFluid;
   public final int inputMeta;
   public final int inputCount;
   public final int outputMeta;
   public final int outputCount;
   public final int washAmount;
   public final int residueAmount;
   public final int recipeEnergy;
   public final int recipeTime;
   public final int energyPerTick;
   public final int processTicks;
   public final int capacityUnits;

   public CokerRecipeSpec(
      String id,
      String inputItem,
      int inputMeta,
      int inputCount,
      String outputItem,
      int outputMeta,
      int outputCount,
      String washFluid,
      int washAmount,
      String residueFluid,
      int residueAmount,
      int recipeEnergy,
      int recipeTime
   ) {
      this.id = identity(id, true);
      this.inputItem = itemIdentity(inputItem);
      this.outputItem = itemIdentity(outputItem);
      this.washFluid = identity(washFluid, false);
      this.residueFluid = identity(residueFluid, false);
      this.inputMeta = range(inputMeta, 0, 32766, "input metadata");
      this.outputMeta = range(outputMeta, 0, 32766, "output metadata");
      this.inputCount = range(inputCount, 1, 64, "input count");
      this.outputCount = range(outputCount, 1, 64, "output count");
      this.washAmount = range(washAmount, 1, 8000, "washing fluid amount");
      this.residueAmount = range(residueAmount, 1, 8000, "residue amount");
      this.recipeTime = range(recipeTime, 1, Integer.MAX_VALUE, "declared ticks");
      this.recipeEnergy = range(recipeEnergy, recipeTime, Integer.MAX_VALUE, "declared energy");
      this.energyPerTick = range(recipeEnergy / recipeTime, 1, 24000, "RF per tick");
      long actualTicks = (long)recipeTime * inputCount;
      if (actualTicks > 2147483647L) {
         throw new IllegalArgumentException("processing duration overflow");
      } else {
         this.processTicks = (int)actualTicks;
         this.capacityUnits = Math.min(64, Math.min(8000 / washAmount, 8000 / residueAmount));
      }
   }

   /** A copy with the configured Coker Unit energy and time modifiers applied. */
   public CokerRecipeSpec withConfiguredModifiers() {
      int ticks = flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleTime(flaxbeard.immersivepetroleum.common.PetroleumConfig.cokerTimeModifier, this.recipeTime);
      return new CokerRecipeSpec(
         this.id, this.inputItem, this.inputMeta, this.inputCount, this.outputItem, this.outputMeta, this.outputCount,
         this.washFluid, this.washAmount, this.residueFluid, this.residueAmount, flaxbeard.immersivepetroleum.common.PetroleumConfig.scaleEnergy(flaxbeard.immersivepetroleum.common.PetroleumConfig.cokerEnergyModifier, this.recipeEnergy, ticks), ticks
      );
   }

   public static CokerRecipeSpec modernDefault() {
      return new CokerRecipeSpec(
         "immersivepetroleum:coking/petcoke",
         "immersivepetroleum:bitumen",
         0,
         2,
         "immersivepetroleum:petcoke",
         0,
         2,
         "water",
         125,
         "diesel_sulfur",
         27,
         15360,
         30
      );
   }

   public boolean matches(String item, int metadata, String washingFluid) {
      return this.inputItem.equals(item) && this.inputMeta == metadata && this.washFluid.equals(washingFluid);
   }

   private static String itemIdentity(String value) {
      if (value != null && value.matches("[A-Za-z0-9_.-]+:[A-Za-z0-9_./-]+")) {
         return value;
      } else {
         throw new IllegalArgumentException("invalid exact item registry identity");
      }
   }

   private static String identity(String value, boolean namespaced) {
      String pattern = namespaced ? "[a-z0-9_.-]+:[a-z0-9_./-]+" : "[a-z0-9_.:/-]+";
      if (value != null && value.matches(pattern)) {
         return value;
      } else {
         throw new IllegalArgumentException("invalid canonical identity");
      }
   }

   private static int range(int value, int minimum, int maximum, String field) {
      if (value >= minimum && value <= maximum) {
         return value;
      } else {
         throw new IllegalArgumentException(field + " range");
      }
   }

   @Override
   public boolean equals(Object other) {
      if (this == other) {
         return true;
      } else if (!(other instanceof CokerRecipeSpec)) {
         return false;
      } else {
         CokerRecipeSpec that = (CokerRecipeSpec)other;
         return this.id.equals(that.id)
            && this.inputItem.equals(that.inputItem)
            && this.inputMeta == that.inputMeta
            && this.inputCount == that.inputCount
            && this.outputItem.equals(that.outputItem)
            && this.outputMeta == that.outputMeta
            && this.outputCount == that.outputCount
            && this.washFluid.equals(that.washFluid)
            && this.washAmount == that.washAmount
            && this.residueFluid.equals(that.residueFluid)
            && this.residueAmount == that.residueAmount
            && this.recipeEnergy == that.recipeEnergy
            && this.recipeTime == that.recipeTime;
      }
   }

   @Override
   public int hashCode() {
      return Objects.hash(
         this.id,
         this.inputItem,
         this.inputMeta,
         this.inputCount,
         this.outputItem,
         this.outputMeta,
         this.outputCount,
         this.washFluid,
         this.washAmount,
         this.residueFluid,
         this.residueAmount,
         this.recipeEnergy,
         this.recipeTime
      );
   }
}
