package flaxbeard.immersivepetroleum.common.molotov;

import com.mojang.authlib.GameProfile;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;

public final class EntityMolotov extends EntityThrowable {
   private static final GameProfile MOB_ACTOR = new GameProfile(UUID.fromString("392b64f8-7731-4efe-a322-e14664026889"), "[IP-Molotov]");
   private String ownerId = "";
   private String transactionToken = "";
   private boolean playerOwner;
   private boolean consumed;
   private boolean quarantined;
   private EntityLivingBase cachedOwner;
   private NBTBase invalid;

   public EntityMolotov(World world) {
      super(world);
      this.preventEntitySpawning = true;
   }

   public EntityMolotov(World world, EntityLivingBase owner) {
      super(world, owner);
      this.preventEntitySpawning = true;
      this.cachedOwner = owner;
      this.ownerId = owner.getUniqueID().toString();
      this.playerOwner = owner instanceof EntityPlayer;
   }

   protected float func_70182_d() {
      return 0.75F;
   }

   public void setTransactionToken(String token) {
      this.transactionToken = token;
   }

   public String getTransactionToken() {
      return this.transactionToken;
   }

   public boolean isConsumed() {
      return this.consumed;
   }

   public boolean isQuarantined() {
      return this.quarantined;
   }

   public EntityLivingBase getThrower() {
      if (this.cachedOwner != null
         && !this.cachedOwner.isDead
         && this.cachedOwner.worldObj == this.worldObj
         && this.cachedOwner.getUniqueID().toString().equals(this.ownerId)) {
         return this.cachedOwner;
      } else {
         this.cachedOwner = null;
         if (this.playerOwner) {
            this.cachedOwner = MolotovWorldData.owner(this.worldObj, this.ownerId);
         } else {
            for (Object object : this.worldObj.loadedEntityList) {
               if (object instanceof EntityLivingBase) {
                  EntityLivingBase living = (EntityLivingBase)object;
                  if (!living.isDead && living.getUniqueID().toString().equals(this.ownerId)) {
                     this.cachedOwner = living;
                     break;
                  }
               }
            }
         }

         return this.cachedOwner;
      }
   }

