package flaxbeard.immersivepetroleum.common.machine.pumpjack;

public final class PumpjackKinematics {
   public static final double CRANK_CENTER_Z = 4.45;
   public static final double CRANK_CENTER_Y = 1.25;
   public static final double CRANK_RADIUS = 0.55;
   public static final double BEAM_PIVOT_Z = 2.45;
   public static final double BEAM_PIVOT_Y = 3.0;
   public static final double BEAM_REAR_RADIUS = 1.65;
   public static final double PITMAN_LENGTH = 1.75;
   public static final double BEAM_FRONT_RADIUS = 2.05;
   public static final double HORSE_HEAD_DROP = 0.35;
   public static final double ROD_BOTTOM_Y = 0.58;
   public static final double TICK_PHASE_SCALE = 0.06;
   private static final double TWO_PI = Math.PI * 2;

   private PumpjackKinematics() {
   }

   public static PumpjackKinematics.Pose fromTicks(double activeTicks) {
      if (!Double.isFinite(activeTicks)) {
         throw new IllegalArgumentException("activeTicks");
      } else {
         return solve(activeTicks * 0.06);
      }
   }

   public static PumpjackKinematics.Pose solve(double phaseRadians) {
      PumpjackKinematics.MutablePose mutable = new PumpjackKinematics.MutablePose();
      solveInto(phaseRadians, mutable);
      return mutable.snapshot();
   }

   public static void fromTicksInto(double activeTicks, PumpjackKinematics.MutablePose out) {
      if (!Double.isFinite(activeTicks)) {
         throw new IllegalArgumentException("activeTicks");
      } else {
         solveInto(activeTicks * 0.06, out);
      }
   }

   public static void solveInto(double phaseRadians, PumpjackKinematics.MutablePose out) {
      if (out == null) {
         throw new IllegalArgumentException("out");
      } else if (!Double.isFinite(phaseRadians)) {
         throw new IllegalArgumentException("phaseRadians");
      } else {
         double phase = normalize(phaseRadians);
         double crankZ = 4.45 + 0.55 * Math.cos(phase);
         double crankY = 1.25 + 0.55 * Math.sin(phase);
         double dz = crankZ - 2.45;
         double dy = crankY - 3.0;
         double centerDistance = Math.hypot(dz, dy);
         if (centerDistance <= 0.0) {
            throw new IllegalStateException("coincident four-bar centers");
         } else {
            double a = (-0.3400000000000003 + centerDistance * centerDistance) / (2.0 * centerDistance);
            double hSquared = 2.7224999999999997 - a * a;
            if (hSquared < -1.0E-12) {
               throw new IllegalStateException("unsolvable four-bar geometry");
            } else {
               double h = Math.sqrt(Math.max(0.0, hSquared));
               double unitZ = dz / centerDistance;
               double unitY = dy / centerDistance;
               double baseZ = 2.45 + a * unitZ;
               double baseY = 3.0 + a * unitY;
               double rearZ = baseZ - h * unitY;
               double rearY = baseY + h * unitZ;
               double beamAngle = Math.atan2(rearY - 3.0, rearZ - 2.45);
               double pitmanAngle = Math.atan2(rearY - crankY, rearZ - crankZ);
               double frontZ = 2.45 - 2.05 * Math.cos(beamAngle);
               double frontY = 3.0 - 2.05 * Math.sin(beamAngle);
               double horseY = frontY - 0.35;
               out.set(phase, crankZ, crankY, rearZ, rearY, beamAngle, pitmanAngle, frontZ, frontY, horseY);
            }
         }
      }
   }

   private static double normalize(double phase) {
      double value = phase % (Math.PI * 2);
      return value < 0.0 ? value + (Math.PI * 2) : value;
   }

   public static final class MutablePose {
      private double phase;
      private double crankZ;
      private double crankY;
      private double beamRearZ;
      private double beamRearY;
      private double beamAngle;
      private double pitmanAngle;
      private double beamFrontZ;
      private double beamFrontY;
      private double horseHeadY;

      private void set(
         double phase,
         double crankZ,
         double crankY,
         double beamRearZ,
         double beamRearY,
         double beamAngle,
         double pitmanAngle,
         double beamFrontZ,
         double beamFrontY,
         double horseHeadY
      ) {
         this.phase = phase;
         this.crankZ = crankZ;
         this.crankY = crankY;
         this.beamRearZ = beamRearZ;
         this.beamRearY = beamRearY;
         this.beamAngle = beamAngle;
         this.pitmanAngle = pitmanAngle;
         this.beamFrontZ = beamFrontZ;
         this.beamFrontY = beamFrontY;
         this.horseHeadY = horseHeadY;
      }

      public double getPhase() {
         return this.phase;
      }

      public double getCrankZ() {
         return this.crankZ;
      }

      public double getCrankY() {
         return this.crankY;
      }

      public double getBeamRearZ() {
         return this.beamRearZ;
      }

      public double getBeamRearY() {
         return this.beamRearY;
      }

      public double getBeamAngle() {
         return this.beamAngle;
      }

      public double getPitmanAngle() {
         return this.pitmanAngle;
      }

      public double getBeamFrontZ() {
         return this.beamFrontZ;
      }

      public double getBeamFrontY() {
         return this.beamFrontY;
      }

      public double getHorseHeadY() {
         return this.horseHeadY;
      }

      public double getRodBottomY() {
         return 0.58;
      }

      public double getPitmanLength() {
         return Math.hypot(this.beamRearZ - this.crankZ, this.beamRearY - this.crankY);
      }

      public double getBeamRearRadius() {
         return Math.hypot(this.beamRearZ - 2.45, this.beamRearY - 3.0);
      }

      private PumpjackKinematics.Pose snapshot() {
         return new PumpjackKinematics.Pose(this);
      }
   }

   public static final class Pose {
      private final double phase;
      private final double crankZ;
      private final double crankY;
      private final double beamRearZ;
      private final double beamRearY;
      private final double beamAngle;
      private final double pitmanAngle;
      private final double beamFrontZ;
      private final double beamFrontY;
      private final double horseHeadY;

      private Pose(PumpjackKinematics.MutablePose source) {
         this.phase = source.phase;
         this.crankZ = source.crankZ;
         this.crankY = source.crankY;
         this.beamRearZ = source.beamRearZ;
         this.beamRearY = source.beamRearY;
         this.beamAngle = source.beamAngle;
         this.pitmanAngle = source.pitmanAngle;
         this.beamFrontZ = source.beamFrontZ;
         this.beamFrontY = source.beamFrontY;
         this.horseHeadY = source.horseHeadY;
      }

      public double getPhase() {
         return this.phase;
      }

      public double getCrankZ() {
         return this.crankZ;
      }

      public double getCrankY() {
         return this.crankY;
      }

      public double getBeamRearZ() {
         return this.beamRearZ;
      }

      public double getBeamRearY() {
         return this.beamRearY;
      }

      public double getBeamAngle() {
         return this.beamAngle;
      }

      public double getPitmanAngle() {
         return this.pitmanAngle;
      }

      public double getBeamFrontZ() {
         return this.beamFrontZ;
      }

      public double getBeamFrontY() {
         return this.beamFrontY;
      }

      public double getHorseHeadY() {
         return this.horseHeadY;
      }

      public double getRodBottomY() {
         return 0.58;
      }

      public double getPitmanLength() {
         return Math.hypot(this.beamRearZ - this.crankZ, this.beamRearY - this.crankY);
      }

      public double getBeamRearRadius() {
         return Math.hypot(this.beamRearZ - 2.45, this.beamRearY - 3.0);
      }
   }
}
