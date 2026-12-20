package flaxbeard.immersivepetroleum.client.model;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.util.MathHelper;

/**
 * 1.7.10 port of the upstream pumpjack armature ({@code ModelPumpjack}): walking beam, horse head,
 * crank arms with counterweights, pitman rods and the polished rod. Units are pixels (1/16 block)
 * in the upstream renderer frame; {@code TileRenderPumpjack} maps that frame onto the template.
 */
@SideOnly(Side.CLIENT)
public final class ModelPumpjackArm extends ModelBase {
   private final ModelRenderer origin;
   private final ModelRenderer arm;
   private final ModelRenderer swingy;
   private final ModelRenderer connector;
   private final ModelRenderer wellConnector;
   private final ModelRenderer wellConnector2;

   public ModelPumpjackArm() {
      this.textureWidth = 190;
      this.textureHeight = 58;
      this.origin = new ModelRenderer(this, 0, 0);
      this.origin.addBox(0.0F, 0.0F, 0.0F, 1, 1, 1);
      this.arm = new ModelRenderer(this, 0, 40);
      this.arm.addBox(-40.0F, 0.0F, -4.0F, 70, 10, 8);
      this.arm.setRotationPoint(56.0F, 48.0F, 24.0F);
      this.origin.addChild(this.arm);
      ModelRenderer head = new ModelRenderer(this, 0, 0);
      head.addBox(30.0F, -15.0F, -5.0F, 12, 30, 10);
      this.arm.addChild(head);
      ModelRenderer barBack = new ModelRenderer(this, 138, 0);
      barBack.addBox(-35.0F, 3.0F, -11.0F, 4, 4, 22);
      this.arm.addChild(barBack);
      this.swingy = new ModelRenderer(this, 44, 14);
      this.swingy.addBox(-4.0F, -2.0F, -14.0F, 8, 10, 4);
      this.swingy.setRotationPoint(24.0F, 30.0F, 30.0F);
      this.origin.addChild(this.swingy);
      ModelRenderer swingy2 = new ModelRenderer(this, 44, 14);
      swingy2.addBox(-4.0F, -2.0F, -2.0F, 8, 10, 4);
      this.swingy.addChild(swingy2);
      ModelRenderer counter = new ModelRenderer(this, 44, 0);
      counter.addBox(-12.0F, 8.0F, -14.0F, 24, 10, 4);
      this.swingy.addChild(counter);
      ModelRenderer counter2 = new ModelRenderer(this, 44, 0);
      counter2.addBox(-12.0F, 8.0F, -2.0F, 24, 10, 4);
      this.swingy.addChild(counter2);
      this.connector = new ModelRenderer(this, 108, 0);
      this.connector.addBox(-1.0F, -1.0F, -12.0F, 2, 24, 2);
      this.origin.addChild(this.connector);
      ModelRenderer connector2 = new ModelRenderer(this, 100, 0);
      connector2.addBox(-1.0F, -1.0F, 6.0F, 2, 24, 2);
      this.connector.addChild(connector2);
      this.wellConnector = new ModelRenderer(this, 108, 0);
      this.wellConnector.addBox(-1.0F, 0.0F, -1.0F, 2, 30, 2);
      this.origin.addChild(this.wellConnector);
      this.wellConnector2 = new ModelRenderer(this, 108, 0);
      this.wellConnector2.addBox(-1.0F, 0.0F, -1.0F, 2, 16, 2);
      this.origin.addChild(this.wellConnector2);
   }

   /** @param ticks animation ticks, already scaled the same way as upstream (1.5 * activeTicks). */
   public void render(float ticks) {
      this.arm.rotateAngleZ = (float)Math.toRadians(15.0 * Math.sin(ticks / 25.0F));
      this.swingy.rotateAngleZ = (float)(2.0 * (Math.PI / 4.0) + ticks / 25.0F);
      float dist = 8.5F;
      float sin = MathHelper.sin(this.swingy.rotateAngleZ);
      float cos = MathHelper.cos(this.swingy.rotateAngleZ);
      float x = 24.0F - dist * sin;
      float y = 30.0F + dist * cos;
      float sin2 = MathHelper.sin(this.arm.rotateAngleZ);
      float cos2 = MathHelper.cos(this.arm.rotateAngleZ);
      float w = 33.0F;
      float h = 4.0F;
      float tx = 56.0F + w * -cos2 - h * sin2;
      float ty = 48.0F + w * -sin2 + h * cos2;
      this.connector.setRotationPoint(x, y, 26.0F);
      this.connector.rotateAngleZ = (float)(3.0 * (Math.PI / 2.0) + Math.atan2(ty - y, tx - x));
      float w2 = -34.0F;
      float h2 = -13.0F;
      float x2 = w2 * -cos2 - h2 * sin2;
      float y2 = w2 * -sin2 + h2 * cos2;
      float tx2 = 32.0F;
      float ty2 = -32.0F;
      this.wellConnector.setRotationPoint(56.0F + x2, 48.0F + y2, 24.0F);
      this.wellConnector2.setRotationPoint(56.0F + x2, 48.0F + y2, 24.0F);
      float zRot = (float)(3.0 * (Math.PI / 2.0) + Math.atan2(ty2 - y2, tx2 - x2));
      this.wellConnector.rotateAngleZ = zRot;
      this.wellConnector2.rotateAngleZ = zRot;
      double length = Math.sqrt((tx2 - x2) * (tx2 - x2) + (ty2 - y2) * (ty2 - y2));
      this.wellConnector.showModel = true;
      this.wellConnector2.showModel = length > 16.0;
      this.origin.render(0.0625F);
   }
}
