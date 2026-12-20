package flaxbeard.immersivepetroleum.client.gasgenerator;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.client.audio.PetroleumSoundLifecycle;
import flaxbeard.immersivepetroleum.client.diagnostics.GasGeneratorRendererProbe;
import flaxbeard.immersivepetroleum.common.gasgenerator.PetroleumGasGeneratorContent;
import flaxbeard.immersivepetroleum.common.gasgenerator.TileEntityGasGenerator;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.IItemRenderer.ItemRendererHelper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class GasGeneratorClient {
   private static final WeakHashMap<TileEntityGasGenerator, GasGeneratorClient.Loop> SOUNDS = new WeakHashMap<>();

   private GasGeneratorClient() {
   }

   public static void register() {
      PetroleumSoundLifecycle.register(new Runnable() {
         @Override
         public void run() {
            for (GasGeneratorClient.Loop loop : GasGeneratorClient.SOUNDS.values()) {
               loop.stop();
               Minecraft.getMinecraft().getSoundHandler().stopSound(loop);
            }

            GasGeneratorClient.SOUNDS.clear();
         }
      });
      GasGeneratorRenderer renderer = new GasGeneratorRenderer();
      ClientRegistry.bindTileEntitySpecialRenderer(TileEntityGasGenerator.class, renderer);
      if ("smoke".equals(System.getProperty("immersivepetroleum.gasGeneratorRendererProbe", "").trim())) {
         GasGeneratorRendererProbe probe = new GasGeneratorRendererProbe(renderer);
         MinecraftForge.EVENT_BUS.register(probe);
         FMLCommonHandler.instance().bus().register(probe);
      }

      MinecraftForgeClient.registerItemRenderer(Item.getItemFromBlock(PetroleumGasGeneratorContent.BLOCK_GAS_GENERATOR), new IItemRenderer() {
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
               GasGeneratorRenderer.draw(false, 15728880);
            } finally {
               GL11.glPopMatrix();
               GL11.glPopAttrib();
            }
         }
      });
   }

   public static void tick(TileEntityGasGenerator tile) {
      Minecraft mc = Minecraft.getMinecraft();
      GasGeneratorClient.Loop loop = SOUNDS.get(tile);
      boolean audible = PetroleumSoundLifecycle.enabled()
         && tile.isActive()
         && !tile.isInvalid()
         && mc.theWorld == tile.getWorldObj()
         && mc.thePlayer != null
         && mc.thePlayer.getDistanceSq(tile.xCoord + 0.5, tile.yCoord + 0.5, tile.zCoord + 0.5) <= 64.0;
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

         loop = new GasGeneratorClient.Loop(tile);
         SOUNDS.put(tile, loop);
         mc.getSoundHandler().playSound(loop);
      }

      if (tile.isActive() && tile.getWorldObj().getTotalWorldTime() % 4L == 0L) {
         ForgeDirection facing = tile.getFacing();
         ForgeDirection right = facing.getRotation(ForgeDirection.UP);
         tile.getWorldObj()
            .spawnParticle(
               tile.getWorldObj().rand.nextInt(10) == 0 ? "largesmoke" : "smoke",
               tile.xCoord + 0.5 - facing.offsetX / 3.0 + right.offsetX * 0.48,
               tile.yCoord + 0.4,
               tile.zCoord + 0.5 - facing.offsetZ / 3.0 + right.offsetZ * 0.48,
               right.offsetX * 0.025,
               0.0,
               right.offsetZ * 0.025
            );
      }
   }

   private static final class Loop extends MovingSound {
      private final PetroleumSoundLifecycle.Owner<TileEntityGasGenerator> owner;
      private long checkedAt = PetroleumSoundLifecycle.tickCount();

      Loop(TileEntityGasGenerator tile) {
         super(new ResourceLocation("immersiveengineering", "dieselGenerator"));
         this.owner = new PetroleumSoundLifecycle.Owner(tile);
         this.volume = 0.3F;
         this.field_147663_c = 1.25F;
         this.repeat = true;
         this.field_147665_h = 0;
         this.xPosF = tile.xCoord + 0.5F;
         this.yPosF = tile.yCoord + 0.5F;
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
         TileEntityGasGenerator tile = (TileEntityGasGenerator)this.owner.getLive();
         Minecraft mc = Minecraft.getMinecraft();
         if (tile == null
            || tile.isInvalid()
            || !tile.isActive()
            || tile.getWorldObj() != mc.theWorld
            || mc.thePlayer == null
            || mc.thePlayer.getDistanceSq(this.xPosF, this.yPosF, this.zPosF) > 64.0) {
            this.stop();
         }
      }
   }
}
