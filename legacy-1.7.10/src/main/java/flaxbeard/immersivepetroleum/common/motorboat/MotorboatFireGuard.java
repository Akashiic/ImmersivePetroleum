package flaxbeard.immersivepetroleum.common.motorboat;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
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
   // Kept in memory, not in the entity's NBT: writing ForgeData on every living entity each tick
   // gave every mob a saved tag, and a saved entity id means nothing after a reload.
   private final Map<EntityLivingBase, EntityMotorboat> lastBoat = new WeakHashMap<>();
   private final Map<EntityLivingBase, Long> grace = new WeakHashMap<>();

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
      Long until = living.isBurning() ? this.grace.remove(living) : null;
      if (until != null && living.worldObj.getTotalWorldTime() <= until) {
         living.extinguish();
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public void onUpdate(LivingEvent.LivingUpdateEvent event) {
      EntityLivingBase living = event.entityLiving;
      if (living.worldObj.isRemote) {
         return;
      }
      EntityMotorboat boat = boatOf(living);
      if (fireproof(boat)) {
         if (living.isBurning()) {
            living.extinguish();
         }
         this.lastBoat.put(living, boat);
      } else if (!this.lastBoat.isEmpty()) {
         EntityMotorboat last = this.lastBoat.remove(living);
         if (last != null && !last.isDead && last.worldObj == living.worldObj && boat == null && inLava(last)) {
            this.grace.put(living, living.worldObj.getTotalWorldTime() + 2L);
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
