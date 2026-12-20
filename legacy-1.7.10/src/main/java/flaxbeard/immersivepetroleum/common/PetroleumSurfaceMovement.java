package flaxbeard.immersivepetroleum.common;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.util.MathHelper;
import net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent;

public final class PetroleumSurfaceMovement {
   private static final UUID MODIFIER_ID = UUID.fromString("85355c7e-eab4-4292-9627-359191bc2fd7");
   private static final AttributeModifier ASPHALT = new AttributeModifier(MODIFIER_ID, "Petroleum surface", 0.2, 2).setSaved(false);
   private static final AttributeModifier WAX = new AttributeModifier(MODIFIER_ID, "Petroleum surface", -0.05, 2).setSaved(false);

   @SubscribeEvent
   public void onLivingUpdate(LivingUpdateEvent event) {
      update(event.entityLiving);
   }

   public static void update(EntityLivingBase entity) {
      if (entity != null && entity.worldObj != null && !entity.worldObj.isRemote) {
         IAttributeInstance speed = entity.getEntityAttribute(SharedMonsterAttributes.movementSpeed);
         if (speed != null) {
            AttributeModifier next = null;
            if (entity.onGround && !entity.isDead && entity.ridingEntity == null) {
               int x = MathHelper.floor_double(entity.posX);
               int y = MathHelper.floor_double(entity.boundingBox.minY - 0.05);
               int z = MathHelper.floor_double(entity.posZ);
               if (entity.worldObj.blockExists(x, y, z)) {
                  Block surface = entity.worldObj.getBlock(x, y, z);
                  if (surface == PetroleumMaterialContent.PARAFFIN_WAX_BLOCK) {
                     next = WAX;
                  } else if (PetroleumConfig.asphaltSpeed
                     && (
                        surface == PetroleumMaterialContent.ASPHALT
                           || surface == PetroleumMaterialContent.ASPHALT_SLAB
                           || surface == PetroleumMaterialContent.ASPHALT_DOUBLE_SLAB
                           || surface == PetroleumMaterialContent.ASPHALT_STAIRS
                     )) {
                     next = ASPHALT;
                  }
               }
            }

            AttributeModifier old = speed.getModifier(MODIFIER_ID);
            if (old != null || next != null) {
               if (old == null || next == null || old.getAmount() != next.getAmount() || old.getOperation() != 2) {
                  if (old != null) {
                     speed.removeModifier(old);
                  }

                  if (next != null) {
                     speed.applyModifier(next);
                  }
               }
            }
         }
      }
   }
}
