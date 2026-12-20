package flaxbeard.immersivepetroleum.client.lubrication;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.client.diagnostics.LubricationRendererProbe;
import flaxbeard.immersivepetroleum.client.render.TileRenderAutoLubricator;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.items.ItemOilCan;
import flaxbeard.immersivepetroleum.common.lubrication.LubricationMachines;
import flaxbeard.immersivepetroleum.common.lubrication.PetroleumLubricationContent;
import flaxbeard.immersivepetroleum.common.tile.TileEntityAutoLubricator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraft.world.World;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.IItemRenderer.ItemRendererHelper;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fluids.FluidStack;
import org.lwjgl.opengl.GL11;

@SideOnly(Side.CLIENT)
public final class LubricationClient {
   private LubricationClient() {
   }

   public static void register() {
      TileRenderAutoLubricator renderer = new TileRenderAutoLubricator();
      ClientRegistry.bindTileEntitySpecialRenderer(TileEntityAutoLubricator.class, renderer);
      if ("smoke".equals(System.getProperty("immersivepetroleum.lubricationRendererProbe", ""))) {
         LubricationRendererProbe probe = new LubricationRendererProbe(renderer);
         FMLCommonHandler.instance().bus().register(probe);
         MinecraftForge.EVENT_BUS.register(probe);
      }

      MinecraftForgeClient.registerItemRenderer(
         Item.getItemFromBlock(PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR), new LubricationClient.ItemRenderer(false)
      );
      MinecraftForgeClient.registerItemRenderer(PetroleumLubricationContent.ITEM_OIL_CAN, new LubricationClient.ItemRenderer(true));
      MinecraftForge.EVENT_BUS.register(new LubricationClient.Ghost());
      FMLCommonHandler.instance().bus().register(new LubricationClientState());
      PetroleumLubricationContent.particles = new PetroleumLubricationContent.ParticleSink() {
         @Override
         public void drips(World world, double x, double y, double z) {
            for (int i = 0; i < 3; i++) {
               Minecraft.getMinecraft()
                  .effectRenderer
                  .addEffect(
                     new EntityLubricantDrop(world, x + (world.rand.nextDouble() - 0.5) * 0.3, y, z + (world.rand.nextDouble() - 0.5) * 0.3)
                  );
            }
         }
      };
   }

   public static final class Ghost {
      @SubscribeEvent
      public void draw(RenderWorldLastEvent event) {
         if (PetroleumConfig.enableAutoLubricator) {
            Minecraft mc = Minecraft.getMinecraft();
            EntityPlayer player = mc.thePlayer;
            if (player != null
               && mc.theWorld != null
               && player.getHeldItem() != null
               && player.getHeldItem().getItem() == Item.getItemFromBlock(PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR)) {
               MovingObjectPosition hit = mc.objectMouseOver;
               if (hit != null && hit.typeOfHit == MovingObjectType.BLOCK) {
                  LubricationMachines.Target target = LubricationMachines.resolve(mc.theWorld, hit.blockX, hit.blockY, hit.blockZ);
                  LubricationMachines.Placement p = LubricationMachines.getPlacement(target);
                  if (p != null && mc.theWorld.blockExists(p.x, p.y, p.z)) {
                     boolean available = PetroleumLubricationContent.BLOCK_AUTO_LUBRICATOR.canPlaceBlockAt(mc.theWorld, p.x, p.y, p.z);
                     double x = player.lastTickPosX + (player.posX - player.lastTickPosX) * event.partialTicks;
                     double y = player.lastTickPosY + (player.posY - player.lastTickPosY) * event.partialTicks;
                     double z = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * event.partialTicks;
                     GL11.glPushMatrix();
                     GL11.glPushAttrib(24837);

                     try {
                        GL11.glTranslated(p.x - x, p.y - y, p.z - z);
                        GL11.glDisable(3553);
                        GL11.glDisable(2896);
                        GL11.glEnable(3042);
                        GL11.glBlendFunc(770, 771);
                        GL11.glDepthMask(false);
                        GL11.glColor4f(available ? 0.3F : 1.0F, available ? 0.95F : 0.3F, 0.3F, 0.75F);
                        GL11.glLineWidth(2.0F);
                        GL11.glBegin(1);

                        for (int i = 0; i < 4; i++) {
                           double ax = i != 0 && i != 3 ? 0.9 : 0.1;
                           double az = i < 2 ? 0.1 : 0.9;
                           int j = (i + 1) % 4;
                           double bx = j != 0 && j != 3 ? 0.9 : 0.1;
                           double bz = j < 2 ? 0.1 : 0.9;
                           vertex(ax, 0.0, az, bx, 0.0, bz);
                           vertex(ax, 2.0, az, bx, 2.0, bz);
                           vertex(ax, 0.0, az, ax, 2.0, az);
                        }

                        double ex = 0.5 + p.facing.offsetX * 0.9;
                        double ez = 0.5 + p.facing.offsetZ * 0.9;
                        vertex(0.5, 0.12, 0.5, ex, 0.12, ez);
                        vertex(
                           ex, 0.12, ez, ex - p.facing.offsetX * 0.25 + p.facing.offsetZ * 0.15, 0.12, ez - p.facing.offsetZ * 0.25 - p.facing.offsetX * 0.15
                        );
                        vertex(
                           ex, 0.12, ez, ex - p.facing.offsetX * 0.25 - p.facing.offsetZ * 0.15, 0.12, ez - p.facing.offsetZ * 0.25 + p.facing.offsetX * 0.15
                        );
                        GL11.glEnd();
                     } finally {
                        GL11.glPopAttrib();
                        GL11.glPopMatrix();
                     }
                  }
               }
            }
         }
      }

      private static void vertex(double x0, double y0, double z0, double x1, double y1, double z1) {
         GL11.glVertex3d(x0, y0, z0);
         GL11.glVertex3d(x1, y1, z1);
      }
   }

   public static final class ItemRenderer implements IItemRenderer {
      private final boolean can;

      public ItemRenderer(boolean can) {
         this.can = can;
      }

      public boolean handleRenderType(ItemStack stack, ItemRenderType type) {
         return true;
      }

      public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack stack, ItemRendererHelper helper) {
         return true;
      }

      public void renderItem(ItemRenderType type, ItemStack stack, Object... data) {
         boolean cull = GL11.glIsEnabled(2884);
         GL11.glPushMatrix();

         try {
            Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
            GL11.glDisable(2884);
            if (!this.can) {
               GL11.glScalef(0.55F, 0.55F, 0.55F);
               GL11.glTranslatef(0.5F, -0.25F, 0.5F);
            } else {
               GL11.glTranslatef(0.45F, 0.15F, 0.5F);
               GL11.glRotatef(-30.0F, 0.0F, 1.0F, 0.0F);
            }

            FluidStack fluid = this.can ? ((ItemOilCan)stack.getItem()).getFluid(stack) : null;
            if (this.can) {
               TileRenderAutoLubricator.drawCan(fluid == null ? 0 : fluid.amount, 15728880);
            } else {
               TileEntityAutoLubricator tile = new TileEntityAutoLubricator();
               if (stack.hasTagCompound() && stack.getTagCompound().hasKey("lubricatorState", 10)) {
                  tile.readState(stack.getTagCompound().getCompoundTag("lubricatorState"));
               }

               TileRenderAutoLubricator.drawModel(tile.getFluidAmount(), false, 15728880);
            }
         } finally {
            if (cull) {
               GL11.glEnable(2884);
            } else {
               GL11.glDisable(2884);
            }

            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glPopMatrix();
         }
      }
   }
}
