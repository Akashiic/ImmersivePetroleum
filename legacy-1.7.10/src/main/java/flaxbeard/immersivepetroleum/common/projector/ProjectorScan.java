package flaxbeard.immersivepetroleum.common.projector;

public final class ProjectorScan {
   public static final byte PENDING = 0;
   public static final byte MISSING = 1;
   public static final byte CORRECT = 2;
   public static final byte CONFLICT = 3;
   public static final byte UNLOADED = 4;
   public static final byte CANDIDATE = 5;
   private final byte[] status;
   private int cursor;
   private int visited;
   private long passes;

   public ProjectorScan(int count) {
      if (count < 0) {
         throw new IllegalArgumentException("count");
      } else {
         this.status = new byte[count];
      }
   }

   public int advance(int budget, ProjectorScan.Query query) {
      if (budget > 0 && this.status.length != 0) {
         int used = Math.min(budget, this.status.length);

         for (int n = 0; n < used; n++) {
            byte result = query.check(this.cursor);
            if (result < 1 || result > 5) {
               result = 0;
            }

            this.status[this.cursor] = result;
            if (this.visited < this.status.length) {
               this.visited++;
            }

            if (++this.cursor == this.status.length) {
               this.cursor = 0;
               this.passes++;
            }
         }

         return used;
      } else {
         return 0;
      }
   }

   public byte get(int index) {
      return this.status[index];
   }

   public int size() {
      return this.status.length;
   }

   public int visited() {
      return this.visited;
   }

   public long passes() {
      return this.passes;
   }

   public int count(byte state) {
      int n = 0;

      for (byte value : this.status) {
         if (value == state) {
            n++;
         }
      }

      return n;
   }

   public boolean complete() {
      return this.status.length > 0 && this.visited == this.status.length && this.count((byte)2) == this.status.length;
   }

   public interface Query {
      byte check(int var1);
   }
}
