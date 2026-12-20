package flaxbeard.immersivepetroleum.common.survey;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirNoiseFieldV1;
import flaxbeard.immersivepetroleum.common.fluids.ReservoirFluidBinding;
import flaxbeard.immersivepetroleum.common.reservoir.IncrementalReservoirScanner;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRecord;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirResolver;
import java.util.Random;
import java.util.UUID;
import net.minecraft.world.WorldServer;

public final class SurveyWork {
   public static final int BUDGET = 256;
   private final WorldServer world;
   private final int x;
   private final int z;
   private final UUID id;
   private final ReservoirNoiseFieldV1 field;
   private final Random noise;
   private final double[] samples = new double[4225];
   private final byte[] map = new byte[4225];
   private final byte[] deposits = new byte[4225];
   private final boolean[] visited = new boolean[4225];
   private final int[] frontier = new int[4225];
   private IncrementalReservoirScanner scanner;
   private int phase;
   private int cursor;
   private int candidate;
   private int front;
   private int end;
   private int maximum;
   private boolean componentPresent;
   private SurveyReport report;
   private String failure;

   public SurveyWork(WorldServer world, int x, int z, UUID id) {
      if (world != null && !world.isRemote && id != null) {
         SurveyReport.reservoir(x, z, world.provider.dimensionId, id, "water", 0L, 0L, 0, false);
         this.world = world;
         this.x = x;
         this.z = z;
         this.id = id;
         this.field = new ReservoirNoiseFieldV1(world.getSeed());
         this.noise = new Random(id.getLeastSignificantBits() ^ id.getMostSignificantBits());
         this.scanner = this.newScanner(x, z);
      } else {
         throw new IllegalArgumentException("server work");
      }
   }

   private IncrementalReservoirScanner newScanner(int bx, int bz) {
      return new IncrementalReservoirScanner(this.field, bx, bz, 65536);
   }

   public boolean isDone() {
      return this.report != null || this.failure != null;
   }

   public SurveyReport getReport() {
      return this.report;
   }

   public String getFailure() {
      return this.failure;
   }

   public int getPhase() {
      return this.phase;
   }

   public int getProgress() {
      return this.phase == 0
         ? 5
         : (
            this.phase == 1
               ? 10 + this.cursor * 30 / 4225
               : (
                  this.phase < 5
                     ? 40 + this.candidate * 35 / 4225
                     : (this.phase == 5 ? 75 + this.cursor * 15 / 4225 : (this.phase == 6 ? 90 + this.cursor * 10 / 4225 : 100))
               )
         );
   }

