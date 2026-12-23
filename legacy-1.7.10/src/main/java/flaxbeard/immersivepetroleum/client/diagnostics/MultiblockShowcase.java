package flaxbeard.immersivepetroleum.client.diagnostics;

import blusunrize.immersiveengineering.api.MultiblockHandler.IMultiblock;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerMaterials;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerStructure;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickMaterials;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickStructure;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationMaterials;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStructure;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterMaterials;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterStructure;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankMaterials;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankStructure;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackMaterials;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackStructure;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockCokerUnit;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockDerrick;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockDistillationTower;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockHydrotreater;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockOilTank;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockPumpjack;
import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * Development-only visual check. With {@code -Dimmersivepetroleum.showcase=all} (or a comma list of
 * machine names) the client creates a superflat creative world, builds each multiblock from its real
 * template, forms it through the real {@code createStructure} path, photographs it and moves on.
 * Screenshots land in {@code screenshots/showcase-<machine>-<facing>[-mirrored].png}.
 */
@SideOnly(Side.CLIENT)
public final class MultiblockShowcase {
   /** {@code -Dimmersivepetroleum.showcaseHeldProjector=true}: also show the projector item in hand, hotbar and on the ground. */
   private static final boolean HELD_PROJECTOR = Boolean.getBoolean("immersivepetroleum.showcaseHeldProjector");

   public static final String PROPERTY = "immersivepetroleum.showcase";
   private static final int BASE_X = 0;
   private static final int BASE_Y = 4;
   private static final int BASE_Z = 40;
   private final List<Shot> shots = new ArrayList<>();
   private int index;
   private volatile int stage;
   private volatile String buildError;
   private volatile double[] bounds;
   private boolean worldRequested;
   private volatile boolean requestGui;
   private int wait;

   private MultiblockShowcase(String filter) {
      Machine[] machines = new Machine[]{
         new Machine("pumpjack", PumpjackStructure.class, PumpjackMaterials.class, MultiblockPumpjack.INSTANCE),
         new Machine("derrick", DerrickStructure.class, DerrickMaterials.class, MultiblockDerrick.INSTANCE),
         new Machine("distillation", DistillationStructure.class, DistillationMaterials.class, MultiblockDistillationTower.INSTANCE),
         new Machine("coker", CokerStructure.class, CokerMaterials.class, MultiblockCokerUnit.INSTANCE),
         new Machine("hydrotreater", HydrotreaterStructure.class, HydrotreaterMaterials.class, MultiblockHydrotreater.INSTANCE),
         new Machine("oiltank", OilTankStructure.class, OilTankMaterials.class, MultiblockOilTank.INSTANCE),
         new Machine("small", null, null, null)
      };

      for (Machine machine : machines) {
         if ("all".equals(filter) || ("," + filter + ",").contains("," + machine.name + ",")) {
            this.shots.add(new Shot(machine, ForgeDirection.NORTH, false));
            this.shots.add(new Shot(machine, ForgeDirection.EAST, machine.structure != null));
            if (guiId(machine.name) >= 0) {
               this.shots.add(new Shot(machine, ForgeDirection.NORTH, false).withGui());
            }
            if ("pumpjack".equals(machine.name) || machine.structure == null) {
               this.shots.add(new Shot(machine, ForgeDirection.SOUTH, false));
               this.shots.add(new Shot(machine, ForgeDirection.WEST, false));
            }
         }
      }
   }

   public static void registerIfRequested() {
      String filter = System.getProperty(PROPERTY, "").trim();
      if (!filter.isEmpty()) {
         MultiblockShowcase showcase = new MultiblockShowcase(filter);
         FMLCommonHandler.instance().bus().register(showcase);
         MinecraftForge.EVENT_BUS.register(showcase);
         ImmersivePetroleum.logger.info("IP_SHOWCASE scheduled {} shots", new Object[]{showcase.shots.size()});
      }
   }

