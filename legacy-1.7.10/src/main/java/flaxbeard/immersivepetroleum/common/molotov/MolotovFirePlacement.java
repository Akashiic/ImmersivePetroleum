package flaxbeard.immersivepetroleum.common.molotov;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.ForgeEventFactory;

public final class MolotovFirePlacement {
   private static final Set<World> BUSY = Collections.newSetFromMap(new IdentityHashMap<>());

   private MolotovFirePlacement() {
   }

   public static boolean nativeWindowLoaded(World world, int x, int y, int z) {
      if (world.blockExists(x, y - 1, z) && y < 255) {
         for (int cx = x - 22 >> 4; cx <= x + 22 >> 4; cx++) {
            for (int cz = z - 22 >> 4; cz <= z + 22 >> 4; cz++) {
               if (!world.getChunkProvider().chunkExists(cx, cz)) {
                  return false;
               }
            }
         }

         return true;
      } else {
         return false;
      }
   }

   // $VF: Could not verify finally blocks. A semaphore variable has been added to preserve control flow.
   // Please report this to the Vineflower issue tracker, at https://github.com/Vineflower/vineflower/issues with a copy of the class file (if you have the rights to distribute it!)
   public static boolean place(World world, EntityPlayer actor, int x, int y, int z) {
      if (!world.isRemote
         && actor != null
         && !world.captureBlockSnapshots
         && !world.restoringBlockSnapshots
         && world.capturedBlockSnapshots.isEmpty()
         && nativeWindowLoaded(world, x, y, z)
         && world.isAirBlock(x, y, z)
         && allowed(world, actor, x, y, z)
         && BUSY.add(world)) {
         List<BlockSnapshot> snapshots = new ArrayList<>();
         List<MolotovFirePlacement.Published> published = new ArrayList<>();
         boolean accepted = false;
         boolean var274 = false /* VF: Semaphore variable */;

         boolean canceled;
         label5090: {
            boolean previous;
            label5091: {
               label5092: {
                  boolean var314;
                  label5093: {
                     boolean var326;
                     label5094: {
                        try {
                           var274 = true;
                           world.captureBlockSnapshots = true;

                           try {
                              world.setBlock(x, y, z, Blocks.fire, 0, 3);
                           } finally {
                              world.captureBlockSnapshots = false;
                              snapshots.addAll(world.capturedBlockSnapshots);
                              world.capturedBlockSnapshots.clear();

                              for (BlockSnapshot snapshot : snapshots) {
                                 published.add(new MolotovFirePlacement.Published(snapshot));
                              }
                           }

                           if (snapshots.isEmpty()) {
                              canceled = false;
                              var274 = false;
                              break label5090;
                           }

                           for (MolotovFirePlacement.Published mutation : published) {
                              if (!mutation.nativeMutation) {
                                 previous = false;
                                 var274 = false;
                                 break label5091;
                              }
                           }

                           for (BlockSnapshot snapshot : snapshots) {
                              if (!allowed(world, actor, snapshot.x, snapshot.y, snapshot.z)) {
                                 previous = false;
                                 var274 = false;
                                 break label5092;
                              }
                           }

                           canceled = snapshots.size() > 1
                              ? ForgeEventFactory.onPlayerMultiBlockPlace(actor, snapshots, ForgeDirection.UP).isCanceled()
                              : ForgeEventFactory.onPlayerBlockPlace(actor, snapshots.get(0), ForgeDirection.UP).isCanceled();
                           if (canceled) {
                              var314 = false;
                              var274 = false;
                              break label5093;
                           }

                           Iterator var311 = published.iterator();

                           while (true) {
                              if (var311.hasNext()) {
                                 MolotovFirePlacement.Published mutationx = (MolotovFirePlacement.Published)var311.next();
                                 if (mutationx.matches() && allowed(world, actor, mutationx.snapshot.x, mutationx.snapshot.y, mutationx.snapshot.z)) {
                                    continue;
                                 }

                                 var326 = false;
                                 var274 = false;
                                 break label5094;
                              }

                              accepted = true;

                              for (MolotovFirePlacement.Published mutationx : published) {
                                 BlockSnapshot snapshotx = mutationx.snapshot;
                                 world.markAndNotifyBlock(snapshotx.x, snapshotx.y, snapshotx.z, null, snapshotx.replacedBlock, mutationx.block, snapshotx.flag);
                              }

                              var314 = world.blockExists(x, y, z)
                                 && (world.getBlock(x, y, z) == Blocks.fire || world.getBlock(x, y, z) == Blocks.portal);
                              var274 = false;
                              break;
                           }
                        } finally {
                           if (var274) {
                              try {
                                 if (!accepted) {
                                    boolean previousx = world.restoringBlockSnapshots;
                                    world.restoringBlockSnapshots = true;

                                    try {
                                       for (int i = 0; i < published.size(); i++) {
                                          MolotovFirePlacement.Published mutationx = published.get(i);
                                          boolean earlier = false;

                                          for (int j = 0; j < i; j++) {
                                             if (published.get(j).samePosition(mutationx)) {
                                                earlier = true;
                                                break;
                                             }
                                          }

                                          if (!earlier && mutationx.matches() && !restoreAbsolute(mutationx.snapshot)) {
                                             throw new IllegalStateException(
                                                "Molotov canceled native placement could not restore "
                                                   + mutationx.snapshot.x
                                                   + ","
                                                   + mutationx.snapshot.y
                                                   + ","
                                                   + mutationx.snapshot.z
                                             );
                                          }
                                       }
                                    } finally {
                                       world.restoringBlockSnapshots = previousx;
                                    }
                                 }
                              } finally {
                                 BUSY.remove(world);
                              }
                           }
                        }

                        try {
                           if (!accepted) {
                              previous = world.restoringBlockSnapshots;
                              world.restoringBlockSnapshots = true;

                              try {
                                 for (int i = 0; i < published.size(); i++) {
                                    MolotovFirePlacement.Published mutationx = published.get(i);
                                    boolean earlier = false;

                                    for (int jx = 0; jx < i; jx++) {
                                       if (published.get(jx).samePosition(mutationx)) {
                                          earlier = true;
                                          break;
                                       }
                                    }

                                    if (!earlier && mutationx.matches() && !restoreAbsolute(mutationx.snapshot)) {
                                       throw new IllegalStateException(
                                          "Molotov canceled native placement could not restore "
                                             + mutationx.snapshot.x
                                             + ","
                                             + mutationx.snapshot.y
                                             + ","
                                             + mutationx.snapshot.z
                                       );
                                    }
                                 }
                              } finally {
                                 world.restoringBlockSnapshots = previous;
                              }
                           }
                        } finally {
                           BUSY.remove(world);
                        }

                        return var314;
                     }

                     try {
                        if (!accepted) {
                           boolean previousx = world.restoringBlockSnapshots;
                           world.restoringBlockSnapshots = true;

                           try {
                              for (int i = 0; i < published.size(); i++) {
                                 MolotovFirePlacement.Published mutationx = published.get(i);
                                 boolean earlier = false;

                                 for (int jxx = 0; jxx < i; jxx++) {
                                    if (published.get(jxx).samePosition(mutationx)) {
                                       earlier = true;
                                       break;
                                    }
                                 }

                                 if (!earlier && mutationx.matches() && !restoreAbsolute(mutationx.snapshot)) {
                                    throw new IllegalStateException(
                                       "Molotov canceled native placement could not restore "
                                          + mutationx.snapshot.x
                                          + ","
                                          + mutationx.snapshot.y
                                          + ","
                                          + mutationx.snapshot.z
                                    );
                                 }
                              }
                           } finally {
                              world.restoringBlockSnapshots = previousx;
                           }
                        }
                     } finally {
                        BUSY.remove(world);
                     }

                     return var326;
                  }

                  try {
                     if (!accepted) {
                        previous = world.restoringBlockSnapshots;
                        world.restoringBlockSnapshots = true;

                        try {
                           for (int i = 0; i < published.size(); i++) {
                              MolotovFirePlacement.Published mutationx = published.get(i);
                              boolean earlier = false;

                              for (int jxxx = 0; jxxx < i; jxxx++) {
                                 if (published.get(jxxx).samePosition(mutationx)) {
                                    earlier = true;
                                    break;
                                 }
                              }

                              if (!earlier && mutationx.matches() && !restoreAbsolute(mutationx.snapshot)) {
                                 throw new IllegalStateException(
                                    "Molotov canceled native placement could not restore "
                                       + mutationx.snapshot.x
                                       + ","
                                       + mutationx.snapshot.y
                                       + ","
                                       + mutationx.snapshot.z
                                 );
                              }
                           }
                        } finally {
                           world.restoringBlockSnapshots = previous;
                        }
                     }
                  } finally {
                     BUSY.remove(world);
                  }

                  return var314;
               }

               try {
                  if (!accepted) {
                     boolean previousx = world.restoringBlockSnapshots;
                     world.restoringBlockSnapshots = true;

                     try {
                        for (int i = 0; i < published.size(); i++) {
                           MolotovFirePlacement.Published mutationx = published.get(i);
                           boolean earlier = false;

                           for (int jxxxx = 0; jxxxx < i; jxxxx++) {
                              if (published.get(jxxxx).samePosition(mutationx)) {
                                 earlier = true;
                                 break;
                              }
                           }

                           if (!earlier && mutationx.matches() && !restoreAbsolute(mutationx.snapshot)) {
                              throw new IllegalStateException(
                                 "Molotov canceled native placement could not restore "
                                    + mutationx.snapshot.x
                                    + ","
                                    + mutationx.snapshot.y
                                    + ","
                                    + mutationx.snapshot.z
                              );
                           }
                        }
                     } finally {
                        world.restoringBlockSnapshots = previousx;
                     }
                  }
               } finally {
                  BUSY.remove(world);
               }

               return previous;
            }

            try {
               if (!accepted) {
                  boolean previousx = world.restoringBlockSnapshots;
                  world.restoringBlockSnapshots = true;

                  try {
                     for (int i = 0; i < published.size(); i++) {
                        MolotovFirePlacement.Published mutationx = published.get(i);
                        boolean earlier = false;

                        for (int jxxxxx = 0; jxxxxx < i; jxxxxx++) {
                           if (published.get(jxxxxx).samePosition(mutationx)) {
                              earlier = true;
                              break;
                           }
                        }

                        if (!earlier && mutationx.matches() && !restoreAbsolute(mutationx.snapshot)) {
                           throw new IllegalStateException(
                              "Molotov canceled native placement could not restore "
                                 + mutationx.snapshot.x
                                 + ","
                                 + mutationx.snapshot.y
                                 + ","
                                 + mutationx.snapshot.z
                           );
                        }
                     }
                  } finally {
                     world.restoringBlockSnapshots = previousx;
                  }
               }
            } finally {
               BUSY.remove(world);
            }

            return previous;
         }

         try {
            if (!accepted) {
               boolean previous = world.restoringBlockSnapshots;
               world.restoringBlockSnapshots = true;

               try {
                  for (int i = 0; i < published.size(); i++) {
                     MolotovFirePlacement.Published mutationx = published.get(i);
                     boolean earlier = false;

                     for (int jxxxxxx = 0; jxxxxxx < i; jxxxxxx++) {
                        if (published.get(jxxxxxx).samePosition(mutationx)) {
                           earlier = true;
                           break;
                        }
                     }

                     if (!earlier && mutationx.matches() && !restoreAbsolute(mutationx.snapshot)) {
                        throw new IllegalStateException(
                           "Molotov canceled native placement could not restore "
                              + mutationx.snapshot.x
                              + ","
                              + mutationx.snapshot.y
                              + ","
                              + mutationx.snapshot.z
                        );
                     }
                  }
               } finally {
                  world.restoringBlockSnapshots = previous;
               }
            }
         } finally {
            BUSY.remove(world);
         }

         return canceled;
      } else {
         return false;
      }
   }

