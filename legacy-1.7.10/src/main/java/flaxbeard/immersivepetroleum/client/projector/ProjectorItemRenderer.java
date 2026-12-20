package flaxbeard.immersivepetroleum.client.projector;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.client.render.obj.IPObjRender;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.IItemRenderer.ItemRendererHelper;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/** Projector item drawn with the upstream model (models/item/projector.obj, texture projectors/projector.png). */
@SideOnly(Side.CLIENT)
public final class ProjectorItemRenderer implements IItemRenderer {
   private static final String MODEL = "item/projector.obj";
   private static final ResourceLocation TEXTURE = IPObjRender.texture("projectors/projector.png");
   // Centre of the model's bounding box (x -0.4375..0.15625, y -0.25..0.15625, z -0.4375..0.4375).
   private static final double CX = -0.140625;
   private static final double CY = -0.046875;

   public boolean handleRenderType(ItemStack item, ItemRenderType type) {
      return type != ItemRenderType.FIRST_PERSON_MAP;
   }

   public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper) {
      return true;
   }

   public void renderItem(ItemRenderType type, ItemStack item, Object... data) {
      GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_POLYGON_BIT);
      GL11.glPushMatrix();

      try {
         GL11.glEnable(GL12.GL_RESCALE_NORMAL);
         GL11.glDisable(GL11.GL_CULL_FACE);
         switch (type) {
            case EQUIPPED_FIRST_PERSON:
               // Held in front of the camera, lens pointing away from the player.
               GL11.glTranslated(0.7, 0.7, 0.5);
               GL11.glScaled(0.8, 0.8, 0.8);
               break;
            case EQUIPPED:
               GL11.glTranslated(0.55, 0.45, 0.5);
               GL11.glRotatef(-90.0F, 0.0F, 1.0F, 0.0F);
               GL11.glScaled(0.9, 0.9, 0.9);
               break;
            case INVENTORY:
               GL11.glRotatef(-90.0F, 0.0F, 1.0F, 0.0F);
               GL11.glScaled(1.5, 1.5, 1.5);
               break;
            default:
               GL11.glScaled(0.8, 0.8, 0.8);
               break;
         }

         GL11.glTranslated(-CX, -CY, 0.0);
         IPObjRender.bind(TEXTURE);
         IPObjRender.model(MODEL).renderAll();
      } finally {
         GL11.glPopMatrix();
         GL11.glPopAttrib();
      }
   }
}
