package flaxbeard.immersivepetroleum.common.reservoir;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirField;

public final class ReservoirComponentScanner {
   public static final int DEFAULT_MAX_COLUMNS = 65536;
   private final int maxColumns;

   public ReservoirComponentScanner() {
      this(65536);
   }

   public ReservoirComponentScanner(int maxColumns) {
      if (maxColumns < 1) {
         throw new IllegalArgumentException("maxColumns");
      } else {
         this.maxColumns = maxColumns;
      }
   }

   public ReservoirComponentScanner.ScanResult scan(ReservoirField field, int startX, int startZ) {
      if (field == null) {
         throw new IllegalArgumentException("field");
      } else {
         double startStrength = field.sample(startX, startZ);
         if (startStrength < 0.0) {
            return ReservoirComponentScanner.ScanResult.outside();
         } else {
            ReservoirComponentScanner.LongSet visited = new ReservoirComponentScanner.LongSet(1024);
            ReservoirComponentScanner.LongQueue queue = new ReservoirComponentScanner.LongQueue(1024, this.maxColumns);
            long start = pack(startX, startZ);
            visited.add(start);
            queue.add(start);
            int area = 0;
            int minX = startX;
            int maxX = startX;
            int minZ = startZ;
            int maxZ = startZ;
            int anchorX = startX;
            int anchorZ = startZ;

            while (!queue.isEmpty()) {
               long current = queue.remove();
               int x = unpackX(current);
               int z = unpackZ(current);
               if (++area > this.maxColumns) {
                  return ReservoirComponentScanner.ScanResult.limitExceeded(area - 1);
               }

               if (x < minX) {
                  minX = x;
               }

               if (x > maxX) {
                  maxX = x;
               }

               if (z < minZ) {
                  minZ = z;
               }

               if (z > maxZ) {
                  maxZ = z;
               }

               if (x < anchorX || x == anchorX && z < anchorZ) {
                  anchorX = x;
                  anchorZ = z;
               }

               if (x != Integer.MAX_VALUE && !this.enqueueIfInside(field, x + 1, z, visited, queue)
                  || x != Integer.MIN_VALUE && !this.enqueueIfInside(field, x - 1, z, visited, queue)
                  || z != Integer.MAX_VALUE && !this.enqueueIfInside(field, x, z + 1, visited, queue)
                  || z != Integer.MIN_VALUE && !this.enqueueIfInside(field, x, z - 1, visited, queue)) {
                  return ReservoirComponentScanner.ScanResult.limitExceeded(area);
               }
            }

            return ReservoirComponentScanner.ScanResult.found(anchorX, anchorZ, minX, minZ, maxX, maxZ, area, startStrength);
         }
      }
   }

   private boolean enqueueIfInside(ReservoirField field, int x, int z, ReservoirComponentScanner.LongSet visited, ReservoirComponentScanner.LongQueue queue) {
      long packed = pack(x, z);
      return !visited.add(packed) ? true : !field.contains(x, z) || queue.add(packed);
   }

   public static long pack(int x, int z) {
      return (long)x << 32 | z & 4294967295L;
   }

   public static int unpackX(long packed) {
      return (int)(packed >> 32);
   }

   public static int unpackZ(long packed) {
      return (int)packed;
   }

   private static final class LongQueue {
      private long[] values;
      private int head;
      private int size;
      private final int hardCapacity;

      LongQueue(int initialCapacity, int maxColumns) {
         this.hardCapacity = maxColumns + 1;
         this.values = new long[Math.min(initialCapacity, this.hardCapacity)];
      }

      boolean add(long value) {
         if (this.size >= this.hardCapacity) {
            return false;
         } else {
            if (this.size == this.values.length) {
               this.grow();
            }

            this.values[this.size++] = value;
            return true;
         }
      }

      long remove() {
         if (this.isEmpty()) {
            throw new IllegalStateException("empty queue");
         } else {
            return this.values[this.head++];
         }
      }

      boolean isEmpty() {
         return this.head >= this.size;
      }

      private void grow() {
         int next = Math.min(this.hardCapacity, Math.max(this.values.length + 1, this.values.length << 1));
         long[] grown = new long[next];
         System.arraycopy(this.values, 0, grown, 0, this.size);
         this.values = grown;
      }
   }

