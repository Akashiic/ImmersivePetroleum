package flaxbeard.immersivepetroleum.client.motorboat;

import flaxbeard.immersivepetroleum.common.motorboat.EntityMotorboat;
import flaxbeard.immersivepetroleum.common.motorboat.MotorboatPhysics;
import flaxbeard.immersivepetroleum.common.motorboat.MotorboatUpgrade;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

public final class MotorboatRenderer extends Render {
   private static final double[][] HULL = hull();
   private static final double[][] PROPELLER = propeller();
   private static final EnumMap<MotorboatUpgrade, double[][]> UPGRADES = upgrades();

   public MotorboatRenderer() {
      this.shadowSize = 0.8F;
   }

   protected ResourceLocation getEntityTexture(Entity entity) {
      return null;
   }

   public void doRender(Entity entity, double x, double y, double z, float yaw, float partial) {
      EntityMotorboat boat = (EntityMotorboat)entity;
      GL11.glPushAttrib(8257);
      GL11.glPushMatrix();

      try {
         GL11.glTranslated(x, y, z);
         GL11.glRotatef(-yaw, 0.0F, 1.0F, 0.0F);
         GL11.glDisable(3553);
         GL11.glDisable(2884);
         GL11.glEnable(32826);
         int mask = 0;

         for (MotorboatUpgrade upgrade : MotorboatUpgrade.values()) {
            if (boat.hasUpgrade(upgrade)) {
               mask |= upgrade.bit();
            }
         }

         draw(
            mask,
            MotorboatPhysics.propellerLerp(boat.previousPropeller, boat.propeller, partial),
            boat.previousSteering + (boat.steering - boat.previousSteering) * partial,
            boat.emergency() ? boat.ticksExisted + partial : 0.0F
         );
         MotorboatClient.observe(boat);
      } finally {
         GL11.glPopMatrix();
         GL11.glPopAttrib();
      }
   }

   public static int quadCount(int mask) {
      int count = HULL.length + PROPELLER.length;

      for (MotorboatUpgrade upgrade : MotorboatUpgrade.values()) {
         if ((mask & upgrade.bit()) != 0) {
            count += ((double[][])UPGRADES.get(upgrade)).length;
         }
      }

      return count;
   }

   public static void draw(int mask, float angle, float steering, float paddling) {
      drawMesh(HULL);

      for (MotorboatUpgrade upgrade : MotorboatUpgrade.values()) {
         if ((mask & upgrade.bit()) != 0) {
            GL11.glPushMatrix();

            try {
               if (upgrade == MotorboatUpgrade.PADDLES && paddling > 0.0F) {
                  GL11.glTranslatef(0.0F, 0.22F, 0.0F);
                  GL11.glRotatef((float)Math.sin(paddling * 0.35) * 16.0F, 1.0F, 0.0F, 0.0F);
                  GL11.glTranslatef(0.0F, -0.22F, 0.0F);
               }

               drawMesh(UPGRADES.get(upgrade));
            } finally {
               GL11.glPopMatrix();
            }
         }
      }

      GL11.glPushMatrix();

      try {
         GL11.glTranslated(0.0, 0.05, -0.79);
         GL11.glRotatef(steering * 22.0F, 0.0F, 1.0F, 0.0F);
         GL11.glRotatef(angle, 0.0F, 0.0F, 1.0F);
         drawMesh(PROPELLER);
      } finally {
         GL11.glPopMatrix();
      }
   }

   public static void drawUpgrade(MotorboatUpgrade upgrade) {
      drawMesh(UPGRADES.get(upgrade));
   }

   private static void drawMesh(double[][] mesh) {
      Tessellator t = Tessellator.instance;
      t.startDrawingQuads();

      for (double[] q : mesh) {
         t.setColorOpaque_F((float)q[15], (float)q[16], (float)q[17]);
         t.setNormal((float)q[12], (float)q[13], (float)q[14]);

         for (int i = 0; i < 4; i++) {
            t.addVertex(q[i * 3], q[i * 3 + 1], q[i * 3 + 2]);
         }
      }

      t.draw();
   }

   private static double[][] hull() {
      List<double[]> mesh = new ArrayList<>();
      box(mesh, -0.52, 0.03, -0.68, 0.52, 0.13, 0.47, 0.31, 0.24, 0.16);
      box(mesh, -0.61, 0.13, -0.69, -0.5, 0.48, 0.45, 0.43, 0.31, 0.18);
      box(mesh, 0.5, 0.13, -0.69, 0.61, 0.48, 0.45, 0.43, 0.31, 0.18);
      box(mesh, -0.6, 0.13, -0.72, 0.6, 0.49, -0.61, 0.43, 0.31, 0.18);
      prism(
         mesh,
         new double[][]{
            {-0.61, 0.13, 0.45},
            {0.61, 0.13, 0.45},
            {0.15, 0.13, 0.8},
            {-0.15, 0.13, 0.8},
            {-0.61, 0.48, 0.45},
            {0.61, 0.48, 0.45},
            {0.15, 0.48, 0.8},
            {-0.15, 0.48, 0.8}
         },
         0.45,
         0.33,
         0.2
      );
      box(mesh, -0.48, 0.13, 0.43, 0.48, 0.43, 0.52, 0.38, 0.27, 0.15);

      for (double z : new double[]{-0.38, 0.07}) {
         box(mesh, -0.51, 0.26, z, 0.51, 0.34, z + 0.18, 0.57, 0.39, 0.21);
      }

      for (double x : new double[]{-0.63, 0.58}) {
         box(mesh, x, 0.46, -0.72, x + 0.05, 0.51, 0.48, 0.19, 0.21, 0.22);
      }

      box(mesh, -0.21, 0.3, -0.85, 0.21, 0.67, -0.61, 0.25, 0.28, 0.28);
      box(mesh, -0.18, 0.6, -0.83, 0.18, 0.72, -0.63, 0.64, 0.21, 0.13);

      for (int i = 0; i < 5; i++) {
         box(mesh, -0.215, 0.37 + i * 0.044, -0.855, 0.215, 0.388 + i * 0.044, -0.835, 0.11, 0.12, 0.13);
      }

      box(mesh, -0.055, 0.02, -0.84, 0.055, 0.4, -0.74, 0.22, 0.24, 0.25);
      box(mesh, -0.04, 0.51, -0.64, 0.04, 0.57, -0.32, 0.16, 0.17, 0.18);

      for (double x : new double[]{-0.635, 0.635}) {
         for (double z : new double[]{-0.58, -0.28, 0.02, 0.32}) {
            box(mesh, x - 0.012, 0.32, z - 0.012, x + 0.012, 0.344, z + 0.012, 0.64, 0.65, 0.62);
         }
      }

      return mesh.toArray(new double[mesh.size()][]);
   }

