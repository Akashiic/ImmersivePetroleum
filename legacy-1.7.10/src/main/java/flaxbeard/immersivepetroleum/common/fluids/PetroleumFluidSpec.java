package flaxbeard.immersivepetroleum.common.fluids;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirType;

public final class PetroleumFluidSpec {
   private final String registryName;
   private final String canonicalId;
   private final int density;
   private final int viscosity;
   private final double modernMotionScale;
   private final int modernTickDelay;
   private final double modernEntitySlowdown;
   private final int fallbackTint;

   public PetroleumFluidSpec(
      String registryName, int density, int viscosity, double modernMotionScale, int modernTickDelay, double modernEntitySlowdown, int fallbackTint
   ) {
      this.registryName = validateRegistryName(registryName);
      this.canonicalId = ReservoirType.canonicalId("immersivepetroleum:" + this.registryName, "canonicalId");
      if (density < 0) {
         throw new IllegalArgumentException("density");
      } else if (viscosity < 0) {
         throw new IllegalArgumentException("viscosity");
      } else if (!(modernMotionScale > 0.0) || Double.isInfinite(modernMotionScale)) {
         throw new IllegalArgumentException("modernMotionScale");
      } else if (modernTickDelay < 1) {
         throw new IllegalArgumentException("modernTickDelay");
      } else if (modernEntitySlowdown > 0.0 && !(modernEntitySlowdown > 1.0)) {
         this.density = density;
         this.viscosity = viscosity;
         this.modernMotionScale = modernMotionScale;
         this.modernTickDelay = modernTickDelay;
         this.modernEntitySlowdown = modernEntitySlowdown;
         this.fallbackTint = fallbackTint & 16777215;
      } else {
         throw new IllegalArgumentException("modernEntitySlowdown");
      }
   }

   public String getRegistryName() {
      return this.registryName;
   }

   public String getCanonicalId() {
      return this.canonicalId;
   }

   public int getDensity() {
      return this.density;
   }

   public int getViscosity() {
      return this.viscosity;
   }

   public double getModernMotionScale() {
      return this.modernMotionScale;
   }

   public int getModernTickDelay() {
      return this.modernTickDelay;
   }

   public double getModernEntitySlowdown() {
      return this.modernEntitySlowdown;
   }

   public int getFallbackTint() {
      return this.fallbackTint;
   }

   private static String validateRegistryName(String value) {
      if (value == null) {
         throw new IllegalArgumentException("registryName");
      } else {
         String text = value.trim();
         if (!text.isEmpty() && text.indexOf(58) < 0) {
            for (int i = 0; i < text.length(); i++) {
               char c = text.charAt(i);
               boolean valid = c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.';
               if (!valid) {
                  throw new IllegalArgumentException("registryName contains: " + c);
               }
            }

            return text;
         } else {
            throw new IllegalArgumentException("registryName");
         }
      }
   }

   @Override
   public String toString() {
      return this.canonicalId;
   }
}
