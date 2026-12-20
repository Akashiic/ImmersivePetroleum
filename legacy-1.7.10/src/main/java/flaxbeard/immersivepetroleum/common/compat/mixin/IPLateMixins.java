package flaxbeard.immersivepetroleum.common.compat.mixin;

import com.gtnewhorizon.gtnhmixins.ILateMixinLoader;
import com.gtnewhorizon.gtnhmixins.LateMixin;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Late mixins into Immersive Engineering. They replace the old ASM coremod: every injector uses
 * {@code require = 0}, so a changed IE jar disables the affected feature and logs a warning
 * instead of stopping the game at boot.
 */
@LateMixin
public class IPLateMixins implements ILateMixinLoader {
   @Override
   public String getMixinConfig() {
      return "mixins.immersivepetroleum.late.json";
   }

   @Override
   public List<String> getMixins(Set<String> loadedMods) {
      List<String> mixins = new ArrayList<>();
      if (loadedMods.contains("ImmersiveEngineering")) {
         mixins.add("ItemDrillMixin");
         mixins.add("IEPotionsMixin");
         mixins.add("TileEntityRefineryMixin");
         mixins.add("ContainerRefineryMixin");
      }
      return mixins;
   }
}
