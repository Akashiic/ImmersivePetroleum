package flaxbeard.immersivepetroleum.client.nei;

public final class PetroleumRecipeLayout {
   public static final int WIDTH = 166;
   public static final int COLUMNS = 4;
   public static final int CELL_WIDTH = 34;
   public static final int CELL_HEIGHT = 28;
   public static final int COLUMN_STEP = 39;
   public static final int ROW_STEP = 29;
   public static final int INPUT_Y = 27;
   public final PetroleumRecipeLayout.Section inputs;
   public final PetroleumRecipeLayout.Section outputs;
   public final int outputY;
   public final int footerY;
   public final int height;

   public PetroleumRecipeLayout(int inputFluids, int inputItems, int outputFluids, int outputItems, boolean footer) {
      int inputRows = rows(inputFluids, inputItems);
      int outputRows = rows(outputFluids, outputItems);
      long outputTop = 27L + inputRows * 29L + 13L;
      long footerTop = outputTop + outputRows * 29L + 1L;
      long total = footerTop + (footer ? 14 : 3);
      if (total > 2147483647L) {
         throw new IllegalArgumentException("recipe card height overflow");
      } else {
         this.outputY = (int)outputTop;
         this.footerY = (int)footerTop;
         this.height = (int)total;
         this.inputs = new PetroleumRecipeLayout.Section(27, inputFluids, inputItems);
         this.outputs = new PetroleumRecipeLayout.Section(this.outputY, outputFluids, outputItems);
      }
   }

   private static int rows(int fluids, int items) {
      if (fluids >= 0 && items >= 0) {
         long cells = (long)fluids + items;
         return (int)Math.max(1L, (cells + 4L - 1L) / 4L);
      } else {
         throw new IllegalArgumentException("negative recipe part count");
      }
   }

   public static final class Cell {
      public final int x;
      public final int y;

      private Cell(int x, int y) {
         this.x = x;
         this.y = y;
      }

      public int iconX() {
         return this.x + 9;
      }

      public int iconY() {
         return this.y + 2;
      }

      public int bottom() {
         return this.y + 28;
      }
   }

   public static final class Section {
      public final int y;
      public final int fluidCount;
      public final int itemCount;

      private Section(int y, int fluids, int items) {
         this.y = y;
         this.fluidCount = fluids;
         this.itemCount = items;
      }

      public PetroleumRecipeLayout.Cell fluid(int index) {
         check(index, this.fluidCount);
         return this.cell(index);
      }

      public PetroleumRecipeLayout.Cell item(int index) {
         check(index, this.itemCount);
         return this.cell((long)this.fluidCount + index);
      }

      private PetroleumRecipeLayout.Cell cell(long index) {
         return new PetroleumRecipeLayout.Cell(7 + (int)(index % 4L) * 39, this.y + (int)(index / 4L) * 29);
      }

      private static void check(int index, int count) {
         if (index < 0 || index >= count) {
            throw new IndexOutOfBoundsException("recipe cell " + index);
         }
      }
   }
}
