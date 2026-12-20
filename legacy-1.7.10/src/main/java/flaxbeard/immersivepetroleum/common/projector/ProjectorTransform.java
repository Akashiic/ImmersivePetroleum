package flaxbeard.immersivepetroleum.common.projector;

public final class ProjectorTransform {
   public final int sizeX;
   public final int sizeY;
   public final int sizeZ;
   public final int rotation;
   public final boolean mirror;

   public ProjectorTransform(int x, int y, int z, int rotation, boolean mirror) {
      if (x >= 1 && y >= 1 && z >= 1 && rotation >= 0 && rotation <= 3) {
         this.sizeX = x;
         this.sizeY = y;
         this.sizeZ = z;
         this.rotation = rotation;
         this.mirror = mirror;
      } else {
         throw new IllegalArgumentException("projection bounds");
      }
   }

   public int width() {
      return (this.rotation & 1) == 0 ? this.sizeX : this.sizeZ;
   }

   public int depth() {
      return (this.rotation & 1) == 0 ? this.sizeZ : this.sizeX;
   }

   public int localX(int x, int z) {
      int mx = this.mirror ? this.sizeX - 1 - x : x;
      return (this.rotation == 0 ? mx : (this.rotation == 1 ? this.sizeZ - 1 - z : (this.rotation == 2 ? this.sizeX - 1 - mx : z))) - this.width() / 2;
   }

   public int localZ(int x, int z) {
      int mx = this.mirror ? this.sizeX - 1 - x : x;
      return (this.rotation == 0 ? z : (this.rotation == 1 ? mx : (this.rotation == 2 ? this.sizeZ - 1 - z : this.sizeX - 1 - mx))) - this.depth() / 2;
   }

   public int alignX(int hitX, int playerFacing) {
      return playerFacing == 5 ? hitX + this.width() / 2 : (playerFacing == 4 ? hitX - this.width() / 2 + ((this.width() & 1) == 0 ? 1 : 0) : hitX);
   }

   public int alignZ(int hitZ, int playerFacing) {
      return playerFacing == 3 ? hitZ + this.depth() / 2 : (playerFacing == 2 ? hitZ - this.depth() / 2 + ((this.depth() & 1) == 0 ? 1 : 0) : hitZ);
   }
}
