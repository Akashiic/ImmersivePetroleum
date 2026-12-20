package flaxbeard.immersivepetroleum.common.machine.distillation;

import java.util.UUID;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;

public final class DistillationRecoveryRecord extends WorldSavedData {
   private NBTTagCompound snapshot;

   public DistillationRecoveryRecord(String name) {
      super(name);
   }

   public static String preserve(World world, NBTTagCompound state, String reason) {
      if (world != null && !world.isRemote && world.perWorldStorage != null && state != null) {
         String name = "immersivepetroleum-distillation-recovery-" + UUID.randomUUID();
         DistillationRecoveryRecord record = new DistillationRecoveryRecord(name);
         NBTTagCompound data = new NBTTagCompound();
         data.setInteger("schema", 1);
         data.setString("record", name);
         data.setInteger("dimension", world.provider.dimensionId);
         data.setLong("worldTime", world.getTotalWorldTime());
         data.setString("reason", reason);
         data.setTag("snapshot", state.copy());
         record.readFromNBT(data);
         world.perWorldStorage.setData(name, record);
         record.markDirty();
         return name;
      } else {
         throw new IllegalArgumentException("server recovery context");
      }
   }

   public NBTTagCompound snapshot() {
      if (this.snapshot == null) {
         throw new IllegalStateException("uninitialized recovery record");
      } else {
         return (NBTTagCompound)this.snapshot.copy();
      }
   }

   public void readFromNBT(NBTTagCompound tag) {
      if (tag == null) {
         throw new IllegalArgumentException("recovery payload");
      } else {
         this.snapshot = (NBTTagCompound)tag.copy();
      }
   }

   public void writeToNBT(NBTTagCompound tag) {
      NBTTagCompound copy = this.snapshot();

      for (Object key : copy.func_150296_c()) {
         String name = (String)key;
         tag.setTag(name, copy.getTag(name).copy());
      }
   }
}
