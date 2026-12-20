package flaxbeard.immersivepetroleum.api.reservoir;

import java.util.Random;

public final class ReservoirNoiseFieldV1 implements ReservoirField {
   public static final int ALGORITHM_VERSION = 1;
   public static final double SCALE = 0.015625;
   public static final double THRESHOLD = 0.6666666666666666;
   private static final double NORMALIZER = 2.9999999999999996;
   private static final int[][] GRADIENTS = new int[][]{{1, 1}, {-1, 1}, {1, -1}, {-1, -1}, {1, 0}, {-1, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {0, 1}, {0, -1}};
   private static final double SQRT_3 = Math.sqrt(3.0);
   private static final double F2 = 0.5 * (SQRT_3 - 1.0);
   private static final double G2 = (3.0 - SQRT_3) / 6.0;
   private final int[] permutation = new int[256];

   public ReservoirNoiseFieldV1(long worldSeed) {
      Random random = new Random(worldSeed);
      random.nextDouble();
      random.nextDouble();
      random.nextDouble();
      int i = 0;

      while (i < this.permutation.length) {
         this.permutation[i] = i++;
      }

      for (int ix = 0; ix < this.permutation.length; ix++) {
         int swap = ix + random.nextInt(this.permutation.length - ix);
         int tmp = this.permutation[ix];
         this.permutation[ix] = this.permutation[swap];
         this.permutation[swap] = tmp;
      }
   }

   @Override
   public double sample(int blockX, int blockZ) {
      double raw = Math.abs(this.simplex(blockX * 0.015625, blockZ * 0.015625));
      return raw > 0.6666666666666666 ? (raw - 0.6666666666666666) * 2.9999999999999996 : -1.0;
   }

   @Override
   public boolean contains(int blockX, int blockZ) {
      return this.sample(blockX, blockZ) >= 0.0;
   }

   double simplex(double x, double z) {
      double skew = (x + z) * F2;
      int i = floor(x + skew);
      int j = floor(z + skew);
      double unskew = (i + j) * G2;
      double x0 = x - (i - unskew);
      double z0 = z - (j - unskew);
      int i1 = x0 > z0 ? 1 : 0;
      int j1 = x0 > z0 ? 0 : 1;
      double x1 = x0 - i1 + G2;
      double z1 = z0 - j1 + G2;
      double x2 = x0 - 1.0 + 2.0 * G2;
      double z2 = z0 - 1.0 + 2.0 * G2;
      int ii = i & 0xFF;
      int jj = j & 0xFF;
      int g0 = this.perm(ii + this.perm(jj)) % 12;
      int g1 = this.perm(ii + i1 + this.perm(jj + j1)) % 12;
      int g2 = this.perm(ii + 1 + this.perm(jj + 1)) % 12;
      return 70.0 * (corner(g0, x0, z0) + corner(g1, x1, z1) + corner(g2, x2, z2));
   }

   private int perm(int value) {
      return this.permutation[value & 0xFF];
   }

   private static double corner(int gradient, double x, double z) {
      double attenuation = 0.5 - x * x - z * z;
      if (attenuation < 0.0) {
         return 0.0;
      } else {
         attenuation *= attenuation;
         int[] g = GRADIENTS[gradient];
         return attenuation * attenuation * (g[0] * x + g[1] * z);
      }
   }

   private static int floor(double value) {
      return (int)Math.floor(value);
   }
}
