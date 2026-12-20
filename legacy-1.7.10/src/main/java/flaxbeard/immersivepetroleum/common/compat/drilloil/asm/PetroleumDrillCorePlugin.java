package flaxbeard.immersivepetroleum.common.compat.drilloil.asm;

import cpw.mods.fml.relauncher.IFMLLoadingPlugin;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin.MCVersion;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin.Name;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin.SortingIndex;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin.TransformerExclusions;
import java.util.Map;

@Name("PetroleumDrillOil")
@MCVersion("1.7.10")
@SortingIndex(1001)
@TransformerExclusions({"flaxbeard.immersivepetroleum.common.compat.drilloil.asm."})
public final class PetroleumDrillCorePlugin implements IFMLLoadingPlugin {
   public String[] getASMTransformerClass() {
      return new String[]{
         PetroleumDrillTransformer.class.getName(), PetroleumPotionIdTransformer.class.getName(), PetroleumRefineryTransformer.class.getName()
      };
   }

   public String getModContainerClass() {
      return null;
   }

   public String getSetupClass() {
      return null;
   }

   public void injectData(Map<String, Object> data) {
   }

   public String getAccessTransformerClass() {
      return null;
   }
}
