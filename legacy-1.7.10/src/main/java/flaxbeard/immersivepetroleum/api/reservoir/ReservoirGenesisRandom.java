package flaxbeard.immersivepetroleum.api.reservoir;

public final class ReservoirGenesisRandom {
   public static final int ALGORITHM_VERSION = 1;
   private static final long GOLDEN_GAMMA = -7046029254386353131L;
   private static final long DIMENSION_SALT = -3335678366873096957L;
   private static final long ANCHOR_SALT = -7723592293110705685L;
   private long state;

   public ReservoirGenesisRandom(long seed) {
      this.state = seed;
   }

   public static ReservoirGenesisRandom forReservoir(long worldSeed, int dimensionId, int anchorX, int anchorZ, int fieldAlgorithmVersion) {
      long packedAnchor = (long)anchorX << 32 | anchorZ & 4294967295L;
      long seed = mix64(worldSeed ^ -7723592293110705685L);
      seed ^= mix64(packedAnchor ^ -7046029254386353131L);
      seed ^= mix64((long)dimensionId << 32 ^ fieldAlgorithmVersion & 4294967295L ^ -3335678366873096957L);
      seed ^= mix64(-7046029254386353131L);
      return new ReservoirGenesisRandom(seed);
   }

   public long nextLong() {
      this.state += -7046029254386353131L;
      return mix64(this.state);
   }

   public float nextFloat() {
      return (float)(this.nextLong() >>> 40) * 5.9604645E-8F;
   }

   public long nextLong(long bound) {
      if (bound <= 0L) {
         throw new IllegalArgumentException("bound");
      } else {
         long u = this.nextLong() >>> 1;

         long r;
         for (r = u % bound; u - r + (bound - 1L) < 0L; r = u % bound) {
            u = this.nextLong() >>> 1;
         }

         return r;
      }
   }

   static long mix64(long z) {
      z = (z ^ z >>> 30) * -4658895280553007687L;
      z = (z ^ z >>> 27) * -7723592293110705685L;
      return z ^ z >>> 31;
   }
}
