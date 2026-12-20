package flaxbeard.immersivepetroleum.common.items;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.api.crafting.LubricantHandler;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.lubrication.LubricationCycle;
import flaxbeard.immersivepetroleum.common.lubrication.LubricationMachines;
import flaxbeard.immersivepetroleum.common.lubrication.LubricationWorldData;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidHandler;
import net.minecraftforge.fluids.ItemFluidContainer;

public final class ItemOilCan extends ItemFluidContainer {
   public static final int CAPACITY = 8000;
   private static final Set<ItemStack> BUSY = Collections.newSetFromMap(new IdentityHashMap<>());

   public ItemOilCan() {
      super(0, 8000);
      this.setMaxStackSize(1);
      this.setUnlocalizedName("immersivepetroleum.oilCan");
      this.setTextureName("immersivepetroleum:oil_can");
      this.setCreativeTab(ImmersiveEngineering.creativeTab);
   }

   private boolean valid(ItemStack stack) {
      return stack != null && stack.getItem() == this && stack.stackSize == 1;
   }

   private boolean blocked(ItemStack stack) {
      return !this.valid(stack)
         || BUSY.contains(stack)
         || stack.hasTagCompound() && stack.getTagCompound().hasKey("Fluid") && this.rawFluid(stack) == null
         || stack.hasTagCompound() && (stack.getTagCompound().hasKey("oilCanQuarantine") || stack.getTagCompound().hasKey("oilCanPending"));
   }

   private FluidStack rawFluid(ItemStack stack) {
      if (!this.valid(stack) || !stack.hasTagCompound() || !stack.getTagCompound().hasKey("Fluid")) {
         return null;
      } else if (!stack.getTagCompound().hasKey("Fluid", 10)) {
         return null;
      } else {
         NBTTagCompound tag = stack.getTagCompound().getCompoundTag("Fluid");
         if (tag.hasKey("Amount", 3) && tag.hasKey("FluidName", 8) && (!tag.hasKey("Tag") || tag.hasKey("Tag", 10))) {
            FluidStack fluid = FluidStack.loadFluidStackFromNBT(tag);
            return fluid != null && fluid.amount > 0 && fluid.amount <= 8000 && FluidRegistry.getFluid(fluid.getFluid().getName()) == fluid.getFluid()
               ? fluid
               : null;
         } else {
            return null;
         }
      }
   }

   public FluidStack getFluid(ItemStack stack) {
      return this.blocked(stack) ? null : this.rawFluid(stack);
   }

   public int fill(ItemStack stack, FluidStack fluid, boolean commit) {
      return PetroleumConfig.enableOilCan
            && !this.blocked(stack)
            && fluid != null
            && fluid.amount > 0
            && fluid.getFluid() != null
            && FluidRegistry.getFluid(fluid.getFluid().getName()) == fluid.getFluid()
            && (!stack.hasTagCompound() || !stack.getTagCompound().hasKey("Fluid") || this.rawFluid(stack) != null)
         ? this.fillInternal(stack, fluid.copy(), commit)
         : 0;
   }

   public FluidStack drain(ItemStack stack, int amount, boolean commit) {
      return PetroleumConfig.enableOilCan && !this.blocked(stack) && this.rawFluid(stack) != null && amount > 0
         ? this.drainInternal(stack, amount, commit)
         : null;
   }

   private int fillInternal(ItemStack stack, FluidStack fluid, boolean commit) {
      FluidStack stored = this.rawFluid(stack);
      if (fluid != null && fluid.amount > 0 && (stored == null || stored.isFluidEqual(fluid))) {
         int amount = Math.min(fluid.amount, 8000 - (stored == null ? 0 : stored.amount));
         if (amount > 0 && commit) {
            FluidStack result = fluid.copy();
            result.amount = amount + (stored == null ? 0 : stored.amount);
            tag(stack).setTag("Fluid", result.writeToNBT(new NBTTagCompound()));
         }

         return amount;
      } else {
         return 0;
      }
   }

