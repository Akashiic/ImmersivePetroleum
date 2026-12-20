package flaxbeard.immersivepetroleum.client.motorboat;

import flaxbeard.immersivepetroleum.client.audio.PetroleumSoundLifecycle;
import flaxbeard.immersivepetroleum.common.motorboat.EntityMotorboat;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.util.ResourceLocation;

public final class MotorboatSound extends MovingSound {
   private final WeakReference<EntityMotorboat> owner;
   private long checkedAt = PetroleumSoundLifecycle.tickCount();

   public MotorboatSound(EntityMotorboat boat) {
      super(new ResourceLocation("immersiveengineering:dieselGenerator"));
      this.owner = new WeakReference<>(boat);
      this.repeat = true;
      this.volume = 0.3F;
      this.field_147663_c = 0.5F;
      this.update();
   }

   public void finish() {
      this.donePlaying = true;
      this.repeat = false;
   }

   public boolean interrupted() {
      long now = PetroleumSoundLifecycle.tickCount();
      if (now - this.checkedAt < 40L) {
         return false;
      } else {
         this.checkedAt = now;
         return !Minecraft.getMinecraft().getSoundHandler().isSoundPlaying(this);
      }
   }

   public void update() {
      EntityMotorboat boat = this.owner.get();
      if (boat == null) {
         this.finish();
      } else {
         Minecraft client = Minecraft.getMinecraft();
         if (client.theWorld == boat.worldObj
            && client.thePlayer != null
            && boat.engineAudible()
            && !(client.thePlayer.getDistanceSqToEntity(boat) > 4096.0)
            && boat.worldObj.getEntityByID(boat.getEntityId()) == boat) {
            int input = boat.controls();
            boolean moving = (input & 12) != 0;
            boolean boost = (input & 20) == 20;
            this.volume = moving ? 0.5F : 0.3F;
            this.field_147663_c = moving ? (boost ? 0.9F : 0.7F) : 0.5F;
            this.xPosF = (float)boat.posX;
            this.yPosF = (float)boat.posY;
            this.zPosF = (float)boat.posZ;
         } else {
            this.finish();
         }
      }
   }
}
