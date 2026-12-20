package flaxbeard.immersivepetroleum.client.audio;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

@SideOnly(Side.CLIENT)
public final class PetroleumSoundLifecycle implements IResourceManagerReloadListener {
   private static final PetroleumSoundLifecycle INSTANCE = new PetroleumSoundLifecycle();
   private static final List<Runnable> CLEANUPS = new ArrayList<>();
   private static boolean registered;
   private static long tick;
   private static World previousWorld;

   private PetroleumSoundLifecycle() {
   }

   public static void register(Runnable cleanup) {
      if (cleanup == null) {
         throw new IllegalArgumentException("cleanup");
      } else {
         CLEANUPS.add(cleanup);
         if (!registered) {
            registered = true;
            FMLCommonHandler.instance().bus().register(INSTANCE);
            ((IReloadableResourceManager)Minecraft.getMinecraft().getResourceManager()).registerReloadListener(INSTANCE);
         }
      }
   }

   public static long tickCount() {
      return tick;
   }

   public static boolean enabled() {
      Minecraft client = Minecraft.getMinecraft();
      return client.gameSettings.getSoundLevel(SoundCategory.MASTER) > 0.0F && client.gameSettings.getSoundLevel(SoundCategory.BLOCKS) > 0.0F;
   }

   public void onResourceManagerReload(IResourceManager resources) {
      clear();
   }

   @SubscribeEvent
   public void tick(ClientTickEvent event) {
      if (event.phase == Phase.END) {
         tick++;
         World current = Minecraft.getMinecraft().theWorld;
         if (previousWorld != current) {
            clear();
            previousWorld = current;
         }
      }
   }

   private static void clear() {
      for (Runnable cleanup : CLEANUPS) {
         cleanup.run();
      }
   }

   public static final class Owner<T extends TileEntity> {
      private final WeakReference<T> tile;
      private final ChunkPosition position;
      private final int chunkX;
      private final int chunkZ;

      public Owner(T value) {
         this.tile = new WeakReference<>(value);
         this.position = new ChunkPosition(value.xCoord & 15, value.yCoord, value.zCoord & 15);
         this.chunkX = value.xCoord >> 4;
         this.chunkZ = value.zCoord >> 4;
      }

      public T getLive() {
         T value = this.tile.get();
         World world = Minecraft.getMinecraft().theWorld;
         if (value != null && !value.isInvalid() && world != null && world.isRemote && value.getWorldObj() == world) {
            Chunk chunk = world.getChunkProvider().provideChunk(this.chunkX, this.chunkZ);
            return chunk.isChunkLoaded && chunk.chunkTileEntityMap.get(this.position) == value ? value : null;
         } else {
            return null;
         }
      }
   }
}
