package flaxbeard.immersivepetroleum.common.molotov;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class MolotovFlood {
   private static final int[][] SIDES = new int[][]{{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};

   private MolotovFlood() {
   }

   public static List<MolotovFlood.Cell> collect(MolotovFlood.Space space, int x, int y, int z) {
      List<MolotovFlood.Cell> result = new ArrayList<>();
      Set<MolotovFlood.Cell> seen = new HashSet<>();
      ArrayDeque<MolotovFlood.Cell> queue = new ArrayDeque<>();
      MolotovFlood.Cell start = new MolotovFlood.Cell(x, y, z);
      queue.add(start);

      while (!queue.isEmpty()) {
         MolotovFlood.Cell p = queue.removeFirst();
         int dx = p.x - x;
         int dy = p.y - y;
         int dz = p.z - z;
         if (dx * dx + dy * dy + dz * dz <= 9 && seen.add(p) && space.loaded(p.x, p.y, p.z) && (p.equals(start) || space.air(p.x, p.y, p.z))) {
            result.add(p);

            for (int[] side : SIDES) {
               queue.addLast(new MolotovFlood.Cell(p.x + side[0], p.y + side[1], p.z + side[2]));
            }
         }
      }

      return result;
   }

   public static boolean mayIgnite(boolean playerOwner, boolean ownerPresent, boolean mobGriefing) {
      return ownerPresent && (playerOwner || mobGriefing);
   }

   public static final class Cell {
      public final int x;
      public final int y;
      public final int z;

      public Cell(int x, int y, int z) {
         this.x = x;
         this.y = y;
         this.z = z;
      }

      @Override
      public int hashCode() {
         return (this.x * 31 + this.y) * 31 + this.z;
      }

      @Override
      public boolean equals(Object o) {
         if (!(o instanceof MolotovFlood.Cell)) {
            return false;
         } else {
            MolotovFlood.Cell c = (MolotovFlood.Cell)o;
            return this.x == c.x && this.y == c.y && this.z == c.z;
         }
      }
   }

   public interface Space {
      boolean loaded(int var1, int var2, int var3);

      boolean air(int var1, int var2, int var3);
   }
}
