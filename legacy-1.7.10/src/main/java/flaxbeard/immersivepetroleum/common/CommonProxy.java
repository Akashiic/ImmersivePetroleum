package flaxbeard.immersivepetroleum.common;

import cpw.mods.fml.common.network.IGuiHandler;
import flaxbeard.immersivepetroleum.common.gui.ContainerCokerUnit;
import flaxbeard.immersivepetroleum.common.gui.ContainerDerrick;
import flaxbeard.immersivepetroleum.common.gui.ContainerHydrotreater;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;
import flaxbeard.immersivepetroleum.common.tile.TileEntityCokerUnit;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDerrick;
import flaxbeard.immersivepetroleum.common.tile.TileEntityHydrotreater;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

public class CommonProxy implements IGuiHandler {
   public static final int GUI_DERRICK = 0;
   public static final int GUI_HYDROTREATER = 1;
   public static final int GUI_COKER_UNIT = 2;

   public void initClient() {
   }

   public void postInitClient() {
   }

   protected TileEntityDerrick findDerrick(EntityPlayer player, World world, int x, int y, int z) {
      if (world != null && player != null && player.worldObj == world && world.blockExists(x, y, z)) {
         TileEntity raw = world.getTileEntity(x, y, z);
         if (!(raw instanceof TileEntityDerrick)) {
            return null;
         } else {
            TileEntityDerrick master = ((TileEntityDerrick)raw).master();
            return master != null && master.isUseableByPlayer(player) ? master : null;
         }
      } else {
         return null;
      }
   }

   public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
      if (id == 3) {
         TileEntityDistillationTower machine = this.findDistillationTower(player, world, x, y, z);
         return machine == null ? null : new flaxbeard.immersivepetroleum.common.gui.ContainerDistillationTower(player, machine);
      } else if (id == 2) {
         TileEntityCokerUnit machine = this.findCokerUnit(player, world, x, y, z);
         return machine == null ? null : new ContainerCokerUnit(player.inventory, machine);
      } else if (id == 1) {
         TileEntityHydrotreater machine = this.findHydrotreater(player, world, x, y, z);
         return machine == null ? null : new ContainerHydrotreater(player, machine);
      } else if (id != 0) {
         return null;
      } else {
         TileEntityDerrick master = this.findDerrick(player, world, x, y, z);
         return master == null ? null : new ContainerDerrick(player.inventory, master);
      }
   }

   protected TileEntityDistillationTower findDistillationTower(EntityPlayer player, World world, int x, int y, int z) {
      if (world != null && player != null && player.worldObj == world && world.blockExists(x, y, z)) {
         TileEntity raw = world.getTileEntity(x, y, z);
         if (raw instanceof TileEntityDistillationTower) {
            TileEntityDistillationTower master = ((TileEntityDistillationTower)raw).master();
            return master != null && master.isUseableByPlayer(player) ? master : null;
         }
      }
      return null;
   }

   protected TileEntityHydrotreater findHydrotreater(EntityPlayer player, World world, int x, int y, int z) {
      if (world != null && player != null && player.worldObj == world && world.blockExists(x, y, z)) {
         TileEntity raw = world.getTileEntity(x, y, z);
         if (!(raw instanceof TileEntityHydrotreater)) {
            return null;
         } else {
            TileEntityHydrotreater master = ((TileEntityHydrotreater)raw).master();
            return master != null && master.isUseableByPlayer(player) ? master : null;
         }
      } else {
         return null;
      }
   }

   public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
      return null;
   }

   protected TileEntityCokerUnit findCokerUnit(EntityPlayer player, World world, int x, int y, int z) {
      if (world != null && player != null && player.worldObj == world && world.blockExists(x, y, z)) {
         TileEntity raw = world.getTileEntity(x, y, z);
         if (!(raw instanceof TileEntityCokerUnit)) {
            return null;
         } else {
            TileEntityCokerUnit master = ((TileEntityCokerUnit)raw).master();
            return master != null && master.isUseableByPlayer(player) ? master : null;
         }
      } else {
         return null;
      }
   }
}
