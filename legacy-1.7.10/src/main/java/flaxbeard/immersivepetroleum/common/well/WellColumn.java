package flaxbeard.immersivepetroleum.common.well;

public final class WellColumn {
   private final int x;
   private final int z;

   public WellColumn(int x, int z) {
      this.x = x;
      this.z = z;
   }

   public int getX() {
      return this.x;
   }

   public int getZ() {
      return this.z;
   }

   @Override
   public boolean equals(Object other) {
      if (this == other) {
         return true;
      } else if (!(other instanceof WellColumn)) {
         return false;
      } else {
         WellColumn that = (WellColumn)other;
         return this.x == that.x && this.z == that.z;
      }
   }

   @Override
   public int hashCode() {
      return 31 * this.x + this.z;
   }

   @Override
   public String toString() {
      return "WellColumn{" + this.x + "," + this.z + "}";
   }
}
