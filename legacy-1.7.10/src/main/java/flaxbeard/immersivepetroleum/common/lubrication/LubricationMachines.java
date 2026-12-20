package flaxbeard.immersivepetroleum.common.lubrication;

import blusunrize.immersiveengineering.common.Config;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityBucketWheel;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityCrusher;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityExcavator;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMultiblockPart;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityPumpjack;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

public final class LubricationMachines {
   private static final Set<TileEntity> DISPATCHING = Collections.newSetFromMap(new IdentityHashMap<>());

   private LubricationMachines() {
   }

   public static TileEntity loadedTile(World world, int x, int y, int z) {
      return world != null && y >= 0 && y < world.getActualHeight() && world.blockExists(x, y, z) ? world.getTileEntity(x, y, z) : null;
   }

   public static LubricationMachines.Target resolve(World world, int x, int y, int z) {
      TileEntity raw = loadedTile(world, x, y, z);
      if (!(raw instanceof TileEntityMultiblockPart)) {
         return null;
      } else {
         TileEntityMultiblockPart part = (TileEntityMultiblockPart)raw;
         if (part.formed && !part.isInvalid() && part.offset != null && part.offset.length == 3) {
            long mx = (long)x - part.offset[0];
            long my = (long)y - part.offset[1];
            long mz = (long)z - part.offset[2];
            if (mx >= -2147483648L && mx <= 2147483647L && my >= 0L && my < world.getActualHeight() && mz >= -2147483648L && mz <= 2147483647L) {
               TileEntity owner = loadedTile(world, (int)mx, (int)my, (int)mz);
               if (owner != null && owner.getClass() == part.getClass() && !owner.isInvalid()) {
                  TileEntityMultiblockPart master = (TileEntityMultiblockPart)owner;
                  if (!master.formed
                     || master.offset == null
                     || master.offset.length != 3
                     || master.offset[0] != 0
                     || master.offset[1] != 0
                     || master.offset[2] != 0
                     || master.mirrored != part.mirrored) {
                     return null;
                  } else if (master instanceof TileEntityPumpjack
                     && ((TileEntityPumpjack)master).isMasterPart()
                     && !((TileEntityPumpjack)master).isTransactionQuarantined()
                     && ((TileEntityPumpjack)master).facing == ((TileEntityPumpjack)part).facing) {
                     return new LubricationMachines.Target(master, "pumpjack");
                  } else if (master instanceof TileEntityCrusher && master.pos == 17 && ((TileEntityCrusher)master).facing == ((TileEntityCrusher)part).facing) {
                     return new LubricationMachines.Target(master, "crusher");
                  } else {
                     return master instanceof TileEntityExcavator
                           && master.pos == 4
                           && ((TileEntityExcavator)master).facing == ((TileEntityExcavator)part).facing
                        ? new LubricationMachines.Target(master, "excavator")
                        : null;
                  }
               } else {
                  return null;
               }
            } else {
               return null;
            }
         } else {
            return null;
         }
      }
   }

   public static LubricationMachines.Target adjacent(World world, int x, int y, int z, ForgeDirection facing) {
      if (facing != null && facing.offsetY == 0 && facing != ForgeDirection.UNKNOWN) {
         LubricationMachines.Target target = resolve(world, x + facing.offsetX, y, z + facing.offsetZ);
         LubricationMachines.Placement placement = getPlacement(target);
         return placement != null && placement.x == x && placement.y == y && placement.z == z && placement.facing == facing ? target : null;
      } else {
         return null;
      }
   }

   public static LubricationMachines.Placement getPlacement(LubricationMachines.Target target) {
      if (target == null) {
         return null;
      } else {
         TileEntityMultiblockPart master = target.master;
         if (master instanceof TileEntityPumpjack) {
            TileEntityPumpjack pump = (TileEntityPumpjack)master;
            ForgeDirection f = pump.getFacing();
            if (!horizontal(f)) {
               return null;
            } else {
               PumpjackStructure.WorldPos p = PumpjackStructure.toWorldOffset(
                  master.xCoord, master.yCoord, master.zCoord, f, master.mirrored, 3, 0, 4
               );
               return new LubricationMachines.Placement(p.x, p.y, p.z, PumpjackStructure.lateralRight(f, master.mirrored).getOpposite());
            }
         } else {
            ForgeDirection f = ForgeDirection.getOrientation(
               master instanceof TileEntityCrusher ? ((TileEntityCrusher)master).facing : ((TileEntityExcavator)master).facing
            );
            if (!horizontal(f)) {
               return null;
            } else if (master instanceof TileEntityCrusher) {
               return new LubricationMachines.Placement(
                  master.xCoord + f.offsetX * 2, master.yCoord, master.zCoord + f.offsetZ * 2, f.getOpposite()
               );
            } else {
               ForgeDirection side = left(f);
               if (master.mirrored) {
                  side = side.getOpposite();
               }

               return new LubricationMachines.Placement(
                  master.xCoord - f.offsetX * 4 + side.offsetX * 2,
                  master.yCoord - 1,
                  master.zCoord - f.offsetZ * 4 + side.offsetZ * 2,
                  side.getOpposite()
               );
            }
         }
      }
   }

