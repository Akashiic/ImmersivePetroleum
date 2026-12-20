package flaxbeard.immersivepetroleum.common.gasgenerator;

import blusunrize.immersiveengineering.api.ApiUtils;
import blusunrize.immersiveengineering.api.energy.IImmersiveConnectable;
import blusunrize.immersiveengineering.api.energy.ImmersiveNetHandler;
import blusunrize.immersiveengineering.api.energy.ImmersiveNetHandler.AbstractConnection;
import blusunrize.immersiveengineering.api.energy.ImmersiveNetHandler.Connection;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityConnectorLV;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

public final class GasGeneratorWireNetwork {
   private final ArrayDeque<ChunkCoordinates> queue = new ArrayDeque<>();
   private final Map<ChunkCoordinates, Set<Connection>> snapshots = new HashMap<>();
   private boolean scanning;
   private Set<AbstractConnection> acceptedCache;

   public void reset() {
      this.scanning = false;
      this.queue.clear();
      this.snapshots.clear();
   }

   public static boolean safeOutput(World world, ChunkCoordinates at) {
      if (!world.blockExists(at.posX, at.posY, at.posZ)) {
         return false;
      } else {
         TileEntity raw = world.getTileEntity(at.posX, at.posY, at.posZ);
         if (!(raw instanceof TileEntityConnectorLV)) {
            return true;
         } else {
            ForgeDirection side = ForgeDirection.getOrientation(((TileEntityConnectorLV)raw).facing);
            int y = at.posY + side.offsetY;
            return y < 0 || y >= world.getHeight() || world.blockExists(at.posX + side.offsetX, y, at.posZ + side.offsetZ);
         }
      }
   }

   public Set<AbstractConnection> routes(World world, ChunkCoordinates source) {
      ImmersiveNetHandler net = ImmersiveNetHandler.INSTANCE;
      Set<AbstractConnection> cached = (Set<AbstractConnection>)net.indirectConnections.get(source);
      if (cached != null && cached == this.acceptedCache) {
         this.reset();
         return cached;
      } else {
         if (cached != null) {
            net.indirectConnections.remove(source, cached);
         }

         if (!this.scanning) {
            this.scanning = true;
            this.queue.add(source);
            this.snapshots.put(source, null);
         }

         for (int work = 0; work < 32 && !this.queue.isEmpty(); work++) {
            ChunkCoordinates at = this.queue.remove();
            if (world.blockExists(at.posX, at.posY, at.posZ) && !safeOutput(world, at)) {
               this.reset();
               return null;
            }

            Set<Connection> connections = net.getConnections(world, at);
            Set<Connection> copy = connections == null ? new HashSet<>() : new HashSet<>(connections);
            this.snapshots.put(at, copy);

            for (Connection edge : copy) {
               if (!this.snapshots.containsKey(edge.end)) {
                  ChunkCoordinates next = new ChunkCoordinates(edge.end);
                  this.snapshots.put(next, null);
                  this.queue.add(next);
               }
            }
         }

         if (!this.queue.isEmpty()) {
            return null;
         } else {
            for (Entry<ChunkCoordinates, Set<Connection>> entry : this.snapshots.entrySet()) {
               Set<Connection> now = net.getConnections(world, entry.getKey());
               if (now == null ? !entry.getValue().isEmpty() : !entry.getValue().equals(now)) {
                  this.reset();
                  return null;
               }

               ChunkCoordinates at = entry.getKey();
               if (world.blockExists(at.posX, at.posY, at.posZ) && !safeOutput(world, at)) {
                  this.reset();
                  return null;
               }
            }

            Set<AbstractConnection> result = net.getIndirectEnergyConnections(source, world);
            this.acceptedCache = (Set<AbstractConnection>)net.indirectConnections.get(source);
            this.reset();
            return result;
         }
      }
   }

   public static GasGeneratorState.Output output(final World world, final AbstractConnection route, final int maxOutput) {
      return new GasGeneratorState.Output() {
         @Override
         public int accept(int offered, boolean simulate) {
            if (route.cableType != null && route.subConnections != null && GasGeneratorWireNetwork.safeOutput(world, route.end)) {
               IImmersiveConnectable target = ApiUtils.toIIC(route.end, world);
               if (target == null) {
                  return 0;
               } else {
                  int limit = Math.min(offered, route.cableType.getTransferRate());
                  Map<Connection, Integer> rates = ImmersiveNetHandler.INSTANCE.getTransferedRates(world.provider.dimensionId);

                  for (Connection edge : route.subConnections) {
                     Set<Connection> edges = ImmersiveNetHandler.INSTANCE.getConnections(world, edge.start);
                     if (edges == null || !edges.contains(edge)) {
                        return 0;
                     }

                     Integer used = rates.get(edge);
                     limit = Math.min(limit, Math.max(0, edge.cableType.getTransferRate() - (used == null ? 0 : used)));
                  }

                  if (limit <= 0) {
                     return 0;
                  } else {
                     int admission = target.outputEnergy(limit, true, 0);
                     if (admission < 0 || admission > limit) {
                        throw new IllegalStateException("wire simulation acknowledgement");
                     } else if (simulate || admission == 0) {
                        return admission;
                     } else if (GasGeneratorWireNetwork.safeOutput(world, route.end) && ApiUtils.toIIC(route.end, world) == target) {
                        for (Connection edge : route.subConnections) {
                           Set<Connection> edges = ImmersiveNetHandler.INSTANCE.getConnections(world, edge.start);
                           if (edges == null || !edges.contains(edge)) {
                              return 0;
                           }
                        }

                        int loss = Math.max(0, (int)Math.floor(admission * route.getPreciseLossRate(admission, maxOutput)));
                        if (loss > admission) {
                           throw new IllegalStateException("wire loss range");
                        } else {
                           int delivered = target.outputEnergy(admission - loss, false, 0);
                           if (delivered >= 0 && delivered <= admission - loss) {
                              int debit = delivered + loss;
                              if (debit > 0) {
                                 Set<IImmersiveConnectable> notified = new HashSet<>();

                                 for (Connection edgex : route.subConnections) {
                                    Integer used = rates.get(edgex);
                                    rates.put(edgex, (used == null ? 0 : used) + debit);
                                    IImmersiveConnectable a = ApiUtils.toIIC(edgex.start, world);
                                    IImmersiveConnectable b = ApiUtils.toIIC(edgex.end, world);
                                    if (a != null && notified.add(a)) {
                                       a.onEnergyPassthrough(delivered);
                                    }

                                    if (b != null && notified.add(b)) {
                                       b.onEnergyPassthrough(delivered);
                                    }
                                 }
                              }

                              return debit;
                           } else {
                              throw new IllegalStateException("wire execute acknowledgement");
                           }
                        }
                     } else {
                        return 0;
                     }
                  }
               }
            } else {
               return 0;
            }
         }
      };
   }
}
