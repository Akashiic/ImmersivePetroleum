package flaxbeard.immersivepetroleum.client;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluid;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluids;
import net.minecraft.util.IIcon;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fluids.Fluid;

/**
 * Gives the mod's own fluids the upstream still/flowing textures (textures/blocks/fluid). The
 * textures are already coloured, so {@link PetroleumFluid#getColor()} turns white once they load.
 * Fluids of the same name owned by another mod keep their own icons.
 */
@SideOnly(Side.CLIENT)
public final class PetroleumFluidIcons {
   /** Fluids with an upstream texture; acetaldehyde is a 1.7.10 extra and keeps its tint. */
   private static final java.util.Set<String> TEXTURED = new java.util.HashSet<>(java.util.Arrays.asList(
      "benzol", "crudeoil", "diesel", "diesel_sulfur", "gasoline", "kerosene", "lubricant", "napalm", "naphtha", "petroleum_gas"));
   private static boolean registered;

   private PetroleumFluidIcons() {
   }

   public static synchronized void register() {
      if (!registered) {
         MinecraftForge.EVENT_BUS.register(new PetroleumFluidIcons());
         registered = true;
      }
   }

   @SubscribeEvent
   public void onStitch(TextureStitchEvent.Pre event) {
      if (event.map.getTextureType() != 0) {
         return;
      }
      for (int i = 0; i < flaxbeard.immersivepetroleum.client.flarestack.FlareFireParticle.FLARE.length; i++) {
         flaxbeard.immersivepetroleum.client.flarestack.FlareFireParticle.FLARE[i] = event.map.registerIcon("immersivepetroleum:particle/flare_" + i);
      }
      for (PetroleumFluids.RegisteredFluid registered : PetroleumFluids.getRegisteredFluids()) {
         String name = registered.getSpec().getRegistryName();
         Fluid fluid = registered.getCandidate();
         if (fluid instanceof PetroleumFluid && TEXTURED.contains(name)) {
            IIcon still = event.map.registerIcon("immersivepetroleum:fluid/" + name + "_still");
            IIcon flow = event.map.registerIcon("immersivepetroleum:fluid/" + name + "_flow");
            fluid.setIcons(still, flow);
         }
      }
   }
}
