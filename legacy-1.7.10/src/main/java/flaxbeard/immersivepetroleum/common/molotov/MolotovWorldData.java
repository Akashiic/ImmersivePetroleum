package flaxbeard.immersivepetroleum.common.molotov;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.common.gameevent.TickEvent.WorldTickEvent;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraftforge.common.DimensionManager;

public final class MolotovWorldData extends WorldSavedData {
   public static final String NAME = "immersivepetroleum_molotov_v1";
   private NBTTagCompound records = new NBTTagCompound();
   private NBTTagCompound invalid;
   private boolean ticking;

   public MolotovWorldData() {
      super("immersivepetroleum_molotov_v1");
   }

   public MolotovWorldData(String name) {
      super(name);
   }

   public static MolotovWorldData get(World world) {
      MolotovWorldData data = (MolotovWorldData)world.perWorldStorage.loadData(MolotovWorldData.class, "immersivepetroleum_molotov_v1");
      if (data == null) {
         data = new MolotovWorldData();
         world.perWorldStorage.setData("immersivepetroleum_molotov_v1", data);
         data.markDirty();
      }

      return data;
   }

   public boolean isQuarantined() {
      return this.invalid != null;
   }

   public int pendingCount() {
      return this.records.func_150296_c().size();
   }

   public String begin(EntityPlayer player, ItemStack original, String operation) {
      if (this.invalid == null && original != null && original.stackSize == 1) {
         String token = UUID.randomUUID().toString();
         NBTTagCompound n = new NBTTagCompound();
         n.setInteger("schema", 1);
         n.setString("owner", player.getUniqueID().toString());
         n.setString("operation", operation);
         n.setString("state", "uncertain");
         n.setTag("item", original.writeToNBT(new NBTTagCompound()));
         n.setInteger("originSlot", player.inventory.currentItem);
         this.records.setTag(token, n);
         this.markDirty();
         return token;
      } else {
         return null;
      }
   }

   public void complete(String token, ItemStack result) {
      if (result == null) {
         this.records.removeTag(token);
         this.markDirty();
      } else {
         NBTTagCompound n = this.record(token);
         if (n != null) {
            n.setTag("item", result.writeToNBT(new NBTTagCompound()));
            n.setString("state", "deliver");
            this.markDirty();
         }
      }
   }

   public void rejected(String token) {
      NBTTagCompound n = this.record(token);
      if (n != null) {
         n.setString("state", "deliver");
         this.markDirty();
      }
   }

   public void uncertain(String token, String reason, int acknowledged) {
      NBTTagCompound n = this.record(token);
      if (n != null) {
         n.setString("state", "uncertain");
         n.setString("reason", reason);
         n.setInteger("acknowledged", acknowledged);
         this.markDirty();
      }
   }

   private NBTTagCompound record(String token) {
      if (token != null && this.records.hasKey(token, 10)) {
         NBTTagCompound n = this.records.getCompoundTag(token);
         return n.hasKey("schema", 3)
               && n.getInteger("schema") == 1
               && n.hasKey("owner", 8)
               && n.hasKey("state", 8)
               && n.hasKey("item", 10)
               && n.hasKey("originSlot", 3)
            ? n
            : null;
      } else {
         return null;
      }
   }

