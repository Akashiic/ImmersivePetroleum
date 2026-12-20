package flaxbeard.immersivepetroleum.client.flarestack;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

@SideOnly(Side.CLIENT)
public final class FlareFireParticle extends EntityFX {
   /** Upstream flare_0..6 frames, stitched into the block atlas by PetroleumFluidIcons. */
   public static final IIcon[] FLARE = new IIcon[7];
   /** Upstream plays 7 flare frames then 12 smoke frames over 60 ticks; the flame is the first 24. */
   private static final int FLAME_TICKS = 24;
   private final boolean flame;
   private final double rise;
   private final float turn;
   private final float gray;
   private float angle;
   private float previousAngle;

   public FlareFireParticle(World world, double x, double y, double z, double rise) {
      this(world, x, y, z, rise, FLARE[0] != null);
   }

   private FlareFireParticle(World world, double x, double y, double z, double rise, boolean flame) {
      super(world, x, y, z, 0.0, 0.0, 0.0);
      this.flame = flame;
      this.rise = rise;
      this.motionX = this.motionY = this.motionZ = 0.0;
      this.noClip = true;
      this.particleMaxAge = 60;
      this.particleScale = 2.5F;
      this.turn = 0.25F * (this.rand.nextFloat() - 0.5F);
      this.gray = this.rand.nextFloat() * 0.4F;
      this.angle = this.rand.nextFloat() * (float) (Math.PI * 2);
      if (flame) {
         this.particleIcon = FLARE[0];
      } else {
         this.setParticleTextureIndex(48);
      }
   }

   public int getFXLayer() {
      return this.flame ? 1 : 0;
   }

   /** Continues a flame as the smoke tail on the vanilla particle sheet. */
   private FlareFireParticle smokeFrom() {
      FlareFireParticle smoke = new FlareFireParticle(this.worldObj, this.posX, this.posY, this.posZ, this.rise, false);
      smoke.particleAge = this.particleAge;
      smoke.angle = this.angle;
      smoke.previousAngle = this.previousAngle;
      smoke.prevPosX = this.prevPosX;
      smoke.prevPosY = this.prevPosY;
      smoke.prevPosZ = this.prevPosZ;
      return smoke;
   }

   public void onUpdate() {
      this.prevPosX = this.posX;
      this.prevPosY = this.posY;
      this.prevPosZ = this.posZ;
      this.previousAngle = this.angle;
      if (this.particleAge++ >= this.particleMaxAge) {
         this.setDead();
      } else {
         float fraction = (float)this.particleAge / this.particleMaxAge;
         this.angle = this.angle + this.turn;
         if (this.flame) {
            if (this.particleAge >= FLAME_TICKS) {
               this.setDead();
               Minecraft.getMinecraft().effectRenderer.addEffect(this.smokeFrom());
               return;
            }
            this.particleIcon = FLARE[Math.min(6, this.particleAge * 18 / this.particleMaxAge)];
         } else if (this.particleAge >= FLAME_TICKS) {
            this.setParticleTextureIndex(Math.max(0, 7 - (this.particleAge - 24) * 8 / 36));
            this.setRBGColorF(this.gray, this.gray, this.gray);
            this.particleAlpha = Math.min(1.0F, (60 - this.particleAge) / 10.0F);
         }

         this.setPosition(
            this.posX + FlarestackClient.windX(this.worldObj) * fraction,
            this.posY + this.rise * (1.0F - fraction),
            this.posZ + FlarestackClient.windZ(this.worldObj) * fraction
         );
      }
   }

   public int getBrightnessForRender(float partial) {
      return this.particleAge < 24 ? 15728880 : super.getBrightnessForRender(partial);
   }

   public void renderParticle(Tessellator t, float partial, float rx, float rz, float ryz, float rxy, float rxz) {
      float u0 = this.particleTextureIndexX / 16.0F;
      float u1 = u0 + 0.0624375F;
      float v0 = this.particleTextureIndexY / 16.0F;
      float v1 = v0 + 0.0624375F;
      if (this.flame && this.particleIcon != null) {
         u0 = this.particleIcon.getMinU();
         u1 = this.particleIcon.getMaxU();
         v0 = this.particleIcon.getMinV();
         v1 = this.particleIcon.getMaxV();
      }
      double x = this.prevPosX + (this.posX - this.prevPosX) * partial - interpPosX;
      double y = this.prevPosY + (this.posY - this.prevPosY) * partial - interpPosY;
      double z = this.prevPosZ + (this.posZ - this.prevPosZ) * partial - interpPosZ;
      double rotation = this.previousAngle + (this.angle - this.previousAngle) * partial;
      double c = Math.cos(rotation) * 0.25;
      double s = Math.sin(rotation) * 0.25;
      t.setColorRGBA_F(this.particleRed, this.particleGreen, this.particleBlue, this.particleAlpha);
      vertex(t, x, y, z, -c + s, -s - c, rx, rz, ryz, rxy, rxz, u1, v1);
      vertex(t, x, y, z, -c - s, -s + c, rx, rz, ryz, rxy, rxz, u1, v0);
      vertex(t, x, y, z, c - s, s + c, rx, rz, ryz, rxy, rxz, u0, v0);
      vertex(t, x, y, z, c + s, s - c, rx, rz, ryz, rxy, rxz, u0, v1);
   }

   private static void vertex(
      Tessellator t, double x, double y, double z, double a, double b, float rx, float rz, float ryz, float rxy, float rxz, double u, double v
   ) {
      t.addVertexWithUV(x + rx * a + rxy * b, y + rz * b, z + ryz * a + rxz * b, u, v);
   }
}
