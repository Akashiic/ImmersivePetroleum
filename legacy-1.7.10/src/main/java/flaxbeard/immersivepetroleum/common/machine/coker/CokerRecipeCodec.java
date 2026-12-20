package flaxbeard.immersivepetroleum.common.machine.coker;

import net.minecraft.nbt.NBTTagCompound;

public final class CokerRecipeCodec {
   private static final String[] KEYS = new String[]{
      "schema",
      "id",
      "inputItem",
      "inputMeta",
      "inputCount",
      "outputItem",
      "outputMeta",
      "outputCount",
      "washFluid",
      "washAmount",
      "residueFluid",
      "residueAmount",
      "energy",
      "ticks"
   };

   private CokerRecipeCodec() {
   }

   public static NBTTagCompound write(CokerRecipeSpec recipe) {
      if (recipe == null) {
         throw new IllegalArgumentException("recipe");
      } else {
         NBTTagCompound tag = new NBTTagCompound();
         tag.setInteger("schema", 1);
         tag.setString("id", recipe.id);
         tag.setString("inputItem", recipe.inputItem);
         tag.setInteger("inputMeta", recipe.inputMeta);
         tag.setInteger("inputCount", recipe.inputCount);
         tag.setString("outputItem", recipe.outputItem);
         tag.setInteger("outputMeta", recipe.outputMeta);
         tag.setInteger("outputCount", recipe.outputCount);
         tag.setString("washFluid", recipe.washFluid);
         tag.setInteger("washAmount", recipe.washAmount);
         tag.setString("residueFluid", recipe.residueFluid);
         tag.setInteger("residueAmount", recipe.residueAmount);
         tag.setInteger("energy", recipe.recipeEnergy);
         tag.setInteger("ticks", recipe.recipeTime);
         return tag;
      }
   }

   public static CokerRecipeSpec read(NBTTagCompound tag) {
      if (tag == null) {
         throw new IllegalArgumentException("recipe payload");
      } else {
         knownKeys(tag, KEYS);
         if (integer(tag, "schema") != 1) {
            throw new IllegalArgumentException("Coker recipe schema");
         } else {
            return new CokerRecipeSpec(
               text(tag, "id"),
               text(tag, "inputItem"),
               integer(tag, "inputMeta"),
               integer(tag, "inputCount"),
               text(tag, "outputItem"),
               integer(tag, "outputMeta"),
               integer(tag, "outputCount"),
               text(tag, "washFluid"),
               integer(tag, "washAmount"),
               text(tag, "residueFluid"),
               integer(tag, "residueAmount"),
               integer(tag, "energy"),
               integer(tag, "ticks")
            );
         }
      }
   }

   static String text(NBTTagCompound tag, String key) {
      if (!tag.hasKey(key, 8)) {
         throw new IllegalArgumentException("Coker " + key + " type");
      } else {
         return tag.getString(key);
      }
   }

   static int integer(NBTTagCompound tag, String key) {
      if (!tag.hasKey(key, 3)) {
         throw new IllegalArgumentException("Coker " + key + " type");
      } else {
         return tag.getInteger(key);
      }
   }

   static void knownKeys(NBTTagCompound tag, String... allowed) {
      for (Object key : tag.func_150296_c()) {
         boolean found = false;

         for (String name : allowed) {
            if (name.equals(key)) {
               found = true;
               break;
            }
         }

         if (!found) {
            throw new IllegalArgumentException("unknown Coker field " + key);
         }
      }
   }
}
