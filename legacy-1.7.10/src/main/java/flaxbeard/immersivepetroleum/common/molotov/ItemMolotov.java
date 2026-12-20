package flaxbeard.immersivepetroleum.common.molotov;

import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.stats.StatList;
import net.minecraft.world.World;

public final class ItemMolotov extends Item {
   public static final String STATE = "molotovState";
   private static final Map<EntityPlayer, ItemMolotov.Ignition> IGNITIONS = new WeakHashMap<>();
   private final boolean lit;

   public ItemMolotov(boolean lit) {
      this.lit = lit;
      this.setMaxStackSize(lit ? 1 : 64);
      this.setUnlocalizedName("immersivepetroleum." + (lit ? "molotov_lit" : "molotov"));
      this.setTextureName("immersivepetroleum:" + (lit ? "molotov_lit" : "molotov"));
      this.setCreativeTab(CreativeTabs.tabCombat);
   }

   public boolean isLit() {
      return this.lit;
   }

   public EnumAction getItemUseAction(ItemStack s) {
      return EnumAction.bow;
   }

   public int getMaxItemUseDuration(ItemStack s) {
      return 20;
   }

   public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
      if (!PetroleumConfig.enableMolotov || MolotovTransactions.busy(player)) {
         return stack;
      } else if (this.lit) {
         if (!world.isRemote) {
            this.launch(player, stack);
         }

         return player.inventory.getCurrentItem();
      } else {
         int lighter = findLighter(player);
         if (lighter < 0) {
            return stack;
         } else {
            if (!world.isRemote) {
               IGNITIONS.put(player, new ItemMolotov.Ignition(player, stack, lighter));
            }

            player.setItemInUse(stack, 20);
            return stack;
         }
      }
   }

   public void onUsingTick(ItemStack stack, EntityPlayer player, int count) {
      if (!player.worldObj.isRemote) {
         ItemMolotov.Ignition ignition = IGNITIONS.get(player);
         if (ignition != null && ignition.valid(player, stack) && ignition.lastTick != player.ticksExisted) {
            ignition.lastTick = player.ticksExisted;
            ignition.ticks++;
         }
      }
   }

   public void onPlayerStoppedUsing(ItemStack stack, World world, EntityPlayer player, int remaining) {
      IGNITIONS.remove(player);
   }

   public ItemStack onEaten(ItemStack stack, World world, EntityPlayer player) {
      if (world.isRemote) {
         return stack;
      } else {
         ItemMolotov.Ignition ignition = IGNITIONS.remove(player);
         if (!this.lit
            && PetroleumConfig.enableMolotov
            && ignition != null
            && ignition.ticks >= 20
            && ignition.valid(player, stack)
            && MolotovTransactions.enter(player)) {
            try {
               ItemStack lighter = ignition.flint.copy();
               boolean broken = !player.capabilities.isCreativeMode && lighter.attemptDamageItem(1, player.getRNG());
               if (broken) {
                  lighter = null;
               }

               int destination = -1;
               if (stack.stackSize > 1) {
                  for (int slot = 0; slot < player.inventory.mainInventory.length; slot++) {
                     if (slot != ignition.slot) {
                        ItemStack existing = slot == ignition.lighter ? lighter : player.inventory.mainInventory[slot];
                        if (existing == null
                           || existing.getItem() == this
                              && ItemStack.areItemStackTagsEqual(existing, stack)
                              && existing.getItemDamage() == stack.getItemDamage()
                              && existing.stackSize + stack.stackSize - 1 <= existing.getMaxStackSize()) {
                           destination = slot;
                           break;
                        }
                     }
                  }

                  if (destination < 0) {
                     return stack;
                  }
               }

               if (ignition.valid(player, stack)) {
                  player.inventory.mainInventory[ignition.lighter] = lighter;
                  if (destination >= 0) {
                     ItemStack old = player.inventory.mainInventory[destination];
                     if (old == null) {
                        old = stack.copy();
                        old.stackSize--;
                        player.inventory.mainInventory[destination] = old;
                     } else {
                        old.stackSize = old.stackSize + (stack.stackSize - 1);
                     }
                  }

                  ItemStack result = freshLit();
                  player.inventory.mainInventory[ignition.slot] = result;
                  player.inventory.markDirty();
                  if (broken) {
                     player.renderBrokenItemStack(ignition.flintOriginal);
                     player.addStat(StatList.objectBreakStats[Item.getIdFromItem(Items.flint_and_steel)], 1);
                  }

                  world.playSoundAtEntity(player, "fire.ignite", 1.0F, 1.0F);
                  return result;
               } else {
                  return stack;
               }
            } finally {
               MolotovTransactions.leave(player);
            }
         } else {
            return stack;
         }
      }
   }

   public static int findLighter(EntityPlayer player) {
      for (int slot = 0; slot < 9; slot++) {
         ItemStack s = player.inventory.mainInventory[slot];
         if (s != null && s.getItem() == Items.flint_and_steel && s.stackSize == 1) {
            return slot;
         }
      }

      return -1;
   }

   public static ItemStack freshLit() {
      ItemStack result = new ItemStack(PetroleumMolotovContent.MOLOTOV_LIT);
      NBTTagCompound n = new NBTTagCompound();
      n.setTag("molotovState", new MolotovState().write());
      result.setTagCompound(n);
      return result;
   }

   public static MolotovState state(ItemStack stack) {
      return stack.hasTagCompound() && stack.getTagCompound().hasKey("molotovState")
         ? MolotovState.read(stack.getTagCompound().hasKey("molotovState", 10) ? stack.getTagCompound().getCompoundTag("molotovState") : null)
         : new MolotovState();
   }

   public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
      if (this.lit && !world.isRemote && PetroleumConfig.enableMolotov && entity instanceof EntityPlayer) {
         EntityPlayer player = (EntityPlayer)entity;
         if (!MolotovTransactions.busy(player)
            && slot >= 0
            && slot < player.inventory.mainInventory.length
            && player.inventory.mainInventory[slot] == stack
            && stack.stackSize == 1) {
            MolotovState state = state(stack);
            if (!state.isQuarantined()) {
               if (state.tick(player.capabilities.isCreativeMode)) {
                  player.inventory.mainInventory[slot] = new ItemStack(Items.glass_bottle);
                  player.inventory.markDirty();
               } else {
                  if (!stack.hasTagCompound()) {
                     stack.setTagCompound(new NBTTagCompound());
                  }

                  stack.getTagCompound().setTag("molotovState", state.write());
                  player.inventory.markDirty();
               }
            }
         }
      }
   }

   public boolean launch(EntityPlayer player, ItemStack held) {
      if (this.lit
         && PetroleumConfig.enableMolotov
         && !player.worldObj.isRemote
         && held != null
         && held.getItem() == this
         && held.stackSize == 1
         && !state(held).isQuarantined()
         && state(held).remaining() != 0
         && MolotovTransactions.enter(player)) {
         World world = player.worldObj;
         MolotovWorldData journal = MolotovWorldData.get(world);
         int slot = player.inventory.currentItem;
         ItemStack before = held.copy();
         String token = null;
         boolean success = false;

         boolean var10;
         try {
            if (journal.isQuarantined() || !MolotovTransactions.sameHeld(player, slot, held, before)) {
               return false;
            }

            EntityMolotov projectile = new EntityMolotov(world, player);
            if (!projectile.pathLoaded()) {
               return false;
            }

            token = journal.begin(player, before, "molotov_launch");
            if (token != null) {
               projectile.setTransactionToken(token);
               if (!player.capabilities.isCreativeMode) {
                  MolotovTransactions.reserveOne(player, slot);
               }

               if (world.spawnEntityInWorld(projectile)) {
                  journal.complete(token, null);
                  success = true;
               } else if (projectile.addedToChunk || projectile.isDead) {
                  journal.uncertain(token, "rejected_but_changed", 0);
               } else if (player.capabilities.isCreativeMode) {
                  journal.complete(token, null);
               } else {
                  journal.rejected(token);
               }

               if (success) {
                  world.playSoundAtEntity(player, "random.bow", 0.5F, 0.4F / (world.rand.nextFloat() * 0.4F + 0.8F));
               }

               return success;
            }

            var10 = false;
         } catch (RuntimeException var14) {
            if (token != null) {
               journal.uncertain(token, "launch_callback: " + var14.getClass().getName(), -1);
            }

            return success;
         } finally {
            MolotovTransactions.leave(player);
            if (token != null) {
               journal.deliver(world, token);
            }
         }

         return var10;
      } else {
         return false;
      }
   }

   public boolean showDurabilityBar(ItemStack stack) {
      return this.lit;
   }

   public double getDurabilityForDisplay(ItemStack stack) {
      return 1.0 - state(stack).remaining() / 300.0;
   }

   private static final class Ignition {
      final World world;
      final int slot;
      final int lighter;
      final ItemStack held;
      final ItemStack original;
      final ItemStack flint;
      final ItemStack flintOriginal;
      int ticks;
      int lastTick = Integer.MIN_VALUE;

      Ignition(EntityPlayer p, ItemStack stack, int lighter) {
         this.world = p.worldObj;
         this.slot = p.inventory.currentItem;
         this.lighter = lighter;
         this.held = stack;
         this.original = stack.copy();
         this.flint = p.inventory.mainInventory[lighter];
         this.flintOriginal = this.flint.copy();
      }

      boolean valid(EntityPlayer p, ItemStack s) {
         return this.world == p.worldObj
            && s == this.held
            && MolotovTransactions.sameHeld(p, this.slot, this.held, this.original)
            && p.inventory.mainInventory[this.lighter] == this.flint
            && ItemStack.areItemStacksEqual(this.flint, this.flintOriginal);
      }
   }
}
