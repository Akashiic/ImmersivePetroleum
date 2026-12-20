package flaxbeard.immersivepetroleum.common.compat.drilloil.asm;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

public final class PetroleumPotionIdTransformer implements IClassTransformer {
   public static final String TARGET = "blusunrize.immersiveengineering.common.util.IEPotions";
   private static final String OWNER = "blusunrize/immersiveengineering/common/util/IEPotions";
   private static final String DESCRIPTOR = "(ILjava/lang/String;)I";

   public byte[] transform(String name, String transformedName, byte[] original) {
      if (original != null && "blusunrize.immersiveengineering.common.util.IEPotions".equals(transformedName)) {
         ClassNode type = new ClassNode();
         new ClassReader(original).accept(type, 0);
         require("blusunrize/immersiveengineering/common/util/IEPotions".equals(type.name), "class identity");
         MethodNode helper = null;

         for (Object raw : type.methods) {
            MethodNode method = (MethodNode)raw;
            if ("getPotionID".equals(method.name)) {
               require(helper == null && "(ILjava/lang/String;)I".equals(method.desc), "helper signature/count");
               helper = method;
            }
         }

         require(helper != null && (helper.access & 8) != 0, "missing/static helper");
         require(helper.tryCatchBlocks == null || helper.tryCatchBlocks.isEmpty(), "exception handlers");
         List<AbstractInsnNode> instructions = new ArrayList<>();

         for (AbstractInsnNode node = helper.instructions.getFirst(); node != null; node = node.getNext()) {
            if (node.getOpcode() >= 0) {
               instructions.add(node);
            }
         }

         int[] shape = new int[]{21, 25, 184, 54, 178, 190, 21, 163, 21, 4, 96, 184, 21, 172};
         require(instructions.size() == shape.length, "instruction count");

         for (int i = 0; i < shape.length; i++) {
            require(instructions.get(i).getOpcode() == shape[i], "opcode " + i);
         }

         int[] positions = new int[]{0, 1, 3, 6, 8};
         int[] slots = new int[]{0, 1, 2, 2, 2};

         for (int i = 0; i < positions.length; i++) {
            require(((VarInsnNode)instructions.get(positions[i])).var == slots[i], "local " + positions[i]);
         }

         call(instructions.get(2), "blusunrize/immersiveengineering/common/Config", "getPotionID", "(ILjava/lang/String;)I");
         call(instructions.get(11), "blusunrize/immersiveengineering/common/util/IEPotions", "setPotionArrayLength", "(I)V");
         FieldInsnNode field = (FieldInsnNode)instructions.get(4);
         require(
            "net/minecraft/potion/Potion".equals(field.owner)
               && "[Lnet/minecraft/potion/Potion;".equals(field.desc)
               && ("potionTypes".equals(field.name) || "field_76425_a".equals(field.name)),
            "potion array"
         );
         require(nextExecutable(((JumpInsnNode)instructions.get(7)).label) == instructions.get(12), "branch target");
         VarInsnNode returned = (VarInsnNode)instructions.get(12);
         require(returned.var == 0 || returned.var == 2, "return local");
         if (returned.var == 2) {
            System.setProperty("immersivepetroleum.iePotionIdTransformer", "already-correct-v1");
            return original;
         } else {
            returned.var = 2;
            ClassWriter writer = new ClassWriter(0);
            type.accept(writer);
            System.setProperty("immersivepetroleum.iePotionIdTransformer", "resolved-local-v1");
            return writer.toByteArray();
         }
      } else {
         return original;
      }
   }

   private static AbstractInsnNode nextExecutable(AbstractInsnNode node) {
      while (node != null && node.getOpcode() < 0) {
         node = node.getNext();
      }

      return node;
   }

   private static void call(AbstractInsnNode node, String owner, String name, String descriptor) {
      MethodInsnNode call = (MethodInsnNode)node;
      require(owner.equals(call.owner) && name.equals(call.name) && descriptor.equals(call.desc) && !call.itf, "method call " + name);
   }

   private static void require(boolean condition, String reason) {
      if (!condition) {
         throw new IllegalStateException("Unsupported pinned IE potion helper: " + reason);
      }
   }
}
