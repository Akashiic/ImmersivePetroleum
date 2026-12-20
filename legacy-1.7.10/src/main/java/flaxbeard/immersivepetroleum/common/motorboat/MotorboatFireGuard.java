package flaxbeard.immersivepetroleum.common.motorboat;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;

/**
 * Upstream CommonEventHandler boat immunity: riders of a fireproof (reinforced hull) motorboat
 * take no lava or fire damage and stop burning, and someone who steps off it into lava gets the
 * one-hit "anti_fire" grace. 1.7.10 has no mount event, so the dismount is seen in the rider's
 * update when the boat it rode last tick is no longer its mount.
 */
public final class MotorboatFireGuard {
   private static final String LAST_BOAT = "immersivepetroleum.lastFireproofBoat";
   private static final String GRACE = "immersivepetroleum.antiDismountFire";

   static EntityMotorboat boatOf(Entity entity) {
      Entity mount = entity == null ? null : entity.ridingEntity;
      if (mount instanceof EntityMotorboat) {
         return (EntityMotorboat)mount;
      }
      return mount instanceof EntityMotorboatSeat ? ((EntityMotorboatSeat)mount).host() : null;
   }

   static boolean fireproof(EntityMotorboat boat) {
      return boat != null && boat.hasUpgrade(MotorboatUpgrade.REINFORCED_HULL);
   }

   private static boolean fireDamage(DamageSource source) {
      return source == DamageSource.lava || source == DamageSource.onFire || source == DamageSource.inFire;
   }

   @SubscribeEvent
   public void onAttack(LivingAttackEvent event) {
      if (!fireDamage(event.source)) {
         return;
      }
      EntityLivingBase living = event.entityLiving;
      if (fireproof(boatOf(living))) {
         event.setCanceled(true);
         return;
      }
      NBTTagCompound data = living.getEntityData();
      if (living.isBurning() && data.hasKey(GRACE)) {
         if (living.worldObj.getTotalWorldTime() <= data.getLong(GRACE)) {
            living.extinguish();
            event.setCanceled(true);
         }
         data.removeTag(GRACE);
      }
   }

   @SubscribeEvent
   public void onUpdate(LivingEvent.LivingUpdateEvent event) {
      EntityLivingBase living = event.entityLiving;
      if (living.worldObj.isRemote) {
         return;
      }
      NBTTagCompound data = living.getEntityData();
      EntityMotorboat boat = boatOf(living);
      if (fireproof(boat)) {
         if (living.isBurning()) {
            living.extinguish();
         }
         data.setInteger(LAST_BOAT, boat.getEntityId());
      } else if (data.hasKey(LAST_BOAT)) {
         Entity last = living.worldObj.getEntityByID(data.getInteger(LAST_BOAT));
         data.removeTag(LAST_BOAT);
         if (last instanceof EntityMotorboat && boat == null && inLava((EntityMotorboat)last)) {
            data.setLong(GRACE, living.worldObj.getTotalWorldTime() + 2L);
            living.extinguish();
         }
      }
   }

   private static boolean inLava(EntityMotorboat boat) {
      int x = MathHelper.floor_double(boat.posX);
      int y = MathHelper.floor_double(boat.posY);
      int z = MathHelper.floor_double(boat.posZ);
      return boat.worldObj.getBlock(x, y, z).getMaterial() == Material.lava
         || boat.worldObj.getBlock(x, y - 1, z).getMaterial() == Material.lava;
   }
}
