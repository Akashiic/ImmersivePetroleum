package flaxbeard.immersivepetroleum.common.lubrication;

import blusunrize.immersiveengineering.common.Config;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityBucketWheel;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityCrusher;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityExcavator;
import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMultiblockPart;
import blusunrize.immersiveengineering.common.blocks.multiblocks.machine.Cell;
import blusunrize.immersiveengineering.common.blocks.multiblocks.machine.TileEntityMachine;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityPumpjack;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

public final class LubricationMachines {
   /** Where the lubricator stands, in the layout of the machine */
   private static final Cell CRUSHER_PLACE = new Cell(2, 0, -1);
   private static final Cell EXCAVATOR_PLACE = new Cell(3, 0, 1);
   private static final Set<TileEntity> DISPATCHING = Collections.newSetFromMap(new IdentityHashMap<>());

   private LubricationMachines() {
   }

   public static TileEntity loadedTile(World world, int x, int y, int z) {
      return world != null && y >= 0 && y < world.getActualHeight() && world.blockExists(x, y, z) ? world.getTileEntity(x, y, z) : null;
   }

   public static LubricationMachines.Target resolve(World world, int x, int y, int z) {
      TileEntity raw = loadedTile(world, x, y, z);
      if (raw instanceof TileEntityMachine) {
         TileEntityMachine machine = ((TileEntityMachine)raw).master();
         if (machine == null || machine.isInvalid()) {
            return null;
         } else if (machine instanceof TileEntityCrusher) {
            return new LubricationMachines.Target(machine, "crusher");
         } else {
            return machine instanceof TileEntityExcavator ? new LubricationMachines.Target(machine, "excavator") : null;
         }
      } else if (!(raw instanceof TileEntityMultiblockPart)) {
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
                  } else {
                     return master instanceof TileEntityPumpjack
                           && ((TileEntityPumpjack)master).isMasterPart()
                           && !((TileEntityPumpjack)master).isTransactionQuarantined()
                           && ((TileEntityPumpjack)master).facing == ((TileEntityPumpjack)part).facing
                        ? new LubricationMachines.Target(master, "pumpjack")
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
               // This pumpjack counts its depth away from the front, so its facing and mirroring are the opposite of the layout's
               return new LubricationMachines.Placement(
                  p.x, p.y, p.z, PumpjackStructure.lateralRight(f, master.mirrored).getOpposite(), f.getOpposite(), !master.mirrored
               );
            }
         } else {
            TileEntityMachine machine = (TileEntityMachine)master;
            ForgeDirection front = ForgeDirection.getOrientation(machine.facing);
            if (!horizontal(front)) {
               return null;
            } else {
               boolean crusher = master instanceof TileEntityCrusher;
               Cell place = machine.toWorld(crusher ? CRUSHER_PLACE : EXCAVATOR_PLACE);
               ForgeDirection facing = crusher ? front.getOpposite() : (master.mirrored ? left(front).getOpposite() : left(front));
               return new LubricationMachines.Placement(place.x, place.y, place.z, facing, front, master.mirrored);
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
      return target != null && target.master instanceof TileEntityExcavator ? ((TileEntityExcavator)target.master).getWheel() : null;
   }

   public static boolean isActive(LubricationMachines.Target target) {
      if (!isLive(target)) {
         return false;
      } else if (target.master instanceof TileEntityPumpjack) {
         return ((TileEntityPumpjack)target.master).active;
      } else if (target.master instanceof TileEntityCrusher) {
         return ((TileEntityCrusher)target.master).active;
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

   /** Lets lubricant drip from one of the two ends of the pipes */
   public static void drip(LubricationMachines.Target target) {
      LubricationMachines.Placement place = getPlacement(target);
      if (place != null) {
         World world = target.master.getWorldObj();
         boolean second = world.rand.nextFloat() > 0.5F;
         boolean along = place.facing.offsetX != 0;
         boolean positive = place.facing.offsetX + place.facing.offsetZ > 0;
         boolean crusher = target.kind.equals("crusher");
         double forward;
         double height;
         double side;
         if (crusher) {
            forward = second ? 1.0 : 2.5;
            height = second ? 3.0 : 1.3;
            side = second ? 1.65 : -0.1;
         } else if (target.kind.equals("pumpjack")) {
            forward = second ? 1.7 : 2.5;
            height = second ? 2.9 : 2.25;
            side = second ? -1.5 : -0.15;
         } else {
            forward = second ? 0.9 : 1.2;
            height = second ? 0.8 : 0.5;
            side = second ? 1.75 : -0.5;
         }

         if (!positive) {
            forward = 1.0 - forward;
         }

         if (!(!along ^ (crusher ? !positive : positive) ^ !place.mirrored)) {
            side = 1.0 - side;
         }

         PetroleumLubricationContent.particles
            .drips(world, place.x + (along ? forward : side), place.y + height, place.z + (along ? side : forward));
      }
   }

   public static final class Placement {
      public final int x;
      public final int y;
      public final int z;
      /** Where the lubricator looks to */
      public final ForgeDirection facing;
      /** The front of the machine, and whether it is mirrored, as in the layouts of the original */
      public final ForgeDirection front;
      public final boolean mirrored;

      Placement(int x, int y, int z, ForgeDirection facing, ForgeDirection front, boolean mirrored) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.facing = facing;
         this.front = front;
         this.mirrored = mirrored;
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
