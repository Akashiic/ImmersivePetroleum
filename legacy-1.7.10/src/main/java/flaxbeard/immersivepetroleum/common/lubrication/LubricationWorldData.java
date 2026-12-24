package flaxbeard.immersivepetroleum.common.lubrication;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent.Phase;
import cpw.mods.fml.common.gameevent.TickEvent.WorldTickEvent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.api.crafting.LubricantHandler;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkDataEvent.Load;
import net.minecraftforge.event.world.ChunkDataEvent.Save;
import net.minecraftforge.fluids.FluidRegistry;

public final class LubricationWorldData extends WorldSavedData {
   public static final String NAME = "immersivepetroleum_lubrication_v1";
   private static final String BINDING = "immersivepetroleumLubricationIdentity";
   private static final Map<TileEntity, LubricationWorldData.Identity> IDENTITIES = new WeakHashMap<>();
   private final List<LubricationWorldData.Application> applications = new ArrayList<>();
   private final List<LubricationWorldData.PackedDrop> drops = new ArrayList<>();
   private final List<LubricationWorldData.PackedDrop> stagedDrops = new ArrayList<>();
   private NBTTagCompound invalidEnvelope;
   private boolean ticking;

   public LubricationWorldData() {
      super("immersivepetroleum_lubrication_v1");
   }

   public LubricationWorldData(String name) {
      super(name);
   }

   public static LubricationWorldData get(World world) {
      LubricationWorldData data = (LubricationWorldData)world.perWorldStorage.loadData(LubricationWorldData.class, "immersivepetroleum_lubrication_v1");
      if (data == null) {
         data = new LubricationWorldData();
         world.perWorldStorage.setData("immersivepetroleum_lubrication_v1", data);
         data.markDirty();
      }

      return data;
   }

   public boolean apply(LubricationMachines.Target target, String fluid, int ticks) {
      return this.apply(target, fluid, ticks, false, -1);
   }

