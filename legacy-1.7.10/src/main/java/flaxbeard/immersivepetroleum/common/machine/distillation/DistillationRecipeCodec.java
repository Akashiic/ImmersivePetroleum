package flaxbeard.immersivepetroleum.common.machine.distillation;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

public final class DistillationRecipeCodec {
   private DistillationRecipeCodec() {
   }

   public static NBTTagCompound write(DistillationRecipeSpec recipe) {
      NBTTagCompound n = new NBTTagCompound();
      n.setInteger("version", 1);
      n.setString("id", recipe.getRecipeId());
      n.setInteger("amount", recipe.getInputAmount());
      n.setInteger("energy", recipe.getTotalEnergy());
      n.setInteger("ticks", recipe.getProcessTime());
      NBTTagList inputs = new NBTTagList();
      NBTTagList outputs = new NBTTagList();
      NBTTagList items = new NBTTagList();

      for (String fluid : recipe.getAcceptedInputFluids()) {
         NBTTagCompound e = new NBTTagCompound();
         e.setString("fluid", fluid);
         inputs.appendTag(e);
      }

      for (DistillationRecipeSpec.FluidOutput output : recipe.getFluidOutputs()) {
         NBTTagCompound e = new NBTTagCompound();
         e.setString("fluid", output.getFluidName());
         e.setInteger("amount", output.getAmount());
         outputs.appendTag(e);
      }

      for (DistillationRecipeSpec.Byproduct item : recipe.getByproducts()) {
         NBTTagCompound e = new NBTTagCompound();
         e.setString("item", item.getItemId());
         e.setInteger("count", item.getCount());
         e.setDouble("chance", item.getChance());
         items.appendTag(e);
      }

      n.setTag("inputs", inputs);
      n.setTag("outputs", outputs);
      n.setTag("items", items);
      return n;
   }

   public static DistillationRecipeSpec read(NBTTagCompound n) {
      keys(n, "version", "id", "amount", "energy", "ticks", "inputs", "outputs", "items");
      type(n, "version", 3);
      if (n.getInteger("version") != 1) {
         throw new IllegalArgumentException("distillation contract version");
      } else {
         type(n, "id", 8);
         type(n, "amount", 3);
         type(n, "energy", 3);
         type(n, "ticks", 3);
         List<String> inputs = new ArrayList<>();
         List<DistillationRecipeSpec.FluidOutput> outputs = new ArrayList<>();
         List<DistillationRecipeSpec.Byproduct> items = new ArrayList<>();
         NBTTagList list = list(n, "inputs");

         for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound e = list.getCompoundTagAt(i);
            keys(e, "fluid");
            type(e, "fluid", 8);
            inputs.add(e.getString("fluid"));
         }

         list = list(n, "outputs");

         for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound e = list.getCompoundTagAt(i);
            keys(e, "fluid", "amount");
            type(e, "fluid", 8);
            type(e, "amount", 3);
            outputs.add(new DistillationRecipeSpec.FluidOutput(e.getString("fluid"), e.getInteger("amount")));
         }

         list = list(n, "items");

         for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound e = list.getCompoundTagAt(i);
            keys(e, "item", "count", "chance");
            type(e, "item", 8);
            type(e, "count", 3);
            type(e, "chance", 6);
            items.add(new DistillationRecipeSpec.Byproduct(e.getString("item"), e.getInteger("count"), e.getDouble("chance")));
         }

         return new DistillationRecipeSpec(
            n.getString("id"), inputs, n.getInteger("amount"), outputs, items, n.getInteger("energy"), n.getInteger("ticks")
         );
      }
   }

   private static NBTTagList list(NBTTagCompound n, String key) {
      type(n, key, 9);
      NBTTagList list = n.getTagList(key, 10);
      if (list.tagCount() != ((NBTTagList)n.getTag(key)).tagCount()) {
         throw new IllegalArgumentException(key + " element type");
      } else {
         return list;
      }
   }

   private static void type(NBTTagCompound n, String key, int type) {
      if (!n.hasKey(key, type)) {
         throw new IllegalArgumentException(key + " type");
      }
   }

   private static void keys(NBTTagCompound n, String... keys) {
      for (Object key : n.func_150296_c()) {
         boolean found = false;

         for (String expected : keys) {
            if (expected.equals(key)) {
               found = true;
               break;
            }
         }

         if (!found) {
            throw new IllegalArgumentException("unknown contract field " + key);
         }
      }
   }
}