   public void advance() {
      if (!this.isDone()) {
         try {
            if (this.phase == 0 || this.phase == 3) {
               this.scanner.advance(256);
               if (!this.scanner.isDone()) {
                  return;
               }

               ReservoirResolver.Result found = this.scanner.resolve(this.world);
               if (!found.isSuccess()
                  && found.getStatus() != ReservoirResolver.ResultStatus.OUTSIDE
                  && found.getStatus() != ReservoirResolver.ResultStatus.NO_ELIGIBLE_TYPE) {
                  this.failure = found.getStatus().name();
                  return;
               }

               if (this.phase == 0) {
                  if (found.isSuccess()) {
                     ReservoirFluidBinding.Result binding = ReservoirFluidBinding.resolve(found.getType());
                     if (!binding.isSuccess()) {
                        this.failure = "FLUID_BINDING";
                        return;
                     }

                     ReservoirRecord record = found.getRecord();
                     this.report = SurveyReport.reservoir(
                        this.x,
                        this.z,
                        this.world.provider.dimensionId,
                        this.id,
                        binding.getEffectiveFluid().getName(),
                        record.getAmount(),
                        record.getCapacity(),
                        record.getPressureLimitedFlow(found.getFieldStrength()),
                        record.isInfinite()
                     );
                     this.phase = 7;
                     return;
                  }

                  this.scanner = null;
                  this.phase = 1;
                  this.cursor = 0;
                  return;
               }

               this.componentPresent = found.isSuccess();
               this.scanner = null;
               this.phase = 4;
               this.front = 0;
               this.end = 1;
               this.frontier[0] = this.candidate;
               this.visited[this.candidate] = true;
               return;
            }

            if (this.phase == 1) {
               for (int n = 0; n < 256 && this.cursor < this.samples.length; this.cursor++) {
                  this.samples[this.cursor] = this.field.sample(this.cellX(this.cursor), this.cellZ(this.cursor));
                  n++;
               }

               if (this.cursor == this.samples.length) {
                  this.phase = 2;
                  this.candidate = 0;
               }

               return;
            }

            if (this.phase == 2) {
               for (int n = 0; n < 256 && this.candidate < this.samples.length; this.candidate++) {
                  if (this.samples[this.candidate] >= 0.0 && !this.visited[this.candidate]) {
                     this.scanner = this.newScanner(this.cellX(this.candidate), this.cellZ(this.candidate));
                     this.phase = 3;
                     return;
                  }

                  n++;
               }

               if (this.candidate == this.samples.length) {
                  this.phase = 5;
                  this.cursor = 0;
               }

               return;
            }

            if (this.phase == 4) {
               for (int n = 0; n < 256 && this.front < this.end; n++) {
                  int cell = this.frontier[this.front++];
                  this.deposits[cell] = (byte)(this.componentPresent ? 1 : 0);
                  int column = cell % 65;
                  int row = cell / 65;
                  if (column > 0) {
                     this.add(cell - 1);
                  }

                  if (column + 1 < 65) {
                     this.add(cell + 1);
                  }

                  if (row > 0) {
                     this.add(cell - 65);
                  }

                  if (row + 1 < 65) {
                     this.add(cell + 65);
                  }
               }

               if (this.front == this.end) {
                  this.candidate++;
                  this.phase = 2;
               }

               return;
            }

            if (this.phase == 5) {
               for (int n = 0; n < 256 && this.cursor < this.samples.length; this.cursor++) {
                  int dx = this.cursor % 65 - 32;
                  int dz = this.cursor / 65 - 32;
                  double blend = Math.min(1.0, Math.sqrt(dx * dx + dz * dz) / Math.sqrt(2048.0));
                  double signal = this.deposits[this.cursor] == 1 ? Math.max(0.0, Math.min(255.0, 255.0 * this.samples[this.cursor])) : 0.0;
                  int value = (int)(signal + (31 + this.noise.nextInt(127) - signal) * blend);
                  this.map[this.cursor] = (byte)value;
                  this.maximum = Math.max(this.maximum, value);
                  n++;
               }

               if (this.cursor == this.samples.length) {
                  this.phase = 6;
                  this.cursor = 0;
               }

               return;
            }

            if (this.phase == 6) {
               for (int n = 0; n < 256 && this.cursor < this.samples.length; this.cursor++) {
                  this.map[this.cursor] = (byte)(this.maximum == 0 ? 0 : 255 * (this.map[this.cursor] & 255) / this.maximum);
                  n++;
               }

               if (this.cursor == this.samples.length) {
                  this.report = SurveyReport.map(this.x, this.z, this.world.provider.dimensionId, this.id, this.map, this.deposits);
                  this.phase = 7;
               }
            }
         } catch (RuntimeException var9) {
            this.failure = var9.getClass().getSimpleName() + ": " + var9.getMessage();
         }
      }
   }

   private void add(int cell) {
      if (!this.visited[cell] && this.samples[cell] >= 0.0) {
         this.visited[cell] = true;
         this.frontier[this.end++] = cell;
      }
   }

   private int cellX(int cell) {
      return this.x + cell % 65 - 32;
   }

   private int cellZ(int cell) {
      return this.z + cell / 65 - 32;
   }
}