   private static final class LongSet {
      private static final float LOAD_FACTOR = 0.6F;
      private long[] keys;
      private int mask;
      private int maxFill;
      private int size;
      private boolean hasZero;

      LongSet(int expected) {
         int capacity = 16;

         while (capacity < expected / 0.6F) {
            capacity <<= 1;
         }

         this.keys = new long[capacity];
         this.mask = capacity - 1;
         this.maxFill = (int)(capacity * 0.6F);
      }

      boolean add(long value) {
         if (value == 0L) {
            if (this.hasZero) {
               return false;
            } else {
               this.ensureCapacityForOneMore();
               this.hasZero = true;
               this.size++;
               return true;
            }
         } else {
            this.ensureCapacityForOneMore();

            int slot;
            for (slot = mix(value) & this.mask; this.keys[slot] != 0L; slot = slot + 1 & this.mask) {
               if (this.keys[slot] == value) {
                  return false;
               }
            }

            this.keys[slot] = value;
            this.size++;
            return true;
         }
      }

      private void ensureCapacityForOneMore() {
         if (this.size + 1 > this.maxFill) {
            this.rehash(this.keys.length << 1);
         }
      }

      private void rehash(int newCapacity) {
         long[] old = this.keys;
         this.keys = new long[newCapacity];
         this.mask = newCapacity - 1;
         this.maxFill = (int)(newCapacity * 0.6F);

         for (long value : old) {
            if (value != 0L) {
               int slot = mix(value) & this.mask;

               while (this.keys[slot] != 0L) {
                  slot = slot + 1 & this.mask;
               }

               this.keys[slot] = value;
            }
         }
      }

      private static int mix(long value) {
         value ^= value >>> 33;
         value *= -49064778989728563L;
         value ^= value >>> 33;
         value *= -4265267296055464877L;
         value ^= value >>> 33;
         return (int)(value ^ value >>> 32);
      }
   }

   public static final class ScanResult {
      private static final ReservoirComponentScanner.ScanResult OUTSIDE = new ReservoirComponentScanner.ScanResult(
         ReservoirComponentScanner.Status.OUTSIDE, 0, 0, 0, 0, 0, 0, 0, -1.0
      );
      private final ReservoirComponentScanner.Status status;
      private final int anchorX;
      private final int anchorZ;
      private final int minX;
      private final int minZ;
      private final int maxX;
      private final int maxZ;
      private final int area;
      private final double startStrength;

      private ScanResult(
         ReservoirComponentScanner.Status status, int anchorX, int anchorZ, int minX, int minZ, int maxX, int maxZ, int area, double startStrength
      ) {
         this.status = status;
         this.anchorX = anchorX;
         this.anchorZ = anchorZ;
         this.minX = minX;
         this.minZ = minZ;
         this.maxX = maxX;
         this.maxZ = maxZ;
         this.area = area;
         this.startStrength = startStrength;
      }

      static ReservoirComponentScanner.ScanResult outside() {
         return OUTSIDE;
      }

      static ReservoirComponentScanner.ScanResult limitExceeded(int scannedArea) {
         return new ReservoirComponentScanner.ScanResult(ReservoirComponentScanner.Status.LIMIT_EXCEEDED, 0, 0, 0, 0, 0, 0, scannedArea, -1.0);
      }

      static ReservoirComponentScanner.ScanResult found(int anchorX, int anchorZ, int minX, int minZ, int maxX, int maxZ, int area, double startStrength) {
         return new ReservoirComponentScanner.ScanResult(ReservoirComponentScanner.Status.FOUND, anchorX, anchorZ, minX, minZ, maxX, maxZ, area, startStrength);
      }

      public ReservoirComponentScanner.Status getStatus() {
         return this.status;
      }

      public boolean isFound() {
         return this.status == ReservoirComponentScanner.Status.FOUND;
      }

      public int getAnchorX() {
         return this.anchorX;
      }

      public int getAnchorZ() {
         return this.anchorZ;
      }

      public int getMinX() {
         return this.minX;
      }

      public int getMinZ() {
         return this.minZ;
      }

      public int getMaxX() {
         return this.maxX;
      }

      public int getMaxZ() {
         return this.maxZ;
      }

      public int getArea() {
         return this.area;
      }

      public double getStartStrength() {
         return this.startStrength;
      }
   }

   public static enum Status {
      OUTSIDE,
      FOUND,
      LIMIT_EXCEEDED;
   }
}
