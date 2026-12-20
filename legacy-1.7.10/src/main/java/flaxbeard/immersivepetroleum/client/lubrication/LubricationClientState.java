package flaxbeard.immersivepetroleum.client.lubrication;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.lubrication.LubricationMachines;
import flaxbeard.immersivepetroleum.common.lubrication.LubricationNetwork;
import flaxbeard.immersivepetroleum.common.lubrication.PetroleumLubricationContent;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

@SideOnly(Side.CLIENT)
public final class LubricationClientState {
   private World world;
   private final Map<String, LubricationNetwork.Snapshot> snapshots = new LinkedHashMap<>();

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         World current = Minecraft.getMinecraft().theWorld;
         if (current != this.world) {
            this.world = current;
            this.snapshots.clear();
            LubricationNetwork.clear();
         }

         if (this.world != null) {
            LubricationNetwork.Snapshot value;
            for (int processed = 0; processed < 256 && (value = LubricationNetwork.poll()) != null; processed++) {
               if (value.dimension == this.world.provider.dimensionId) {
                  String key = value.x + ":" + value.y + ":" + value.z;
                  this.snapshots.remove(key);
                  if (value.remaining >= 0) {
                     if (this.snapshots.size() >= 4096) {
                        Iterator<String> keys = this.snapshots.keySet().iterator();
                        keys.next();
                        keys.remove();
                     }

                     this.snapshots.put(key, value);
                  }
               }
            }

            if (PetroleumConfig.enableOilCan) {
               Iterator<LubricationNetwork.Snapshot> it = this.snapshots.values().iterator();

               while (it.hasNext()) {
                  value = it.next();
                  if (!this.world.blockExists(value.x, value.y, value.z)) {
                     it.remove();
                  } else {
                     LubricationMachines.Target target = LubricationMachines.resolve(this.world, value.x, value.y, value.z);
                     if (target == null) {
                        it.remove();
                     } else {
                        if (LubricationMachines.isActive(target)) {
                           LubricationMachines.animate(target);
                           if (value.remaining % 50 == 0) {
                              PetroleumLubricationContent.particles.drips(this.world, value.x + 0.5, value.y + 1.5, value.z + 0.5);
                           }
                        }

                        if (value.remaining-- <= 0) {
                           it.remove();
                        }
                     }
                  }
               }
            }
         }
      }
   }
}
