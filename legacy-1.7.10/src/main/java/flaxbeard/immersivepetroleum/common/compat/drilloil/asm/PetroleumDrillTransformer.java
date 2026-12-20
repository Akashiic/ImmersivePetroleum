package flaxbeard.immersivepetroleum.common.compat.drilloil.asm;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

public final class PetroleumDrillTransformer implements IClassTransformer {
   public static final String TARGET = "blusunrize.immersiveengineering.common.items.ItemDrill";
   public static final String HEAD = "blusunrize/immersiveengineering/api/tool/IDrillHead";
   public static final String HOOK = "flaxbeard/immersivepetroleum/common/compat/drilloil/PetroleumDrillOil";
   private static final String ORIGINAL = "(Lnet/minecraft/item/ItemStack;I)V";
   private static final String PATCHED = "(Lblusunrize/immersiveengineering/api/tool/IDrillHead;Lnet/minecraft/item/ItemStack;ILnet/minecraft/item/ItemStack;Lnet/minecraft/entity/EntityLivingBase;)V";
   private static final String BREAK = "(Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;Lnet/minecraft/block/Block;IIILnet/minecraft/entity/EntityLivingBase;)Z";

   public byte[] transform(String name, String transformedName, byte[] original) {
      if (original != null && "blusunrize.immersiveengineering.common.items.ItemDrill".equals(transformedName)) {
         ClassNode type = new ClassNode();
         new ClassReader(original).accept(type, 0);
         MethodNode target = null;
         MethodInsnNode invocation = null;
         int matches = 0;
         int existing = 0;

         for (Object raw : type.methods) {
            MethodNode method = (MethodNode)raw;

            for (AbstractInsnNode instruction = method.instructions.getFirst(); instruction != null; instruction = instruction.getNext()) {
               if (instruction instanceof MethodInsnNode) {
                  MethodInsnNode call = (MethodInsnNode)instruction;
                  if ("flaxbeard/immersivepetroleum/common/compat/drilloil/PetroleumDrillOil".equals(call.owner)
                     && "damageHead".equals(call.name)
                     && "(Lblusunrize/immersiveengineering/api/tool/IDrillHead;Lnet/minecraft/item/ItemStack;ILnet/minecraft/item/ItemStack;Lnet/minecraft/entity/EntityLivingBase;)V"
                        .equals(call.desc)) {
                     existing++;
                  }

                  if ("blusunrize/immersiveengineering/api/tool/IDrillHead".equals(call.owner)
                     && "damageHead".equals(call.name)
                     && "(Lnet/minecraft/item/ItemStack;I)V".equals(call.desc)) {
                     if (!"onBlockDestroyed".equals(method.name) && !"onBlockDestroyed".equals(method.name)
                        || !"(Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;Lnet/minecraft/block/Block;IIILnet/minecraft/entity/EntityLivingBase;)Z"
                           .equals(method.desc)
                        || call.getOpcode() != 185
                        || (method.access & 8) != 0) {
                        throw new IllegalStateException("Unsupported IE drill wear call location: " + method.name + method.desc);
                     }

                     target = method;
                     invocation = call;
                     matches++;
                  }
               }
            }
         }

         if (existing == 1 && matches == 0) {
            return original;
         } else if (existing == 0 && matches == 1) {
            InsnList context = new InsnList();
            context.add(new VarInsnNode(25, 1));
            context.add(new VarInsnNode(25, 7));
            target.instructions.insertBefore(invocation, context);
            target.instructions
               .set(
                  invocation,
                  new MethodInsnNode(
                     184,
                     "flaxbeard/immersivepetroleum/common/compat/drilloil/PetroleumDrillOil",
                     "damageHead",
                     "(Lblusunrize/immersiveengineering/api/tool/IDrillHead;Lnet/minecraft/item/ItemStack;ILnet/minecraft/item/ItemStack;Lnet/minecraft/entity/EntityLivingBase;)V",
                     false
                  )
               );
            ClassWriter writer = new ClassWriter(1);
            type.accept(writer);
            System.setProperty("immersivepetroleum.drillOilTransformer", "single-call-v1");
            return writer.toByteArray();
         } else {
            throw new IllegalStateException("Unsupported IE drill wear shape: original=" + matches + " patched=" + existing);
         }
      } else {
         return original;
      }
   }
}
