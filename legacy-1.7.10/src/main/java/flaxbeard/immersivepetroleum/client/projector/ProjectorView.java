package flaxbeard.immersivepetroleum.client.projector;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.projector.ProjectorScan;
import flaxbeard.immersivepetroleum.common.projector.ProjectorSettings;
import flaxbeard.immersivepetroleum.common.projector.ProjectorTemplate;
import flaxbeard.immersivepetroleum.common.projector.ProjectorTransform;
import net.minecraft.world.World;

@SideOnly(Side.CLIENT)
public final class ProjectorView implements ProjectorScan.Query {
   public final World world;
   public final ProjectorTemplate template;
   public final ProjectorSettings settings;
   public final ProjectorTransform transform;
   public final int anchorX;
   public final int anchorY;
   public final int anchorZ;
   public final int[] x;
   public final int[] y;
   public final int[] z;
   public final ProjectorScan scan;
   public final boolean fixed;

   public ProjectorView(World world, ProjectorTemplate template, ProjectorSettings s, int ax, int ay, int az, boolean fixed) {
      this.world = world;
      this.template = template;
      this.settings = s;
      this.anchorX = ax;
      this.anchorY = ay;
      this.anchorZ = az;
      this.fixed = fixed;
      this.transform = new ProjectorTransform(template.sizeX, template.sizeY, template.sizeZ, s.rotation, s.mirrored);
      int count = template.cells.size();
      this.x = new int[count];
      this.y = new int[count];
      this.z = new int[count];
      this.scan = new ProjectorScan(count);

      for (int i = 0; i < count; i++) {
         ProjectorTemplate.Cell cell = template.cells.get(i);
         this.x[i] = ax + this.transform.localX(cell.x, cell.z);
         this.y[i] = ay + cell.y;
         this.z[i] = az + this.transform.localZ(cell.x, cell.z);
      }
   }

   public boolean same(World w, ProjectorTemplate t, ProjectorSettings s, int ax, int ay, int az, boolean pinned) {
      return this.world == w
         && this.template == t
         && this.fixed == pinned
         && this.anchorX == ax
         && this.anchorY == ay
         && this.anchorZ == az
         && this.settings.tokenHigh == s.tokenHigh
         && this.settings.tokenLow == s.tokenLow
         && this.settings.revision == s.revision;
   }

   @Override
   public byte check(int i) {
      if (this.y[i] >= 0 && this.y[i] < this.world.getHeight() && this.world.blockExists(this.x[i], this.y[i], this.z[i])) {
         ProjectorTemplate.Cell cell = this.template.cells.get(i);
         if (cell.matches(this.world, this.x[i], this.y[i], this.z[i])) {
            return 2;
         } else if (!cell.exactRule() && cell.candidate(this.world, this.x[i], this.y[i], this.z[i])) {
            return 5;
         } else {
            return (byte)(this.world.isAirBlock(this.x[i], this.y[i], this.z[i]) ? 1 : 3);
         }
      } else {
         return 4;
      }
   }

   public int visibleLayer() {
      if (!this.fixed) {
         return -1;
      } else if (this.settings.layer >= 0) {
         return this.settings.layer;
      } else {
         int layer = Integer.MAX_VALUE;

         for (int i = 0; i < this.scan.size(); i++) {
            if (this.scan.get(i) != 2) {
               layer = Math.min(layer, this.template.cells.get(i).y);
            }
         }

         return layer == Integer.MAX_VALUE ? -1 : layer;
      }
   }
}