   private static boolean restoreAbsolute(BlockSnapshot snapshot) {
      World world = snapshot.world;
      if (world.getBlock(snapshot.x, snapshot.y, snapshot.z) != snapshot.replacedBlock
         || world.getBlockMetadata(snapshot.x, snapshot.y, snapshot.z) != snapshot.meta) {
         world.setBlock(snapshot.x, snapshot.y, snapshot.z, snapshot.replacedBlock, snapshot.meta, 2);
      }

      world.markBlockForUpdate(snapshot.x, snapshot.y, snapshot.z);
      return world.getBlock(snapshot.x, snapshot.y, snapshot.z) == snapshot.replacedBlock
         && world.getBlockMetadata(snapshot.x, snapshot.y, snapshot.z) == snapshot.meta;
   }

   private static boolean allowed(World world, EntityPlayer actor, int x, int y, int z) {
      return world.blockExists(x, y, z)
         && world.canMineBlock(actor, x, y, z)
         && actor.canPlayerEdit(x, y, z, ForgeDirection.UP.ordinal(), new ItemStack(PetroleumMolotovContent.MOLOTOV_LIT));
   }

   private static final class Published {
      final BlockSnapshot snapshot;
      final Block block;
      final int metadata;
      final boolean nativeMutation;

      Published(BlockSnapshot snapshot) {
         this.snapshot = snapshot;
         this.block = snapshot.world.getBlock(snapshot.x, snapshot.y, snapshot.z);
         this.metadata = snapshot.world.getBlockMetadata(snapshot.x, snapshot.y, snapshot.z);
         this.nativeMutation = (snapshot.replacedBlock == Blocks.air || snapshot.replacedBlock == Blocks.fire)
            && (this.block == Blocks.air || this.block == Blocks.fire || this.block == Blocks.portal)
            && snapshot.world.getTileEntity(snapshot.x, snapshot.y, snapshot.z) == null;
      }

      boolean matches() {
         return this.nativeMutation
            && this.snapshot.world.blockExists(this.snapshot.x, this.snapshot.y, this.snapshot.z)
            && this.snapshot.world.getBlock(this.snapshot.x, this.snapshot.y, this.snapshot.z) == this.block
            && this.snapshot.world.getBlockMetadata(this.snapshot.x, this.snapshot.y, this.snapshot.z) == this.metadata
            && this.snapshot.world.getTileEntity(this.snapshot.x, this.snapshot.y, this.snapshot.z) == null;
      }

      boolean samePosition(MolotovFirePlacement.Published other) {
         return this.snapshot.x == other.snapshot.x && this.snapshot.y == other.snapshot.y && this.snapshot.z == other.snapshot.z;
      }
   }
}