   public void deliver(World world, String token) {
      NBTTagCompound n = this.record(token);
      if (n != null && "deliver".equals(n.getString("state"))) {
         EntityPlayer player = owner(world, n.getString("owner"));
         if (player == null) {
            for (World loadedWorld : DimensionManager.getWorlds()) {
               player = owner(loadedWorld, n.getString("owner"));
               if (player != null) {
                  break;
               }
            }
         }

         if (player != null && !player.isDead && !MolotovTransactions.busy(player)) {
            NBTTagCompound raw = n.getCompoundTag("item");
            if (raw.hasKey("id", 2)
               && raw.hasKey("Count", 1)
               && raw.hasKey("Damage", 2)
               && raw.getShort("Damage") >= 0
               && (!raw.hasKey("tag") || raw.hasKey("tag", 10))) {
               ItemStack item = ItemStack.loadItemStackFromNBT(raw);
               if (item == null || item.stackSize != 1) {
                  this.uncertain(token, "invalid_delivery", 0);
               } else if (MolotovTransactions.enter(player)) {
                  try {
                     int preferred = n.getInteger("originSlot");
                     if (preferred >= 0 && preferred < player.inventory.mainInventory.length && insert(player, preferred, item)) {
                        this.complete(token, null);
                        return;
                     }

                     for (int slot = 0; slot < player.inventory.mainInventory.length; slot++) {
                        if (insert(player, slot, item)) {
                           this.complete(token, null);
                           return;
                        }
                     }

                     int x = (int)Math.floor(player.posX);
                     int y = (int)Math.floor(player.posY);
                     int z = (int)Math.floor(player.posZ);
                     World destination = player.worldObj;
                     if (destination.isRemote || !destination.blockExists(x, y, z)) {
                        return;
                     }

                     n.setString("state", "uncertain");
                     this.markDirty();
                     EntityItem drop = new EntityItem(destination, player.posX, player.posY + 0.5, player.posZ, item.copy());
                     drop.delayBeforeCanPickup = 10;

                     try {
                        if (destination.spawnEntityInWorld(drop)) {
                           this.complete(token, null);
                        } else if (!drop.addedToChunk && !drop.isDead) {
                           this.rejected(token);
                        } else {
                           this.uncertain(token, "rejected_but_changed", 0);
                        }
                     } catch (RuntimeException var17) {
                        this.uncertain(token, "delivery_callback: " + var17.getClass().getName(), 0);
                        return;
                     }
                  } finally {
                     MolotovTransactions.leave(player);
                  }
               }
            } else {
               this.uncertain(token, "invalid_item_nbt", 0);
            }
         }
      }
   }

   private static boolean insert(EntityPlayer p, int slot, ItemStack item) {
      ItemStack current = p.inventory.mainInventory[slot];
      if (current == null) {
         p.inventory.mainInventory[slot] = item.copy();
         p.inventory.markDirty();
         return true;
      } else if (current.getItem() == item.getItem()
         && current.getItemDamage() == item.getItemDamage()
         && ItemStack.areItemStackTagsEqual(current, item)
         && current.stackSize < Math.min(current.getMaxStackSize(), p.inventory.getInventoryStackLimit())) {
         current.stackSize++;
         p.inventory.markDirty();
         return true;
      } else {
         return false;
      }
   }

   public static EntityPlayer owner(World world, String id) {
      for (Object object : world.playerEntities) {
         if (object instanceof EntityPlayer) {
            EntityPlayer p = (EntityPlayer)object;
            if (p.getUniqueID().toString().equals(id)) {
               return p;
            }
         }
      }

      return null;
   }

   public void tick(World world) {
      if (!world.isRemote && this.invalid == null && !this.ticking) {
         this.ticking = true;

         try {
            for (Object key : new ArrayList(this.records.func_150296_c())) {
               this.deliver(world, String.valueOf(key));
            }
         } finally {
            this.ticking = false;
         }
      }
   }

   public void readFromNBT(NBTTagCompound n) {
      this.records = new NBTTagCompound();
      this.invalid = null;
      if (only(n, "schema", "records") && n.hasKey("schema", 3) && n.getInteger("schema") == 1 && n.hasKey("records", 10)) {
         this.records = (NBTTagCompound)n.getCompoundTag("records").copy();
      } else {
         this.invalid = (NBTTagCompound)n.copy();
      }
   }

   private static boolean only(NBTTagCompound n, String... allowed) {
      for (Object raw : n.func_150296_c()) {
         boolean known = false;
         String key = String.valueOf(raw);

         for (String expected : allowed) {
            if (expected.equals(key)) {
               known = true;
               break;
            }
         }

         if (!known) {
            return false;
         }
      }

      return true;
   }

   public void writeToNBT(NBTTagCompound n) {
      if (this.invalid == null) {
         n.setInteger("schema", 1);
         n.setTag("records", this.records.copy());
      } else {
         for (Object key : this.invalid.func_150296_c()) {
            String k = String.valueOf(key);
            NBTBase b = this.invalid.getTag(k);
            n.setTag(k, b.copy());
         }
      }
   }

   public static final class Events {
      @SubscribeEvent
      public void tick(WorldTickEvent e) {
         if (e.phase == Phase.END && !e.world.isRemote && e.world.getTotalWorldTime() % 20L == 0L) {
            MolotovWorldData.get(e.world).tick(e.world);
         }
      }
   }
}
