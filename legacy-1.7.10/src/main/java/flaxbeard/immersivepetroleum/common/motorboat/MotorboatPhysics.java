package flaxbeard.immersivepetroleum.common.motorboat;

public final class MotorboatPhysics {
   public static final int LEFT = 1;
   public static final int RIGHT = 2;
   public static final int FORWARD = 4;
   public static final int REVERSE = 8;
   public static final int BOOST = 16;
   public static final int MASK = 31;
   public double x;
   public double y;
   public double z;
   public float yaw;
   public float turn;
   public boolean powered;
   public boolean boosting;
   public boolean emergency;

   public void tick(MotorboatPhysics.Surface surface, double immersion, float glide, int controls, MotorboatState fuel, MotorboatFuels fuels) {
      if (surface != null
         && (controls & -32) == 0
         && finite(this.x)
         && finite(this.y)
         && finite(this.z)
         && finite(this.yaw)
         && finite(this.turn)
         && finite(immersion)
         && finite(glide)) {
         double gravity = -0.04F;
         double buoyancy = 0.0;
         float friction = 0.9F;
         switch (surface) {
            case WATER:
               buoyancy = Math.max(0.0, immersion);
               break;
            case SUBMERGED:
               buoyancy = 0.01F;
               friction = 0.45F;
               break;
            case FLOWING_SUBMERGED:
               gravity = -7.0E-4;
               break;
            case LAND:
               friction = Math.max(0.0F, glide);
         }

         this.x *= friction;
         this.z *= friction;
         this.turn *= friction;
         this.y += gravity;
         if (buoyancy > 0.0) {
            this.y += buoyancy * 0.06153846016296973;
            this.y *= 0.75;
         }

         if (fuel.isQuarantined()) {
            controls = 0;
         }

         this.emergency = !fuel.isQuarantined() && fuel.emergency(fuels);
         int before = fuel.amount();
         int rate = fuels.rate(fuel.fuel());
         int used = fuel.consumeForInput(controls, fuels);
         this.powered = used > 0;
         this.boosting = !this.emergency && (controls & 4) != 0 && (controls & 16) != 0;
         float acceleration = 0.0F;
         if (this.emergency) {
            if ((controls & 1) != 0) {
               this.turn--;
            }

            if ((controls & 2) != 0) {
               this.turn++;
            }

            if ((controls & 1) != 0 != ((controls & 2) != 0) && (controls & 12) == 0) {
               acceleration += 0.005F;
            }

            this.yaw = this.yaw + this.turn;
            if ((controls & 4) != 0) {
               acceleration += 0.04F;
            }

            if ((controls & 8) != 0) {
               acceleration -= 0.005F;
            }
         } else if (this.powered) {
            if ((controls & 4) != 0) {
               acceleration += this.boosting && before >= rate * 3 ? 0.080000006F : 0.05F;
            }

            if ((controls & 8) != 0) {
               acceleration -= 0.01F;
            }
         }

         double radians = Math.toRadians(-this.yaw);
         this.x = this.x + Math.sin(radians) * acceleration;
         this.z = this.z + Math.cos(radians) * acceleration;
         if (!this.emergency) {
            float delta = 1.1F
               * (float)Math.sqrt(this.x * this.x + this.z * this.z)
               * (fuel.has(MotorboatUpgrade.RUDDERS) ? 1.5F : 1.0F)
               * (this.boosting ? 0.5F : 1.0F)
               * ((controls & 8) != 0 && (controls & 4) == 0 ? 2.0F : 1.0F);
            if ((controls & 2) != 0) {
               this.turn += delta;
            }

            if ((controls & 1) != 0) {
               this.turn -= delta;
            }

            this.yaw = this.yaw + this.turn;
         }

         this.yaw = wrap(this.yaw);
      } else {
         throw new IllegalArgumentException("motorboat movement input");
      }
   }

   public static double mountedOffset(boolean lava) {
      return -0.1 + (lava ? 0.24375F : 0.0);
   }

   public static float propellerAngle(float value) {
      if (!Float.isNaN(value) && !Float.isInfinite(value)) {
         return value % 360.0F;
      } else {
         throw new IllegalArgumentException("propeller angle");
      }
   }

   public static float propellerLerp(float previous, float current, float partial) {
      if (finite(previous) && finite(current) && finite(partial)) {
         return previous + wrap(current - previous) * partial;
      } else {
         throw new IllegalArgumentException("propeller interpolation");
      }
   }

   public static boolean finite(double value) {
      return !Double.isNaN(value) && !Double.isInfinite(value);
   }

   public static float wrap(float value) {
      value %= 360.0F;
      if (value >= 180.0F) {
         value -= 360.0F;
      }

      if (value < -180.0F) {
         value += 360.0F;
      }

      return value;
   }

   public static enum Surface {
      AIR,
      WATER,
      SUBMERGED,
      FLOWING_SUBMERGED,
      LAND;
   }
}
