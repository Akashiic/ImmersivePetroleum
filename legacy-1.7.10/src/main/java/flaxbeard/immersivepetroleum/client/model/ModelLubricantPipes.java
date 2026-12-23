package flaxbeard.immersivepetroleum.client.model;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;

/** The pipes that lead from a lubricator into the machine */
public final class ModelLubricantPipes extends ModelBase {
   private final ModelRenderer root;

   private ModelLubricantPipes(String kind, boolean mirrored) {
      this.textureWidth = 16;
      this.textureHeight = 16;
      if (kind.equals("crusher")) {
         this.root = this.crusher();
      } else if (kind.equals("excavator")) {
         this.root = mirrored ? this.excavatorMirrored() : this.excavator();
      } else {
         this.root = mirrored ? this.pumpjackMirrored() : this.pumpjack();
      }
   }

   private static final ModelLubricantPipes[] MODELS = new ModelLubricantPipes[6];

   public static ModelLubricantPipes get(String kind, boolean mirrored) {
      int index = (kind.equals("crusher") ? 0 : (kind.equals("excavator") ? 2 : 4)) + (mirrored ? 1 : 0);
      if (MODELS[index] == null) {
         MODELS[index] = new ModelLubricantPipes(kind, mirrored);
      }

      return MODELS[index];
   }

   public void render() {
      this.root.render(0.0625F);
   }

   /** The angles are in degrees */
   private ModelRenderer pipe(
      ModelRenderer parent, float x, float y, float z, int length, float pointX, float pointY, float pointZ, float angleX, float angleY, float angleZ
   ) {
      ModelRenderer part = new ModelRenderer(this, 0, 0);
      if (length > 0) {
         part.addBox(x, y, z, length, 2, 2);
      }

      part.setRotationPoint(pointX, pointY, pointZ);
      part.rotateAngleX = (float)Math.toRadians(angleX);
      part.rotateAngleY = (float)Math.toRadians(angleY);
      part.rotateAngleZ = (float)Math.toRadians(angleZ);
      if (parent != null) {
         parent.addChild(part);
      }

      return part;
   }

   private ModelRenderer crusher() {
      ModelRenderer root = pipe(null, 20F, 8F, 9F, 12, 0F, 0F, 0F, 0F, 0F, 0F);
      pipe(root, -1F, -1F, 0F, 12, 20F, 9F, 10F, 0F, 270F, 0F);
      pipe(root, -1F, -1F, 0F, 18, 31F, 9F, -10F, 0F, 270F, 0F);
      pipe(root, 0F, -1F, -1F, 40, 30F, 10F, -10F, 0F, 0F, 90F);
      pipe(root, 31F, 8F, 5F, 1, 0F, 0F, 0F, 0F, 0F, 0F);
      pipe(root, 23F, 48F, -11F, 6, 0F, 0F, 0F, 0F, 0F, 0F);
      pipe(root, 8F, 8F, 19F, 10, 0F, 0F, 0F, 0F, 0F, 0F);
      pipe(root, -1F, -1F, 0F, 5, 8F, 9F, 17F, 0F, 270F, 0F);
      pipe(root, 0F, -1F, -1F, 14, 7F, 10F, 17F, 0F, 0F, 90F);
      return root;
   }

   private ModelRenderer excavator() {
      ModelRenderer root = pipe(null, 51F, 8F, 40F, 20, 0F, 0F, 0F, 0F, 0F, 0F);
      pipe(root, -1F, -1F, 0F, 6, 71F, 9F, 43F, 0F, 270F, 0F);
      pipe(root, -1F, -1F, 0F, 4, 53F, 9F, 43F, 0F, 270F, 0F);
      pipe(root, 0F, -1F, -1F, 6, 52F, 10F, 45F, 0F, 0F, 90F);
      pipe(root, 0F, -1F, -1F, 9, 52F, 32F, 40F, 0F, 0F, 90F);
      pipe(root, 48F, 39F, 39F, 3, 0F, 0F, 0F, 0F, 0F, 0F);
      pipe(root, 0F, -1F, -1F, 18, 52F, 16F, 49F, 0F, 0F, 90F);
      pipe(root, -1F, -1F, 0F, 4, 53F, 15F, 47F, 0F, 270F, 0F);
      pipe(root, -1F, -1F, 0F, 7, 53F, 33F, 42F, 0F, 270F, 0F);
      pipe(root, -1F, -1F, 0F, 2, 75F, 9F, 47F, 0F, 270F, 0F);
      pipe(root, 73F, 8F, 44F, 16, 0F, 0F, 0F, 0F, 0F, 0F);
      pipe(root, -1F, -1F, 0F, 4, 89F, 9F, 41F, 0F, 270F, 0F);
      return root;
   }

