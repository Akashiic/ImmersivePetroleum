package flaxbeard.immersivepetroleum.common.machine.hydrotreater;

public final class HydrotreaterRecipe {
   public final String id;
   public final String primary;
   public final String secondary;
   public final String output;
   public final String item;
   public final int primaryAmount;
   public final int secondaryAmount;
   public final int outputAmount;
   public final int itemCount;
   public final int energy;
   public final int ticks;

   public HydrotreaterRecipe(
      String id,
      String primary,
      int primaryAmount,
      String secondary,
      int secondaryAmount,
      String output,
      int outputAmount,
      String item,
      int itemCount,
      int energy,
      int ticks
   ) {
      if (id != null && id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
         requireFluid(primary);
         requireFluid(output);
         if (secondary != null) {
            requireFluid(secondary);
         }

         if (primaryAmount > 0
            && primaryAmount <= 12000
            && outputAmount > 0
            && outputAmount <= 12000
            && secondaryAmount >= 0
            && secondaryAmount <= 12000
            && secondary == null == (secondaryAmount == 0)
            && ticks > 0
            && ticks <= 1200000
            && energy >= ticks
            && energy / ticks <= 8000
            && itemCount >= 0
            && itemCount <= 64
            && item == null == (itemCount == 0)
            && (item == null || item.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))) {
            this.id = id;
            this.primary = primary;
            this.primaryAmount = primaryAmount;
            this.secondary = secondary;
            this.secondaryAmount = secondaryAmount;
            this.output = output;
            this.outputAmount = outputAmount;
            this.item = item;
            this.itemCount = itemCount;
            this.energy = energy;
            this.ticks = ticks;
         } else {
            throw new IllegalArgumentException("recipe bounds");
         }
      } else {
         throw new IllegalArgumentException("recipe id");
      }
   }

   public int energyPerTick() {
      return this.energy / this.ticks;
   }

   public static void requireFluid(String name) {
      if (name == null || name.length() > 128 || !name.matches("[a-z0-9_.-]+")) {
         throw new IllegalArgumentException("fluid name");
      }
   }
}
