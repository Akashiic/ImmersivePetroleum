package flaxbeard.immersivepetroleum.common.fluids.world;

import blusunrize.immersiveengineering.common.util.IEPotions;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluid;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluidSpec;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.potion.Potion;
import net.minecraft.util.IIcon;
import net.minecraft.util.Vec3;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.BlockFluidClassic;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class BlockPetroleumFluid extends BlockFluidClassic {
   private final PetroleumFluidSpec spec;
   private final boolean napalm;

   BlockPetroleumFluid(PetroleumFluid fluid) {
      super(fluid, Material.water);
      this.spec = fluid.getSpec();
      this.napalm = "napalm".equals(this.spec.getRegistryName());
      this.setBlockName("immersivepetroleum." + this.spec.getRegistryName() + "Fluid");
      this.setHardness(100.0F);
      this.setResistance(100.0F);
      this.setTickRate(this.spec.getModernTickDelay());
      this.setQuantaPerBlock(8);
      this.setRenderPass(1);
   }

   public String fluidName() {
      return this.spec.getRegistryName();
   }

   public void updateTick(World world, int x, int y, int z, Random random) {
      if (!world.isRemote && world.blockExists(x, y, z) && world.getBlock(x, y, z) == this) {
         if (!this.napalm || !this.igniteFromNeighbor(world, x, y, z)) {
            if (!world.checkChunksExist(x - 6, Math.max(0, y - 1), z - 6, x + 6, Math.min(255, y + 1), z + 6)) {
               world.scheduleBlockUpdate(x, y, z, this, this.tickRate(world));
            } else {
               super.updateTick(world, x, y, z, random);
            }
         }
      }
   }

   public void onBlockAdded(World world, int x, int y, int z) {
      super.onBlockAdded(world, x, y, z);
      if (this.napalm && !world.isRemote && this.hasAdjacentFire(world, x, y, z)) {
         world.scheduleBlockUpdate(x, y, z, this, 1);
      }
   }

   public void onNeighborBlockChange(World world, int x, int y, int z, Block changed) {
      super.onNeighborBlockChange(world, x, y, z, changed);
      if (this.napalm && !world.isRemote && this.hasAdjacentFire(world, x, y, z)) {
         world.scheduleBlockUpdate(x, y, z, this, 1);
      }
   }

   private boolean hasAdjacentFire(World world, int x, int y, int z) {
      for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
         int nx = x + side.offsetX;
         int ny = y + side.offsetY;
         int nz = z + side.offsetZ;
         if (world.blockExists(nx, ny, nz) && world.getBlock(nx, ny, nz) == Blocks.fire) {
            return true;
         }
      }

      return false;
   }

   private boolean igniteFromNeighbor(World world, int x, int y, int z) {
      if (!this.hasAdjacentFire(world, x, y, z)) {
         return false;
      } else if (!world.setBlock(x, y, z, Blocks.fire, 0, 2)) {
         return false;
      } else {
         for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            int nx = x + side.offsetX;
            int ny = y + side.offsetY;
            int nz = z + side.offsetZ;
            if (world.blockExists(nx, ny, nz) && world.getBlock(nx, ny, nz) == this) {
               world.scheduleBlockUpdate(nx, ny, nz, this, 1);
            }
         }

         return true;
      }
   }

   public void onEntityCollidedWithBlock(World world, int x, int y, int z, Entity entity) {
      String name = this.fluidName();
      boolean acetaldehyde = "acetaldehyde".equals(name);
      Potion potion = acetaldehyde ? Potion.confusion : ("lubricant".equals(name) ? IEPotions.slippery : IEPotions.flammable);
      int duration = acetaldehyde
         ? 70
         : (
            "crudeoil".equals(name) || "lubricant".equals(name)
               ? 100
               : (
                  "diesel".equals(name) || "diesel_sulfur".equals(name)
                     ? 40
                     : ("napalm".equals(name) ? 140 : (!"gasoline".equals(name) && !"kerosene".equals(name) && !"naphtha".equals(name) ? 0 : 120))
               )
         );
      int amplifier = acetaldehyde ? 0 : (duration >= 120 ? 2 : 1);
      PetroleumFluidContact.apply(world, entity, this.spec.getModernEntitySlowdown(), duration == 0 ? null : potion, duration, amplifier);
   }

   public boolean canDisplace(IBlockAccess world, int x, int y, int z) {
      return world instanceof World && !((World)world).blockExists(x, y, z)
         ? false
         : world.getTileEntity(x, y, z) == null && super.canDisplace(world, x, y, z);
   }

   public boolean displaceIfPossible(World world, int x, int y, int z) {
      return world.blockExists(x, y, z) && world.getTileEntity(x, y, z) == null && super.displaceIfPossible(world, x, y, z);
   }

   public Vec3 getFlowVector(IBlockAccess world, int x, int y, int z) {
      return world instanceof World && !((World)world).checkChunksExist(x - 1, Math.max(0, y - 1), z - 1, x + 1, Math.min(255, y + 1), z + 1)
         ? Vec3.createVectorHelper(0.0, 0.0, 0.0)
         : super.getFlowVector(world, x, y, z);
   }

   public boolean canDrain(World world, int x, int y, int z) {
      return world != null
         && world.blockExists(x, y, z)
         && world.getBlock(x, y, z) == this
         && world.getBlockMetadata(x, y, z) == 0
         && world.getTileEntity(x, y, z) == null;
   }

   public FluidStack drain(World world, int x, int y, int z, boolean doDrain) {
      if (this.canDrain(world, x, y, z) && (!doDrain || !world.isRemote)) {
         if (doDrain) {
            try {
               if (!world.setBlockToAir(x, y, z)) {
                  return null;
               }
            } catch (RuntimeException var7) {
               ImmersivePetroleum.logger.error("Petroleum source removal callback failed at {},{},{}: {}", new Object[]{x, y, z, var7.toString()});
               if (world.getBlock(x, y, z) == this && world.getBlockMetadata(x, y, z) == 0) {
                  return null;
               }
            }
         }

         return new FluidStack(FluidRegistry.getFluid(this.fluidName()), 1000);
      } else {
         return null;
      }
   }

   @SideOnly(Side.CLIENT)
   public void registerBlockIcons(IIconRegister register) {
   }

   @SideOnly(Side.CLIENT)
   public IIcon getIcon(int side, int meta) {
      Fluid fluid = this.getFluid();
      IIcon still = fluid == null ? null : fluid.getStillIcon();
      IIcon flow = fluid == null ? null : fluid.getFlowingIcon();
      return side != 0 && side != 1 ? (flow != null ? flow : FluidRegistry.WATER.getFlowingIcon()) : (still != null ? still : FluidRegistry.WATER.getStillIcon());
   }

   @SideOnly(Side.CLIENT)
   public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
      return this.getRenderColor(0);
   }

   @SideOnly(Side.CLIENT)
   public int getRenderColor(int meta) {
      Fluid fluid = this.getFluid();
      return fluid == null ? this.spec.getFallbackTint() : fluid.getColor();
   }
}
