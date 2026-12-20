package flaxbeard.immersivepetroleum.common.fluids.world;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;

final class PetroleumFluidContact {
   private static final Map<Entity, PetroleumFluidContact.Contact> SERVER = new WeakHashMap<>();
   private static final Map<Entity, PetroleumFluidContact.Contact> CLIENT = new WeakHashMap<>();

   private PetroleumFluidContact() {
   }

   static void apply(World world, Entity entity, double drag, Potion potion, int duration, int amplifier) {
      if (entity instanceof EntityLivingBase) {
         Map<Entity, PetroleumFluidContact.Contact> contacts = world.isRemote ? CLIENT : SERVER;
         PetroleumFluidContact.Contact contact = contacts.get(entity);
         if (contact == null) {
            contact = new PetroleumFluidContact.Contact();
            contacts.put(entity, contact);
         }

         if (contact.world == null || contact.world.get() != world || contact.tick != entity.ticksExisted) {
            if (contact.world == null || contact.world.get() != world) {
               contact.world = new WeakReference<>(world);
            }

            contact.tick = entity.ticksExisted;
            contact.drag = 0.8;
            contact.potion = -1;
            contact.duration = contact.amplifier = -1;
         }

         if (drag < contact.drag) {
            double ratio = drag / contact.drag;
            entity.motionX *= ratio;
            entity.motionY *= ratio;
            entity.motionZ *= ratio;
            contact.drag = drag;
         }

         if (!world.isRemote && potion != null && (contact.potion != potion.id || contact.amplifier < amplifier || contact.duration < duration)
            )
          {
            ((EntityLivingBase)entity).addPotionEffect(new PotionEffect(potion.id, duration, amplifier));
            contact.potion = potion.id;
            contact.amplifier = amplifier;
            contact.duration = duration;
         }
      }
   }

   private static final class Contact {
      WeakReference<World> world;
      int tick = -1;
      int potion = -1;
      int duration = -1;
      int amplifier = -1;
      double drag = 0.8;

      private Contact() {
      }
   }
}
