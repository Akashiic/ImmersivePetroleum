package flaxbeard.immersivepetroleum.client.materials;

import cpw.mods.fml.client.registry.RenderingRegistry;
import flaxbeard.immersivepetroleum.common.compat.materials.BlockPetroleumCandle;
import flaxbeard.immersivepetroleum.common.compat.materials.PetroleumLegacyMaterialContent;

public final class LegacyMaterialClient {
   private static boolean registered;

   private LegacyMaterialClient() {
   }

   public static synchronized void register() {
      if (!registered) {
         int renderId = RenderingRegistry.getNextAvailableRenderId();
         BlockPetroleumCandle.setRenderId(renderId);
         RenderingRegistry.registerBlockHandler(new CandleRenderer(renderId));
         if (PetroleumLegacyMaterialContent.CANDLE.getRenderType() != renderId) {
            throw new IllegalStateException("candle render id was not installed");
         } else {
            registered = true;
         }
      }
   }
}
