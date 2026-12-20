package flaxbeard.immersivepetroleum.client.motorboat;

import cpw.mods.fml.client.registry.RenderingRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import flaxbeard.immersivepetroleum.client.audio.PetroleumSoundLifecycle;
import flaxbeard.immersivepetroleum.common.motorboat.EntityMotorboat;
import flaxbeard.immersivepetroleum.common.motorboat.EntityMotorboatSeat;
import flaxbeard.immersivepetroleum.common.motorboat.MotorboatContent;
import flaxbeard.immersivepetroleum.common.motorboat.MotorboatInputMessage;
import flaxbeard.immersivepetroleum.common.motorboat.MotorboatNetwork;
import flaxbeard.immersivepetroleum.common.motorboat.MotorboatUpgrade;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.common.MinecraftForge;

public final class MotorboatClient {
   private static final Map<EntityMotorboat, MotorboatSound> SOUNDS = new IdentityHashMap<>();
   private static boolean initialized;
   private EntityMotorboat last;
   private int lastFlags = -1;
   private int sequence;
   private int ticks;

   private MotorboatClient() {
   }

   public static void init() {
      if (!initialized) {
         initialized = true;
         RenderingRegistry.registerEntityRenderingHandler(EntityMotorboat.class, new MotorboatRenderer());
         RenderingRegistry.registerEntityRenderingHandler(EntityMotorboatSeat.class, new MotorboatRenderer.Seat());
         MotorboatItemRenderer item = new MotorboatItemRenderer();
         MinecraftForgeClient.registerItemRenderer(MotorboatContent.BOAT, item);

         for (MotorboatUpgrade upgrade : MotorboatUpgrade.values()) {
            MinecraftForgeClient.registerItemRenderer(MotorboatContent.upgrade(upgrade), item);
         }

         FMLCommonHandler.instance().bus().register(new MotorboatClient());
         PetroleumSoundLifecycle.register(new Runnable() {
            @Override
            public void run() {
               MotorboatClient.clearSounds();
            }
         });
         if ("smoke".equals(System.getProperty("immersivepetroleum.motorboatRendererProbe", ""))) {
            MotorboatRendererProbe probe = new MotorboatRendererProbe();
            FMLCommonHandler.instance().bus().register(probe);
            MinecraftForge.EVENT_BUS.register(probe);
         }
      }
   }

   public static void observe(EntityMotorboat boat) {
      if (PetroleumSoundLifecycle.enabled() && SOUNDS.size() < 128 && !SOUNDS.containsKey(boat) && boat.engineAudible()) {
         Minecraft client = Minecraft.getMinecraft();
         if (client.thePlayer != null && !(client.thePlayer.getDistanceSqToEntity(boat) > 4096.0)) {
            MotorboatSound sound = new MotorboatSound(boat);
            if (!sound.isDonePlaying()) {
               SOUNDS.put(boat, sound);
               client.getSoundHandler().playSound(sound);
            }
         }
      }
   }

   private static void clearSounds() {
      for (MotorboatSound sound : SOUNDS.values()) {
         sound.finish();
         Minecraft.getMinecraft().getSoundHandler().stopSound(sound);
      }

      SOUNDS.clear();
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         Minecraft client = Minecraft.getMinecraft();
         this.ticks++;
         Iterator<Entry<EntityMotorboat, MotorboatSound>> iterator = SOUNDS.entrySet().iterator();

         while (iterator.hasNext()) {
            Entry<EntityMotorboat, MotorboatSound> entry = iterator.next();
            MotorboatSound sound = entry.getValue();
            sound.update();
            if (!PetroleumSoundLifecycle.enabled()) {
               sound.finish();
            }

            if (sound.isDonePlaying()) {
               client.getSoundHandler().stopSound(sound);
               iterator.remove();
            } else if (sound.interrupted()) {
               sound.finish();
               client.getSoundHandler().stopSound(sound);
               MotorboatSound replacement = new MotorboatSound(entry.getKey());
               if (replacement.isDonePlaying()) {
                  iterator.remove();
               } else {
                  entry.setValue(replacement);
                  client.getSoundHandler().playSound(replacement);
               }
            }
         }

         EntityMotorboat boat = client.thePlayer != null && client.thePlayer.ridingEntity instanceof EntityMotorboat
            ? (EntityMotorboat)client.thePlayer.ridingEntity
            : null;
         if (boat == null) {
            this.last = null;
            this.lastFlags = -1;
         } else {
            int flags = 0;
            if (client.currentScreen == null) {
               if (client.gameSettings.keyBindLeft.getIsKeyPressed()) {
                  flags |= 1;
               }

               if (client.gameSettings.keyBindRight.getIsKeyPressed()) {
                  flags |= 2;
               }

               if (client.gameSettings.keyBindForward.getIsKeyPressed()) {
                  flags |= 4;
               }

               if (client.gameSettings.keyBindBack.getIsKeyPressed()) {
                  flags |= 8;
               }

               if (client.gameSettings.keyBindJump.getIsKeyPressed()) {
                  flags |= 16;
               }
            }

            if (this.last != boat || this.lastFlags != flags || this.ticks % 5 == 0) {
               this.sequence = this.sequence + 1 & 65535;
               MotorboatNetwork.send(new MotorboatInputMessage(boat.getEntityId(), this.sequence, flags));
               this.last = boat;
               this.lastFlags = flags;
            }

            observe(boat);
         }
      }
   }
}