   public boolean pathLoaded() {
      if (finite(this.posX)
         && finite(this.posY)
         && finite(this.posZ)
         && finite(this.motionX)
         && finite(this.motionY)
         && finite(this.motionZ)
         && !(Math.abs(this.posX) > 2.9999999E7)
         && !(Math.abs(this.posZ) > 2.9999999E7)
         && !(Math.abs(this.posX + this.motionX) > 2.9999999E7)
         && !(Math.abs(this.posZ + this.motionZ) > 2.9999999E7)) {
         double ex = this.posX + this.motionX;
         double ez = this.posZ + this.motionZ;
         int cx = MathHelper.floor_double(this.posX) >> 4;
         int cz = MathHelper.floor_double(this.posZ) >> 4;
         int tx = MathHelper.floor_double(ex) >> 4;
         int tz = MathHelper.floor_double(ez) >> 4;
         int sx = this.motionX > 0.0 ? 1 : (this.motionX < 0.0 ? -1 : 0);
         int sz = this.motionZ > 0.0 ? 1 : (this.motionZ < 0.0 ? -1 : 0);
         double nextX = sx == 0 ? Double.POSITIVE_INFINITY : ((sx > 0 ? cx + 1 : cx) * 16.0 - this.posX) / this.motionX;
         double nextZ = sz == 0 ? Double.POSITIVE_INFINITY : ((sz > 0 ? cz + 1 : cz) * 16.0 - this.posZ) / this.motionZ;
         double deltaX = sx == 0 ? Double.POSITIVE_INFINITY : 16.0 / Math.abs(this.motionX);
         double deltaZ = sz == 0 ? Double.POSITIVE_INFINITY : 16.0 / Math.abs(this.motionZ);

         while (this.worldObj.getChunkProvider().chunkExists(cx, cz)) {
            if (cx == tx && cz == tz) {
               for (int dx = -1; dx <= 1; dx += 2) {
                  for (int dz = -1; dz <= 1; dz += 2) {
                     if (!this.worldObj
                           .getChunkProvider()
                           .chunkExists(
                              MathHelper.floor_double(this.posX + dx * 0.25) >> 4, MathHelper.floor_double(this.posZ + dz * 0.25) >> 4
                           )
                        || !this.worldObj
                           .getChunkProvider()
                           .chunkExists(MathHelper.floor_double(ex + dx * 0.25) >> 4, MathHelper.floor_double(ez + dz * 0.25) >> 4)) {
                        return false;
                     }
                  }
               }

               return true;
            }

            if (nextX < nextZ) {
               cx += sx;
               nextX += deltaX;
            } else if (!(nextZ < nextX)) {
               if (!this.worldObj.getChunkProvider().chunkExists(cx + sx, cz) || !this.worldObj.getChunkProvider().chunkExists(cx, cz + sz)) {
                  return false;
               }

               cx += sx;
               cz += sz;
               nextX += deltaX;
               nextZ += deltaZ;
            } else {
               cz += sz;
               nextZ += deltaZ;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static boolean finite(double value) {
      return !Double.isNaN(value) && !Double.isInfinite(value);
   }

   public void onUpdate() {
      if (this.consumed) {
         this.setDead();
      } else if (!this.quarantined && PetroleumConfig.enableMolotov && this.pathLoaded()) {
         if (!this.worldObj.isRemote) {
            MovingObjectPosition liquid = this.worldObj
               .rayTraceBlocks(
                  Vec3.createVectorHelper(this.posX, this.posY, this.posZ),
                  Vec3.createVectorHelper(this.posX + this.motionX, this.posY + this.motionY, this.posZ + this.motionZ),
                  true
               );
            int x = MathHelper.floor_double(this.posX);
            int y = MathHelper.floor_double(this.posY);
            int z = MathHelper.floor_double(this.posZ);
            if (this.worldObj.blockExists(x, y, z) && this.worldObj.getBlock(x, y, z).getMaterial().isLiquid()
               || liquid != null
                  && liquid.typeOfHit == MovingObjectType.BLOCK
                  && this.worldObj.blockExists(liquid.blockX, liquid.blockY, liquid.blockZ)
                  && this.worldObj.getBlock(liquid.blockX, liquid.blockY, liquid.blockZ).getMaterial().isLiquid()) {
               this.consumed = true;

               try {
                  this.worldObj.playSoundAtEntity(this, "random.fizz", 1.0F, this.rand.nextFloat() * 0.4F + 0.8F);
                  this.worldObj.setEntityState(this, (byte)3);
               } finally {
                  this.setDead();
               }

               return;
            }
         }

         super.onUpdate();
         if (this.worldObj.isRemote && !this.isDead) {
            this.worldObj
               .spawnParticle(
                  "flame",
                  this.posX + (this.rand.nextDouble() - 0.5) * 0.25,
                  this.posY + (this.rand.nextDouble() - 0.5) * 0.25,
                  this.posZ + (this.rand.nextDouble() - 0.5) * 0.25,
                  0.0,
                  0.0,
                  0.0
               );
         }
      }
   }

   protected void onImpact(MovingObjectPosition hit) {
      if (!this.worldObj.isRemote && !this.consumed && !this.quarantined && PetroleumConfig.enableMolotov) {
         this.consumed = true;

         try {
            int x;
            int y;
            int z;
            if (hit.typeOfHit == MovingObjectType.BLOCK) {
               ForgeDirection side = ForgeDirection.getOrientation(hit.sideHit);
               x = hit.blockX + side.offsetX;
               y = hit.blockY + side.offsetY;
               z = hit.blockZ + side.offsetZ;
            } else {
               x = MathHelper.floor_double(hit.hitVec.xCoord);
               y = MathHelper.floor_double(hit.hitVec.yCoord);
               z = MathHelper.floor_double(hit.hitVec.zCoord);
            }

            this.ignite(x, y, z);
         } catch (RuntimeException var9) {
            this.quarantined = true;
            ImmersivePetroleum.logger.error("Molotov impact {} stopped after external callback: {}", new Object[]{this.transactionToken, var9.toString()});
         } finally {
            this.worldObj.setEntityState(this, (byte)3);
            this.setDead();
         }
      }
   }

   public void impactAt(int x, int y, int z) {
      this.onImpact(new MovingObjectPosition(x, y - 1, z, ForgeDirection.UP.ordinal(), Vec3.createVectorHelper(x + 0.5, y, z + 0.5)));
   }

   private void ignite(int x, int y, int z) {
      if (this.worldObj.blockExists(x, y, z)) {
         if (this.worldObj.getBlock(x, y, z).getMaterial().isLiquid()) {
            this.worldObj.playSoundAtEntity(this, "random.fizz", 1.0F, this.rand.nextFloat() * 0.4F + 0.8F);
         } else {
            this.worldObj.playSoundAtEntity(this, "dig.glass", 0.3F, 0.7F);
            EntityLivingBase owner = this.getThrower();
            if (MolotovFlood.mayIgnite(this.playerOwner, owner != null, this.worldObj.getGameRules().getGameRuleBooleanValue("mobGriefing"))) {
               EntityPlayer actor = (EntityPlayer)(owner instanceof EntityPlayer
                  ? (EntityPlayer)owner
                  : FakePlayerFactory.get((WorldServer)this.worldObj, MOB_ACTOR));
               List<MolotovFlood.Cell> cells = MolotovFlood.collect(new MolotovFlood.Space() {
                  @Override
                  public boolean loaded(int px, int py, int pz) {
                     return EntityMolotov.this.worldObj.blockExists(px, py, pz);
                  }

                  @Override
                  public boolean air(int px, int py, int pz) {
                     return EntityMolotov.this.worldObj.isAirBlock(px, py, pz);
                  }
               }, x, y, z);

               for (MolotovFlood.Cell cell : cells) {
                  MolotovFirePlacement.place(this.worldObj, actor, cell.x, cell.y, cell.z);
               }

               if (!cells.isEmpty()) {
                  this.worldObj.playSoundAtEntity(this, "game.neutral.swim", 1.0F, 1.0F);

                  for (Object object : this.worldObj
                     .getEntitiesWithinAABB(EntityLivingBase.class, AxisAlignedBB.getBoundingBox(x - 3.25, y - 3.25, z - 3.25, x + 3.25, y + 3.25, z + 3.25))) {
                     EntityLivingBase target = (EntityLivingBase)object;
                     if (owner instanceof EntityPlayer) {
                        target.attackEntityFrom(DamageSource.causePlayerDamage((EntityPlayer)owner), 1.0F);
                     }

                     owner.setLastAttacker(target);
                  }
               }
            }
         }
      }
   }

   public void writeEntityToNBT(NBTTagCompound out) {
      super.writeEntityToNBT(out);
      if (this.invalid != null) {
         out.setTag("molotov", this.invalid.copy());
      } else {
         NBTTagCompound n = new NBTTagCompound();
         n.setInteger("schema", 1);
         n.setString("owner", this.ownerId);
         n.setBoolean("playerOwner", this.playerOwner);
         n.setString("transaction", this.transactionToken);
         n.setBoolean("consumed", this.consumed);
         n.setBoolean("quarantine", this.quarantined);
         out.setTag("molotov", n);
      }
   }

   public void readEntityFromNBT(NBTTagCompound in) {
      super.readEntityFromNBT(in);
      this.cachedOwner = null;
      NBTTagCompound n = in.getCompoundTag("molotov");
      boolean valid = in.hasKey("molotov", 10)
         && only(n, "schema", "owner", "playerOwner", "transaction", "consumed", "quarantine")
         && n.hasKey("schema", 3)
         && n.getInteger("schema") == 1
         && n.hasKey("owner", 8)
         && strictBoolean(n, "playerOwner")
         && n.hasKey("transaction", 8)
         && strictBoolean(n, "consumed")
         && strictBoolean(n, "quarantine");

      try {
         if (valid) {
            UUID.fromString(n.getString("owner"));
         }
      } catch (IllegalArgumentException var5) {
         valid = false;
      }

      if (!valid) {
         this.invalid = (NBTBase)(in.hasKey("molotov") ? in.getTag("molotov").copy() : new NBTTagCompound());
         this.quarantined = true;
      } else {
         this.invalid = null;
         this.ownerId = n.getString("owner");
         this.playerOwner = n.getBoolean("playerOwner");
         this.transactionToken = n.getString("transaction");
         this.consumed = n.getBoolean("consumed");
         this.quarantined = n.getBoolean("quarantine");
      }
   }

   private static boolean strictBoolean(NBTTagCompound n, String key) {
      if (!n.hasKey(key, 1)) {
         return false;
      } else {
         byte value = n.getByte(key);
         return value == 0 || value == 1;
      }
   }

   private static boolean only(NBTTagCompound n, String... allowed) {
      for (Object raw : n.func_150296_c()) {
         String key = String.valueOf(raw);
         boolean known = false;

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

   @SideOnly(Side.CLIENT)
   public void handleHealthUpdate(byte event) {
      if (event == 3) {
         for (int i = 0; i < 8; i++) {
            this.worldObj
               .spawnParticle(
                  "iconcrack_" + Item.getIdFromItem(Items.glass_bottle),
                  this.posX,
                  this.posY,
                  this.posZ,
                  this.rand.nextGaussian() * 0.1,
                  this.rand.nextDouble() * 0.15,
                  this.rand.nextGaussian() * 0.1
               );
         }
      } else {
         super.handleHealthUpdate(event);
      }
   }
}
