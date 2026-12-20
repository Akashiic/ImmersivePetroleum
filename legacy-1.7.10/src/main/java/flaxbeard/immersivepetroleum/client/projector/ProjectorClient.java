package flaxbeard.immersivepetroleum.client.projector;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.projector.ItemProjector;
import flaxbeard.immersivepetroleum.common.projector.PetroleumProjectorContent;
import flaxbeard.immersivepetroleum.common.projector.ProjectorCatalog;
import flaxbeard.immersivepetroleum.common.projector.ProjectorMessage;
import flaxbeard.immersivepetroleum.common.projector.ProjectorNetwork;
import flaxbeard.immersivepetroleum.common.projector.ProjectorSettings;
import flaxbeard.immersivepetroleum.common.projector.ProjectorTemplate;
import flaxbeard.immersivepetroleum.common.projector.ProjectorTransform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraft.world.World;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent.Text;
import net.minecraftforge.common.MinecraftForge;

@SideOnly(Side.CLIENT)
public final class ProjectorClient implements IResourceManagerReloadListener {
   private static final ProjectorView[] VIEWS = new ProjectorView[9];
   private static final KeyBinding FLIP = new KeyBinding("key.immersivepetroleum.projector.flip", 33, "Immersive Petroleum");
   private static final KeyBinding MENU = new KeyBinding("key.immersivepetroleum.projector.menu", 25, "Immersive Petroleum");
   private static World lastWorld;
   private static int nextSlot;
   private static boolean registered;

   private ProjectorClient() {
   }

   public static void register() {
      if (!registered) {
         registered = true;
         ProjectorClient events = new ProjectorClient();
         FMLCommonHandler.instance().bus().register(events);
         MinecraftForge.EVENT_BUS.register(events);
         ClientRegistry.registerKeyBinding(FLIP);
         ClientRegistry.registerKeyBinding(MENU);
         MinecraftForgeClient.registerItemRenderer(PetroleumProjectorContent.ITEM_PROJECTOR, new ProjectorItemRenderer());
         if (Minecraft.getMinecraft().getResourceManager() instanceof IReloadableResourceManager) {
            ((IReloadableResourceManager)Minecraft.getMinecraft().getResourceManager()).registerReloadListener(events);
         }

         if ("smoke".equals(System.getProperty("immersivepetroleum.projectorRendererProbe", ""))) {
            ProjectorRendererProbe probe = new ProjectorRendererProbe();
            FMLCommonHandler.instance().bus().register(probe);
            MinecraftForge.EVENT_BUS.register(probe);
         }
      }
   }

   public static void open() {
      Minecraft mc = Minecraft.getMinecraft();
      if (PetroleumConfig.enableProjector && mc.thePlayer != null && ItemProjector.settings(mc.thePlayer.getCurrentEquippedItem()) != null) {
         mc.displayGuiScreen(new GuiProjector());
      }
   }

   public static ProjectorView selectedView() {
      Minecraft mc = Minecraft.getMinecraft();
      return mc.thePlayer == null ? null : VIEWS[mc.thePlayer.inventory.currentItem];
   }

   public static void send(int action, String name, int rotation, boolean mirror, int layer) {
      Minecraft mc = Minecraft.getMinecraft();
      if (mc.thePlayer != null) {
         ProjectorSettings s = ItemProjector.settings(mc.thePlayer.getCurrentEquippedItem());
         if (s != null) {
            ProjectorNetwork.send(new ProjectorMessage(s, mc.thePlayer.inventory.currentItem, action, name, rotation, mirror, layer));
         }
      }
   }

   private static void clear() {
      for (int i = 0; i < VIEWS.length; i++) {
         VIEWS[i] = null;
      }

      ProjectorRenderer.clear();
      nextSlot = 0;
   }

