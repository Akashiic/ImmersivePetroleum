package flaxbeard.immersivepetroleum.client.render;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.client.model.ModelPumpjackArm;
import flaxbeard.immersivepetroleum.client.render.obj.IPObjRender;
import flaxbeard.immersivepetroleum.client.render.obj.TileRenderObjMultiblock;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityPumpjack;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Pumpjack drawn with the original Immersive Petroleum model (multiblock/pumpjack.obj). */
@SideOnly(Side.CLIENT)
public final class TileRenderPumpjack extends TileRenderObjMultiblock<TileEntityPumpjack> {
   private static final ResourceLocation ARMATURE = IPObjRender.texture("models/pumpjack_armature.png");
   private final ModelPumpjackArm arm = new ModelPumpjackArm();

   public TileRenderPumpjack() {
      super(TileEntityPumpjack.class, "multiblock/pumpjack.obj", "multiblock/pumpjack_base.png");
   }

   @Override
   protected boolean shouldRender(TileEntityPumpjack tile) {
      return tile.formed && tile.isMasterPart();
   }

   @Override
   protected int[] worldOffset(TileEntityPumpjack tile, int dx, int dz) {
      PumpjackStructure.WorldPos origin = PumpjackStructure.toWorld(0, 0, 0, tile.getFacing(), tile.mirrored, PumpjackStructure.MASTER);
      PumpjackStructure.WorldPos moved = PumpjackStructure.toWorld(
         0, 0, 0, tile.getFacing(), tile.mirrored, new PumpjackStructure.LocalPos(PumpjackStructure.MASTER.x + dx, PumpjackStructure.MASTER.y, PumpjackStructure.MASTER.z + dz)
      );
      return new int[]{moved.x - origin.x, moved.z - origin.z};
   }

   @Override
   protected void renderDynamic(TileEntityPumpjack tile, float partialTicks, boolean reflected) {
      float ticks = tile.activeTicks + (tile.active ? partialTicks : 0.0F);
      // Upstream draws the armature in a frame where template (x, z) = (armZ - 1, 6 - armX).
      GL11.glPushMatrix();
      GL11.glTranslatef(-1.0F, 0.0F, 6.0F);
      GL11.glRotatef(90.0F, 0.0F, 1.0F, 0.0F);
      IPObjRender.bind(ARMATURE);
      this.arm.render(1.5F * ticks);
      GL11.glPopMatrix();
   }
}