   private FluidStack drainInternal(ItemStack stack, int amount, boolean commit) {
      FluidStack stored = this.rawFluid(stack);
      if (stored != null && amount > 0) {
         FluidStack result = stored.copy();
         result.amount = Math.min(amount, stored.amount);
         if (commit) {
            stored.amount = stored.amount - result.amount;
            if (stored.amount == 0) {
               tag(stack).removeTag("Fluid");
            } else {
               tag(stack).setTag("Fluid", stored.writeToNBT(new NBTTagCompound()));
            }
         }

         return result;
      } else {
         return null;
      }
   }

   private static NBTTagCompound tag(ItemStack stack) {
      if (!stack.hasTagCompound()) {
         stack.setTagCompound(new NBTTagCompound());
      }

      return stack.getTagCompound();
   }

   private static void quarantine(ItemStack stack, String reason) {
      tag(stack).setString("oilCanQuarantine", reason);
   }

   private static boolean held(EntityPlayer player, ItemStack stack, ItemStack before) {
      return player.getCurrentEquippedItem() == stack && ItemStack.areItemStacksEqual(stack, before);
   }

   public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hx, float hy, float hz) {
      if (!PetroleumConfig.enableOilCan
         || this.blocked(stack)
         || player == null
         || player.getCurrentEquippedItem() != stack
         || player.getDistanceSq(x + 0.5, y + 0.5, z + 0.5) > 64.0
         || !player.canPlayerEdit(x, y, z, side, stack)) {
         return false;
      } else if (world.isRemote) {
         return true;
      } else if (!BUSY.add(stack)) {
         return false;
      } else {
         boolean fluid;
         try {
            ItemStack before = stack.copy();
            TileEntity raw = LubricationMachines.loadedTile(world, x, y, z);
            if (!(raw instanceof IFluidHandler) || !this.transfer(stack, before, player, (IFluidHandler)raw, ForgeDirection.getOrientation(side))) {
               if (held(player, stack, before) && !tag(stack).hasKey("oilCanQuarantine")) {
                  FluidStack fluidx = this.rawFluid(stack);
                  int cost = fluidx == null ? 0 : LubricantHandler.getLubeAmount(fluidx.getFluid());
                  if (cost > 0 && fluidx.amount >= LubricationCycle.manualCost(cost)) {
                     LubricationMachines.Target target = LubricationMachines.resolve(world, x, y, z);
                     if (target != null && LubricationWorldData.get(world).apply(target, fluidx.getFluid().getName(), 600)) {
                        if (!player.capabilities.isCreativeMode) {
                           this.drainInternal(stack, LubricationCycle.manualCost(cost), true);
                        }

                        player.inventory.markDirty();
                        world.playSoundEffect(x + 0.5, y + 0.5, z + 0.5, "liquid.swim", 0.5F, 1.25F);
                        flaxbeard.immersivepetroleum.common.achievements.PetroleumAchievements.grant(player, "oil_can");
                        return true;
                     }

                     return false;
                  }

                  return false;
               }

               return false;
            }

            player.inventory.markDirty();
            fluid = true;
         } catch (RuntimeException var20) {
            quarantine(stack, "interaction exception: " + var20.getClass().getSimpleName());
            player.inventory.markDirty();
            return false;
         } finally {
            BUSY.remove(stack);
         }

         return fluid;
      }
   }

   private boolean transfer(ItemStack stack, ItemStack before, EntityPlayer player, IFluidHandler handler, ForgeDirection side) {
      FluidStack existing = this.rawFluid(stack);
      int room = 8000 - (existing == null ? 0 : existing.amount);
      if (room > 0) {
         FluidStack offered = handler.drain(side, room, false);
         if (!held(player, stack, before)) {
            return false;
         }

         if (offered != null
            && offered.amount > 0
            && offered.amount <= room
            && FluidRegistry.getFluid(offered.getFluid().getName()) == offered.getFluid()
            && (existing == null || existing.isFluidEqual(offered))) {
            tag(stack).setTag("oilCanPending", offered.writeToNBT(new NBTTagCompound()));
            tag(stack).getCompoundTag("oilCanPending").setString("direction", "pull");
            FluidStack received = handler.drain(side, offered.copy(), true);
            if (received == null) {
               tag(stack).removeTag("oilCanPending");
               return false;
            } else if (received.amount > 0 && received.amount <= offered.amount && received.isFluidEqual(offered)) {
               int accepted = this.fillInternal(stack, received.copy(), true);
               if (accepted != received.amount) {
                  quarantine(stack, "reserved can capacity changed");
                  return true;
               } else {
                  tag(stack).removeTag("oilCanPending");
                  return true;
               }
            } else {
               tag(stack).setTag("oilCanUnexpected", received.writeToNBT(new NBTTagCompound()));
               quarantine(stack, "invalid external drain acknowledgement");
               return true;
            }
         }
      }

      if (existing != null && held(player, stack, before)) {
         int offeredx = handler.fill(side, existing.copy(), false);
         if (!held(player, stack, before)) {
            return false;
         } else if (offeredx < 0 || offeredx > existing.amount) {
            quarantine(stack, "invalid external fill simulation");
            return false;
         } else if (offeredx == 0) {
            return false;
         } else {
            FluidStack reserved = this.drainInternal(stack, offeredx, true);
            tag(stack).setTag("oilCanPending", reserved.writeToNBT(new NBTTagCompound()));
            tag(stack).getCompoundTag("oilCanPending").setString("direction", "push");
            int accepted = handler.fill(side, reserved.copy(), true);
            if (accepted >= 0 && accepted <= offeredx) {
               if (accepted < offeredx) {
                  FluidStack rejected = reserved.copy();
                  rejected.amount = offeredx - accepted;
                  if (this.fillInternal(stack, rejected, true) != rejected.amount) {
                     quarantine(stack, "reserved can remainder changed");
                     return true;
                  }
               }

               tag(stack).removeTag("oilCanPending");
               return accepted > 0;
            } else {
               quarantine(stack, "invalid external fill acknowledgement");
               return true;
            }
         }
      } else {
         return false;
      }
   }

   public boolean lubricateGolem(ItemStack stack, EntityPlayer player, EntityLivingBase target) {
      if (PetroleumConfig.enableOilCan && target instanceof EntityIronGolem && !this.blocked(stack)) {
         FluidStack fluid = this.rawFluid(stack);
         int cost = fluid == null ? 0 : LubricantHandler.getLubeAmount(fluid.getFluid());
         if (cost <= 0 || fluid.amount < LubricationCycle.manualCost(cost)) {
            return false;
         } else if (target.worldObj.isRemote) {
            return true;
         } else if (!BUSY.add(stack)) {
            return false;
         } else {
            boolean var7;
            try {
               if (player == null || !player.capabilities.isCreativeMode) {
                  this.drainInternal(stack, LubricationCycle.manualCost(cost), true);
               }

               target.heal(2.0F);
               target.addPotionEffect(new PotionEffect(Potion.moveSpeed.id, 1200, 1));
               target.addPotionEffect(new PotionEffect(Potion.damageBoost.id, 1200, 1));
               target.worldObj.playSoundEffect(target.posX, target.posY, target.posZ, "liquid.swim", 0.5F, 1.25F);
               if (player != null) {
                  player.inventory.markDirty();
               }

               return true;
            } catch (RuntimeException var11) {
               quarantine(stack, "golem callback exception");
               var7 = false;
            } finally {
               BUSY.remove(stack);
            }

            return var7;
         }
      } else {
         return false;
      }
   }

   public boolean itemInteractionForEntity(ItemStack stack, EntityPlayer player, EntityLivingBase target) {
      return this.lubricateGolem(stack, player, target);
   }

   public boolean hitEntity(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker) {
      return this.lubricateGolem(stack, attacker instanceof EntityPlayer ? (EntityPlayer)attacker : null, target);
   }

   @SideOnly(Side.CLIENT)
   public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
      FluidStack fluid = this.rawFluid(stack);
      lines.add((fluid == null ? 0 : fluid.amount) + " / " + 8000 + " mB");
      if (fluid != null) {
         lines.add(fluid.getLocalizedName());
      }

      lines.add(StatCollector.translateToLocal("item.immersivepetroleum.oilCan.desc"));
      if (stack.hasTagCompound() && (stack.getTagCompound().hasKey("oilCanQuarantine") || stack.getTagCompound().hasKey("oilCanPending"))) {
         lines.add(StatCollector.translateToLocal("immersivepetroleum.lubrication.quarantined"));
      }
   }
}
