package flaxbeard.immersivepetroleum.common.machine.derrick;

import flaxbeard.immersivepetroleum.common.well.WellColumn;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class DerrickGrid {
   public static final int WIDTH = 69;
   public static final int HEIGHT = 69;
   public static final int CELLS = 4761;
   public static final int CENTER_X = 34;
   public static final int CENTER_Z = 34;
   public static final int EMPTY = 0;
   public static final int PIPE_NORMAL = 1;
   public static final int PIPE_PERFORATED = 2;
   public static final int PIPE_PERFORATED_FIXED = 3;
   public static final int MAX_EDITABLE_PERFORATIONS = 2;
   private final byte[] cells;

   private DerrickGrid(byte[] cells) {
      this.cells = cells;
   }

   public static DerrickGrid empty() {
      return new DerrickGrid(new byte[4761]);
   }

   public static DerrickGrid directional(int endpoint, int perforationA, int perforationB) {
      if (endpoint >= 0 && endpoint < 4761) {
         byte[] cells = new byte[4761];
         boolean[] line = buildExpectedLine(endpoint % 69, endpoint / 69);

         for (int i = 0; i < 4761; i++) {
            if (line[i]) {
               cells[i] = 1;
            }
         }

         cells[index(34, 34)] = 3;
         cells[endpoint] = 3;
         if (perforationA >= 0) {
            markPerforation(cells, perforationA);
         } else if (perforationA != -1) {
            throw new IllegalArgumentException("perforationA");
         }

         if (perforationB >= 0) {
            markPerforation(cells, perforationB);
         } else if (perforationB != -1) {
            throw new IllegalArgumentException("perforationB");
         }

         return fromBytes(cells);
      } else {
         throw new IllegalArgumentException("endpoint");
      }
   }

   private static void markPerforation(byte[] cells, int cell) {
      if (cell < 4761 && cells[cell] == 1) {
         cells[cell] = 2;
      } else {
         throw new IllegalArgumentException("perforation must be an unused interior pipe");
      }
   }

   public int[] toDirectionalDescriptor() {
      if (this.isEmpty()) {
         return new int[]{-1, -1, -1};
      } else {
         int center = index(34, 34);
         int endpoint = center;
         int a = -1;
         int b = -1;

         for (int i = 0; i < 4761; i++) {
            if (this.cells[i] == 3 && i != center) {
               endpoint = i;
            }

            if (this.cells[i] == 2) {
               if (a < 0) {
                  a = i;
               } else {
                  b = i;
               }
            }
         }

         return new int[]{endpoint, a, b};
      }
   }

   public DerrickGrid clicked(int x, int z) {
      checkCoordinate(x, z);
      int cell = index(x, z);
      int type = this.get(x, z);
      if (type != 1 && type != 2) {
         return directional(cell, -1, -1);
      } else {
         byte[] next = this.toByteArray();
         int count = 0;

         for (byte value : this.cells) {
            if (value == 2) {
               count++;
            }
         }

         next[cell] = (byte)(type == 1 && count < 2 ? 2 : 1);
         return fromBytes(next);
      }
   }

   public static DerrickGrid fromBytes(byte[] raw) {
      if (raw == null) {
         throw new IllegalArgumentException("grid");
      } else if (raw.length != 4761) {
         throw new IllegalArgumentException("grid must contain 4761 cells");
      } else {
         byte[] copy = (byte[])raw.clone();

         for (int i = 0; i < copy.length; i++) {
            int value = copy[i] & 255;
            if (value < 0 || value > 3) {
               throw new IllegalArgumentException("invalid pipe type at index " + i + ": " + value);
            }
         }

         DerrickGrid grid = new DerrickGrid(copy);
         grid.validateTopology();
         return grid;
      }
   }

   public byte[] toByteArray() {
      return (byte[])this.cells.clone();
   }

   public int get(int x, int z) {
      checkCoordinate(x, z);
      return this.cells[index(x, z)] & 0xFF;
   }

   public boolean isEmpty() {
      for (byte cell : this.cells) {
         if ((cell & 255) != 0) {
            return false;
         }
      }

      return true;
   }

   public DerrickGrid.Topology toTopology(int masterX, int masterZ) {
      List<WellColumn> taps = new ArrayList<>();
      int additionalPipes = 0;

      for (int z = 0; z < 69; z++) {
         for (int x = 0; x < 69; x++) {
            int type = this.get(x, z);
            if (type != 0) {
               additionalPipes++;
               if (type == 2 || type == 3) {
                  taps.add(new WellColumn(masterX + x - 34, masterZ + z - 34));
               }
            }
         }
      }

      return new DerrickGrid.Topology(taps, additionalPipes);
   }

   private void validateTopology() {
      if (!this.isEmpty()) {
         if (this.get(34, 34) != 3) {
            throw new IllegalArgumentException("non-empty grid must have fixed perforation at center");
         } else {
            int fixed = 0;
            int editablePerforations = 0;
            int occupied = 0;
            int endpointX = -1;
            int endpointZ = -1;

            for (int z = 0; z < 69; z++) {
               for (int x = 0; x < 69; x++) {
                  int type = this.get(x, z);
                  if (type != 0) {
                     occupied++;
                     if (type == 2) {
                        editablePerforations++;
                     }

                     if (type == 3) {
                        fixed++;
                        if (x != 34 || z != 34) {
                           if (endpointX >= 0) {
                              throw new IllegalArgumentException("grid has multiple fixed endpoints");
                           }

                           endpointX = x;
                           endpointZ = z;
                        }
                     }
                  }
               }
            }

            if (editablePerforations > 2) {
               throw new IllegalArgumentException("grid has too many editable perforations");
            } else if (fixed == 1) {
               if (occupied != 1) {
                  throw new IllegalArgumentException("single fixed center may not have extra segments");
               }
            } else if (fixed == 2 && endpointX >= 0) {
               boolean[] expected = buildExpectedLine(endpointX, endpointZ);

               for (int z = 0; z < 69; z++) {
                  for (int xx = 0; xx < 69; xx++) {
                     boolean occupiedHere = this.get(xx, z) != 0;
                     if (expected[index(xx, z)] != occupiedHere) {
                        throw new IllegalArgumentException("grid contains cells outside canonical center-to-endpoint line");
                     }

                     if (occupiedHere && (xx != 34 || z != 34) && (xx != endpointX || z != endpointZ) && this.get(xx, z) == 3) {
                        throw new IllegalArgumentException("fixed perforation may only be center or endpoint");
                     }
                  }
               }
            } else {
               throw new IllegalArgumentException("grid must have one fixed endpoint besides center");
            }
         }
      }
   }

   private static boolean[] buildExpectedLine(int endpointX, int endpointZ) {
      boolean[] expected = new boolean[4761];
      int dx = endpointX - 34;
      int dz = endpointZ - 34;
      int length = Math.max(Math.abs(dx), Math.abs(dz));
      if (length <= 0) {
         expected[index(34, 34)] = true;
         return expected;
      } else {
         float stepX = (float)dx / length;
         float stepZ = (float)dz / length;
         float x = 34.0F;
         float z = 34.0F;
         int lastX = -1;
         int lastZ = -1;

         for (int i = 1; i <= length; i++) {
            int cellX = Math.round(x);
            int cellZ = Math.round(z);
            if (cellX != lastX || cellZ != lastZ) {
               expected[index(cellX, cellZ)] = true;
               lastX = cellX;
               lastZ = cellZ;
            }

            x += stepX;
            z += stepZ;
         }

         expected[index(34, 34)] = true;
         expected[index(endpointX, endpointZ)] = true;
         return expected;
      }
   }

   private static int index(int x, int z) {
      return 69 * z + x;
   }

   private static void checkCoordinate(int x, int z) {
      if (x < 0 || x >= 69 || z < 0 || z >= 69) {
         throw new IndexOutOfBoundsException("grid coordinate " + x + "," + z);
      }
   }

   public static final class Topology {
      private final List<WellColumn> tappedColumns;
      private final int additionalPipes;

      private Topology(List<WellColumn> tappedColumns, int additionalPipes) {
         this.tappedColumns = Collections.unmodifiableList(new ArrayList<>(tappedColumns));
         this.additionalPipes = additionalPipes;
      }

      public List<WellColumn> getTappedColumns() {
         return this.tappedColumns;
      }

      public int getAdditionalPipes() {
         return this.additionalPipes;
      }
   }
}
