package flaxbeard.immersivepetroleum.common.projector;

import flaxbeard.immersivepetroleum.common.WorldHeight;
import net.minecraft.nbt.NBTTagCompound;

public final class ProjectorSettings {
   public static final String TAG = "petroleumProjector";
   public final long tokenHigh;
   public final long tokenLow;
   public final int revision;
   public final int rotation;
   public final int layer;
   public final int dimension;
   public final int x;
   public final int y;
   public final int z;
   public final String multiblock;
   public final boolean mirrored;
   public final boolean pinned;
   public final boolean projection;

   public ProjectorSettings(
      long high,
      long low,
      int revision,
      String name,
      int rotation,
      boolean mirrored,
      boolean pinned,
      boolean projection,
      int dimension,
      int x,
      int y,
      int z,
      int layer
   ) {
      if ((high | low) != 0L
         && revision >= 0
         && ProjectorText.valid(name)
         && rotation >= 0
         && rotation <= 3
         && layer >= -1
         && layer <= 255
         && x >= -30000000
         && x <= 30000000
         && z >= -30000000
         && z <= 30000000
         && WorldHeight.isValid(y)) {
         this.tokenHigh = high;
         this.tokenLow = low;
         this.revision = revision;
         this.multiblock = name;
         this.rotation = rotation;
         this.mirrored = mirrored;
         this.pinned = pinned;
         this.projection = projection;
         this.dimension = dimension;
         this.x = x;
         this.y = y;
         this.z = z;
         this.layer = layer;
      } else {
         throw new IllegalArgumentException("projector settings");
      }
   }

   public boolean sameAs(ProjectorSettings other) {
      return other != null
         && this.tokenHigh == other.tokenHigh
         && this.tokenLow == other.tokenLow
         && this.revision == other.revision
         && this.multiblock.equals(other.multiblock)
         && this.rotation == other.rotation
         && this.mirrored == other.mirrored
         && this.pinned == other.pinned
         && this.projection == other.projection
         && this.dimension == other.dimension
         && this.x == other.x
         && this.y == other.y
         && this.z == other.z
         && this.layer == other.layer;
   }

   public ProjectorSettings edit(String name, int turn, boolean mirror, boolean fixed, boolean projecting, int dimension, int x, int y, int z, int layer) {
      if (this.revision == Integer.MAX_VALUE) {
         throw new IllegalStateException("projector revision exhausted");
      } else {
         return new ProjectorSettings(this.tokenHigh, this.tokenLow, this.revision + 1, name, turn, mirror, fixed, projecting, dimension, x, y, z, layer);
      }
   }

   public NBTTagCompound write() {
      NBTTagCompound n = new NBTTagCompound();
      n.setInteger("schema", 1);
      n.setLong("tokenHigh", this.tokenHigh);
      n.setLong("tokenLow", this.tokenLow);
      n.setInteger("revision", this.revision);
      n.setString("multiblock", this.multiblock);
      n.setInteger("rotation", this.rotation);
      n.setBoolean("mirrored", this.mirrored);
      n.setBoolean("pinned", this.pinned);
      n.setBoolean("projection", this.projection);
      n.setInteger("dimension", this.dimension);
      n.setInteger("x", this.x);
      n.setInteger("y", this.y);
      n.setInteger("z", this.z);
      n.setInteger("layer", this.layer);
      return n;
   }

   public static ProjectorSettings read(NBTTagCompound n) {
      if (n != null) {
         for (Object key : n.func_150296_c()) {
            boolean known = false;

            for (String allowed : new String[]{
               "schema", "tokenHigh", "tokenLow", "revision", "multiblock", "rotation", "mirrored", "pinned", "projection", "dimension", "x", "y", "z", "layer"
            }) {
               if (allowed.equals(key)) {
                  known = true;
                  break;
               }
            }

            if (!known) {
               throw new IllegalArgumentException("unknown projector settings field " + key);
            }
         }
      }

      if (n != null && integer(n, "schema") == 1 && n.hasKey("tokenHigh", 4) && n.hasKey("tokenLow", 4) && n.hasKey("multiblock", 8)) {
         return new ProjectorSettings(
            n.getLong("tokenHigh"),
            n.getLong("tokenLow"),
            integer(n, "revision"),
            n.getString("multiblock"),
            integer(n, "rotation"),
            bool(n, "mirrored"),
            bool(n, "pinned"),
            bool(n, "projection"),
            integer(n, "dimension"),
            integer(n, "x"),
            integer(n, "y"),
            integer(n, "z"),
            integer(n, "layer")
         );
      } else {
         throw new IllegalArgumentException("projector schema");
      }
   }

   private static int integer(NBTTagCompound n, String key) {
      if (!n.hasKey(key, 3)) {
         throw new IllegalArgumentException(key);
      } else {
         return n.getInteger(key);
      }
   }

   private static boolean bool(NBTTagCompound n, String key) {
      if (n.hasKey(key, 1) && n.getByte(key) >= 0 && n.getByte(key) <= 1) {
         return n.getBoolean(key);
      } else {
         throw new IllegalArgumentException(key);
      }
   }
}
