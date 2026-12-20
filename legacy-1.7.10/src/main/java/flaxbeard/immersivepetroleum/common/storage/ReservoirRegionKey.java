package flaxbeard.immersivepetroleum.common.storage;

public final class ReservoirRegionKey {
   public static final int REGION_SHIFT = 9;
   public static final int REGION_SIZE = 512;
   public static final String PREFIX = "immersivepetroleum-reservoir-region-v1-";
   private final int x;
   private final int z;

   public ReservoirRegionKey(int x, int z) {
      this.x = x;
      this.z = z;
   }

   public static ReservoirRegionKey fromBlock(int blockX, int blockZ) {
      return new ReservoirRegionKey(blockX >> 9, blockZ >> 9);
   }

   public int getX() {
      return this.x;
   }

   public int getZ() {
      return this.z;
   }

   public String storageName() {
      return "immersivepetroleum-reservoir-region-v1-" + this.x + "_" + this.z;
   }

   public static ReservoirRegionKey parseStorageName(String storageName) {
      if (storageName != null && storageName.startsWith("immersivepetroleum-reservoir-region-v1-")) {
         String payload = storageName.substring("immersivepetroleum-reservoir-region-v1-".length());
         int separator = payload.lastIndexOf(95);
         if (separator > 0 && separator < payload.length() - 1) {
            try {
               int regionX = Integer.parseInt(payload.substring(0, separator));
               int regionZ = Integer.parseInt(payload.substring(separator + 1));
               return new ReservoirRegionKey(regionX, regionZ);
            } catch (NumberFormatException var5) {
               return null;
            }
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   @Override
   public boolean equals(Object other) {
      if (this == other) {
         return true;
      } else if (!(other instanceof ReservoirRegionKey)) {
         return false;
      } else {
         ReservoirRegionKey that = (ReservoirRegionKey)other;
         return this.x == that.x && this.z == that.z;
      }
   }

   @Override
   public int hashCode() {
      int result = this.x;
      return 31 * result + this.z;
   }

   @Override
   public String toString() {
      return "ReservoirRegionKey{" + this.x + "," + this.z + "}";
   }
}