   private ModelRenderer excavatorMirrored() {
      ModelRenderer root = pipe(null, 51F, 8F, 6F, 20, 0F, 0F, 0F, 0F, 0F, 0F);
      pipe(root, -1F, -1F, 0F, 6, 71F, 9F, 1F, 0F, 270F, 0F);
      pipe(root, -1F, -1F, 0F, 4, 53F, 9F, 3F, 0F, 270F, 0F);
      pipe(root, 0F, -1F, -1F, 6, 52F, 10F, 3F, 0F, 0F, 90F);
      pipe(root, 0F, -1F, -1F, 9, 52F, 32F, 8F, 0F, 0F, 90F);
      pipe(root, 48F, 39F, 7F, 3, 0F, 0F, 0F, 0F, 0F, 0F);
      pipe(root, 0F, -1F, -1F, 18, 52F, 16F, -1F, 0F, 0F, 90F);
      pipe(root, -1F, -1F, 0F, 4, 53F, 15F, -1F, 0F, 270F, 0F);
      pipe(root, -1F, -1F, 0F, 7, 53F, 33F, 1F, 0F, 270F, 0F);
      pipe(root, -1F, -1F, 0F, 2, 75F, 9F, 1F, 0F, 270F, 0F);
      pipe(root, 73F, 8F, 2F, 16, 0F, 0F, 0F, 0F, 0F, 0F);
      pipe(root, -1F, -1F, 0F, 4, 89F, 9F, 5F, 0F, 270F, 0F);
      return root;
   }

   private ModelRenderer pumpjack() {
      ModelRenderer root = pipe(null, 21F, 8F, 34F, 15, 0F, 0F, 0F, 0F, 0F, 0F);
      pipe(root, -1F, -1F, 0F, 12, 23F, 9F, 37F, 0F, 270F, 0F);
      pipe(root, -1F, -1F, 0F, 13, 38F, 9F, 24F, 0F, 270F, 0F);
      pipe(root, 34F, 8F, 23F, 2, 0F, 0F, 0F, 0F, 0F, 0F);
      pipe(root, 0F, -1F, -1F, 30, 33F, 8F, 24F, 0F, 0F, 90F);
      pipe(root, 24F, 36F, 23F, 8, 0F, 0F, 0F, 0F, 0F, 0F);
      pipe(root, 39F, -1F, -1F, 9, 26F, 9.01F, 0F, 0F, 270F, 0F);
      pipe(root, 25F, 8F, 38.5F, 18, 0F, 0F, 0F, 0F, 0F, 0F);
      ModelRenderer leg = pipe(root, 0F, 0F, 0F, 0, 42.4F, 8F, 36F, -10F, -20F, -15F);
      pipe(leg, 1F, -1F, 3F, 38, 0F, 0F, 0F, 0F, 0F, 90F);
      pipe(root, 0F, 0F, 0F, 4, 53F, 43.3F, 31.7F, 0F, -30F, 0F);
      pipe(root, 0F, -2F, 0F, 6, 55F, 43.3F, 33F, 0F, 0F, 90F);
      return root;
   }

   private ModelRenderer pumpjackMirrored() {
      ModelRenderer root = pipe(null, 21F, 8F, 12F, 15, 0F, 0F, 0F, 0F, 0F, 0F);
      pipe(root, -1F, -1F, 0F, 12, 23F, 9F, 1F, 0F, 270F, 0F);
      pipe(root, -1F, -1F, 0F, 13, 38F, 9F, 13F, 0F, 270F, 0F);
      pipe(root, 34F, 8F, 23F, 2, 0F, 0F, 0F, 0F, 0F, 0F);
      pipe(root, 0F, -1F, -1F, 30, 33F, 8F, 24F, 0F, 0F, 90F);
      pipe(root, 24F, 36F, 23F, 8, 0F, 0F, 0F, 0F, 0F, 0F);
      pipe(root, 0F, -1F, -1F, 9, 26F, 9.01F, 0F, 0F, 270F, 0F);
      pipe(root, 25F, 8F, 8.5F, 18, 0F, 0F, 0F, 0F, 0F, 0F);
      ModelRenderer leg = pipe(root, 0F, 0F, 0F, 0, 42.4F, 8F, 12F, 9F, 20F, -14F);
      pipe(leg, 1F, -1F, -4F, 38, 0F, 0F, 0F, 0F, 0F, 90F);
      pipe(root, 0F, 0F, 0F, 4, 52.5F, 43.3F, 14.7F, 0F, 30F, 0F);
      pipe(root, 0F, -2F, 0F, 6, 55F, 43.3F, 13F, 0F, 0F, 90F);
      return root;
   }
}
