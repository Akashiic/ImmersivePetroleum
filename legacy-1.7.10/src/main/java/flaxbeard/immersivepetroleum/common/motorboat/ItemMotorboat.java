package flaxbeard.immersivepetroleum.common.motorboat;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import blusunrize.immersiveengineering.api.tool.IUpgradeableTool;
import blusunrize.immersiveengineering.common.gui.IESlot.Upgrades;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import java.util.Iterator;
import java.util.List;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class ItemMotorboat extends Item implements IUpgradeableTool {
   public static final String UPGRADE_TYPE = "MOTORBOAT";
   public static final String STATE_TAG = "motorboat";

   public ItemMotorboat() {
      this.setMaxStackSize(1);
      this.setUnlocalizedName("immersivepetroleum.motorboat");
      this.setTextureName("immersivepetroleum:speedboat");
      this.setCreativeTab(ImmersiveEngineering.creativeTab);
   }

   public static MotorboatState readState(ItemStack stack) {
      if (stack == null || !stack.hasTagCompound() || !stack.getTagCompound().hasKey("motorboat")) {
         return new MotorboatState();
      } else if (stack.getTagCompound().hasKey("motorboat", 10)) {
         return MotorboatState.read(stack.getTagCompound().getCompoundTag("motorboat"));
      } else {
         NBTTagCompound invalid = new NBTTagCompound();
         invalid.setTag("invalidMotorboat", stack.getTagCompound().getTag("motorboat").copy());
         return MotorboatState.read(invalid);
      }
   }

   public static void writeState(ItemStack stack, MotorboatState state) {
      if (!stack.hasTagCompound()) {
         stack.setTagCompound(new NBTTagCompound());
      }

      stack.getTagCompound().setTag("motorboat", state.write());
   }

   public static ItemStack fromState(MotorboatState state) {
      ItemStack stack = new ItemStack(MotorboatContent.BOAT);
      writeState(stack, state);
      return stack;
   }

   public int getInternalSlots(ItemStack stack) {
      return 3;
   }

   public ItemStack[] getContainedItems(ItemStack stack) {
      MotorboatState state = readState(stack);
      ItemStack[] out = new ItemStack[3];
      if (state.isQuarantined()) {
         return out;
      } else {
         for (int i = 0; i < out.length; i++) {
            if (state.upgrade(i) != null) {
               out[i] = new ItemStack(MotorboatContent.upgrade(state.upgrade(i)));
               NBTTagCompound tag = state.upgradeTag(i);
               if (tag != null) {
                  out[i].setTagCompound(tag);
               }
            }
         }

         return out;
      }
   }

   public void setContainedItems(ItemStack stack, ItemStack[] items) {
      MotorboatState state = readState(stack);
      if (!state.isQuarantined() && items != null && items.length == 3) {
         MotorboatUpgrade[] upgrades = new MotorboatUpgrade[3];
         NBTTagCompound[] tags = new NBTTagCompound[3];

         for (int i = 0; i < items.length; i++) {
            if (items[i] != null) {
               if (!(items[i].getItem() instanceof ItemMotorboatUpgrade) || items[i].stackSize != 1 || items[i].getItemDamage() != 0) {
                  return;
               }

               upgrades[i] = ((ItemMotorboatUpgrade)items[i].getItem()).upgrade;
               tags[i] = items[i].hasTagCompound() ? (NBTTagCompound)items[i].getTagCompound().copy() : null;
            }
         }

         if (state.configure(upgrades, tags)) {
            writeState(stack, state);
         }
      }
   }

   public NBTTagCompound getUpgrades(ItemStack stack) {
      MotorboatState state = readState(stack);
      NBTTagCompound out = new NBTTagCompound();

      for (MotorboatUpgrade upgrade : MotorboatUpgrade.values()) {
         if (state.has(upgrade)) {
            out.setBoolean(upgrade.id, true);
         }
      }

      return out;
   }

   public void clearUpgrades(ItemStack stack) {
   }

   public void finishUpgradeRecalculation(ItemStack stack) {
   }

   public void recalculateUpgrades(ItemStack stack) {
   }

   public boolean canTakeFromWorkbench(ItemStack stack) {
      return true;
   }

   public void removeFromWorkbench(EntityPlayer player, ItemStack stack) {
   }

   public boolean canModify(ItemStack stack) {
      return PetroleumConfig.enableMotorboat && !readState(stack).isQuarantined();
   }

   public Slot[] getWorkbenchSlots(Container container, ItemStack stack, IInventory inventory) {
      return !this.canModify(stack)
         ? new Slot[0]
         : new Slot[]{
            new Upgrades(container, inventory, 0, 78, 30, "MOTORBOAT", stack, true),
            new Upgrades(container, inventory, 1, 98, 40, "MOTORBOAT", stack, true),
            new Upgrades(container, inventory, 2, 118, 30, "MOTORBOAT", stack, true)
         };
   }

   public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
      if (!world.isRemote
         && PetroleumConfig.enableMotorboat
         && player != null
         && !player.isDead
         && stack != null
         && stack.stackSize == 1
         && player.getCurrentEquippedItem() == stack
         && MotorboatTransactions.begin(player)) {
         ItemStack accepted;
         try {
            MotorboatState state = readState(stack);
            if (state.isQuarantined()) {
               return stack;
            }

            Vec3 start = Vec3.createVectorHelper(player.posX, player.posY + 1.62 - player.yOffset, player.posZ);
            Vec3 look = player.getLook(1.0F);
            Vec3 end = start.addVector(look.xCoord * 5.0, look.yCoord * 5.0, look.zCoord * 5.0);
            if (!world.checkChunksExist(
               MathHelper.floor_double(Math.min(start.xCoord, end.xCoord)) - 2,
               Math.max(0, MathHelper.floor_double(Math.min(start.yCoord, end.yCoord)) - 2),
               MathHelper.floor_double(Math.min(start.zCoord, end.zCoord)) - 2,
               MathHelper.floor_double(Math.max(start.xCoord, end.xCoord)) + 2,
               Math.min(world.getHeight() - 1, MathHelper.floor_double(Math.max(start.yCoord, end.yCoord)) + 2),
               MathHelper.floor_double(Math.max(start.zCoord, end.zCoord)) + 2
            )) {
               return stack;
            }

            MovingObjectPosition hit = world.rayTraceBlocks(start, end, true);
            if (hit == null
               || hit.typeOfHit != MovingObjectType.BLOCK
               || !player.canPlayerEdit(hit.blockX, hit.blockY, hit.blockZ, hit.sideHit, stack)) {
               return stack;
            }

            Iterator material = world.getEntitiesWithinAABBExcludingEntity(
                  player,
                  player.boundingBox.addCoord(look.xCoord * 5.0, look.yCoord * 5.0, look.zCoord * 5.0).expand(1.0, 1.0, 1.0)
               )
               .iterator();

            Entity other;
            do {
               if (!material.hasNext()) {
                  Material materialx = world.getBlock(hit.blockX, hit.blockY, hit.blockZ).getMaterial();
                  EntityMotorboat boat = new EntityMotorboat(
                     world,
                     hit.hitVec.xCoord,
                     hit.hitVec.yCoord - (materialx == Material.water ? 0.12 : 0.0),
                     hit.hitVec.zCoord,
                     state
                  );
                  boat.rotationYaw = player.rotationYaw;
                  if (!world.getCollidingBoundingBoxes(boat, boat.boundingBox.expand(-0.1, -0.1, -0.1)).isEmpty()) {
                     return stack;
                  }

                  ItemStack original = stack.copy();

                  boolean spawned;
                  try {
                     spawned = world.spawnEntityInWorld(boat);
                  } catch (RuntimeException var18) {
                     state.uncertainPublication("boat deployment publication uncertain");
                     writeState(stack, state);
                     boat.freezeForRecovery("deployment callback threw");
                     return player.getCurrentEquippedItem();
                  }

                  if (!spawned) {
                     return player.getCurrentEquippedItem();
                  }

                  if (boat.isDead
                     || !boat.bound()
                     || !boat.stateCopy().write().equals(state.write())
                     || player.getCurrentEquippedItem() != stack
                     || !ItemStack.areItemStacksEqual(stack, original)) {
                     state.uncertainPublication("boat deployment source changed during callback");
                     writeState(stack, state);
                     boat.freezeForRecovery("deployment source changed");
                     return player.getCurrentEquippedItem();
                  }

                  if (player.capabilities.isCreativeMode) {
                     return stack;
                  }

                  stack.stackSize = 0;
                  return null;
               }

               Object raw = material.next();
               other = (Entity)raw;
            } while (
               !other.canBeCollidedWith() || !other.boundingBox.expand(other.getCollisionBorderSize(), other.getCollisionBorderSize(), other.getCollisionBorderSize()).isVecInside(start)
            );

            accepted = stack;
         } finally {
            MotorboatTransactions.end(player);
         }

         return accepted;
      } else {
         return stack;
      }
   }

   @SideOnly(Side.CLIENT)
   public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
      MotorboatState state = readState(stack);
      if (state.isQuarantined()) {
         lines.add(StatCollector.translateToLocal("desc.immersivepetroleum.motorboat.quarantined"));
      } else {
         Fluid fluid = FluidRegistry.getFluid(state.fuel());
         String label = fluid == null
            ? StatCollector.translateToLocal("desc.immersivepetroleum.motorboat.empty")
            : new FluidStack(fluid, state.amount()).getLocalizedName();
         lines.add(label + ": " + state.amount() + " / " + state.capacity() + " mB");
         if (state.excess() > 0) {
            lines.add(StatCollector.translateToLocal("desc.immersivepetroleum.motorboat.retainedFuel"));
         }

         for (int i = 0; i < 3; i++) {
            if (state.upgrade(i) != null) {
               lines.add(i + 1 + ": " + new ItemStack(MotorboatContent.upgrade(state.upgrade(i))).getDisplayName());
            }
         }
      }
   }
}
