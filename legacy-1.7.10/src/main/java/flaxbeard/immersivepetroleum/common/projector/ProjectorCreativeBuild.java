package flaxbeard.immersivepetroleum.common.projector;

import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

public final class ProjectorCreativeBuild {
   private static final Map<EntityPlayer, ProjectorCreativeBuild.Job> JOBS = new LinkedHashMap<>();
   private static final ArrayDeque<ProjectorCreativeBuild.Job> QUEUE = new ArrayDeque<>();
   private static boolean ticking;

   private ProjectorCreativeBuild() {
   }

   public static boolean begin(EntityPlayer player, ItemStack held, ProjectorSettings s) {
      if (player != null
         && player.worldObj != null
         && s != null
         && !player.worldObj.isRemote
         && player.capabilities.isCreativeMode
         && PetroleumConfig.enableProjector
         && s.pinned
         && s.projection
         && player.getCurrentEquippedItem() == held
         && player.dimension == s.dimension
         && !(player.getDistanceSq(s.x + 0.5, s.y + 0.5, s.z + 0.5) > 4096.0)) {
         ProjectorTemplate template = ProjectorCatalog.get(s.multiblock);
         if (template == null || !template.exact || s.y + template.sizeY > 256) {
            return false;
         } else if (player.isDead || player.worldObj.provider.dimensionId != s.dimension || !s.sameAs(ItemProjector.settings(held))) {
            return false;
         } else if (JOBS.containsKey(player)) {
            return false;
         } else {
            ProjectorCreativeBuild.Job job = new ProjectorCreativeBuild.Job(player, held, s, template);
            JOBS.put(player, job);
            QUEUE.add(job);
            player.addChatComponentMessage(new ChatComponentTranslation("projector.immersivepetroleum.build_started", new Object[0]));
            return true;
         }
      } else {
         return false;
      }
   }

   public static void cancel(EntityPlayer player) {
      ProjectorCreativeBuild.Job job = JOBS.remove(player);
      if (job != null) {
         QUEUE.remove(job);
      }
   }

   public static void clear() {
      JOBS.clear();
      QUEUE.clear();
   }

   private static boolean valid(ProjectorCreativeBuild.Job job) {
      EntityPlayer player = job.player;
      ProjectorSettings current = ItemProjector.settings(player.getCurrentEquippedItem());
      return JOBS.get(player) == job
         && PetroleumConfig.enableProjector
         && !player.isDead
         && player.capabilities.isCreativeMode
         && player.worldObj == job.world
         && !job.world.isRemote
         && player.dimension == job.settings.dimension
         && player.getDistanceSq(job.settings.x + 0.5, job.settings.y + 0.5, job.settings.z + 0.5) <= 4096.0
         && player.getCurrentEquippedItem() == job.held
         && job.world.provider.dimensionId == job.settings.dimension
         && job.settings.sameAs(current);
   }

   public static void tick() {
      if (!ticking && !JOBS.isEmpty()) {
         int budget = Math.max(1, PetroleumConfig.projectorChecksPerTick);
         ticking = true;

         try {
            long attempts = (long)budget + QUEUE.size();

            while (budget > 0 && !QUEUE.isEmpty() && attempts-- > 0L) {
               ProjectorCreativeBuild.Job job = QUEUE.removeFirst();
               EntityPlayer player = job.player;
               if (JOBS.get(player) == job) {
                  if (!valid(job)) {
                     JOBS.remove(player);
                  } else {
                     ProjectorTemplate.Cell cell = job.template.cells.get(job.cursor);
                     int x = job.settings.x + job.transform.localX(cell.x, cell.z);
                     int y = job.settings.y + cell.y;
                     int z = job.settings.z + job.transform.localZ(cell.x, cell.z);
                     World world = job.world;
                     if (!world.blockExists(x, y, z)) {
                        if (!job.waiting) {
                           job.waiting = true;
                           player.addChatComponentMessage(new ChatComponentTranslation("projector.immersivepetroleum.build_wait", new Object[0]));
                        }

                        QUEUE.addLast(job);
                     } else {
                        job.waiting = false;
                        budget--;

                        try {
                           Block existing = world.getBlock(x, y, z);
                           int metadata = world.getBlockMetadata(x, y, z);
                           if (world.canMineBlock(player, x, y, z)
                              && player.canPlayerEdit(x, y, z, 1, job.held)
                              && world.getTileEntity(x, y, z) == null
                              && existing.isReplaceable(world, x, y, z)) {
                              if (!valid(job)
                                 || !world.blockExists(x, y, z)
                                 || world.getBlock(x, y, z) != existing
                                 || world.getBlockMetadata(x, y, z) != metadata
                                 || world.getTileEntity(x, y, z) != null) {
                                 job.conflicts++;
                              } else if (placeCell(job, cell, x, y, z)) {
                                 job.placed++;
                              } else {
                                 job.conflicts++;
                              }
                           } else if (!cell.matches(world, x, y, z)) {
                              job.conflicts++;
                           }
                        } catch (RuntimeException var15) {
                           JOBS.remove(player);
                           player.addChatComponentMessage(new ChatComponentTranslation("projector.immersivepetroleum.build_stopped", new Object[0]));
                           continue;
                        }

                        if (JOBS.get(player) == job) {
                           if (++job.cursor == job.template.cells.size()) {
                              JOBS.remove(player);
                              player.addChatComponentMessage(
                                 new ChatComponentTranslation("projector.immersivepetroleum.build_done", new Object[]{job.placed, job.conflicts})
                              );
                           } else {
                              QUEUE.addLast(job);
                           }
                        }
                     }
                  }
               }
            }
         } finally {
            ticking = false;
         }
      }
   }

   private static boolean placeCell(ProjectorCreativeBuild.Job job, ProjectorTemplate.Cell cell, int x, int y, int z) {
      return ProjectorPlacement.place(job.world, job.player, cell.block, cell.worldMeta, x, y, z, () -> valid(job))
         && job.world.blockExists(x, y, z)
         && cell.matches(job.world, x, y, z);
   }

   private static final class Job {
      final EntityPlayer player;
      final World world;
      final ItemStack held;
      final ProjectorSettings settings;
      final ProjectorTemplate template;
      final ProjectorTransform transform;
      int cursor;
      int placed;
      int conflicts;
      boolean waiting;

      Job(EntityPlayer player, ItemStack held, ProjectorSettings s, ProjectorTemplate t) {
         this.player = player;
         this.world = player.worldObj;
         this.held = held;
         this.settings = s;
         this.template = t;
         this.transform = new ProjectorTransform(t.sizeX, t.sizeY, t.sizeZ, s.rotation, s.mirrored);
      }
   }
}
