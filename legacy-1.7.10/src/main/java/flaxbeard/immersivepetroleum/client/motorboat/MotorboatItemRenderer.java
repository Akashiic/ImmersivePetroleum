package flaxbeard.immersivepetroleum.client.motorboat;

import flaxbeard.immersivepetroleum.common.motorboat.ItemMotorboat;
import flaxbeard.immersivepetroleum.common.motorboat.ItemMotorboatUpgrade;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.IItemRenderer.ItemRendererHelper;
import org.lwjgl.opengl.GL11;

public final class MotorboatItemRenderer implements IItemRenderer {
   public boolean handleRenderType(ItemStack stack, ItemRenderType type) {
      return type != ItemRenderType.FIRST_PERSON_MAP;
   }

   public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack stack, ItemRendererHelper helper) {
      return true;
   }

   public void renderItem(ItemRenderType type, ItemStack stack, Object... data) {
      GL11.glPushAttrib(8257);
      GL11.glPushMatrix();

      try {
         GL11.glDisable(3553);
         GL11.glDisable(2884);
         GL11.glEnable(32826);
         GL11.glScalef(0.7F, 0.7F, 0.7F);
         if (type == ItemRenderType.INVENTORY) {
            GL11.glRotatef(15.0F, 1.0F, 0.0F, 0.0F);
            GL11.glRotatef(35.0F, 0.0F, 1.0F, 0.0F);
         } else {
            GL11.glTranslatef(0.5F, 0.1F, 0.5F);
         }

         if (stack.getItem() instanceof ItemMotorboat) {
            MotorboatRenderer.draw(ItemMotorboat.readState(stack).upgradeMask(), 0.0F, 0.0F, 0.0F);
         } else if (stack.getItem() instanceof ItemMotorboatUpgrade) {
            MotorboatRenderer.drawUpgrade(((ItemMotorboatUpgrade)stack.getItem()).upgrade);
         }
      } finally {
         GL11.glPopMatrix();
         GL11.glPopAttrib();
      }
   }
}
