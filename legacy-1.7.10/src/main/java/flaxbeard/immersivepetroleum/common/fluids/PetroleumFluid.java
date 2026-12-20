package flaxbeard.immersivepetroleum.common.fluids;

import net.minecraft.util.IIcon;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

public final class PetroleumFluid extends Fluid {
   private final PetroleumFluidSpec spec;

   public PetroleumFluid(PetroleumFluidSpec spec) {
      super(requireSpec(spec).getRegistryName());
      this.spec = spec;
      this.setDensity(spec.getDensity());
      this.setViscosity(spec.getViscosity());
      this.setUnlocalizedName("immersivepetroleum." + spec.getRegistryName());
   }

   public PetroleumFluidSpec getSpec() {
      return this.spec;
   }

   /** White once the upstream (pre-coloured) textures are loaded, so tinting renderers keep their colours. */
   public int getColor() {
      return super.getStillIcon() != null ? 0xFFFFFF : this.spec.getFallbackTint();
   }

   /** Flat colour for places that draw a plain rectangle instead of the texture. */
   public int getTint() {
      return this.spec.getFallbackTint();
   }

   public IIcon getStillIcon() {
      IIcon icon = super.getStillIcon();
      return icon != null ? icon : FluidRegistry.WATER.getStillIcon();
   }

   public IIcon getFlowingIcon() {
      IIcon icon = super.getFlowingIcon();
      return icon != null ? icon : FluidRegistry.WATER.getFlowingIcon();
   }

   private static PetroleumFluidSpec requireSpec(PetroleumFluidSpec spec) {
      if (spec == null) {
         throw new IllegalArgumentException("spec");
      } else {
         return spec;
      }
   }
}
