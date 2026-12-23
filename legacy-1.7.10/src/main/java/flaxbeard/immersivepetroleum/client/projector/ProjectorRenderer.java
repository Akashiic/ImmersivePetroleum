package flaxbeard.immersivepetroleum.client.projector;

import blusunrize.immersiveengineering.common.IEContent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.projector.ProjectorTemplate;
import flaxbeard.immersivepetroleum.common.projector.ProjectorTransform;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GLContext;

@SideOnly(Side.CLIENT)
public final class ProjectorRenderer {
   private static final Map<Block, Map<Integer, Integer>> MODELS = new IdentityHashMap<>();
   private static final RenderBlocks BLOCKS = new RenderBlocks();

   private ProjectorRenderer() {
   }

   public static void clear() {
      for (Map<Integer, Integer> byMeta : MODELS.values()) {
         for (Integer list : byMeta.values()) {
            if (list > 0) {
               GLAllocation.deleteDisplayLists(list);
            }
         }
      }

      MODELS.clear();
   }

   public static void render(ProjectorView view, double cameraX, double cameraY, double cameraZ, ItemStack held) {
      int layer = view.visibleLayer();
      GL11.glPushAttrib(287045);
      GL11.glPushMatrix();

      try {
         GL11.glTranslated(-cameraX, -cameraY, -cameraZ);
         GL11.glDisable(2896);
         GL11.glDisable(2884);
         GL11.glEnable(3042);
         GL11.glDepthMask(false);
         GL11.glLineWidth(1.5F);
         Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
         boolean constant = GLContext.getCapabilities().OpenGL14;
         if (constant) {
            GL14.glBlendColor(0.18F, 0.42F, 0.55F, 0.45F);
            GL11.glBlendFunc(32769, 32772);
         } else {
            GL11.glBlendFunc(770, 771);
         }

         for (int i = 0; i < view.template.cells.size(); i++) {
            ProjectorTemplate.Cell cell = view.template.cells.get(i);
            if (layer < 0 || cell.y == layer) {
               byte state = view.fixed ? view.scan.get(i) : 1;
               if (state == 1 || !view.fixed) {
                  GL11.glPushMatrix();

                  try {
                     GL11.glTranslated(view.x[i] + 0.5, view.y[i] + 0.5, view.z[i] + 0.5);
                     GL11.glScaled(0.99, 0.99, 0.99);
                     drawModel(cell);
                  } finally {
                     GL11.glPopMatrix();
                  }
               }
            }
         }

         GL11.glDisable(3553);
         GL11.glBlendFunc(770, 771);
         GL11.glBegin(1);

         for (int ix = 0; ix < view.template.cells.size(); ix++) {
            ProjectorTemplate.Cell cell = view.template.cells.get(ix);
            if (layer < 0 || cell.y == layer) {
               byte state = view.fixed ? view.scan.get(ix) : 1;
               if (state == 2) {
                  GL11.glColor4f(0.2F, 1.0F, 0.45F, 0.65F);
               } else if (state == 3) {
                  GL11.glColor4f(1.0F, 0.18F, 0.16F, 0.95F);
               } else if (state == 5) {
                  GL11.glColor4f(1.0F, 0.72F, 0.2F, 0.8F);
               } else if (state == 0 || state == 4) {
                  GL11.glColor4f(0.73F, 0.43F, 1.0F, 0.7F);
               } else if (cell.heldMatches(held)) {
                  GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
               } else {
                  GL11.glColor4f(0.25F, 0.8F, 1.0F, 0.42F);
               }

               edges(view.x[ix] - 0.005, view.y[ix] - 0.005, view.z[ix] - 0.005, view.x[ix] + 1.005, view.y[ix] + 1.005, view.z[ix] + 1.005);
            }
         }

         GL11.glEnd();
         if (view.fixed && view.scan.complete()) {
            GL11.glLineWidth(3.0F);
            GL11.glColor4f(0.2F, 1.0F, 0.3F, 0.9F);
            GL11.glBegin(1);
            edges(
               view.anchorX - view.transform.width() / 2,
               view.anchorY,
               view.anchorZ - view.transform.depth() / 2,
               view.anchorX - view.transform.width() / 2 + view.transform.width(),
               view.anchorY + view.template.sizeY,
               view.anchorZ - view.transform.depth() / 2 + view.transform.depth()
            );
            GL11.glEnd();
         }
      } finally {
         GL11.glPopMatrix();
         GL11.glPopAttrib();
      }
   }

   public static void preview(ProjectorTemplate template, int rotation, boolean mirror, int layer) {
      ProjectorTransform transform = new ProjectorTransform(template.sizeX, template.sizeY, template.sizeZ, rotation, mirror);
      GL11.glPushAttrib(270401);
      GL11.glPushMatrix();

      try {
         Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
         GL11.glDisable(2884);
         GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);

         for (ProjectorTemplate.Cell cell : template.cells) {
            if (layer < 0 || cell.y <= layer) {
               GL11.glPushMatrix();

               try {
                  GL11.glTranslated(transform.localX(cell.x, cell.z) + 0.5, cell.y + 0.5 - template.sizeY / 2.0, transform.localZ(cell.x, cell.z) + 0.5);
                  drawModel(cell);
               } finally {
                  GL11.glPopMatrix();
               }
            }
         }
      } finally {
         GL11.glPopMatrix();
         GL11.glPopAttrib();
      }
   }

   private static void drawModel(ProjectorTemplate.Cell cell) {
      Block block = cell.block;
      if (block != null && block != Blocks.air) {
         Map<Integer, Integer> byMeta = MODELS.get(block);
         if (byMeta == null) {
            byMeta = new HashMap<>();
            MODELS.put(block, byMeta);
         }

         Integer list = byMeta.get(cell.worldMeta);
         if (list == null) {
            int built = GLAllocation.generateDisplayLists(1);
            GL11.glNewList(built, 4864);
            GL11.glPushMatrix();
            GL11.glPushAttrib(8257);

            try {
               if (cell.exactRule() && block == IEContent.blockScaffoldingSlabs) {
                  GL11.glTranslated(0.0, 0.5, 0.0);
               }

               BLOCKS.renderBlockAsItem(block, cell.worldMeta, 1.0F);
            } finally {
               GL11.glPopAttrib();
               GL11.glPopMatrix();
               GL11.glEndList();
            }

            list = built;
            byMeta.put(cell.worldMeta, list);
         }

         GL11.glCallList(list);
      }
   }

   private static void edges(double x0, double y0, double z0, double x1, double y1, double z1) {
      line(x0, y0, z0, x1, y0, z0);
      line(x1, y0, z0, x1, y0, z1);
      line(x1, y0, z1, x0, y0, z1);
      line(x0, y0, z1, x0, y0, z0);
      line(x0, y1, z0, x1, y1, z0);
      line(x1, y1, z0, x1, y1, z1);
      line(x1, y1, z1, x0, y1, z1);
      line(x0, y1, z1, x0, y1, z0);
      line(x0, y0, z0, x0, y1, z0);
      line(x1, y0, z0, x1, y1, z0);
      line(x1, y0, z1, x1, y1, z1);
      line(x0, y0, z1, x0, y1, z1);
   }

   private static void line(double a, double b, double c, double x, double y, double z) {
      GL11.glVertex3d(a, b, c);
      GL11.glVertex3d(x, y, z);
   }
}