   public void onResourceManagerReload(IResourceManager manager) {
      clear();
      ProjectorCatalog.invalidate();
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         Minecraft mc = Minecraft.getMinecraft();
         if (lastWorld != mc.theWorld) {
            clear();
            lastWorld = mc.theWorld;
         }

         if (mc.theWorld != null && mc.thePlayer != null && PetroleumConfig.enableProjector) {
            if (mc.currentScreen == null) {
               if (MENU.isPressed()) {
                  open();
               }

               if (FLIP.isPressed()) {
                  ProjectorSettings s = ItemProjector.settings(mc.thePlayer.getCurrentEquippedItem());
                  if (s != null) {
                     send(2, s.multiblock, s.rotation, !s.mirrored, s.layer);
                  }
               }
            }

            int active = 0;

            for (int slot = 0; slot < 9; slot++) {
               ItemStack item = mc.thePlayer.inventory.getStackInSlot(slot);
               ProjectorSettings s = ItemProjector.settings(item);
               ProjectorTemplate t = s == null ? null : ProjectorCatalog.get(s.multiblock);
               if (s != null && t != null && s.projection && (!s.pinned || s.dimension == mc.thePlayer.dimension)) {
                  int x = s.x;
                  int y = s.y;
                  int z = s.z;
                  if (!s.pinned) {
                     MovingObjectPosition hit = mc.objectMouseOver;
                     if (slot != mc.thePlayer.inventory.currentItem
                        || hit == null
                        || hit.typeOfHit != MovingObjectType.BLOCK
                        || !mc.theWorld.blockExists(hit.blockX, hit.blockY, hit.blockZ)) {
                        VIEWS[slot] = null;
                        continue;
                     }

                     x = hit.blockX;
                     y = hit.blockY;
                     z = hit.blockZ;
                     if (hit.sideHit == 1 && !mc.theWorld.getBlock(x, y, z).isReplaceable(mc.theWorld, x, y, z)) {
                        y++;
                     }

                     ProjectorTransform transform = new ProjectorTransform(t.sizeX, t.sizeY, t.sizeZ, s.rotation, s.mirrored);
                     int facing = ItemProjector.horizontal(mc.thePlayer);
                     x = transform.alignX(x, facing);
                     z = transform.alignZ(z, facing);
                  }

                  int range = Math.max(1, PetroleumConfig.projectorRenderDistance);
                  if (mc.thePlayer.getDistanceSq(x + 0.5, y + 0.5, z + 0.5) > (double)range * range) {
                     VIEWS[slot] = null;
                  } else {
                     if (VIEWS[slot] == null || !VIEWS[slot].same(mc.theWorld, t, s, x, y, z, s.pinned)) {
                        VIEWS[slot] = new ProjectorView(mc.theWorld, t, s, x, y, z, s.pinned);
                     }

                     if (s.pinned) {
                        active++;
                     }
                  }
               } else {
                  VIEWS[slot] = null;
               }
            }

            int budget = Math.max(1, PetroleumConfig.projectorChecksPerTick);
            int share = Math.max(1, budget / Math.max(1, active));

            for (int n = 0; n < 9 && budget > 0; n++) {
               ProjectorView view = VIEWS[(nextSlot + n) % 9];
               if (view != null && view.fixed) {
                  budget -= view.scan.advance(Math.min(share, budget), view);
               }
            }

            nextSlot = (nextSlot + 1) % 9;
         } else {
            for (int i = 0; i < 9; i++) {
               VIEWS[i] = null;
            }
         }
      }
   }

   @SubscribeEvent
   public void wheel(MouseEvent event) {
      Minecraft mc = Minecraft.getMinecraft();
      if (event.dwheel != 0 && mc.currentScreen == null && mc.thePlayer != null && mc.thePlayer.isSneaking() && PetroleumConfig.enableProjector) {
         ProjectorSettings s = ItemProjector.settings(mc.thePlayer.getCurrentEquippedItem());
         if (s != null) {
            int rotation = s.rotation + (event.dwheel > 0 ? 3 : 1) & 3;
            send(1, s.multiblock, rotation, s.mirrored, s.layer);
            event.setCanceled(true);
         }
      }
   }

   @SubscribeEvent
   public void render(RenderWorldLastEvent event) {
      Minecraft mc = Minecraft.getMinecraft();
      if (PetroleumConfig.enableProjector && mc.theWorld != null && mc.thePlayer != null && mc.renderViewEntity != null) {
         double x = mc.renderViewEntity.lastTickPosX + (mc.renderViewEntity.posX - mc.renderViewEntity.lastTickPosX) * event.partialTicks;
         double y = mc.renderViewEntity.lastTickPosY + (mc.renderViewEntity.posY - mc.renderViewEntity.lastTickPosY) * event.partialTicks;
         double z = mc.renderViewEntity.lastTickPosZ + (mc.renderViewEntity.posZ - mc.renderViewEntity.lastTickPosZ) * event.partialTicks;

         for (ProjectorView view : VIEWS) {
            if (view != null && view.world == mc.theWorld) {
               ProjectorRenderer.render(view, x, y, z, mc.thePlayer.getCurrentEquippedItem());
            }
         }
      }
   }

   @SubscribeEvent
   public void overlay(Text event) {
      ProjectorView view = selectedView();
      if (view != null && view.fixed) {
         event.left.add("§b" + view.template.id + " §7" + view.scan.count((byte)2) + " / " + view.scan.size());
         event.left.add(StatCollector.translateToLocal("projector.immersivepetroleum.legend"));
         if (view.scan.visited() < view.scan.size()) {
            event.left.add(StatCollector.translateToLocal("projector.immersivepetroleum.checking") + " " + view.scan.visited() + "/" + view.scan.size());
         }

         if (view.scan.count((byte)4) > 0) {
            event.left.add(StatCollector.translateToLocal("projector.immersivepetroleum.unloaded"));
         }

         if (!view.template.exact) {
            event.left.add(StatCollector.translateToLocal("projector.immersivepetroleum.candidate"));
         }
      }
   }
}
