package flaxbeard.immersivepetroleum.client.lubrication;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.world.World;

@SideOnly(Side.CLIENT)
public final class EntityLubricantDrop extends EntityFX {
   public EntityLubricantDrop(World world, double x, double y, double z) {
      super(world, x, y, z, 0.0, 0.0, 0.0);
      this.motionX = 0.0;
      this.motionY = -0.01;
      this.motionZ = 0.0;
      this.particleGravity = 0.3F;
      this.particleScale = 0.35F;
      this.particleRed = 0.85F;
      this.particleGreen = 0.7F;
      this.particleBlue = 0.16F;
      this.particleMaxAge = 35;
      this.setParticleTextureIndex(113);
   }

   public void onUpdate() {
      super.onUpdate();
      this.particleRed = 0.85F;
      this.particleGreen = 0.7F;
      this.particleBlue = 0.16F;
      if (this.onGround) {
         this.setDead();
      }
   }
}