   public boolean apply(LubricationMachines.Target target, String fluid, int ticks, boolean additive, int cap) {
      if (!this.ticking
         && this.invalidEnvelope == null
         && LubricationMachines.isLive(target)
         && ticks > 0
         && LubricantHandler.isValidLube(FluidRegistry.getFluid(fluid))) {
         String binding = identity(target.master, true);
         if (!binding.isEmpty() && LubricationMachines.isLive(target)) {
            for (LubricationWorldData.Application value : this.applications) {
               if (value.at(target.master) && value.binding.equals(binding)) {
                  if (value.uncertain) {
                     return false;
                  }

                  if (value.remaining >= ticks) {
                     if (!additive) {
                        return false;
                     }

                     long sum = (long)value.remaining + ticks;
                     value.remaining = (int)Math.min(cap < 0 ? 2147483647L : cap, sum);
                  } else {
                     value.remaining = ticks;
                  }

                  this.markDirty();
                  LubricationNetwork.send(target.master, value.remaining);
                  return true;
               }
            }

            this.applications
               .add(
                  new LubricationWorldData.Application(
                     target.master.xCoord, target.master.yCoord, target.master.zCoord, target.kind, binding, fluid, ticks
                  )
               );
            this.markDirty();
            LubricationNetwork.send(target.master, ticks);
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public int remaining(TileEntity master) {
      if (master == null) {
         return -1;
      } else {
         String binding = identity(master, false);

         for (LubricationWorldData.Application value : this.applications) {
            if (value.at(master) && value.binding.equals(binding)) {
               return value.remaining;
            }
         }

         return -1;
      }
   }

   static String identity(TileEntity master, boolean create) {
      if (master == null) {
         return "";
      } else {
         boolean created = false;
         LubricationWorldData.Identity identity;
         synchronized (IDENTITIES) {
            identity = IDENTITIES.get(master);
            if (identity == null && create) {
               identity = new LubricationWorldData.Identity(UUID.randomUUID().toString(), null);
               IDENTITIES.put(master, identity);
               created = true;
            }
         }

         if (created) {
            master.markDirty();
         }

         return identity == null ? "" : identity.value;
      }
   }

   static void restoreIdentity(TileEntity tile, NBTTagCompound serialized) {
      if (serialized.hasKey("immersivepetroleumLubricationIdentity")) {
         NBTBase raw = serialized.getTag("immersivepetroleumLubricationIdentity");
         String value = serialized.hasKey("immersivepetroleumLubricationIdentity", 8)
            ? serialized.getString("immersivepetroleumLubricationIdentity")
            : "";

         try {
            if (!UUID.fromString(value).toString().equals(value)) {
               value = "";
            }
         } catch (IllegalArgumentException var9) {
            value = "";
         }

         synchronized (IDENTITIES) {
            LubricationWorldData.Identity previous = IDENTITIES.get(tile);
            if (previous != null && !previous.value.equals(value)) {
               NBTTagCompound conflict = new NBTTagCompound();
               conflict.setTag("invalidOriginal", raw.copy());
               conflict.setString("previousIdentity", previous.value);
               raw = conflict;
               value = "";
            }

            IDENTITIES.put(tile, new LubricationWorldData.Identity(value, value.isEmpty() ? raw.copy() : null));
         }
      }
   }

   static void writeIdentity(TileEntity tile, NBTTagCompound serialized) {
      synchronized (IDENTITIES) {
         LubricationWorldData.Identity identity = IDENTITIES.get(tile);
         if (identity != null) {
            if (identity.invalid != null) {
               serialized.setTag("immersivepetroleumLubricationIdentity", identity.invalid.copy());
            } else {
               serialized.setString("immersivepetroleumLubricationIdentity", identity.value);
            }
         }
      }
   }

   private static void transferIdentities(Chunk chunk, NBTTagCompound data, boolean loading) {
      if (!chunk.worldObj.isRemote && data.hasKey("Level", 10)) {
         NBTTagCompound level = data.getCompoundTag("Level");
         if (loading) {
            // Below Core keeps the tiles under Y 0 in a list of its own on disk
            transferIdentities(chunk, level.getTagList("AkashicBellowDeepTiles", 10), true);
         }

         transferIdentities(chunk, level.getTagList("TileEntities", 10), loading);
      }
   }

   private static void transferIdentities(Chunk chunk, NBTTagList tiles, boolean loading) {
      for (int i = 0; i < tiles.tagCount(); i++) {
         NBTTagCompound serialized = tiles.getCompoundTagAt(i);
         if (serialized.hasKey("x", 3) && serialized.hasKey("y", 3) && serialized.hasKey("z", 3)) {
            int x = serialized.getInteger("x");
            int y = serialized.getInteger("y");
            int z = serialized.getInteger("z");
            if (x >> 4 == chunk.xPosition && z >> 4 == chunk.zPosition) {
               TileEntity tile = (TileEntity)chunk.chunkTileEntityMap.get(new ChunkPosition(x & 15, y, z & 15));
               if (tile != null && tile.xCoord == x && tile.yCoord == y && tile.zCoord == z) {
                  if (loading) {
                     restoreIdentity(tile, serialized);
                  } else {
                     writeIdentity(tile, serialized);
                  }
               }
            }
         }
      }
   }

   public void escrow(String token, int x, int y, int z, ItemStack stack) {
      for (LubricationWorldData.PackedDrop drop : this.drops) {
         if (drop.token.equals(token)) {
            return;
         }
      }

      for (LubricationWorldData.PackedDrop dropx : this.stagedDrops) {
         if (dropx.token.equals(token)) {
            return;
         }
      }

      (this.ticking ? this.stagedDrops : this.drops).add(new LubricationWorldData.PackedDrop(token, x, y, z, stack.copy()));
      this.markDirty();
   }

   public int pendingDrops() {
      return this.drops.size() + this.stagedDrops.size();
   }

   public boolean isQuarantined() {
      return this.invalidEnvelope != null;
   }

   public void tick(World world) {
      if (!world.isRemote && !this.ticking) {
         this.ticking = true;

         try {
            if (this.invalidEnvelope == null && PetroleumConfig.enableOilCan) {
               Iterator<LubricationWorldData.Application> it = this.applications.iterator();

               while (it.hasNext()) {
                  LubricationWorldData.Application value = it.next();
                  if (!value.uncertain && world.blockExists(value.x, value.y, value.z)) {
                     LubricationMachines.Target target = LubricationMachines.resolve(world, value.x, value.y, value.z);
                     if (target != null && target.kind.equals(value.kind) && value.binding.equals(identity(target.master, false))) {
                        if (world.getTotalWorldTime() % 40L == 0L) {
                           LubricationNetwork.send(target.master, value.remaining);
                        }

                        int phase = value.remaining;
                        boolean finished = value.remaining <= 0;
                        value.remaining = Math.max(0, value.remaining - 1);
                        this.markDirty();
                        if (phase % 4 == 0 && LubricationMachines.isActive(target)) {
                           value.uncertain = true;
                           this.markDirty();

                           try {
                              LubricationMachines.boost(target);
                              value.uncertain = false;
                           } catch (RuntimeException var13) {
                              value.remaining = Math.max(0, value.remaining);
                              LubricationNetwork.send(target.master, -1);
                              ImmersivePetroleum.logger
                                 .error("Oil-can native tick quarantined at {},{},{}: {}", new Object[]{value.x, value.y, value.z, var13.toString()});
                           }

                           this.markDirty();
                        }

                        if (finished && !value.uncertain) {
                           LubricationNetwork.send(target.master, -1);
                           it.remove();
                        }
                     } else {
                        if (target != null) {
                           LubricationNetwork.send(target.master, -1);
                        }

                        it.remove();
                        this.markDirty();
                     }
                  }
               }
            }

            Iterator<LubricationWorldData.PackedDrop> it = this.drops.iterator();

            while (it.hasNext()) {
               LubricationWorldData.PackedDrop value = it.next();
               if (!value.uncertain && world.blockExists(value.x, value.y, value.z)) {
                  value.uncertain = true;
                  this.markDirty();

                  try {
                     EntityItem entity = new EntityItem(world, value.x + 0.5, value.y + 0.5, value.z + 0.5, value.stack.copy());
                     if (world.spawnEntityInWorld(entity)) {
                        it.remove();
                     } else {
                        value.uncertain = false;
                     }
                  } catch (RuntimeException var12) {
                     ImmersivePetroleum.logger.error("Lubricator escrow publication quarantined: {}", new Object[]{var12.toString()});
                  }

                  this.markDirty();
               }
            }
         } finally {
            this.ticking = false;
            if (!this.stagedDrops.isEmpty()) {
               this.drops.addAll(this.stagedDrops);
               this.stagedDrops.clear();
               this.markDirty();
            }
         }
      }
   }

   public void readFromNBT(NBTTagCompound tag) {
      this.applications.clear();
      this.drops.clear();
      this.stagedDrops.clear();
      this.invalidEnvelope = null;

      try {
         if (!tag.hasKey("schema", 3) || tag.getInteger("schema") != 1 || !tag.hasKey("applications", 9) || !tag.hasKey("drops", 9)) {
            throw new IllegalArgumentException("lubrication schema");
         }

         NBTTagList list = tag.getTagList("applications", 10);
         if (list.tagCount() != ((NBTTagList)tag.getTag("applications")).tagCount()) {
            throw new IllegalArgumentException("application list type");
         }

         for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            if (!entry.hasKey("x", 3)
               || !entry.hasKey("y", 3)
               || !entry.hasKey("z", 3)
               || !entry.hasKey("remaining", 3)
               || entry.getInteger("remaining") < 0
               || !entry.hasKey("uncertain", 1)
               || entry.getString("binding").isEmpty()
               || entry.getString("kind").isEmpty()
               || !LubricantHandler.isValidLube(FluidRegistry.getFluid(entry.getString("fluid")))) {
               throw new IllegalArgumentException("application envelope");
            }

            LubricationWorldData.Application value = new LubricationWorldData.Application(
               entry.getInteger("x"),
               entry.getInteger("y"),
               entry.getInteger("z"),
               entry.getString("kind"),
               entry.getString("binding"),
               entry.getString("fluid"),
               entry.getInteger("remaining")
            );
            value.uncertain = entry.getBoolean("uncertain");

            for (LubricationWorldData.Application prior : this.applications) {
               if (prior.x == value.x && prior.y == value.y && prior.z == value.z && prior.binding.equals(value.binding)) {
                  throw new IllegalArgumentException("duplicate application authority");
               }
            }

            this.applications.add(value);
         }

         list = tag.getTagList("drops", 10);
         if (list.tagCount() != ((NBTTagList)tag.getTag("drops")).tagCount()) {
            throw new IllegalArgumentException("drop list type");
         }

         for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            ItemStack stack = ItemStack.loadItemStackFromNBT(entry.getCompoundTag("stack"));
            if (entry.getString("token").isEmpty()
               || stack == null
               || stack.stackSize != 1
               || !entry.hasKey("x", 3)
               || !entry.hasKey("y", 3)
               || !entry.hasKey("z", 3)
               || !entry.hasKey("uncertain", 1)) {
               throw new IllegalArgumentException("drop envelope");
            }

            for (LubricationWorldData.PackedDrop priorx : this.drops) {
               if (priorx.token.equals(entry.getString("token"))) {
                  throw new IllegalArgumentException("duplicate drop authority");
               }
            }

            LubricationWorldData.PackedDrop drop = new LubricationWorldData.PackedDrop(
               entry.getString("token"), entry.getInteger("x"), entry.getInteger("y"), entry.getInteger("z"), stack
            );
            drop.uncertain = entry.getBoolean("uncertain");
            this.drops.add(drop);
         }
      } catch (RuntimeException var10) {
         this.applications.clear();
         this.drops.clear();
         this.invalidEnvelope = (NBTTagCompound)tag.copy();

         for (Object rawKey : tag.func_150296_c()) {
            String key = (String)rawKey;
            if (key.startsWith("backportRecoveryEntryV1_") && tag.hasKey(key, 10)) {
               NBTTagCompound entry = tag.getCompoundTag(key);
               ItemStack stack = ItemStack.loadItemStackFromNBT(entry.getCompoundTag("stack"));
               String token = entry.getString("token");
               if (stack != null
                  && stack.stackSize == 1
                  && !token.isEmpty()
                  && key.equals("backportRecoveryEntryV1_" + token)
                  && entry.hasKey("x", 3)
                  && entry.hasKey("y", 3)
                  && entry.hasKey("z", 3)
                  && entry.hasKey("uncertain", 1)) {
                  LubricationWorldData.PackedDrop drop = new LubricationWorldData.PackedDrop(
                     token, entry.getInteger("x"), entry.getInteger("y"), entry.getInteger("z"), stack
                  );
                  drop.uncertain = entry.getBoolean("uncertain");
                  this.drops.add(drop);
                  this.invalidEnvelope.removeTag(key);
               }
            }
         }
      }
   }

   public void writeToNBT(NBTTagCompound tag) {
      if (this.invalidEnvelope != null) {
         for (Object raw : this.invalidEnvelope.func_150296_c()) {
            String key = (String)raw;
            tag.setTag(key, this.invalidEnvelope.getTag(key).copy());
         }

         for (LubricationWorldData.PackedDrop value : this.allDrops()) {
            NBTTagCompound entry = position(value.x, value.y, value.z);
            entry.setString("token", value.token);
            entry.setBoolean("uncertain", value.uncertain);
            entry.setTag("stack", value.stack.writeToNBT(new NBTTagCompound()));
            tag.setTag("backportRecoveryEntryV1_" + value.token, entry);
         }
      } else {
         tag.setInteger("schema", 1);
         NBTTagList list = new NBTTagList();

         for (LubricationWorldData.Application value : this.applications) {
            NBTTagCompound entry = position(value.x, value.y, value.z);
            entry.setString("kind", value.kind);
            entry.setString("binding", value.binding);
            entry.setString("fluid", value.fluid);
            entry.setInteger("remaining", value.remaining);
            entry.setBoolean("uncertain", value.uncertain);
            list.appendTag(entry);
         }

         tag.setTag("applications", list);
         tag.setTag("drops", this.writeDrops());
      }
   }

   private NBTTagList writeDrops() {
      NBTTagList list = new NBTTagList();

      for (LubricationWorldData.PackedDrop value : this.allDrops()) {
         NBTTagCompound entry = position(value.x, value.y, value.z);
         entry.setString("token", value.token);
         entry.setBoolean("uncertain", value.uncertain);
         entry.setTag("stack", value.stack.writeToNBT(new NBTTagCompound()));
         list.appendTag(entry);
      }

      return list;
   }

   private List<LubricationWorldData.PackedDrop> allDrops() {
      if (this.stagedDrops.isEmpty()) {
         return this.drops;
      } else {
         List<LubricationWorldData.PackedDrop> all = new ArrayList<>(this.drops);
         all.addAll(this.stagedDrops);
         return all;
      }
   }

   private static NBTTagCompound position(int x, int y, int z) {
      NBTTagCompound tag = new NBTTagCompound();
      tag.setInteger("x", x);
      tag.setInteger("y", y);
      tag.setInteger("z", z);
      return tag;
   }

   private static final class Application {
      final int x;
      final int y;
      final int z;
      final String kind;
      final String binding;
      final String fluid;
      int remaining;
      boolean uncertain;

      Application(int x, int y, int z, String kind, String binding, String fluid, int remaining) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.kind = kind;
         this.binding = binding;
         this.fluid = fluid;
         this.remaining = remaining;
      }

      boolean at(TileEntity tile) {
         return tile.xCoord == this.x && tile.yCoord == this.y && tile.zCoord == this.z;
      }
   }

   public static final class Events {
      @SubscribeEvent
      public void onChunkLoad(Load event) {
         LubricationWorldData.transferIdentities(event.getChunk(), event.getData(), true);
      }

      @SubscribeEvent
      public void onChunkSave(Save event) {
         LubricationWorldData.transferIdentities(event.getChunk(), event.getData(), false);
      }

      @SubscribeEvent
      public void onWorldTick(WorldTickEvent event) {
         if (event.phase == Phase.END && !event.world.isRemote) {
            LubricationWorldData.get(event.world).tick(event.world);
         }
      }
   }

   private static final class Identity {
      final String value;
      final NBTBase invalid;

      Identity(String value, NBTBase invalid) {
         this.value = value;
         this.invalid = invalid;
      }
   }

   private static final class PackedDrop {
      final String token;
      final int x;
      final int y;
      final int z;
      final ItemStack stack;
      boolean uncertain;

      PackedDrop(String token, int x, int y, int z, ItemStack stack) {
         this.token = token;
         this.x = x;
         this.y = y;
         this.z = z;
         this.stack = stack;
      }
   }
}
