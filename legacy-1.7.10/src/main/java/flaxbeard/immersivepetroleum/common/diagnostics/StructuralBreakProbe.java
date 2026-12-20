package flaxbeard.immersivepetroleum.common.diagnostics;

import blusunrize.immersiveengineering.common.blocks.metal.TileEntityMultiblockPart;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;

public final class StructuralBreakProbe {
   private StructuralBreakProbe() {
   }

   static void verifyExternal(WorldServer world, TileEntityMultiblockPart part, Runnable restored) {
      ItemStack material = part.getOriginalBlock();
      int before = count(world, part, material);
      require(world.setBlockToAir(part.xCoord, part.yCoord, part.zCoord), "external master removal failed");
      require(count(world, part, material) == before + 1, "external removed snapshot lost material");
      restored.run();
      part.invalidate();
      require(count(world, part, material) == before + 1, "external repeat duplicated material");
   }

   static void verify(WorldServer world, Block machine, TileEntityMultiblockPart part, Runnable intact, Runnable restored) {
      ItemStack material = part.getOriginalBlock();
      require(material != null, "original structural material missing");
      NBTTagCompound before = new NBTTagCompound();
      part.writeToNBT(before);
      int original = count(world, part, material);
      StructuralBreakProbe.StructuralDropListener cancelled = new StructuralBreakProbe.StructuralDropListener(world, machine, part, material, false);
      MinecraftForge.EVENT_BUS.register(cancelled);

      try {
         require(
            !machine.removedByPlayer(world, null, part.xCoord, part.yCoord, part.zCoord, false),
            "cancelled structural drop allowed removal"
         );
         require(cancelled.calls == 1 && !cancelled.reentryAccepted && count(world, part, material) == original, "cancel/reentry structural accounting");
         intact.run();
      } finally {
         MinecraftForge.EVENT_BUS.unregister(cancelled);
      }

      StructuralBreakProbe.StructuralDropListener uncertain = new StructuralBreakProbe.StructuralDropListener(world, machine, part, material, true);
      MinecraftForge.EVENT_BUS.register(uncertain);

      try {
         require(
            !machine.removedByPlayer(world, null, part.xCoord, part.yCoord, part.zCoord, false),
            "uncertain structural drop allowed removal"
         );
         NBTTagCompound saved = new NBTTagCompound();
         part.writeToNBT(saved);
         require(saved.getBoolean("recoveryUncertain"), "uncertain structural delivery was not persisted");
         part.readFromNBT(saved);
         require(
            !machine.removedByPlayer(world, null, part.xCoord, part.yCoord, part.zCoord, false) && uncertain.calls == 1,
            "uncertain structural delivery retried after reload"
         );
         intact.run();
      } finally {
         MinecraftForge.EVENT_BUS.unregister(uncertain);
         part.readFromNBT(before);
      }

      require(machine.removedByPlayer(world, null, part.xCoord, part.yCoord, part.zCoord, false), "confirmed structural break rejected");
      require(
         world.isAirBlock(part.xCoord, part.yCoord, part.zCoord) && count(world, part, material) == original + 1,
         "structural material not delivered exactly once"
      );
      restored.run();
      part.invalidate();
      part.invalidate();
      require(count(world, part, material) == original + 1, "repeated invalidation duplicated structural material");
   }

   private static int count(WorldServer world, TileEntityMultiblockPart part, ItemStack material) {
      int count = 0;

      for (Object raw : world.getEntitiesWithinAABB(
         EntityItem.class,
         AxisAlignedBB.getBoundingBox(
            part.xCoord - 1,
            part.yCoord - 1,
            part.zCoord - 1,
            part.xCoord + 2,
            part.yCoord + 2,
            part.zCoord + 2
         )
      )) {
         ItemStack stack = ((EntityItem)raw).getEntityItem();
         if (stack != null && stack.isItemEqual(material) && ItemStack.areItemStackTagsEqual(stack, material)) {
            count += stack.stackSize;
         }
      }

      return count;
   }

   private static void require(boolean value, String reason) {
      if (!value) {
         throw new IllegalStateException("Structural break probe: " + reason);
      }
   }

   public static final class StructuralDropListener {
      private final WorldServer world;
      private final Block machine;
      private final TileEntityMultiblockPart part;
      private final ItemStack material;
      private final boolean fail;
      int calls;
      boolean reentryAccepted;

      StructuralDropListener(WorldServer world, Block machine, TileEntityMultiblockPart part, ItemStack material, boolean fail) {
         this.world = world;
         this.machine = machine;
         this.part = part;
         this.material = material;
         this.fail = fail;
      }

      @SubscribeEvent
      public void onSpawn(EntityJoinWorldEvent event) {
         if (event.world == this.world && event.entity instanceof EntityItem) {
            EntityItem entity = (EntityItem)event.entity;
            ItemStack stack = entity.getEntityItem();
            if (stack != null
               && stack.isItemEqual(this.material)
               && ItemStack.areItemStackTagsEqual(stack, this.material)
               && !(Math.abs(entity.posX - this.part.xCoord - 0.5) > 0.01)
               && !(Math.abs(entity.posY - this.part.yCoord - 0.5) > 0.01)
               && !(Math.abs(entity.posZ - this.part.zCoord - 0.5) > 0.01)) {
               this.calls++;
               this.reentryAccepted = this.reentryAccepted
                  | this.machine.removedByPlayer(this.world, null, this.part.xCoord, this.part.yCoord, this.part.zCoord, false);
               if (this.fail) {
                  throw new IllegalStateException("intentional structural publication uncertainty");
               } else {
                  event.setCanceled(true);
               }
            }
         }
      }
   }
}
