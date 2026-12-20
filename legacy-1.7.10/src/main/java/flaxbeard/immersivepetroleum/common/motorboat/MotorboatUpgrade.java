package flaxbeard.immersivepetroleum.common.motorboat;

public enum MotorboatUpgrade {
   REINFORCED_HULL("reinforced_hull"),
   ICEBREAKER("icebreaker"),
   TANK("tank"),
   RUDDERS("rudders"),
   PADDLES("paddles");

   public final String id;

   private MotorboatUpgrade(String id) {
      this.id = id;
   }

   public int bit() {
      return 1 << this.ordinal();
   }

   public static MotorboatUpgrade byId(String id) {
      for (MotorboatUpgrade upgrade : values()) {
         if (upgrade.id.equals(id)) {
            return upgrade;
         }
      }

      return null;
   }
}
