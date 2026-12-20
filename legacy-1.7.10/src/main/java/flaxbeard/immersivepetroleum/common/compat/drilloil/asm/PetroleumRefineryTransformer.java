package flaxbeard.immersivepetroleum.common.compat.drilloil.asm;

import java.util.Arrays;
import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

public final class PetroleumRefineryTransformer implements IClassTransformer {
   static final String TILE = "blusunrize.immersiveengineering.common.blocks.metal.TileEntityRefinery";
   static final String CONTAINER = "blusunrize.immersiveengineering.common.gui.ContainerRefinery";
   private static final String TILE_I = "blusunrize.immersiveengineering.common.blocks.metal.TileEntityRefinery".replace('.', '/');
   private static final String HOOK = "flaxbeard/immersivepetroleum/common/compat/refinery/PetroleumCatalystRefinery";
   private static final String RECIPE = "Lblusunrize/immersiveengineering/api/energy/DieselHandler$RefineryRecipe;";

   public byte[] transform(String name, String transformedName, byte[] original) {
      if (original == null) {
         return null;
      } else if (!"blusunrize.immersiveengineering.common.blocks.metal.TileEntityRefinery".equals(transformedName)
         && !"blusunrize.immersiveengineering.common.gui.ContainerRefinery".equals(transformedName)) {
         return original;
      } else {
         ClassNode type = new ClassNode();
         new ClassReader(original).accept(type, 0);
         if ("blusunrize.immersiveengineering.common.blocks.metal.TileEntityRefinery".equals(transformedName)) {
            patchTile(type);
         } else {
            patchContainer(type);
         }

         ClassWriter writer = new ClassWriter(1);
         type.accept(writer);
         return writer.toByteArray();
      }
   }

   private static void patchTile(ClassNode type) {
      require(TILE_I.equals(type.name), "tile class identity");
      MethodNode init = method(type, "<init>", "()V");
      MethodNode read = method(type, "readCustomNBT", "(Lnet/minecraft/nbt/NBTTagCompound;Z)V");
      MethodNode recipe = method(type, "getRecipe", "(Z)Lblusunrize/immersiveengineering/api/energy/DieselHandler$RefineryRecipe;");
      MethodNode update = methodOneOf(type, "()V", "updateEntity", "updateEntity");
      patchArraySize(init);
      patchReadSize(read);
      patchRecipeLookup(recipe);
      patchEnergy(update);
      patchFluidEquality(update);
   }

   private static void patchArraySize(MethodNode method) {
      int matches = 0;

      for (AbstractInsnNode n = method.instructions.getFirst(); n != null; n = n.getNext()) {
         if (n instanceof TypeInsnNode && n.getOpcode() == 189 && "net/minecraft/item/ItemStack".equals(((TypeInsnNode)n).desc)) {
            AbstractInsnNode size = previousCode(n);
            int value = intValue(size);
            require(value == 6 || value == 7, "refinery inventory size");
            if (value == 6) {
               setInt(method, size, 7);
            }

            matches++;
         }
      }

      require(matches == 1, "refinery inventory allocation count=" + matches);
   }

   private static void patchReadSize(MethodNode method) {
      int matches = 0;

      for (AbstractInsnNode n = method.instructions.getFirst(); n != null; n = n.getNext()) {
         if (n instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode)n;
            if ("blusunrize/immersiveengineering/common/util/Utils".equals(call.owner) && "readInventory".equals(call.name)) {
               AbstractInsnNode size = previousCode(n);
               int value = intValue(size);
               require(value == 6 || value == 7, "refinery persisted inventory size");
               if (value == 6) {
                  setInt(method, size, 7);
               }

               matches++;
            }
         }
      }

