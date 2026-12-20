package flaxbeard.immersivepetroleum.client.projector;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.projector.ProjectorTemplate;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class ProjectorGuiProbe {
   private ProjectorGuiProbe() {
   }

   public static void verifyOwnership(Minecraft mc, ItemStack fixture) {
      NBTTagCompound original = (NBTTagCompound)fixture.getTagCompound().copy();
      int slot = mc.thePlayer.inventory.currentItem;
      List<String> failures = new ArrayList<>();

      try {
         for (int mode = 0; mode < 4; mode++) {
            fixture.setTagCompound((NBTTagCompound)original.copy());
            mc.thePlayer.inventory.currentItem = slot;
            mc.thePlayer.inventory.setInventorySlotContents(slot, fixture);
            GuiProjector gui = new GuiProjector();
            mc.displayGuiScreen(gui);
            int rotation = integer(gui, "rotation");
            NBTTagCompound altered = fixture.getTagCompound().getCompoundTag("petroleumProjector");
            if (mode == 0 || mode == 3) {
               altered.setInteger("revision", altered.getInteger("revision") + 1);
            }

            if (mode == 1) {
               altered.setInteger("x", altered.getInteger("x") + 1);
            }

            if (mode == 2) {
               altered.setLong("tokenHigh", altered.getLong("tokenHigh") + 1L);
            }

            if (mode == 3) {
               gui.actionPerformed(new GuiButton(4, 0, 0, ">"));
            } else {
               gui.updateScreen();
            }

            if (mc.currentScreen != null) {
               failures.add("stale-screen-retained-" + mode);
            }

            if (mode == 3 && integer(gui, "rotation") != rotation) {
               failures.add("stale-action-applied");
            }
         }
      } finally {
         fixture.setTagCompound(original);
         mc.thePlayer.inventory.currentItem = slot;
         mc.thePlayer.inventory.setInventorySlotContents(slot, fixture);
         mc.displayGuiScreen(null);
      }

      if (!failures.isEmpty()) {
         throw new IllegalStateException("PROJECTOR_GUI_OWNER_FAIL " + failures);
      } else {
         ImmersivePetroleum.logger.info("PROJECTOR_GUI_OWNER_PASS revision=true fullSettings=true token=true actionGuard=true restored=true");
      }
   }

   public static GuiProjector open(Minecraft mc, String id, boolean materials) {
      GuiProjector gui = new GuiProjector();
      mc.displayGuiScreen(gui);

      try {
         GuiTextField search = (GuiTextField)field(gui, "search");
         search.setText(id);
         Method rebuild = GuiProjector.class.getDeclaredMethod("rebuild");
         rebuild.setAccessible(true);
         rebuild.invoke(gui);
         gui.mouseClicked(integer(gui, "left") + 12, integer(gui, "top") + 55, 0);
         ProjectorTemplate selected = (ProjectorTemplate)field(gui, "selected");
         require(selected != null && id.equals(selected.id), "search/selection did not choose exact template");
         int rotation = integer(gui, "rotation");

         for (int i = 0; i < 4; i++) {
            gui.actionPerformed(new GuiButton(4, 0, 0, ">"));
         }

         require(integer(gui, "rotation") == rotation, "four GUI rotations did not wrap");
         boolean mirror = (Boolean)field(gui, "mirror");
         gui.actionPerformed(new GuiButton(5, 0, 0, "M"));
         gui.actionPerformed(new GuiButton(5, 0, 0, "M"));
         require((Boolean)field(gui, "mirror") == mirror, "two GUI mirrors did not restore pose");

         for (int i = 0; i <= selected.sizeY; i++) {
            gui.actionPerformed(new GuiButton(7, 0, 0, "+"));
         }

         require(integer(gui, "layer") == -1, "layer sequence did not wrap to auto");
         List<?> totals = (List<?>)field(gui, "totals");
         int count = 0;

         for (Object raw : totals) {
            count += ((ItemStack)raw).stackSize;
         }

         require(count == selected.cells.size(), "GUI bill of materials did not equal occupied cells");
         gui.actionPerformed(new GuiButton(materials ? 9 : 8, 0, 0, "view"));
         gui.updateScreen();
         require(mc.currentScreen == gui, "valid GUI owner was rejected");
         ImmersivePetroleum.logger
            .info(
               "PROJECTOR_GUI_NAVIGATION_PASS template={} cells={} materialKinds={} materials={} rotate=true mirror=true layer=true",
               new Object[]{id, count, totals.size(), materials}
            );
         return gui;
      } catch (ReflectiveOperationException var13) {
         throw new IllegalStateException("projector GUI navigation fixture", var13);
      }
   }

   public static void verifyResourceReload(Minecraft mc) {
      try {
         Field models = ProjectorRenderer.class.getDeclaredField("MODELS");
         models.setAccessible(true);
         Map<?, ?> cache = (Map<?, ?>)models.get(null);
         List<Integer> lists = new ArrayList<>();

         for (Object raw : cache.values()) {
            for (Object value : ((Map)raw).values()) {
               lists.add((Integer)value);
            }
         }

         require(!lists.isEmpty(), "no compiled native models to release");

         for (int list : lists) {
            require(GL11.glIsList(list), "uncompiled model receipt");
         }

         Constructor<ProjectorClient> constructor = ProjectorClient.class.getDeclaredConstructor();
         constructor.setAccessible(true);
         constructor.newInstance().onResourceManagerReload(mc.getResourceManager());
         require(cache.isEmpty() && ProjectorClient.selectedView() == null, "reload listener retained model/view ownership");

         for (int list : lists) {
            require(!GL11.glIsList(list), "native display list leaked after reload listener");
         }

         mc.refreshResources();
         require(cache.isEmpty() && ProjectorClient.selectedView() == null, "resource manager did not leave an empty projector cache");
         ImmersivePetroleum.logger
            .info("PROJECTOR_RESOURCE_RELOAD_PASS releasedLists={} nativeDeleted=true viewsCleared=true resourceManager=true", new Object[]{lists.size()});
      } catch (ReflectiveOperationException var8) {
         throw new IllegalStateException("projector cache fixture", var8);
      }
   }

   private static Object field(Object owner, String name) throws ReflectiveOperationException {
      Field field = owner.getClass().getDeclaredField(name);
      field.setAccessible(true);
      return field.get(owner);
   }

   private static void require(boolean condition, String message) {
      if (!condition) {
         throw new IllegalStateException("PROJECTOR_GUI_AUDIT_FAIL " + message);
      }
   }

   private static int integer(Object owner, String name) {
      try {
         Field field = owner.getClass().getDeclaredField(name);
         field.setAccessible(true);
         return field.getInt(owner);
      } catch (ReflectiveOperationException var3) {
         throw new IllegalStateException("projector GUI fixture field " + name, var3);
      }
   }
}
