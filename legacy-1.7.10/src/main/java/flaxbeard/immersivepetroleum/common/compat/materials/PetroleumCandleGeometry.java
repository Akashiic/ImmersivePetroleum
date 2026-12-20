package flaxbeard.immersivepetroleum.common.compat.materials;

public final class PetroleumCandleGeometry {
   public static final int LIT_BIT = 4;
   private static final double[][][] FLAMES = new double[][][]{
      {{0.5, 0.5, 0.5}},
      {{0.375, 0.44, 0.5}, {0.625, 0.5, 0.44}},
      {{0.5, 0.313, 0.625}, {0.375, 0.44, 0.5}, {0.56, 0.5, 0.44}},
      {{0.44, 0.313, 0.56}, {0.625, 0.44, 0.56}, {0.375, 0.44, 0.375}, {0.56, 0.5, 0.375}}
   };
   private static final double[][] BOUNDS = new double[][]{
      {0.4375, 0.0, 0.4375, 0.5625, 0.375, 0.5625},
      {0.3125, 0.0, 0.375, 0.6875, 0.375, 0.5625},
      {0.3125, 0.0, 0.375, 0.625, 0.375, 0.6875},
      {0.3125, 0.0, 0.3125, 0.6875, 0.375, 0.625}
   };

   private PetroleumCandleGeometry() {
   }

   public static int count(int metadata) {
      return (metadata & 3) + 1;
   }

   public static boolean lit(int metadata) {
      return (metadata & 4) != 0;
   }

   public static int metadata(int count, boolean lit) {
      if (count >= 1 && count <= 4) {
         return count - 1 | (lit ? 4 : 0);
      } else {
         throw new IllegalArgumentException("candle count");
      }
   }

   public static int light(int metadata) {
      return lit(metadata) ? count(metadata) * 3 : 0;
   }

   public static double[] bounds(int count) {
      if (count >= 1 && count <= 4) {
         return (double[])BOUNDS[count - 1].clone();
      } else {
         throw new IllegalArgumentException("candle count");
      }
   }

   public static int flames(int count) {
      if (count >= 1 && count <= 4) {
         return FLAMES[count - 1].length;
      } else {
         throw new IllegalArgumentException("candle count");
      }
   }

   public static double flameX(int count, int index) {
      return flame(count, index)[0];
   }

   public static double flameY(int count, int index) {
      return flame(count, index)[1];
   }

   public static double flameZ(int count, int index) {
      return flame(count, index)[2];
   }

   public static float bodyHeight(int count, int index) {
      return (float)Math.max(0.125, flameY(count, index) - 0.0625);
   }

   public static float interpolateAngle(float oldAngle, float newAngle, float partial) {
      float delta = ((newAngle - oldAngle) % 360.0F + 540.0F) % 360.0F - 180.0F;
      return oldAngle + delta * partial;
   }

   private static double[] flame(int count, int index) {
      if (count >= 1 && count <= 4 && index >= 0 && index < FLAMES[count - 1].length) {
         return FLAMES[count - 1][index];
      } else {
         throw new IndexOutOfBoundsException("candle flame");
      }
   }
}
