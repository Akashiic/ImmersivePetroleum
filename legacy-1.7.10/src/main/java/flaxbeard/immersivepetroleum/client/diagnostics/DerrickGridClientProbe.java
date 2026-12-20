package flaxbeard.immersivepetroleum.client.diagnostics;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.client.gui.GuiDerrick;
import flaxbeard.immersivepetroleum.common.gui.ContainerDerrick;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickGrid;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;

@SideOnly(Side.CLIENT)
public final class DerrickGridClientProbe {
   private static final long TOKEN = 7644843035628582237L;

   private DerrickGridClientProbe() {
   }

   public static GuiDerrick verifyAndOpen(Minecraft mc, ContainerDerrick menu) {
      snapshot(menu, 7644843035628582237L, 42, true, null, 0, 1);
      GuiDerrick gui = open(mc, menu);
      action(gui, 10);
      require(flag(gui, "editing"), "editor did not open");
      require(integer(gui, "baseRevision") == 42, "base revision");
      require(field(gui, "draft") == null, "vertical snapshot was invented");
      route(gui);
      DerrickGrid draft = (DerrickGrid)field(gui, "draft");
      int[] descriptor = draft.toDirectionalDescriptor();
      require(descriptor[0] == cell(40, 34) && descriptor[1] == cell(36, 34) && descriptor[2] == cell(38, 34), "route descriptor");
      require(draft.get(37, 34) == 1, "third editable perforation admitted");
      require(draft.toTopology(menu.machine.xCoord, menu.machine.zCoord).getAdditionalPipes() == 7, "route cost");
      require(draft.toTopology(menu.machine.xCoord, menu.machine.zCoord).getTappedColumns().size() == 4, "route taps");
      require(button(gui, 11).enabled, "save not enabled for valid draft");
      action(gui, 12);
      require(field(gui, "draft") == null && !flag(gui, "dirty"), "reset did not restore snapshot");
      route(gui);
      action(gui, 14);
      require(field(gui, "draft") == null && flag(gui, "dirty"), "vertical reset failed");
      action(gui, 12);
      route(gui);
      snapshot(menu, 7644843035628582237L, 43, true, null, 0, 2);
      gui.updateScreen();
      require(flag(gui, "dirty") && !button(gui, 11).enabled, "revision conflict overwrote draft or enabled save");
      snapshot(menu, 7644843035628582237L, 43, false, null, 2, 3);
      gui.updateScreen();
      require(!button(gui, 14).enabled, "locked editor allowed vertical edit");
      snapshot(menu, 7644843035628582237L, 44, true, null, 0, 4);
      gui = open(mc, menu);
      action(gui, 10);
      route(gui);
      require(button(gui, 11).enabled, "final visual route invalid");
      ImmersivePetroleum.logger
         .info("DERRICK_GRID_CLIENT_PROBE_PASS endpoint=40,34 taps=4 additionalPipes=7 reset=true vertical=true conflict=true locked=true");
      return gui;
   }

   private static GuiDerrick open(Minecraft mc, ContainerDerrick menu) {
      GuiDerrick gui = new GuiDerrick(menu);
      mc.displayGuiScreen(gui);
      gui.updateScreen();
      return gui;
   }

   private static void route(GuiDerrick gui) {
      click(gui, 40, 34);
      click(gui, 36, 34);
      click(gui, 38, 34);
      click(gui, 37, 34);
   }

   private static void click(GuiDerrick gui, int x, int z) {
      try {
         // The route editor is its own upstream-sized panel centred on the screen.
         int left = (integer(gui, "width") - GuiDerrick.EDIT_W) / 2;
         int top = (integer(gui, "height") - GuiDerrick.EDIT_H) / 2;
         Method method = GuiDerrick.class.getDeclaredMethod("mouseClicked", int.class, int.class, int.class);
         method.setAccessible(true);
         method.invoke(gui, left + GuiDerrick.GRID_X + x * 2 + 1, top + GuiDerrick.GRID_Y + z * 2 + 1, 0);
      } catch (ReflectiveOperationException var6) {
         throw new IllegalStateException("Derrick grid click fixture", var6);
      }
   }

   private static void action(GuiDerrick gui, int id) {
      try {
         Method method = GuiDerrick.class.getDeclaredMethod("actionPerformed", GuiButton.class);
         method.setAccessible(true);
         method.invoke(gui, button(gui, id));
      } catch (ReflectiveOperationException var3) {
         throw new IllegalStateException("Derrick grid action fixture", var3);
      }
   }

   private static GuiButton button(GuiDerrick gui, int id) {
      for (Object raw : (List)field(gui, "buttonList")) {
         if (((GuiButton)raw).id == id) {
            return (GuiButton)raw;
         }
      }

      throw new IllegalStateException("Derrick grid button missing " + id);
   }

   private static void snapshot(ContainerDerrick menu, long token, int revision, boolean editable, DerrickGrid grid, int result, int sequence) {
      for (int i = 0; i < 4; i++) {
         menu.updateProgressBar(6 + i, (short)(token >>> i * 16 & 65535L));
      }

      menu.updateProgressBar(10, (short)(revision & 65535));
      menu.updateProgressBar(11, (short)(revision >>> 16));
      int[] descriptor = grid == null ? new int[]{-1, -1, -1} : grid.toDirectionalDescriptor();
      menu.updateProgressBar(12, editable ? 1 : 0);
      menu.updateProgressBar(13, descriptor[0]);
      menu.updateProgressBar(14, descriptor[1]);
      menu.updateProgressBar(15, descriptor[2]);
      menu.updateProgressBar(16, result);
      menu.updateProgressBar(17, sequence);
      require(menu.gridSnapshotReady, "snapshot transport not committed");
   }

   private static Object field(Object owner, String name) {
      Class<?> type = owner.getClass();

      while (type != null) {
         try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(owner);
         } catch (NoSuchFieldException var4) {
            type = type.getSuperclass();
         } catch (ReflectiveOperationException var5) {
            throw new IllegalStateException("Derrick grid fixture field " + name, var5);
         }
      }

      throw new IllegalStateException("Derrick grid fixture field missing " + name);
   }

   private static int integer(Object owner, String name) {
      return ((Number)field(owner, name)).intValue();
   }

   private static boolean flag(Object owner, String name) {
      return (Boolean)field(owner, name);
   }

   private static int cell(int x, int z) {
      return z * 69 + x;
   }

   private static void require(boolean condition, String message) {
      if (!condition) {
         throw new IllegalStateException("Derrick grid client probe: " + message);
      }
   }
}