   private static double[][] propeller() {
      List<double[]> mesh = new ArrayList<>();
      box(mesh, -0.05, -0.05, -0.025, 0.05, 0.05, 0.04, 0.36, 0.38, 0.39);
      box(mesh, -0.25, -0.035, -0.015, 0.25, 0.035, 0.02, 0.62, 0.56, 0.35);
      box(mesh, -0.035, -0.25, -0.015, 0.035, 0.25, 0.02, 0.62, 0.56, 0.35);
      return mesh.toArray(new double[mesh.size()][]);
   }

   private static EnumMap<MotorboatUpgrade, double[][]> upgrades() {
      EnumMap<MotorboatUpgrade, double[][]> out = new EnumMap<>(MotorboatUpgrade.class);

      for (MotorboatUpgrade upgrade : MotorboatUpgrade.values()) {
         List<double[]> mesh = new ArrayList<>();
         switch (upgrade) {
            case REINFORCED_HULL:
               box(mesh, -0.64, 0.01, -0.73, 0.64, 0.12, 0.46, 0.24, 0.27, 0.29);

               for (double x : new double[]{-0.65, 0.61}) {
                  box(mesh, x, 0.1, -0.72, x + 0.04, 0.39, 0.46, 0.28, 0.31, 0.33);
               }
               break;
            case ICEBREAKER:
               for (int i = 0; i < 5; i++) {
                  double x = (i - 2) * 0.13;
                  box(mesh, x - 0.045, 0.06, 0.65 - Math.abs(i - 2) * 0.045, x + 0.045, 0.31, 0.94 - Math.abs(i - 2) * 0.07, 0.62, 0.64, 0.64);
               }

               box(mesh, -0.44, 0.24, 0.52, 0.44, 0.3, 0.72, 0.35, 0.38, 0.39);
               break;
            case TANK:
               box(mesh, -0.42, 0.15, -0.6, -0.08, 0.56, -0.39, 0.51, 0.21, 0.13);
               box(mesh, -0.33, 0.56, -0.53, -0.2, 0.6, -0.43, 0.17, 0.18, 0.19);

               for (double x : new double[]{-0.39, -0.14}) {
                  box(mesh, x, 0.16, -0.61, x + 0.035, 0.55, -0.38, 0.17, 0.19, 0.2);
               }
               break;
            case RUDDERS:
               for (double x : new double[]{-0.48, 0.41}) {
                  box(mesh, x, -0.22, -0.82, x + 0.07, 0.33, -0.6, 0.43, 0.46, 0.48);
               }
               break;
            case PADDLES:
               for (double x : new double[]{-0.83, 0.79}) {
                  box(mesh, x, 0.28, -0.4, x + 0.04, 0.32, 0.58, 0.45, 0.29, 0.14);
                  box(mesh, x - 0.06, 0.26, 0.42, x + 0.1, 0.34, 0.73, 0.57, 0.39, 0.21);
               }
               break;
            default:
               throw new AssertionError(upgrade);
         }

         out.put(upgrade, mesh.toArray(new double[mesh.size()][]));
      }

      return out;
   }

   private static void box(List<double[]> mesh, double x0, double y0, double z0, double x1, double y1, double z1, double r, double g, double b) {
      prism(mesh, new double[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}, {x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}}, r, g, b);
   }

   private static void prism(List<double[]> mesh, double[][] vertices, double r, double g, double b) {
      int[][] faces = new int[][]{{0, 3, 2, 1}, {4, 5, 6, 7}, {0, 1, 5, 4}, {3, 7, 6, 2}, {0, 4, 7, 3}, {1, 2, 6, 5}};

      for (int[] indices : faces) {
         double[] q = new double[18];

         for (int i = 0; i < 4; i++) {
            System.arraycopy(vertices[indices[i]], 0, q, i * 3, 3);
         }

         double ax = q[3] - q[0];
         double ay = q[4] - q[1];
         double az = q[5] - q[2];
         double bx = q[6] - q[0];
         double by = q[7] - q[1];
         double bz = q[8] - q[2];
         double nx = ay * bz - az * by;
         double ny = az * bx - ax * bz;
         double nz = ax * by - ay * bx;
         double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
         q[12] = nx / length;
         q[13] = ny / length;
         q[14] = nz / length;
         q[15] = r;
         q[16] = g;
         q[17] = b;
         mesh.add(q);
      }
   }

   public static final class Seat extends Render {
      public void doRender(Entity entity, double x, double y, double z, float yaw, float partial) {
      }

      protected ResourceLocation getEntityTexture(Entity entity) {
         return null;
      }
   }
}
