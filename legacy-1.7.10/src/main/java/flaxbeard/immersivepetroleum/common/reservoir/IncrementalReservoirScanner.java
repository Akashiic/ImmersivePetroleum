package flaxbeard.immersivepetroleum.common.reservoir;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirField;
import net.minecraft.world.WorldServer;

public final class IncrementalReservoirScanner {
   private final ReservoirField field;
   private final int maxColumns;
   private final IncrementalReservoirScanner.PrimitiveSet visited = new IncrementalReservoirScanner.PrimitiveSet();
   private long[] queue = new long[64];
   private int head;
   private int tail;
   private int area;
   private int neighbour = 4;
   private int currentX;
   private int currentZ;
   private int minX;
   private int minZ;
   private int maxX;
   private int maxZ;
   private int anchorX;
   private int anchorZ;
   private final int startX;
   private final int startZ;
   private double strength;
   private boolean started;
   private ReservoirComponentScanner.ScanResult result;
   private int lastSamples;

   public IncrementalReservoirScanner(ReservoirField field, int x, int z, int maxColumns) {
      if (field != null && maxColumns >= 1 && maxColumns <= 65536) {
         this.field = field;
         this.maxColumns = maxColumns;
         this.startX = this.minX = this.maxX = this.anchorX = x;
         this.startZ = this.minZ = this.maxZ = this.anchorZ = z;
      } else {
         throw new IllegalArgumentException("field/maxColumns");
      }
   }

   public boolean isDone() {
      return this.result != null;
   }

   public int getLastSamples() {
      return this.lastSamples;
   }

   public int getDiscoveredColumns() {
      return this.tail;
   }

   public ReservoirComponentScanner.ScanResult getResult() {
      if (this.result == null) {
         throw new IllegalStateException("discovery incomplete");
      } else {
         return this.result;
      }
   }

   public ReservoirResolver.Result resolve(WorldServer world) {
      return ReservoirRuntime.getResolver().resolveCompletedScan(world, this.getResult());
   }

   public void advance(int sampleBudget) {
      if (sampleBudget >= 1 && sampleBudget <= 4096) {
         this.lastSamples = 0;
         if (this.result == null) {
            if (!this.started) {
               this.started = true;
               this.strength = this.field.sample(this.startX, this.startZ);
               this.lastSamples++;
               if (this.strength < 0.0) {
                  this.result = ReservoirComponentScanner.ScanResult.outside();
                  return;
               }

               this.visited.add(ReservoirComponentScanner.pack(this.startX, this.startZ));
               this.enqueue(this.startX, this.startZ);
            }

            int work = 0;

            while (this.lastSamples < sampleBudget && work++ < sampleBudget * 5 && this.result == null) {
               if (this.neighbour == 4) {
                  if (this.head == this.tail) {
                     this.result = ReservoirComponentScanner.ScanResult.found(
                        this.anchorX, this.anchorZ, this.minX, this.minZ, this.maxX, this.maxZ, this.area, this.strength
                     );
                     return;
                  }

                  long current = this.queue[this.head++];
                  this.currentX = ReservoirComponentScanner.unpackX(current);
                  this.currentZ = ReservoirComponentScanner.unpackZ(current);
                  if (++this.area > this.maxColumns) {
                     this.result = ReservoirComponentScanner.ScanResult.limitExceeded(this.area - 1);
                     return;
                  }

                  this.minX = Math.min(this.minX, this.currentX);
                  this.maxX = Math.max(this.maxX, this.currentX);
                  this.minZ = Math.min(this.minZ, this.currentZ);
                  this.maxZ = Math.max(this.maxZ, this.currentZ);
                  if (this.currentX < this.anchorX || this.currentX == this.anchorX && this.currentZ < this.anchorZ) {
                     this.anchorX = this.currentX;
                     this.anchorZ = this.currentZ;
                  }

                  this.neighbour = 0;
               }

               int direction = this.neighbour++;
               if ((direction != 0 || this.currentX != Integer.MAX_VALUE)
                  && (direction != 1 || this.currentX != Integer.MIN_VALUE)
                  && (direction != 2 || this.currentZ != Integer.MAX_VALUE)
                  && (direction != 3 || this.currentZ != Integer.MIN_VALUE)) {
                  int x = this.currentX + (direction == 0 ? 1 : (direction == 1 ? -1 : 0));
                  int z = this.currentZ + (direction == 2 ? 1 : (direction == 3 ? -1 : 0));
                  if (this.visited.add(ReservoirComponentScanner.pack(x, z))) {
                     this.lastSamples++;
                     if (this.field.sample(x, z) >= 0.0 && !this.enqueue(x, z)) {
                        this.result = ReservoirComponentScanner.ScanResult.limitExceeded(this.area);
                     }
                  }
               }
            }
         }
      } else {
         throw new IllegalArgumentException("sampleBudget");
      }
   }

   private boolean enqueue(int x, int z) {
      if (this.tail >= this.maxColumns + 1) {
         return false;
      } else {
         if (this.tail == this.queue.length) {
            long[] grown = new long[Math.min(this.maxColumns + 1, this.queue.length * 2)];
            System.arraycopy(this.queue, 0, grown, 0, this.tail);
            this.queue = grown;
         }

         this.queue[this.tail++] = ReservoirComponentScanner.pack(x, z);
         return true;
      }
   }

   private static final class PrimitiveSet {
      private long[] keys = new long[128];
      private int count;
      private boolean zero;

      private PrimitiveSet() {
      }

      boolean add(long key) {
         if (key == 0L && this.zero) {
            return false;
         } else {
            int slot = mix(key) & this.keys.length - 1;
            if (key != 0L) {
               while (this.keys[slot] != 0L) {
                  if (this.keys[slot] == key) {
                     return false;
                  }

                  slot = slot + 1 & this.keys.length - 1;
               }
            }

            if ((this.count + 1) * 2 > this.keys.length) {
               long[] old = this.keys;
               this.keys = new long[old.length * 2];

               for (long value : old) {
                  if (value != 0L) {
                     this.insert(value);
                  }
               }

               slot = mix(key) & this.keys.length - 1;

               while (this.keys[slot] != 0L) {
                  slot = slot + 1 & this.keys.length - 1;
               }
            }

            if (key == 0L) {
               this.zero = true;
            } else {
               this.keys[slot] = key;
            }

            this.count++;
            return true;
         }
      }

      private void insert(long key) {
         int slot = mix(key) & this.keys.length - 1;

         while (this.keys[slot] != 0L) {
            slot = slot + 1 & this.keys.length - 1;
         }

         this.keys[slot] = key;
      }

      private static int mix(long value) {
         value ^= value >>> 33;
         value *= -49064778989728563L;
         value ^= value >>> 33;
         value *= -4265267296055464877L;
         return (int)(value ^ value >>> 32);
      }
   }
}
