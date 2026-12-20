package flaxbeard.immersivepetroleum.client.derrick;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDerrick;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

/** Client effects of a running derrick, as upstream DerrickLogic.tickClient: rock chips while drilling and a fluid fountain while spilling. */
@SideOnly(Side.CLIENT)
public final class DerrickClient {
   private static final Block[] DRILL_DEBRIS = new Block[]{Blocks.stone, Blocks.cobblestone, Blocks.gravel, Blocks.sand, Blocks.dirt, Blocks.hardened_clay};

   private DerrickClient() {
   }

   public static void tick(TileEntityDerrick derrick, boolean drilling, boolean spilling, String spilledFluid) {
      World world = derrick.getWorldObj();
      if (world == null || Minecraft.getMinecraft().gameSettings.particleSetting == 2) {
         return;
      }

      Random random = world.rand;
      double x = derrick.xCoord + 0.5;
      double z = derrick.zCoord + 0.5;
      if (drilling) {
         Block block = DRILL_DEBRIS[random.nextInt(DRILL_DEBRIS.length)];
         String name = "blockcrack_" + Block.getIdFromBlock(block) + "_0";
         for (int i = 0; i < 5; i++) {
            // Upstream velocities are in ticks of 1/20 block; vanilla block particles scale motion by ~0.4 on spawn.
            double xa = (random.nextFloat() - 0.5F) * 0.5F;
            double ya = 0.5F;
            double za = (random.nextFloat() - 0.5F) * 0.5F;
            world.spawnParticle(name, x, derrick.yCoord + 1.0, z, xa, ya, za);
         }
      }

      if (spilling && spilledFluid != null && !spilledFluid.isEmpty()) {
         Fluid fluid = FluidRegistry.getFluid(spilledFluid);
         if (fluid != null && fluid.getStillIcon() != null) {
            for (int i = 0; i < 5; i++) {
               double xa = (random.nextFloat() - 0.5F) / 2.0F;
               double ya = 0.25F + (0.5F + random.nextFloat() * 0.25F) * 0.5F;
               double za = (random.nextFloat() - 0.5F) / 2.0F;
               double px = x + (random.nextFloat() - 0.5F) * 0.5F;
               double pz = z + (random.nextFloat() - 0.5F) * 0.5F;
               Minecraft.getMinecraft().effectRenderer.addEffect(new FluidDrop(world, px, derrick.yCoord + 1.25, pz, xa, ya, za, fluid));
            }
         }
      }
   }

   /** A fluid-textured droplet, like upstream FluidParticleData. */
   static final class FluidDrop extends EntityFX {
      FluidDrop(World world, double x, double y, double z, double xa, double ya, double za, Fluid fluid) {
         super(world, x, y, z, 0.0, 0.0, 0.0);
         this.motionX = xa;
         this.motionY = ya;
         this.motionZ = za;
         this.particleGravity = 1.0F;
         this.particleScale = 1.0F + this.rand.nextFloat();
         this.particleMaxAge = 40 + this.rand.nextInt(20);
         IIcon icon = fluid.getStillIcon();
         this.setParticleIcon(icon);
         int color = fluid.getColor();
         this.particleRed = (color >> 16 & 255) / 255.0F;
         this.particleGreen = (color >> 8 & 255) / 255.0F;
         this.particleBlue = (color & 255) / 255.0F;
      }

      @Override
      public int getFXLayer() {
         return 1;
      }

      @Override
      public void onUpdate() {
         super.onUpdate();
         if (this.onGround) {
            this.setDead();
         }
      }
   }
}
