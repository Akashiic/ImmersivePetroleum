package flaxbeard.immersivepetroleum.common.diagnostics;

import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.well.WellColumn;
import flaxbeard.immersivepetroleum.common.well.WellState;
import flaxbeard.immersivepetroleum.common.well.WellStateCodec;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;

public final class WellStateProbe {
   public static final String PROPERTY = "immersivepetroleum.wellStateProbe";

   private WellStateProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.wellStateProbe", "").trim();
      if (!mode.isEmpty()) {
         if (!"verify".equals(mode)) {
            throw new IllegalArgumentException("Unknown Well probe mode: " + mode);
         } else if (server == null) {
            throw new IllegalStateException("Well probe requires server");
         } else {
            WellState input = createRepresentativeState();
            NBTTagCompound encoded = WellStateCodec.write(input);
            WellState decoded = WellStateCodec.read(encoded);
            verifyRoundTrip(input, decoded);
            NBTTagCompound malformed = WellStateCodec.write(input);
            malformed.setInteger("additionalPipes", 4762);
            boolean rejected = false;

            try {
               WellStateCodec.read(malformed);
            } catch (IllegalArgumentException var8) {
               rejected = true;
            }

            require(rejected, "malformed additionalPipes must fail closed");
            ImmersivePetroleum.logger
               .info(
                  "WELL_STATE_PROBE_PASS taps={} duplicates=preserved pipeLength={} additional={} malformed=rejected",
                  new Object[]{decoded.getTappedColumns().size(), decoded.getWellPipeLength(), decoded.getAdditionalPipes()}
               );
            server.initiateShutdown();
         }
      }
   }

   private static WellState createRepresentativeState() {
      WellState state = new WellState();
      state.addTappedColumn(new WellColumn(10, 20));
      state.addTappedColumn(new WellColumn(-4, 7));
      state.addTappedColumn(new WellColumn(10, 20));
      state.addPhysicalPipeY(200);
      state.addPhysicalPipeY(199);
      state.addPhysicalPipeY(-60);
      state.setAdditionalPipes(9);
      state.loadPipeItem();
      require(!state.usePipeUnit(), "first pipe unit unexpectedly completed well");
      require(!state.usePipeUnit(), "second pipe unit unexpectedly completed well");
      state.setPastPhysicalPart(true);
      state.startSelfDestructSequence();
      require(!state.advanceSelfDestructTimer(), "self-destruct advanced too early");
      return state;
   }

   private static void verifyRoundTrip(WellState input, WellState output) {
      require(input.getTappedColumns().equals(output.getTappedColumns()), "tap topology changed");
      require(input.getPhysicalPipeYs().equals(output.getPhysicalPipeYs()), "physical pipe Ys changed");
      require(input.getPipeUnits() == output.getPipeUnits(), "pipeUnits changed");
      require(input.getWellPipeLength() == output.getWellPipeLength(), "wellPipeLength changed");
      require(input.getAdditionalPipes() == output.getAdditionalPipes(), "additionalPipes changed");
      require(input.isDrillingCompleted() == output.isDrillingCompleted(), "completion changed");
      require(input.isPastPhysicalPart() == output.isPastPhysicalPart(), "physical phase changed");
      require(input.isSelfDestruct() == output.isSelfDestruct(), "self-destruct state changed");
      require(input.getSelfDestructTimer() == output.getSelfDestructTimer(), "self-destruct timer changed");
      require(output.getTappedColumns().get(0).equals(output.getTappedColumns().get(2)), "duplicate tap identity was not preserved");
   }

   private static void require(boolean condition, String detail) {
      if (!condition) {
         throw new IllegalStateException("Well state probe failed: " + detail);
      }
   }
}