      require(matches == 1, "refinery readInventory count=" + matches);
   }

   private static void patchRecipeLookup(MethodNode method) {
      int nativeCalls = 0;
      int hookCalls = 0;
      AbstractInsnNode n = method.instructions.getFirst();

      while (n != null) {
         AbstractInsnNode next = n.getNext();
         if (n instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode)n;
            if ("flaxbeard/immersivepetroleum/common/compat/refinery/PetroleumCatalystRefinery".equals(call.owner) && "findRecipe".equals(call.name)) {
               hookCalls++;
            } else if ("blusunrize/immersiveengineering/api/energy/DieselHandler".equals(call.owner) && "findRefineryRecipe".equals(call.name)) {
               method.instructions.insertBefore(call, new VarInsnNode(25, 0));
               method.instructions
                  .set(
                     call,
                     new MethodInsnNode(
                        184,
                        "flaxbeard/immersivepetroleum/common/compat/refinery/PetroleumCatalystRefinery",
                        "findRecipe",
                        "(Lnet/minecraftforge/fluids/FluidStack;Lnet/minecraftforge/fluids/FluidStack;L"
                           + TILE_I
                           + ";)"
                           + "Lblusunrize/immersiveengineering/api/energy/DieselHandler$RefineryRecipe;",
                        false
                     )
                  );
               nativeCalls++;
            }
         }

         n = next;
      }

      require(nativeCalls == 1 && hookCalls == 0 || nativeCalls == 0 && hookCalls == 1, "refinery lookup shape native=" + nativeCalls + " hook=" + hookCalls);
   }

   private static void patchEnergy(MethodNode method) {
      int nativeCalls = 0;
      int hookCalls = 0;
      AbstractInsnNode n = method.instructions.getFirst();

      while (n != null) {
         AbstractInsnNode next = n.getNext();
         if (n instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode)n;
            if ("flaxbeard/immersivepetroleum/common/compat/refinery/PetroleumCatalystRefinery".equals(call.owner) && "energyCost".equals(call.name)) {
               hookCalls++;
            } else if ("blusunrize/immersiveengineering/common/Config".equals(call.owner)
               && "getInt".equals(call.name)
               && "(Ljava/lang/String;)I".equals(call.desc)) {
               AbstractInsnNode key = previousCode(call);
               require(key instanceof LdcInsnNode && "refinery_consumption".equals(((LdcInsnNode)key).cst), "refinery energy key");
               method.instructions.insertBefore(call, new VarInsnNode(25, 4));
               method.instructions
                  .set(
                     call,
                     new MethodInsnNode(
                        184,
                        "flaxbeard/immersivepetroleum/common/compat/refinery/PetroleumCatalystRefinery",
                        "energyCost",
                        "(Ljava/lang/String;Lblusunrize/immersiveengineering/api/energy/DieselHandler$RefineryRecipe;)I",
                        false
                     )
                  );
               nativeCalls++;
            }
         }

         n = next;
      }

      require(nativeCalls == 1 && hookCalls == 0 || nativeCalls == 0 && hookCalls == 1, "refinery energy shape native=" + nativeCalls + " hook=" + hookCalls);
   }

   private static void patchFluidEquality(MethodNode method) {
      int nativeCalls = 0;
      int hookCalls = 0;
      AbstractInsnNode n = method.instructions.getFirst();

      while (n != null) {
         AbstractInsnNode next = n.getNext();
         if (n instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode)n;
            if ("flaxbeard/immersivepetroleum/common/compat/refinery/PetroleumCatalystRefinery".equals(call.owner) && "fluidEqual".equals(call.name)) {
               hookCalls++;
            } else if ("net/minecraftforge/fluids/FluidStack".equals(call.owner)
               && "isFluidEqual".equals(call.name)
               && "(Lnet/minecraftforge/fluids/FluidStack;)Z".equals(call.desc)) {
               method.instructions
                  .set(
                     call,
                     new MethodInsnNode(
                        184,
                        "flaxbeard/immersivepetroleum/common/compat/refinery/PetroleumCatalystRefinery",
                        "fluidEqual",
                        "(Lnet/minecraftforge/fluids/FluidStack;Lnet/minecraftforge/fluids/FluidStack;)Z",
                        false
                     )
                  );
               nativeCalls++;
            }
         }

         n = next;
      }

      require(
         nativeCalls == 2 && hookCalls == 0 || nativeCalls == 0 && hookCalls == 2, "refinery input equality shape native=" + nativeCalls + " hook=" + hookCalls
      );
   }

   private static void patchContainer(ClassNode type) {
      require("blusunrize.immersiveengineering.common.gui.ContainerRefinery".replace('.', '/').equals(type.name), "container class identity");
      MethodNode init = method(type, "<init>", "(Lnet/minecraft/entity/player/InventoryPlayer;L" + TILE_I + ";)V");
      int hookCalls = countCalls(init, "flaxbeard/immersivepetroleum/common/compat/refinery/PetroleumCatalystRefinery", "createCatalystSlot");
      String slotMethod = nativeSlotMethod(init, type.name);
      FieldInsnNode slotCount = null;
      AbstractInsnNode countValue = null;

      for (AbstractInsnNode n = init.instructions.getFirst(); n != null; n = n.getNext()) {
         if (n instanceof FieldInsnNode) {
            FieldInsnNode field = (FieldInsnNode)n;
            if (field.getOpcode() == 181 && "slotCount".equals(field.name) && "I".equals(field.desc)) {
               require(slotCount == null, "multiple refinery slotCount assignments");
               slotCount = field;
               countValue = previousCode(field);
            }
         }
      }

      require(slotCount != null, "refinery slotCount assignment missing");
      int value = intValue(countValue);
      require(value == 6 || value == 7, "refinery slotCount value=" + value);
      if (hookCalls == 0) {
         require(value == 6, "catalyst hook missing on already-sized container");
         AbstractInsnNode ownerLoad = previousCode(countValue);
         require(ownerLoad instanceof VarInsnNode && ownerLoad.getOpcode() == 25 && ((VarInsnNode)ownerLoad).var == 0, "refinery slotCount owner load");
         InsnList add = new InsnList();
         add.add(new VarInsnNode(25, 0));
         add.add(new VarInsnNode(25, 2));
         add.add(
            new MethodInsnNode(
               184,
               "flaxbeard/immersivepetroleum/common/compat/refinery/PetroleumCatalystRefinery",
               "createCatalystSlot",
               "(L" + TILE_I + ";)Lnet/minecraft/inventory/Slot;",
               false
            )
         );
         add.add(new MethodInsnNode(182, type.name, slotMethod, "(Lnet/minecraft/inventory/Slot;)Lnet/minecraft/inventory/Slot;", false));
         add.add(new InsnNode(87));
         init.instructions.insertBefore(ownerLoad, add);
         setInt(init, countValue, 7);
      } else {
         require(hookCalls == 1 && value == 7, "refinery catalyst slot idempotence");
      }
   }

   private static String nativeSlotMethod(MethodNode method, String owner) {
      String desc = "(Lnet/minecraft/inventory/Slot;)Lnet/minecraft/inventory/Slot;";
      String found = null;
      int calls = 0;

      for (AbstractInsnNode n = method.instructions.getFirst(); n != null; n = n.getNext()) {
         if (n instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode)n;
            if (call.getOpcode() == 182 && owner.equals(call.owner) && desc.equals(call.desc)) {
               require("addSlotToContainer".equals(call.name) || "addSlotToContainer".equals(call.name), "refinery slot method name=" + call.name);
               if (found == null) {
                  found = call.name;
               } else {
                  require(found.equals(call.name), "mixed refinery slot method names");
               }

               calls++;
            }
         }
      }

      require(calls >= 1, "refinery native slot calls missing");
      return found;
   }

   private static MethodNode methodOneOf(ClassNode type, String desc, String... names) {
      MethodNode found = null;
      int matches = 0;

      for (Object raw : type.methods) {
         MethodNode method = (MethodNode)raw;
         if (desc.equals(method.desc)) {
            for (String name : names) {
               if (name.equals(method.name)) {
                  found = method;
                  matches++;
                  break;
               }
            }
         }
      }

      require(matches == 1, "method aliases " + Arrays.toString((Object[])names) + desc + " matches=" + matches);
      return found;
   }

   private static MethodNode method(ClassNode type, String name, String desc) {
      MethodNode found = null;

      for (Object raw : type.methods) {
         MethodNode method = (MethodNode)raw;
         if (name.equals(method.name) && desc.equals(method.desc)) {
            require(found == null, "duplicate method " + name + desc);
            found = method;
         }
      }

      require(found != null, "missing method " + name + desc);
      return found;
   }

   private static AbstractInsnNode previousCode(AbstractInsnNode node) {
      AbstractInsnNode p = node.getPrevious();

      while (p != null && p.getOpcode() < 0) {
         p = p.getPrevious();
      }

      require(p != null, "missing previous instruction");
      return p;
   }

   private static int countCalls(MethodNode method, String owner, String name) {
      int count = 0;

      for (AbstractInsnNode n = method.instructions.getFirst(); n != null; n = n.getNext()) {
         if (n instanceof MethodInsnNode) {
            MethodInsnNode call = (MethodInsnNode)n;
            if (owner.equals(call.owner) && name.equals(call.name)) {
               count++;
            }
         }
      }

      return count;
   }

   private static int intValue(AbstractInsnNode node) {
      if (node instanceof IntInsnNode) {
         return ((IntInsnNode)node).operand;
      } else {
         switch (node.getOpcode()) {
            case 2:
               return -1;
            case 3:
               return 0;
            case 4:
               return 1;
            case 5:
               return 2;
            case 6:
               return 3;
            case 7:
               return 4;
            case 8:
               return 5;
            default:
               return Integer.MIN_VALUE;
         }
      }
   }

   private static void setInt(MethodNode method, AbstractInsnNode old, int value) {
      require(value >= -128 && value <= 127, "integer patch range");
      method.instructions.set(old, new IntInsnNode(16, value));
   }

   private static void require(boolean condition, String message) {
      if (!condition) {
         throw new IllegalStateException("IE17 Refinery transformer: " + message);
      }
   }
}
