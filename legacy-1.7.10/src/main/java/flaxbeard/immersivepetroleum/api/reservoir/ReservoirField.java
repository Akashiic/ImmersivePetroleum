package flaxbeard.immersivepetroleum.api.reservoir;

public interface ReservoirField {
   double sample(int var1, int var2);

   default boolean contains(int blockX, int blockZ) {
      return this.sample(blockX, blockZ) >= 0.0;
   }
}
