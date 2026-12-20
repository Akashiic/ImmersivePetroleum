package flaxbeard.immersivepetroleum.common.motorboat;

import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

public final class EntityMotorboatSeat extends Entity {
   private UUID hostUuid;
   private EntityMotorboat host;
   private int orphanTicks;

   public EntityMotorboatSeat(World world) {
      super(world);
      this.setSize(0.1F, 0.1F);
      this.noClip = true;
      this.yOffset = 0.0F;
   }

   EntityMotorboatSeat(World world, EntityMotorboat host) {
      this(world);
      this.host = host;
      this.hostUuid = host.getUniqueID();
      this.dataWatcher.updateObject(20, host.getEntityId());
      this.setPosition(host.posX, host.posY, host.posZ);
   }

   /** The boat this seat belongs to, or null while it is not bound. */
   public EntityMotorboat host() {
      return this.host;
   }

   UUID hostUuid() {
      return this.hostUuid;
   }

   protected void entityInit() {
      this.dataWatcher.addObject(20, -1);
   }

   public boolean canBeCollidedWith() {
      return false;
   }

   public boolean canBePushed() {
      return false;
   }

   public boolean isPushedByWater() {
      return false;
   }

   public void onUpdate() {
      if (this.worldObj.isRemote) {
         Entity candidate = this.worldObj.getEntityByID(this.dataWatcher.getWatchableObjectInt(20));
         if (candidate instanceof EntityMotorboat && ((EntityMotorboat)candidate).isTrackedSeat(this.getEntityId())) {
            this.follow((EntityMotorboat)candidate);
         }
      } else {
         if (this.host != null && (!this.host.ownsSeat(this) || !this.host.bound())) {
            this.host = null;
         }

         if (this.host == null
            && this.hostUuid != null
            && this.worldObj
               .checkChunksExist(
                  MathHelper.floor_double(this.posX) - 4,
                  Math.max(0, MathHelper.floor_double(this.posY) - 3),
                  MathHelper.floor_double(this.posZ) - 4,
                  MathHelper.floor_double(this.posX) + 4,
                  Math.min(this.worldObj.getHeight() - 1, MathHelper.floor_double(this.posY) + 3),
                  MathHelper.floor_double(this.posZ) + 4
               )) {
            for (Object raw : this.worldObj.getEntitiesWithinAABB(EntityMotorboat.class, this.boundingBox.expand(3.0, 2.0, 3.0))) {
               EntityMotorboat candidate = (EntityMotorboat)raw;
               if (this.hostUuid.equals(candidate.getUniqueID()) && candidate.ownsSeat(this)) {
                  this.host = candidate;
                  break;
               }
            }
         }

         if (this.host != null) {
            this.orphanTicks = 0;
            this.dataWatcher.updateObject(20, this.host.getEntityId());
            this.follow(this.host);
         } else if (++this.orphanTicks > 200) {
            this.setDead();
         }
      }
   }

   void follow(EntityMotorboat boat) {
      this.host = boat;
      this.setPosition(boat.posX, boat.posY, boat.posZ);
      this.rotationYaw = boat.rotationYaw;
      this.updateRiderPosition();
   }

   public void updateRiderPosition() {
      if (this.host != null && this.riddenByEntity != null) {
         this.host.positionPassenger(this.riddenByEntity, -0.6);
      }
   }

   public void setDead() {
      if (this.riddenByEntity != null) {
         this.riddenByEntity.mountEntity(null);
      }

      super.setDead();
   }

   protected void readEntityFromNBT(NBTTagCompound tag) {
      this.host = null;

      try {
         this.hostUuid = UUID.fromString(tag.getString("motorboatHost"));
      } catch (RuntimeException var3) {
         this.hostUuid = null;
      }
   }

   protected void writeEntityToNBT(NBTTagCompound tag) {
      if (this.hostUuid != null) {
         tag.setString("motorboatHost", this.hostUuid.toString());
      }
   }
}