   public static ForgeDirection left(ForgeDirection f) {
      return f == ForgeDirection.NORTH
         ? ForgeDirection.WEST
         : (f == ForgeDirection.WEST ? ForgeDirection.SOUTH : (f == ForgeDirection.SOUTH ? ForgeDirection.EAST : ForgeDirection.NORTH));
   }

   private static boolean horizontal(ForgeDirection f) {
      return f != null && f != ForgeDirection.UNKNOWN && f.offsetY == 0;
   }

   public static TileEntityBucketWheel wheel(LubricationMachines.Target target) {
      if (target != null && target.master instanceof TileEntityExcavator) {
         TileEntityExcavator master = (TileEntityExcavator)target.master;
         ForgeDirection f = ForgeDirection.getOrientation(master.facing);
         if (!horizontal(f)) {
            return null;
         } else {
            TileEntity raw = loadedTile(
               master.getWorldObj(), master.xCoord - 4 * f.offsetX, master.yCoord, master.zCoord - 4 * f.offsetZ
            );
            if (!(raw instanceof TileEntityBucketWheel)) {
               return null;
            } else {
               TileEntityBucketWheel wheel = (TileEntityBucketWheel)raw;
               return !wheel.isInvalid()
                     && wheel.formed
                     && wheel.pos == 24
                     && wheel.offset != null
                     && wheel.offset.length == 3
                     && wheel.offset[0] == 0
                     && wheel.offset[1] == 0
                     && wheel.offset[2] == 0
                  ? wheel
                  : null;
            }
         }
      } else {
         return null;
      }
   }

   public static boolean isActive(LubricationMachines.Target target) {
      if (!isLive(target)) {
         return false;
      } else if (target.master instanceof TileEntityPumpjack) {
         return ((TileEntityPumpjack)target.master).active;
      } else if (target.master instanceof TileEntityCrusher) {
         TileEntityCrusher crusher = (TileEntityCrusher)target.master;
         return crusher.active && crusher.hasPower && crusher.process > 0 || crusher.mobGrinding && crusher.grindingTimer > 0;
      } else {
         TileEntityBucketWheel wheel = wheel(target);
         return wheel != null && wheel.active;
      }
   }

   public static boolean isLive(LubricationMachines.Target target) {
      if (target == null) {
         return false;
      } else {
         TileEntity master = target.master;
         LubricationMachines.Target current = resolve(master.getWorldObj(), master.xCoord, master.yCoord, master.zCoord);
         return current != null && current.master == master && current.kind.equals(target.kind);
      }
   }

   public static boolean hasLoadedTickArea(LubricationMachines.Target target) {
      return isLive(target) && (!(target.master instanceof TileEntityExcavator) || wheel(target) != null);
   }

   public static boolean boost(LubricationMachines.Target target) {
      if (hasLoadedTickArea(target) && isActive(target) && DISPATCHING.add(target.master)) {
         boolean var1;
         try {
            if (target.master instanceof TileEntityExcavator) {
               wheel(target).updateEntity();
            } else {
               target.master.updateEntity();
            }

            target.master.markDirty();
            var1 = true;
         } finally {
            DISPATCHING.remove(target.master);
         }

         return var1;
      } else {
         return false;
      }
   }

   public static void animate(LubricationMachines.Target target) {
      if (isActive(target)) {
         if (target.master instanceof TileEntityPumpjack) {
            ((TileEntityPumpjack)target.master).activeTicks += 0.25F;
         } else if (target.master instanceof TileEntityExcavator) {
            TileEntityBucketWheel wheel = wheel(target);
            wheel.rotation = (wheel.rotation + (float)(Config.getDouble("excavator_speed") / 4.0)) % 360.0F;
         }
      }
   }

   public static final class Placement {
      public final int x;
      public final int y;
      public final int z;
      public final ForgeDirection facing;

      Placement(int x, int y, int z, ForgeDirection facing) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.facing = facing;
      }
   }

   public static final class Target {
      public final TileEntityMultiblockPart master;
      public final String kind;

      Target(TileEntityMultiblockPart master, String kind) {
         this.master = master;
         this.kind = kind;
      }
   }
}
