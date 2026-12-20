package flaxbeard.immersivepetroleum.client.flarestack;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.client.audio.PetroleumSoundLifecycle;
import flaxbeard.immersivepetroleum.client.diagnostics.FlarestackRendererProbe;
import flaxbeard.immersivepetroleum.common.flarestack.PetroleumFlarestackContent;
import flaxbeard.immersivepetroleum.common.flarestack.TileEntityFlarestack;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.IItemRenderer.ItemRendererHelper;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class FlarestackClient {
   private static final WeakHashMap<TileEntityFlarestack, FlarestackClient.Loop> SOUNDS = new WeakHashMap<>();
   private static long windTick = Long.MIN_VALUE;
   private static double wx;
   private static double wz;

   private FlarestackClient() {
   }

   public static void register() {
      PetroleumSoundLifecycle.register(new Runnable() {
         @Override
         public void run() {
            for (FlarestackClient.Loop loop : FlarestackClient.SOUNDS.values()) {
               loop.stop();
               Minecraft.getMinecraft().getSoundHandler().stopSound(loop);
            }

            FlarestackClient.SOUNDS.clear();
            FlarestackClient.windTick = Long.MIN_VALUE;
         }
      });
      FlarestackRenderer renderer = new FlarestackRenderer();
      ClientRegistry.bindTileEntitySpecialRenderer(TileEntityFlarestack.class, renderer);
      if ("smoke".equals(System.getProperty("immersivepetroleum.flarestackRendererProbe", "").trim())) {
         FlarestackRendererProbe probe = new FlarestackRendererProbe(renderer);
         MinecraftForge.EVENT_BUS.register(probe);
         FMLCommonHandler.instance().bus().register(probe);
      }

      MinecraftForgeClient.registerItemRenderer(Item.getItemFromBlock(PetroleumFlarestackContent.BLOCK_FLARESTACK), new IItemRenderer() {
         public boolean handleRenderType(ItemStack item, ItemRenderType type) {
            return type != ItemRenderType.FIRST_PERSON_MAP;
         }

         public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper) {
            return true;
         }

         public void renderItem(ItemRenderType type, ItemStack item, Object... data) {
            GL11.glPushAttrib(8193);
            GL11.glPushMatrix();

            try {
               Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
               GL11.glTranslated(0.5, 0.0, 0.5);
               GL11.glScaled(0.56, 0.56, 0.56);
               FlarestackRenderer.draw(15728880);
            } finally {
               GL11.glPopMatrix();
               GL11.glPopAttrib();
            }
         }
      });
   }

   public static double windX(World world) {
      wind(world);
      return wx;
   }

   public static double windZ(World world) {
      wind(world);
      return wz;
   }

   private static void wind(World world) {
      long now = world.getTotalWorldTime();
      if (windTick != now) {
         windTick = now;
         long a = Math.floorDiv(now, 20L);
         double fraction = Math.floorMod(now, 20L) / 20.0;
         double first = angle(a);
         double second = angle(a + 1L);
         double delta = Math.atan2(Math.sin(second - first), Math.cos(second - first));
         double current = first + delta * fraction;
         wx = Math.sin(current) * 0.1;
         wz = Math.cos(current) * 0.1;
      }
   }

   private static double angle(long second) {
      long hash = second * 6364136223846793005L + 1442695040888963407L;
      hash ^= hash >>> 23;
      return (hash & 16777215L) * 3.7450702829239286E-7;
   }

   public static void tick(TileEntityFlarestack tile) {
      Minecraft mc = Minecraft.getMinecraft();
      World world = tile.getWorldObj();
      FlarestackClient.Loop loop = SOUNDS.get(tile);
      boolean visible = !tile.isInvalid() && !tile.isPublished() && world == mc.theWorld && mc.thePlayer != null;
      double distance = visible
         ? mc.thePlayer.getDistanceSq(tile.xCoord + 0.5, tile.yCoord + 1.5, tile.zCoord + 0.5)
         : Double.MAX_VALUE;
      boolean audible = PetroleumSoundLifecycle.enabled() && visible && tile.isActive() && distance <= 256.0;
      if (!audible) {
         if (loop != null) {
            loop.stop();
            mc.getSoundHandler().stopSound(loop);
            SOUNDS.remove(tile);
         }
      } else if (loop == null || loop.isDonePlaying() || loop.interrupted()) {
         if (loop != null) {
            loop.stop();
            mc.getSoundHandler().stopSound(loop);
         }

         loop = new FlarestackClient.Loop(tile);
         SOUNDS.put(tile, loop);
         mc.getSoundHandler().playSound(loop);
      }

      if (visible && !(distance > 4096.0) && !tile.isQuarantined()) {
         long tick = world.getTotalWorldTime();
         double x = tile.xCoord + 0.5 + (world.rand.nextDouble() - 0.5) * 0.4375;
         double z = tile.zCoord + 0.5 + (world.rand.nextDouble() - 0.5) * 0.4375;
         if (tile.isActive() && tick % 2L == 0L) {
            if (mc.gameSettings.particleSetting == 2 || mc.gameSettings.particleSetting == 1 && world.rand.nextInt(3) == 0) {
               return;
            }

            mc.effectRenderer
               .addEffect(
                  new FlareFireParticle(
                     world, x, tile.yCoord + 1.875 + world.rand.nextDouble() * 0.2, z, 0.0625 + tile.getDrained() / 250.0 * 0.125
                  )
               );
         } else if (!tile.isActive() && tick % 5L == 0L) {
            world.spawnParticle(
               "flame",
               x,
               tile.yCoord + 1.6,
               z,
               (world.rand.nextDouble() - 0.5) * 0.00625,
               0.025,
               (world.rand.nextDouble() - 0.5) * 0.00625
            );
         }
      }
   }

   private static final class Loop extends MovingSound {
      private final PetroleumSoundLifecycle.Owner<TileEntityFlarestack> owner;
      private long checkedAt = PetroleumSoundLifecycle.tickCount();

      Loop(TileEntityFlarestack tile) {
         super(new ResourceLocation("immersivepetroleum", "flarestack_fire"));
         this.owner = new PetroleumSoundLifecycle.Owner<>(tile);
         this.volume = 1.0F;
         this.field_147663_c = 0.75F;
         this.repeat = true;
         this.field_147665_h = 0;
         this.xPosF = tile.xCoord + 0.5F;
         this.yPosF = tile.yCoord + 1.5F;
         this.zPosF = tile.zCoord + 0.5F;
      }

      void stop() {
         this.donePlaying = true;
         this.repeat = false;
      }

      boolean interrupted() {
         long now = PetroleumSoundLifecycle.tickCount();
         if (now - this.checkedAt < 40L) {
            return false;
         } else {
            this.checkedAt = now;
            return !Minecraft.getMinecraft().getSoundHandler().isSoundPlaying(this);
         }
      }

      public void update() {
         TileEntityFlarestack tile = this.owner.getLive();
         Minecraft mc = Minecraft.getMinecraft();
         if (tile == null
            || tile.isInvalid()
            || !tile.isActive()
            || tile.getWorldObj() != mc.theWorld
            || mc.thePlayer == null
            || mc.thePlayer.getDistanceSq(this.xPosF, this.yPosF, this.zPosF) > 256.0) {
            this.stop();
         }
      }
   }
}
