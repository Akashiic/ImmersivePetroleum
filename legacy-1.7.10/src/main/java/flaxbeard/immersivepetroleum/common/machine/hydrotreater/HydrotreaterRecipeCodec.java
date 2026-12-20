package flaxbeard.immersivepetroleum.common.machine.hydrotreater;

import net.minecraft.nbt.NBTTagCompound;

public final class HydrotreaterRecipeCodec {
   private HydrotreaterRecipeCodec() {
   }

   public static NBTTagCompound write(HydrotreaterRecipe r) {
      NBTTagCompound n = new NBTTagCompound();
      n.setInteger("version", 1);
      n.setString("id", r.id);
      n.setString("primary", r.primary);
      n.setInteger("primaryAmount", r.primaryAmount);
      if (r.secondary != null) {
         n.setString("secondary", r.secondary);
      }

      n.setInteger("secondaryAmount", r.secondaryAmount);
      n.setString("output", r.output);
      n.setInteger("outputAmount", r.outputAmount);
      if (r.item != null) {
         n.setString("item", r.item);
      }

      n.setInteger("itemCount", r.itemCount);
      n.setInteger("energy", r.energy);
      n.setInteger("ticks", r.ticks);
      return n;
   }

   public static HydrotreaterRecipe read(NBTTagCompound n) {
      String[] allowed = new String[]{
         "version", "id", "primary", "primaryAmount", "secondary", "secondaryAmount", "output", "outputAmount", "item", "itemCount", "energy", "ticks"
      };

      for (Object key : n.func_150296_c()) {
         boolean found = false;

         for (String expected : allowed) {
            if (expected.equals(key)) {
               found = true;
               break;
            }
         }

         if (!found) {
            throw new IllegalArgumentException("unknown contract field " + key);
         }
      }

      for (String key : new String[]{"version", "primaryAmount", "secondaryAmount", "outputAmount", "itemCount", "energy", "ticks"}) {
         type(n, key, 3);
      }

      for (String key : new String[]{"id", "primary", "output"}) {
         type(n, key, 8);
      }

      if (n.hasKey("secondary")) {
         type(n, "secondary", 8);
      }

      if (n.hasKey("item")) {
         type(n, "item", 8);
      }

      if (n.getInteger("version") != 1) {
         throw new IllegalArgumentException("hydrotreater contract version");
      } else {
         return new HydrotreaterRecipe(
            n.getString("id"),
            n.getString("primary"),
            n.getInteger("primaryAmount"),
            n.hasKey("secondary") ? n.getString("secondary") : null,
            n.getInteger("secondaryAmount"),
            n.getString("output"),
            n.getInteger("outputAmount"),
            n.hasKey("item") ? n.getString("item") : null,
            n.getInteger("itemCount"),
            n.getInteger("energy"),
            n.getInteger("ticks")
         );
      }
   }

   private static void type(NBTTagCompound n, String key, int type) {
      if (!n.hasKey(key, type)) {
         throw new IllegalArgumentException(key + " type");
      }
   }
}
