package flaxbeard.immersivepetroleum.common;

/**
 * Limits for a Y coordinate that arrives without a world, as in NBT or a packet. With a world, ask {@code World.blockExists}
 * instead: mods that extend a dimension below 0 move the floor, and only the world knows where it is.
 */
public final class WorldHeight {
   /** Deeper than any extended world is allowed to go. */
   public static final int MIN_Y = -512;
   public static final int MAX_Y = 255;

   private WorldHeight() {
   }

   public static boolean isValid(int y) {
      return y >= MIN_Y && y <= MAX_Y;
   }
}