   @SubscribeEvent
   public void serverTick(TickEvent.ServerTickEvent event) {
      if (event.phase != TickEvent.Phase.END || this.index >= this.shots.size()) {
         return;
      }

      MinecraftServer server = MinecraftServer.getServer();
      if (server == null || server.worldServers == null || server.worldServers.length == 0) {
         return;
      }

      WorldServer world = server.worldServers[0];
      Shot shot = this.shots.get(this.index);
      try {
         if (this.stage == 1) {
            this.bounds = shot.build(world);
            this.stage = 2;
         } else if (this.stage == 2 && this.requestGui) {
            this.requestGui = false;
            shot.openGui(world, server);
         } else if (this.stage == 4) {
            shot.clear(world);
            this.stage = 5;
         }
      } catch (Exception e) {
         this.buildError = e.toString();
         ImmersivePetroleum.logger.error("IP_SHOWCASE build failed for " + shot.name(), e);
         this.stage = 2;
      }
   }

   @SubscribeEvent
   public void clientTick(TickEvent.ClientTickEvent event) {
      if (event.phase != TickEvent.Phase.END) {
         return;
      }

      Minecraft mc = Minecraft.getMinecraft();
      // Headless X server never gives the window focus: keep the integrated server ticking.
      mc.gameSettings.pauseOnLostFocus = false;
      if (mc.theWorld == null || mc.thePlayer == null) {
         if (!this.worldRequested && mc.currentScreen instanceof GuiMainMenu) {
            this.worldRequested = true;
            WorldSettings settings = new WorldSettings(1L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT);
            mc.launchIntegratedServer("ip-showcase-" + System.currentTimeMillis(), "IP Showcase", settings);
         }

         return;
      }

      if (this.index >= this.shots.size()) {
         ImmersivePetroleum.logger.info("IP_SHOWCASE_DONE shots={}", new Object[]{this.shots.size()});
         mc.shutdown();
         return;
      }

      boolean guiShot = this.index < this.shots.size() && this.shots.get(this.index).gui && this.stage >= 2 && this.stage <= 3;
      if (mc.currentScreen != null && !guiShot) {
         mc.displayGuiScreen(null);
      }
      mc.thePlayer.capabilities.isFlying = true;
      mc.gameSettings.hideGUI = !HELD_PROJECTOR;
      if (HELD_PROJECTOR) {
         // Hand + hotbar + a dropped copy show the first-person, inventory and entity item renders.
         mc.thePlayer.inventory.currentItem = 0;
         mc.thePlayer.inventory.mainInventory[0] = new net.minecraft.item.ItemStack(flaxbeard.immersivepetroleum.common.projector.PetroleumProjectorContent.ITEM_PROJECTOR);
         mc.thePlayer.inventory.mainInventory[1] = new net.minecraft.item.ItemStack(flaxbeard.immersivepetroleum.common.projector.PetroleumProjectorContent.ITEM_PROJECTOR);
         if (this.stage == 2 && this.wait == 1) {
            net.minecraft.entity.item.EntityItem drop = new net.minecraft.entity.item.EntityItem(mc.theWorld, mc.thePlayer.posX + mc.thePlayer.getLookVec().xCoord * 2.0,
               mc.thePlayer.posY - 0.5, mc.thePlayer.posZ + mc.thePlayer.getLookVec().zCoord * 2.0, new net.minecraft.item.ItemStack(flaxbeard.immersivepetroleum.common.projector.PetroleumProjectorContent.ITEM_PROJECTOR));
            drop.motionX = drop.motionY = drop.motionZ = 0.0;
            drop.delayBeforeCanPickup = 10000;
            mc.theWorld.spawnEntityInWorld(drop);
         }
      }
      Shot shot = this.shots.get(this.index);
      switch (this.stage) {
         case 0:
            if (++this.wait > 60) {
               this.wait = 0;
               this.stage = 1;
            }
            break;
         case 2:
            if (this.buildError != null) {
               ImmersivePetroleum.logger.error("IP_SHOWCASE_FAIL {} {}", new Object[]{shot.name(), this.buildError});
               this.buildError = null;
            }

            if (!shot.gui) {
               this.aim(mc, this.bounds, shot.machine.name.equals("oiltank") ? -1.0 : 1.0);
            }
            if (shot.machine.name.equals("small") && this.wait % 2 == 0) {
               // Flarestack flame particles (the fixture has no gas feed).
               mc.effectRenderer.addEffect(new flaxbeard.immersivepetroleum.client.flarestack.FlareFireParticle(
                  mc.theWorld, BASE_X + 0.5 + (mc.theWorld.rand.nextDouble() - 0.5) * 0.4375, BASE_Y + 1.875, BASE_Z + 0.5 + (mc.theWorld.rand.nextDouble() - 0.5) * 0.4375, 0.125));
            }
            if (shot.gui && this.wait == 35 && mc.currentScreen instanceof flaxbeard.immersivepetroleum.client.gui.GuiDerrick
               && Boolean.getBoolean("immersivepetroleum.showcaseDerrickEditor")) {
               // Open the route editor for the screenshot (dev-only, MCP names).
               try {
                  java.lang.reflect.Field f = net.minecraft.client.gui.GuiScreen.class.getDeclaredField("buttonList");
                  f.setAccessible(true);
                  java.lang.reflect.Method m = net.minecraft.client.gui.GuiScreen.class.getDeclaredMethod("actionPerformed", net.minecraft.client.gui.GuiButton.class);
                  m.setAccessible(true);
                  for (Object raw : new ArrayList<Object>((List<?>)f.get(mc.currentScreen))) {
                     if (((net.minecraft.client.gui.GuiButton)raw).id == 10) {
                        m.invoke(mc.currentScreen, raw);
                     }
                  }
               } catch (ReflectiveOperationException e) {
                  ImmersivePetroleum.logger.warn("IP_SHOWCASE derrick editor", e);
               }
            }
            if (shot.gui && this.wait == 15) {
               this.requestGui = true;
            }
            if (++this.wait > 50) {
               this.wait = 0;
               this.stage = 3;
            }
            break;
         case 3:
            if (!shot.gui) {
               this.aim(mc, this.bounds, shot.machine.name.equals("oiltank") ? -1.0 : 1.0);
            }
            ImmersivePetroleum.logger.info("IP_SHOWCASE_SCREEN {} player={},{},{}", new Object[]{mc.currentScreen == null ? "none" : mc.currentScreen.getClass().getSimpleName(), mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ});
            String file = "showcase-" + shot.name() + (shot.gui ? "-gui" : "") + ".png";
            ScreenShotHelper.saveScreenshot(mc.mcDataDir, file, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            ImmersivePetroleum.logger.info("IP_SHOWCASE_SHOT {}", new Object[]{new File(new File(mc.mcDataDir, "screenshots"), file).getAbsolutePath()});
            this.stage = 4;
            break;
         case 5:
            if (++this.wait > 10) {
               this.wait = 0;
               this.index++;
               this.stage = 1;
            }
            break;
         default:
            break;
      }
   }

   private void aim(Minecraft mc, double[] b, double side) {
      if (b == null) {
         return;
      }

      double cx = (b[0] + b[3]) / 2.0;
      double cy = (b[1] + b[4]) / 2.0;
      double cz = (b[2] + b[5]) / 2.0;
      double size = Math.max(Math.max(b[3] - b[0], b[4] - b[1]), b[5] - b[2]);
      double dist = size * 0.95 + 2.5;
      double ex = cx + dist * 0.62;
      double ey = cy + dist * 0.35;
      double ez = cz - side * dist * 0.78;
      double dx = cx - ex;
      double dy = cy - ey;
      double dz = cz - ez;
      float yaw = (float)(Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
      float pitch = (float)(-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
      mc.thePlayer.setPositionAndRotation(ex, ey - mc.thePlayer.getEyeHeight() + mc.thePlayer.yOffset, ez, yaw, pitch);
      mc.thePlayer.prevRotationYaw = yaw;
      mc.thePlayer.prevRotationPitch = pitch;
      mc.thePlayer.rotationYawHead = yaw;
      mc.thePlayer.prevRotationYawHead = yaw;
      mc.thePlayer.motionX = mc.thePlayer.motionY = mc.thePlayer.motionZ = 0.0;
   }

   /** GUI id of a machine screen, or -1. */
   static int guiId(String name) {
      switch (name) {
         case "derrick": return 0;
         case "hydrotreater": return 1;
         case "coker": return 2;
         case "distillation": return 3;
         default: return -1;
      }
   }

   private static final class Machine {
      final String name;
      final Class<?> structure;
      final Class<?> materials;
      final IMultiblock multiblock;

      Machine(String name, Class<?> structure, Class<?> materials, IMultiblock multiblock) {
         this.name = name;
         this.structure = structure;
         this.materials = materials;
         this.multiblock = multiblock;
      }
   }

   private static final class Shot {
      final Machine machine;
      final ForgeDirection facing;
      final boolean mirrored;
      final List<int[]> placed = new ArrayList<>();
      final List<net.minecraft.entity.Entity> frames = new ArrayList<>();
      boolean gui;

      Shot(Machine machine, ForgeDirection facing, boolean mirrored) {
         this.machine = machine;
         this.facing = facing;
         this.mirrored = mirrored;
      }

      Shot withGui() {
         this.gui = true;
         return this;
      }

      String name() {
         return this.machine.name + "-" + this.facing.name().toLowerCase() + (this.mirrored ? "-mirrored" : "");
      }

      double[] build(WorldServer world) throws Exception {
         if (this.machine.structure == null) {
            return this.buildSmall(world);
         }
         Class<?> s = this.machine.structure;
         Class<?> localPos = Class.forName(s.getName() + "$LocalPos");
         Method toWorld = s.getMethod("toWorld", int.class, int.class, int.class, ForgeDirection.class, boolean.class, localPos);
         Method stackFor = null;
         Method worldMeta = null;
         Method matches = null;
         for (Method m : this.machine.materials.getMethods()) {
            if (m.getName().equals("stackFor")) {
               stackFor = m;
            } else if (m.getName().equals("getWorldMeta") || m.getName().equals("getMeta")) {
               worldMeta = m;
            } else if (m.getName().equals("matches")) {
               matches = m;
            }
         }

         Object master = s.getField("MASTER").get(null);
         int my = localPos.getField("y").getInt(master);
         int baseY = BASE_Y + my;
         double[] b = new double[]{Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
         List<?> entries = (List<?>)s.getMethod("getEntries").invoke(null);
         for (Object entry : entries) {
            Object pos = entry.getClass().getMethod("getPos").invoke(entry);
            Object component = entry.getClass().getMethod("getComponent").invoke(entry);
            Object wp = toWorld.invoke(null, BASE_X, baseY, BASE_Z, this.facing, this.mirrored, pos);
            int x = wp.getClass().getField("x").getInt(wp);
            int y = wp.getClass().getField("y").getInt(wp);
            int z = wp.getClass().getField("z").getInt(wp);
            ItemStack stack = (ItemStack)stackFor.invoke(null, component);
            Block block = Block.getBlockFromItem(stack.getItem());
            int meta = worldMeta != null ? (Integer)worldMeta.invoke(null, component) : stack.getItem().getMetadata(stack.getItemDamage());
            IEParts.place(world, x, y, z, block, meta, 3);
            this.placed.add(new int[]{x, y, z});
            b[0] = Math.min(b[0], x);
            b[1] = Math.min(b[1], y);
            b[2] = Math.min(b[2], z);
            b[3] = Math.max(b[3], x + 1);
            b[4] = Math.max(b[4], y + 1);
            b[5] = Math.max(b[5], z + 1);
         }

         if (matches != null) {
            for (Object entry : entries) {
               Object pos = entry.getClass().getMethod("getPos").invoke(entry);
               Object component = entry.getClass().getMethod("getComponent").invoke(entry);
               Object wp = toWorld.invoke(null, BASE_X, baseY, BASE_Z, this.facing, this.mirrored, pos);
               if (!(Boolean)matches.invoke(null, world, wp, component)) {
                  int x = wp.getClass().getField("x").getInt(wp);
                  int y = wp.getClass().getField("y").getInt(wp);
                  int z = wp.getClass().getField("z").getInt(wp);
                  ImmersivePetroleum.logger.warn("IP_SHOWCASE_MISMATCH {} {} at {},{},{} block={} meta={} tile={}", new Object[]{this.name(), component, x, y, z,
                     Block.blockRegistry.getNameForObject(world.getBlock(x, y, z)), world.getBlockMetadata(x, y, z), world.getTileEntity(x, y, z)});
                  break;
               }
            }
         }

         Object trigger = s.getField("TRIGGER").get(null);
         Object tw = toWorld.invoke(null, BASE_X, baseY, BASE_Z, this.facing, this.mirrored, trigger);
         int tx = tw.getClass().getField("x").getInt(tw);
         int ty = tw.getClass().getField("y").getInt(tw);
         int tz = tw.getClass().getField("z").getInt(tw);
         boolean formed = this.machine.multiblock.createStructure(world, tx, ty, tz, 1, FakePlayerFactory.getMinecraft(world));
         ImmersivePetroleum.logger.info("IP_SHOWCASE_BUILD {} blocks={} formed={}", new Object[]{this.name(), entries.size(), formed});
         if (!formed) {
            throw new IllegalStateException("createStructure returned false");
         }

         // Half-fill the oil tank through its top input port so the gauge shows up in the shot.
         net.minecraftforge.fluids.Fluid oil = net.minecraftforge.fluids.FluidRegistry.getFluid("crudeoil");
         if (oil != null && this.machine.name.equals("oiltank")) {
            flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankStructure.WorldPos top = flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankStructure.toWorld(
               BASE_X, baseY, BASE_Z, this.facing, this.mirrored, flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankState.Port.TOP.pos);
            net.minecraft.tileentity.TileEntity portTile = world.getTileEntity(top.x, top.y, top.z);
            int filled = portTile instanceof net.minecraftforge.fluids.IFluidHandler
               ? ((net.minecraftforge.fluids.IFluidHandler)portTile).fill(ForgeDirection.UP, new net.minecraftforge.fluids.FluidStack(oil, 512000), true) : -1;
            ImmersivePetroleum.logger.info("IP_SHOWCASE_FILL {} {}", new Object[]{this.name(), filled});
         }

         return b;
      }

      /** Fills the distillation tower, powers it, and opens the machine screen for the real player. */
      void openGui(WorldServer world, MinecraftServer server) throws Exception {
         Class<?> s = this.machine.structure;
         Class<?> localPos = Class.forName(s.getName() + "$LocalPos");
         Method toWorld = s.getMethod("toWorld", int.class, int.class, int.class, ForgeDirection.class, boolean.class, localPos);
         Object master = s.getField("MASTER").get(null);
         int baseY = BASE_Y + localPos.getField("y").getInt(master);
         Object mw = toWorld.invoke(null, BASE_X, baseY, BASE_Z, this.facing, this.mirrored, master);
         int mx = mw.getClass().getField("x").getInt(mw);
         int my = mw.getClass().getField("y").getInt(mw);
         int mz = mw.getClass().getField("z").getInt(mw);
         net.minecraft.tileentity.TileEntity tile = world.getTileEntity(mx, my, mz);
         if (tile instanceof flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower) {
            flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower tower = (flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower)tile;
            int filled = tower.getFluidState().fillInput("crudeoil", 12000, false);
            tower.energyStorage.receiveEnergy(16000, false);
            ImmersivePetroleum.logger.info("IP_SHOWCASE_GUI_FILL {}", new Object[]{filled});
         }
         net.minecraft.entity.player.EntityPlayerMP player = (net.minecraft.entity.player.EntityPlayerMP)server.getConfigurationManager().playerEntityList.get(0);
         player.playerNetServerHandler.setPlayerLocation(mx + 3.5, my + 1, mz + 3.5, 0F, 0F);
         ImmersivePetroleum.logger.info("IP_SHOWCASE_GUI_OPEN tile={} useable={}", new Object[]{tile,
            tile instanceof flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower && ((flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower)tile).isUseableByPlayer(player)});
         player.openGui(ImmersivePetroleum.instance, guiId(this.machine.name), world, mx, my, mz);
         ImmersivePetroleum.logger.info("IP_SHOWCASE_GUI_CONTAINER {}", new Object[]{player.openContainer.getClass().getSimpleName()});
      }

      /** Places the single-block machines in a row with a fake player looking toward {@link #facing}. */
      double[] buildSmall(WorldServer world) {
         String[] items = {"flarestack", "gas_generator", "auto_lubricator", "seismic_survey"};
         net.minecraftforge.common.util.FakePlayer player = FakePlayerFactory.getMinecraft(world);
         float yaw = this.facing == ForgeDirection.SOUTH ? 0F : this.facing == ForgeDirection.WEST ? 90F : this.facing == ForgeDirection.NORTH ? 180F : 270F;
         player.rotationYaw = yaw;
         player.rotationYawHead = yaw;
         player.rotationPitch = 0F;
         int y = BASE_Y - 1;
         for (int i = 0; i < items.length; i++) {
            int x = BASE_X + i * 3;
            int z = BASE_Z;
            player.setPosition(x + 0.5 - 4 * this.facing.offsetX, BASE_Y, z + 0.5 - 4 * this.facing.offsetZ);
            net.minecraft.item.Item item = cpw.mods.fml.common.registry.GameRegistry.findItem("immersivepetroleum", items[i]);
            ItemStack held = item == null ? null : new ItemStack(item);
            player.inventory.setInventorySlotContents(player.inventory.currentItem, held);
            boolean ok = item != null && item.onItemUse(held, player, world, x, y, z, 1, 0.5F, 1.0F, 0.5F);
            player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
            ImmersivePetroleum.logger.info("IP_SHOWCASE_PLACE {} {} ok={}", new Object[]{this.name(), items[i], ok});
            for (int dy = 0; dy < 3; dy++) {
               this.placed.add(new int[]{x, BASE_Y + dy, z});
            }
         }
         // Well pipes (intact over broken) and a seismic map in an item frame, to show their upstream looks.
         int px = BASE_X + 3 * items.length;
         net.minecraft.block.Block pipe = cpw.mods.fml.common.registry.GameRegistry.findBlock("immersivepetroleum", "well_pipe");
         if (pipe != null) {
            world.setBlock(px, BASE_Y, BASE_Z, pipe, 1, 2);
            world.setBlock(px, BASE_Y + 1, BASE_Z, pipe, 0, 2);
            this.placed.add(new int[]{px, BASE_Y, BASE_Z});
            this.placed.add(new int[]{px, BASE_Y + 1, BASE_Z});
         }
         int fx = px + 2;
         int fy = BASE_Y + 1;
         world.setBlock(fx + this.facing.offsetX, fy, BASE_Z + this.facing.offsetZ, Blocks.stone, 0, 2);
         this.placed.add(new int[]{fx + this.facing.offsetX, fy, BASE_Z + this.facing.offsetZ});
         int dir = this.facing == ForgeDirection.SOUTH ? 2 : this.facing == ForgeDirection.WEST ? 3 : this.facing == ForgeDirection.NORTH ? 0 : 1;
         net.minecraft.entity.item.EntityItemFrame frame = new net.minecraft.entity.item.EntityItemFrame(world, fx, fy, BASE_Z, dir);
         byte[] scan = new byte[flaxbeard.immersivepetroleum.common.survey.SurveyReport.CELLS];
         byte[] deposits = new byte[scan.length];
         for (int i = 0; i < scan.length; i++) {
            int cx = i % 65 - 32;
            int cz = i / 65 - 32;
            double r = Math.sqrt((cx - 8) * (cx - 8) + (cz + 5) * (cz + 5));
            scan[i] = (byte)Math.max(30, Math.min(255, (int)(230 - r * 9 + (i * 7919 % 23))));
            deposits[i] = (byte)(r < 10 ? 1 : 0);
         }
         flaxbeard.immersivepetroleum.common.survey.SurveyReport report = flaxbeard.immersivepetroleum.common.survey.SurveyReport.map(
            fx, BASE_Z, 0, java.util.UUID.randomUUID(), scan, deposits);
         net.minecraft.item.Item result = cpw.mods.fml.common.registry.GameRegistry.findItem("immersivepetroleum", "survey_result");
         if (result != null) {
            ItemStack stack = new ItemStack(result);
            stack.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
            stack.getTagCompound().setTag(flaxbeard.immersivepetroleum.common.survey.SurveyReport.KEY, report.write());
            frame.setDisplayedItem(stack);
            world.spawnEntityInWorld(frame);
            this.frames.add(frame);
         }
         return new double[]{BASE_X, BASE_Y, BASE_Z, fx, BASE_Y + 2, BASE_Z + 1};
      }

      void clear(WorldServer world) {
         for (int[] p : this.placed) {
            world.removeTileEntity(p[0], p[1], p[2]);
            world.setBlock(p[0], p[1], p[2], Blocks.air, 0, 2);
         }

         this.placed.clear();
         for (net.minecraft.entity.Entity frame : this.frames) {
            frame.setDead();
         }
         this.frames.clear();
      }
   }
}
