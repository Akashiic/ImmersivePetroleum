package flaxbeard.immersivepetroleum.common.machine.distillation;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

public final class DistillationDeliveryCodec {
   private DistillationDeliveryCodec() {
   }

   public static NBTTagCompound write(DistillationDeliveryLedger ledger) {
      DistillationDeliveryLedger.Snapshot snapshot = ledger.snapshot();
      NBTTagCompound tag = new NBTTagCompound();
      tag.setInteger("schema", 1);
      tag.setString("phase", snapshot.getPhase().name());
      NBTTagList pending = new NBTTagList();

      for (DistillationDeliveryLedger.Entry entry : snapshot.getPending()) {
         pending.appendTag(writeEntry(entry));
      }

      tag.setTag("pending", pending);
      if (snapshot.getReservation() != null) {
         tag.setTag("reservation", writeEntry(snapshot.getReservation()));
      }

      return tag;
   }

   public static DistillationDeliveryLedger read(NBTTagCompound tag) {
      if (tag == null) {
         throw new IllegalArgumentException("null delivery state");
      } else {
         keys(tag, "schema", "phase", "pending", "reservation");
         type(tag, "schema", 3);
         if (tag.getInteger("schema") != 1) {
            throw new IllegalArgumentException("delivery schema");
         } else {
            type(tag, "phase", 8);
            type(tag, "pending", 9);
            DistillationDeliveryLedger.Phase phase = DistillationDeliveryLedger.Phase.valueOf(tag.getString("phase"));
            NBTTagList raw = (NBTTagList)tag.getTag("pending");
            if (raw.func_150303_d() == 10 || raw.tagCount() == 0 && raw.func_150303_d() == 0) {
               List<DistillationDeliveryLedger.Entry> pending = new ArrayList<>();

               for (int i = 0; i < raw.tagCount(); i++) {
                  pending.add(readEntry(raw.getCompoundTagAt(i)));
               }

               DistillationDeliveryLedger.Entry reservation = null;
               if (tag.hasKey("reservation")) {
                  type(tag, "reservation", 10);
                  reservation = readEntry(tag.getCompoundTag("reservation"));
               }

               return DistillationDeliveryLedger.restore(DistillationDeliveryLedger.decoded(pending, phase, reservation));
            } else {
               throw new IllegalArgumentException("delivery list type");
            }
         }
      }
   }

   private static NBTTagCompound writeEntry(DistillationDeliveryLedger.Entry entry) {
      NBTTagCompound tag = new NBTTagCompound();
      tag.setString("item", entry.getItemId());
      tag.setInteger("count", entry.getCount());
      return tag;
   }

   private static DistillationDeliveryLedger.Entry readEntry(NBTTagCompound tag) {
      keys(tag, "item", "count");
      type(tag, "item", 8);
      type(tag, "count", 3);
      return new DistillationDeliveryLedger.Entry(tag.getString("item"), tag.getInteger("count"));
   }

   private static void type(NBTTagCompound tag, String key, int type) {
      if (!tag.hasKey(key, type)) {
         throw new IllegalArgumentException("delivery " + key + " type");
      }
   }

   private static void keys(NBTTagCompound tag, String... allowed) {
      for (Object key : tag.func_150296_c()) {
         boolean found = false;

         for (String name : allowed) {
            if (name.equals(key)) {
               found = true;
               break;
            }
         }

         if (!found) {
            throw new IllegalArgumentException("unknown delivery field " + key);
         }
      }
   }
}
