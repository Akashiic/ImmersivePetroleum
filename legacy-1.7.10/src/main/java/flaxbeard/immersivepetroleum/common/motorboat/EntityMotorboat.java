package flaxbeard.immersivepetroleum.common.motorboat;

import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityWaterMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidContainerItem;

public final class EntityMotorboat extends Entity {
   private MotorboatState state = new MotorboatState();
   private NBTBase invalidState;
   private NBTBase invalidRuntime;
   private UUID seatUuid;
   private UUID inputOwner;
   /** Server-side achievement trackers (upstream updateAdvancementConditions). */
   private float lastYaw;
   private boolean spinningFast;
   private int lastFuel = -1;
   private EntityMotorboatSeat seat;
   private boolean busy;
   private boolean removing;
   private int input;
   private int sequence = -1;
   private int inputAge = 100;
   private int hurtTicks;
   private int submerged;
   private float damage;
   private float turn;
   private Entity firstYawPassenger;
   private Entity secondYawPassenger;
   private int firstYawTick = -1;
   private int secondYawTick = -1;
   private MotorboatPhysics.Surface surface = MotorboatPhysics.Surface.AIR;
   private double waterLevel;
   private boolean inLava;
   private float glide = 0.6F;
   private int interpolation;
   private double targetX;
   private double targetY;
   private double targetZ;
   private float targetYaw;
   private float targetPitch;
   public float propeller;
   public float previousPropeller;
   public float propellerSpeed;
   public float steering;
   public float previousSteering;

   public EntityMotorboat(World world) {
      super(world);
      this.preventEntitySpawning = true;
      this.setSize(1.375F, 0.5625F);
      this.yOffset = 0.0F;
      this.stepHeight = 0.0F;
   }

   public EntityMotorboat(World world, double x, double y, double z, MotorboatState packed) {
      this(world);
      this.state = packed.copy();
      this.setPosition(x, y, z);
      this.sync();
   }

   protected void entityInit() {
      this.dataWatcher.addObject(20, 0);
      this.dataWatcher.addObject(21, 0);
      this.dataWatcher.addObject(22, -1);
      this.dataWatcher.addObject(23, (byte)0);
      this.dataWatcher.addObject(24, 0.0F);
      this.dataWatcher.addObject(25, (byte)0);
      this.dataWatcher.addObject(26, -1);
      this.dataWatcher.addObject(27, -1);
      this.dataWatcher.addObject(28, 0);
      this.dataWatcher.addObject(29, (byte)0);
   }

   public MotorboatState stateCopy() {
      return this.state.copy();
   }

   public int fuelAmount() {
      return this.worldObj != null && this.worldObj.isRemote ? this.dataWatcher.getWatchableObjectInt(21) : this.state.amount();
   }

   public boolean hasUpgrade(MotorboatUpgrade upgrade) {
      return this.worldObj != null && this.worldObj.isRemote
         ? (this.dataWatcher.getWatchableObjectInt(20) & upgrade.bit()) != 0
         : this.state.has(upgrade);
   }

   public boolean isQuarantined() {
      return this.state.isQuarantined() || this.worldObj != null && this.worldObj.isRemote && this.dataWatcher.getWatchableObjectByte(25) != 0;
   }

   public int controls() {
      return this.worldObj != null && this.worldObj.isRemote ? this.dataWatcher.getWatchableObjectByte(23) & 31 : this.input;
   }

   public boolean emergency() {
      return this.hasUpgrade(MotorboatUpgrade.PADDLES) && (this.fuelAmount() < this.fuelRate() || this.fuelRate() == 0);
   }

   public int fuelRate() {
      return this.worldObj != null && this.worldObj.isRemote
         ? this.dataWatcher.getWatchableObjectInt(28)
         : MotorboatContent.fuels().rate(this.state.fuel());
   }

   public int driverId() {
      return this.dataWatcher.getWatchableObjectInt(27);
   }

   public boolean inLava() {
      return this.worldObj != null && this.worldObj.isRemote ? this.dataWatcher.getWatchableObjectByte(29) != 0 : this.inLava;
   }

   public boolean engineAudible() {
      return PetroleumConfig.enableMotorboat
         && !this.isDead
         && !this.isQuarantined()
         && this.driverId() >= 0
         && this.fuelAmount() > 0
         && !this.emergency();
   }

   public boolean bound() {
      return !this.isDead
         && this.worldObj != null
         && this.worldObj.getEntityByID(this.getEntityId()) == this
         && this.loaded(this.boundingBox.expand(1.0, 1.0, 1.0));
   }

   private boolean available() {
      return this.bound() && !this.worldObj.isRemote && PetroleumConfig.enableMotorboat && !this.isQuarantined() && !this.busy;
   }

   public void freezeForRecovery(String reason) {
      this.state.uncertainPublication(reason);
      this.input = 0;
      this.motionX = this.motionY = this.motionZ = 0.0;
      this.sync();
   }

   public int fillFuel(FluidStack resource, boolean execute) {
      if (this.available() && resource != null && resource.getFluid() != null) {
         int filled = this.state.fill(resource.getFluid().getName(), resource.tag, resource.amount, !execute, MotorboatContent.fuels());
         if (execute && filled > 0) {
            this.sync();
         }

         return filled;
      } else {
         return 0;
      }
   }

   public boolean acceptInput(EntityPlayer player, int entityId, int nextSequence, int flags) {
      if (this.available()
         && player != null
         && !player.isDead
         && player.worldObj == this.worldObj
         && this.riddenByEntity == player
         && player.ridingEntity == this
         && entityId == this.getEntityId()
         && nextSequence >= 0
         && nextSequence <= 65535
         && (flags & -32) == 0) {
         if (!player.getUniqueID().equals(this.inputOwner)) {
            this.inputOwner = player.getUniqueID();
            this.sequence = -1;
         }

         if (this.sequence >= 0) {
            int delta = nextSequence - this.sequence & 65535;
            if (delta == 0 || delta >= 32768) {
               return false;
            }
         }

         this.sequence = nextSequence;
         this.input = flags;
         this.inputAge = 0;
         return true;
      } else {
         return false;
      }
   }

   public boolean canBeCollidedWith() {
      return !this.isDead;
   }

   public boolean canBePushed() {
      return !this.isDead && !this.busy && !this.isQuarantined();
   }

   public AxisAlignedBB getBoundingBox() {
      return this.boundingBox;
   }

   public AxisAlignedBB getCollisionBox(Entity other) {
      return other != this.riddenByEntity && other != this.seat && (this.seat == null || other != this.seat.riddenByEntity)
         ? (other.canBePushed() ? other.boundingBox : null)
         : null;
   }

   public boolean isPushedByWater() {
      return false;
   }

   public double getMountedYOffset() {
      return MotorboatPhysics.mountedOffset(this.inLava());
   }

   public void onUpdate() {
      if (this.worldObj != null && this.loaded(this.boundingBox.expand(2.0, 2.0, 2.0))) {
         this.isImmuneToFire = this.hasUpgrade(MotorboatUpgrade.REINFORCED_HULL);
         super.onUpdate();
         if (this.hurtTicks > 0) {
            this.hurtTicks--;
         }

         if (this.damage > 0.0F) {
            this.damage = Math.max(0.0F, this.damage - 1.0F);
         }

         if (this.worldObj.isRemote) {
            this.turn = this.dataWatcher.getWatchableObjectFloat(24);
            if (this.interpolation > 0) {
               this.setPosition(
                  this.posX + (this.targetX - this.posX) / this.interpolation,
                  this.posY + (this.targetY - this.posY) / this.interpolation,
                  this.posZ + (this.targetZ - this.posZ) / this.interpolation
               );
               this.rotationYaw = this.rotationYaw + MotorboatPhysics.wrap(this.targetYaw - this.rotationYaw) / this.interpolation;
               this.rotationPitch = this.rotationPitch + (this.targetPitch - this.rotationPitch) / this.interpolation;
               this.interpolation--;
            }

            this.animate();
         } else if (!this.available()) {
            this.input = 0;
            this.motionX = this.motionY = this.motionZ = 0.0;
            this.sync();
         } else {
            this.updateAchievementConditions();
            this.reconcileSeat();
            if (!(this.riddenByEntity instanceof EntityPlayer) || this.riddenByEntity.isDead || this.riddenByEntity.ridingEntity != this) {
               this.input = 0;
               this.inputOwner = null;
               this.sequence = -1;
            }

            if (++this.inputAge > 10) {
               this.input = 0;
            }

            MotorboatPhysics.Surface previous = this.surface;
            this.surface = this.sampleSurface();
            if (this.surface != MotorboatPhysics.Surface.SUBMERGED && this.surface != MotorboatPhysics.Surface.FLOWING_SUBMERGED) {
               this.submerged = 0;
            } else {
               this.submerged = Math.min(60, this.submerged + 1);
               if (this.submerged >= 60) {
                  this.ejectPassengers();
               }
            }

            if (previous == MotorboatPhysics.Surface.AIR && this.surface != MotorboatPhysics.Surface.AIR && this.surface != MotorboatPhysics.Surface.LAND) {
               this.setPosition(this.posX, this.waterLevel - this.height + 0.101, this.posZ);
               this.motionY = 0.0;
               this.surface = MotorboatPhysics.Surface.WATER;
            }

            MotorboatPhysics movement = new MotorboatPhysics();
            movement.x = this.motionX;
            movement.y = this.motionY;
            movement.z = this.motionZ;
            movement.yaw = this.rotationYaw;
            movement.turn = this.turn;
            MotorboatState planned = this.state.copy();

            try {
               movement.tick(
                  this.surface,
                  (this.waterLevel - this.boundingBox.minY) / this.height,
                  this.glide,
                  this.input,
                  planned,
                  MotorboatContent.fuels()
               );
            } catch (RuntimeException var6) {
               this.freezeForRecovery("invalid movement state");
               return;
            }

            if (!MotorboatPhysics.finite(movement.x)
               || !MotorboatPhysics.finite(movement.y)
               || !MotorboatPhysics.finite(movement.z)
               || Math.abs(movement.x) > 8.0
               || Math.abs(movement.y) > 16.0
               || Math.abs(movement.z) > 8.0) {
               this.freezeForRecovery("movement exceeds bounded world adapter");
            } else if (!this.loaded(this.boundingBox.addCoord(movement.x, movement.y, movement.z).expand(2.0, 2.0, 2.0))) {
               this.input = 0;
               this.motionX = this.motionY = this.motionZ = 0.0;
               this.sync();
            } else {
               this.state = planned;
               this.motionX = movement.x;
               this.motionY = movement.y;
               this.motionZ = movement.z;
               this.rotationYaw = movement.yaw;
               this.turn = movement.turn;

               try {
                  this.moveEntity(this.motionX, this.motionY, this.motionZ);
               } catch (RuntimeException var5) {
                  this.freezeForRecovery("movement callback failed");
                  return;
               }

               if (!this.isDead && this.bound()) {
                  if (this.hasUpgrade(MotorboatUpgrade.ICEBREAKER) && !this.emergency()) {
                     this.breakIce();
                  }

                  this.collideAndBoard();
                  this.updateRiderPosition();
                  if (this.seat != null) {
                     this.seat.follow(this);
                  }

                  this.animate();
                  this.sync();
               }
            }
         }
      } else {
         this.input = 0;
         this.motionX = this.motionY = this.motionZ = 0.0;
      }
   }

   private MotorboatPhysics.Surface sampleSurface() {
      this.waterLevel = this.boundingBox.minY;
      this.inLava = false;
      boolean wet = false;
      boolean under = false;
      boolean flow = false;
      int minX = MathHelper.floor_double(this.boundingBox.minX);
      int maxX = MathHelper.ceiling_double_int(this.boundingBox.maxX);
      int minZ = MathHelper.floor_double(this.boundingBox.minZ);
      int maxZ = MathHelper.ceiling_double_int(this.boundingBox.maxZ);
      int bottom = MathHelper.floor_double(this.boundingBox.minY);
      int top = MathHelper.floor_double(this.boundingBox.maxY + 0.001);

      for (int x = minX; x < maxX; x++) {
         for (int z = minZ; z < maxZ; z++) {
            Block bottomBlock = this.worldObj.getBlock(x, bottom, z);
            if (this.buoyant(bottomBlock)) {
               double level = this.liquidHeight(x, bottom, z);
               if (bottomBlock.getMaterial() == Material.lava) {
                  this.inLava = true;
               }

               this.waterLevel = Math.max(this.waterLevel, level);
               wet |= this.boundingBox.minY < level;
            }

            Block topBlock = this.worldObj.getBlock(x, top, z);
            if (this.buoyant(topBlock) && this.boundingBox.maxY + 0.001 < this.liquidHeight(x, top, z)) {
               if (topBlock.getMaterial() == Material.lava) {
                  this.inLava = true;
               }

               under = true;
               flow |= this.worldObj.getBlockMetadata(x, top, z) != 0;
               this.waterLevel = Math.max(this.waterLevel, this.liquidHeight(x, top, z));
            }
         }
      }

      if (under) {
         return flow ? MotorboatPhysics.Surface.FLOWING_SUBMERGED : MotorboatPhysics.Surface.SUBMERGED;
      } else if (wet) {
         return MotorboatPhysics.Surface.WATER;
      } else {
         AxisAlignedBB below = AxisAlignedBB.getBoundingBox(
            this.boundingBox.minX,
            this.boundingBox.minY - 0.001,
            this.boundingBox.minZ,
            this.boundingBox.maxX,
            this.boundingBox.minY,
            this.boundingBox.maxZ
         );
         List<AxisAlignedBB> boxes = new ArrayList<>();
         float friction = 0.0F;
         int count = 0;

         for (int x = minX - 1; x <= maxX; x++) {
            for (int z = minZ - 1; z <= maxZ; z++) {
               for (int y = bottom - 1; y <= bottom; y++) {
                  Block block = this.worldObj.getBlock(x, y, z);
                  block.addCollisionBoxesToList(this.worldObj, x, y, z, below, boxes, this);
                  if (!boxes.isEmpty()) {
                     friction += block.slipperiness;
                     count++;
                     boxes.clear();
                  }
               }
            }
         }

         if (count > 0) {
            this.glide = friction / count;
            return MotorboatPhysics.Surface.LAND;
         } else {
            return MotorboatPhysics.Surface.AIR;
         }
      }
   }

   private boolean buoyant(Block block) {
      Material material = block.getMaterial();
      return material == Material.water || this.hasUpgrade(MotorboatUpgrade.REINFORCED_HULL) && material == Material.lava;
   }

   private double liquidHeight(int x, int y, int z) {
      Block block = this.worldObj.getBlock(x, y, z);
      return this.worldObj.getBlock(x, y + 1, z).getMaterial() == block.getMaterial()
         ? y + 1.0
         : y + 1.0 - BlockLiquid.getLiquidHeightPercent(this.worldObj.getBlockMetadata(x, y, z));
   }

   private boolean loaded(AxisAlignedBB area) {
      if (this.worldObj != null
         && area != null
         && MotorboatPhysics.finite(area.minX)
         && MotorboatPhysics.finite(area.minY)
         && MotorboatPhysics.finite(area.minZ)
         && MotorboatPhysics.finite(area.maxX)
         && MotorboatPhysics.finite(area.maxY)
         && MotorboatPhysics.finite(area.maxZ)) {
         return !(area.maxX - area.minX > 24.0)
               && !(area.maxZ - area.minZ > 24.0)
               && !(area.maxY - area.minY > 40.0)
            ? this.worldObj
               .checkChunksExist(
                  MathHelper.floor_double(area.minX),
                  Math.max(0, MathHelper.floor_double(area.minY)),
                  MathHelper.floor_double(area.minZ),
                  MathHelper.floor_double(area.maxX),
                  Math.min(this.worldObj.getHeight() - 1, MathHelper.floor_double(area.maxY)),
                  MathHelper.floor_double(area.maxZ)
               )
            : false;
      } else {
         return false;
      }
   }

   private boolean boardPlayer(EntityPlayer player) {
      boolean boarded = this.board(player);
      if (boarded && this.worldObj.provider.dimensionId == -1 && this.hasUpgrade(MotorboatUpgrade.REINFORCED_HULL)) {
         flaxbeard.immersivepetroleum.common.achievements.PetroleumAchievements.grant(player, "reinforced_hull");
      }
      return boarded;
   }

   private boolean refillPlayer(EntityPlayer player) {
      int before = this.state.amount();
      boolean refilled = this.refill(player);
      if (refilled && this.state.amount() > before) {
         flaxbeard.immersivepetroleum.common.achievements.PetroleumAchievements.grant(player, "motorboat");
         if (this.hasUpgrade(MotorboatUpgrade.TANK) && this.state.amount() >= this.state.capacity()) {
            flaxbeard.immersivepetroleum.common.achievements.PetroleumAchievements.grant(player, "tank");
         }
      }
      return refilled;
   }

   private void updateAchievementConditions() {
      this.spinningFast = Math.abs(MotorboatPhysics.wrap(this.rotationYaw - this.lastYaw)) >= 5.0F;
      this.lastYaw = this.rotationYaw;
      int fuel = this.state.amount();
      if (this.lastFuel > 0 && fuel == 0 && this.hasUpgrade(MotorboatUpgrade.PADDLES) && this.riddenByEntity instanceof EntityPlayer) {
         flaxbeard.immersivepetroleum.common.achievements.PetroleumAchievements.grant((EntityPlayer)this.riddenByEntity, "paddles");
      }
      this.lastFuel = fuel;
   }

   /** True while the boat turns at least 5 degrees a tick (server side only). */
   public boolean isSpinningFastEnough() {
      return this.spinningFast;
   }

   private void breakIce() {
      AxisAlignedBB box = this.boundingBox.expand(0.1, 0.1, 0.1);
      double fx = Math.sin(Math.toRadians(-this.rotationYaw));
      double fz = Math.cos(Math.toRadians(-this.rotationYaw));

      for (int x = MathHelper.floor_double(box.minX); x <= MathHelper.floor_double(box.maxX); x++) {
         for (int y = MathHelper.floor_double(box.minY); y <= MathHelper.floor_double(box.maxY); y++) {
            for (int z = MathHelper.floor_double(box.minZ); z <= MathHelper.floor_double(box.maxZ); z++) {
               double dx = x + 0.5 - this.posX;
               double dz = z + 0.5 - this.posZ;
               double length = Math.sqrt(dx * dx + dz * dz);
               if (length > 0.0
                  && (fx * dx + fz * dz) / length > 0.3
                  && this.worldObj.getBlock(x, y, z) == Blocks.ice
                  && this.worldObj.getTileEntity(x, y, z) == null) {
                  this.worldObj.setBlock(x, y, z, Blocks.water, 0, 3);
                  if (this.riddenByEntity instanceof EntityPlayer) {
                     flaxbeard.immersivepetroleum.common.achievements.PetroleumAchievements.grant((EntityPlayer)this.riddenByEntity, "ice_breaker");
                  }
               }
            }
         }
      }
   }

   private void collideAndBoard() {
      for (Object raw : this.worldObj.getEntitiesWithinAABBExcludingEntity(this, this.boundingBox.expand(0.2, -0.01, 0.2))) {
         Entity other = (Entity)raw;
         if (other != this.seat && other != this.riddenByEntity && (this.seat == null || other != this.seat.riddenByEntity) && !other.isDead) {
            if (other instanceof EntityLivingBase
               && !(other instanceof EntityPlayer)
               && !(other instanceof EntityWaterMob)
               && other.width < this.width
               && other.ridingEntity == null
               && !(this.riddenByEntity instanceof EntityPlayer)
               && this.passengerCount() < 2) {
               this.board(other);
            } else {
               if (other instanceof EntityLivingBase
                  && !(other instanceof EntityPlayer)
                  && this.riddenByEntity instanceof EntityPlayer
                  && this.hasUpgrade(MotorboatUpgrade.ICEBREAKER)) {
                  double dx = other.posX - this.posX;
                  double dz = other.posZ - this.posZ;
                  double length = Math.sqrt(dx * dx + dz * dz);
                  if (length > 0.0 && (Math.sin(Math.toRadians(-this.rotationYaw)) * dx + Math.cos(Math.toRadians(-this.rotationYaw)) * dz) / length > 0.5) {
                     other.attackEntityFrom(DamageSource.causePlayerDamage((EntityPlayer)this.riddenByEntity), 4.0F);
                     other.addVelocity(dx / length * 0.75, 0.0, dz / length * 0.75);
                  }
               }

               if (other.canBePushed()) {
                  other.applyEntityCollision(this);
               }
            }
         }
      }
   }

   public boolean interactFirst(EntityPlayer player) {
      ItemStack debug = player == null ? null : player.getCurrentEquippedItem();
      if (debug != null && debug.getItem() instanceof flaxbeard.immersivepetroleum.common.items.ItemDebug
         && flaxbeard.immersivepetroleum.common.items.ItemDebug.onMotorboatClick(this, player, debug)) {
         return true;
      }
      if (this.worldObj.isRemote) {
         return true;
      } else if (this.available()
         && player != null
         && player.worldObj == this.worldObj
         && !player.isDead
         && !(player.getDistanceSqToEntity(this) > 36.0)
         && !MotorboatTransactions.active(player)) {
         ItemStack held = player.getCurrentEquippedItem();
         return held == null || !(held.getItem() instanceof IFluidContainerItem) && !FluidContainerRegistry.isContainer(held)
            ? !player.isSneaking() && this.submerged < 60 && player.ridingEntity == null && this.boardPlayer(player)
            : this.refillPlayer(player);
      } else {
         return false;
      }
   }

   private boolean refill(EntityPlayer player) {
      if (!MotorboatTransactions.begin(player)) {
         return false;
      } else {
         this.busy = true;

         try {
            ItemStack held = player.getCurrentEquippedItem();
            if (held == null || held.stackSize <= 0) {
               return false;
            } else {
               ItemStack[] references = (ItemStack[])player.inventory.mainInventory.clone();
               ItemStack[] snapshots = new ItemStack[references.length];

               for (int i = 0; i < references.length; i++) {
                  snapshots[i] = references[i] == null ? null : references[i].copy();
               }

               NBTTagCompound before = this.state.write();
               ItemStack one = held.copy();
               one.stackSize = 1;
               ItemStack result;
               FluidStack fluid;
               if (one.getItem() instanceof IFluidContainerItem) {
                  IFluidContainerItem item = (IFluidContainerItem)one.getItem();
                  fluid = item.getFluid(one);
                  if (fluid == null || fluid.getFluid() == null || fluid.amount <= 0) {
                     return false;
                  }

                  fluid = fluid.copy();
                  int amount = this.state.fill(fluid.getFluid().getName(), fluid.tag, fluid.amount, true, MotorboatContent.fuels());
                  if (amount <= 0) {
                     return false;
                  }

                  FluidStack drained = item.drain(one, amount, true);
                  if (drained == null || drained.amount != amount || !drained.isFluidEqual(fluid)) {
                     return false;
                  }

                  ItemStack drainedSnapshot = one.copy();
                  FluidStack remainder = item.getFluid(one);
                  if (!ItemStack.areItemStacksEqual(one, drainedSnapshot)
                     || fluid.amount == amount && remainder != null && remainder.amount != 0
                     || fluid.amount > amount && (remainder == null || remainder.amount != fluid.amount - amount || !remainder.isFluidEqual(fluid))) {
                     return false;
                  }

                  fluid.amount = amount;
                  result = one;
               } else {
                  fluid = FluidContainerRegistry.getFluidForFilledItem(one);
                  if (fluid == null || fluid.getFluid() == null || fluid.amount <= 0) {
                     return false;
                  }

                  fluid = fluid.copy();
                  if (this.state.fill(fluid.getFluid().getName(), fluid.tag, fluid.amount, true, MotorboatContent.fuels()) != fluid.amount) {
                     return false;
                  }

                  result = FluidContainerRegistry.drainFluidContainer(one);
               }

               if (result != null && result.stackSize == 1) {
                  ItemStack immutable = result.copy();
                  int limit = result.getMaxStackSize();
                  if (limit >= 1 && ItemStack.areItemStacksEqual(result, immutable)) {
                     int current = player.inventory.currentItem;
                     int destination = -1;
                     if (held.stackSize == 1) {
                        destination = current;
                     } else {
                        for (int i = 0; i < references.length; i++) {
                           if (references[i] == null) {
                              destination = i;
                              break;
                           }
                        }
                     }

                     if (destination >= 0
                        && this.bound()
                        && !player.isDead
                        && player.worldObj == this.worldObj
                        && PetroleumConfig.enableMotorboat
                        && !this.isQuarantined()
                        && this.state.write().equals(before)
                        && player.getCurrentEquippedItem() == held) {
                        for (int ix = 0; ix < references.length; ix++) {
                           if (player.inventory.mainInventory[ix] != references[ix] || !ItemStack.areItemStacksEqual(references[ix], snapshots[ix])) {
                              return false;
                           }
                        }

                        if (!player.capabilities.isCreativeMode) {
                           if (held.stackSize > 1) {
                              held.stackSize--;
                           }

                           player.inventory.mainInventory[destination] = immutable;
                        }

                        this.state.fill(fluid.getFluid().getName(), fluid.tag, fluid.amount, false, MotorboatContent.fuels());
                        player.inventory.markDirty();
                        this.sync();
                        return true;
                     } else {
                        return false;
                     }
                  } else {
                     return false;
                  }
               } else {
                  return false;
               }
            }
         } catch (RuntimeException var18) {
            return false;
         } finally {
            this.busy = false;
            MotorboatTransactions.end(player);
         }
      }
   }

   private int passengerCount() {
      return (this.riddenByEntity == null ? 0 : 1) + (this.seat != null && this.seat.riddenByEntity != null ? 1 : 0);
   }

   boolean ownsSeat(EntityMotorboatSeat candidate) {
      return candidate != null
         && this.seatUuid != null
         && this.seatUuid.equals(candidate.getUniqueID())
         && this.getUniqueID().equals(candidate.hostUuid())
         && !this.isDead;
   }

   public boolean isTrackedSeat(int id) {
      return !this.isDead && this.dataWatcher.getWatchableObjectInt(26) == id;
   }

   private boolean board(Entity passenger) {
      if (!this.available() || passenger == null || passenger.ridingEntity != null || passenger.worldObj != this.worldObj) {
         return false;
      } else if (this.riddenByEntity == null) {
         passenger.mountEntity(this);
         return passenger.ridingEntity == this;
      } else if (this.seat != null && this.seat.riddenByEntity != null) {
         return false;
      } else {
         if (this.seat == null) {
            EntityMotorboatSeat created = new EntityMotorboatSeat(this.worldObj, this);
            this.seatUuid = created.getUniqueID();
            this.busy = true;

            try {
               if (!this.worldObj.spawnEntityInWorld(created)) {
                  this.seatUuid = null;
                  return false;
               }

               this.seat = created;
            } catch (RuntimeException var8) {
               this.seatUuid = null;
               created.setDead();
               return false;
            } finally {
               this.busy = false;
            }
         }

         if (this.available() && this.ownsSeat(this.seat)) {
            passenger.mountEntity(this.seat);
            this.seat.follow(this);
            this.sync();
            return passenger.ridingEntity == this.seat;
         } else {
            return false;
         }
      }
   }

   private void reconcileSeat() {
      if (this.seat != null
         && (!this.ownsSeat(this.seat) || this.seat.isDead || this.worldObj.getEntityByID(this.seat.getEntityId()) != this.seat)) {
         this.seat = null;
      }

      if (this.seat == null && this.seatUuid != null && this.loaded(this.boundingBox.expand(4.0, 3.0, 4.0))) {
         for (Object raw : this.worldObj.getEntitiesWithinAABB(EntityMotorboatSeat.class, this.boundingBox.expand(3.0, 2.0, 3.0))) {
            EntityMotorboatSeat candidate = (EntityMotorboatSeat)raw;
            if (this.ownsSeat(candidate)) {
               this.seat = candidate;
               break;
            }
         }
      }

      if (this.seat != null && this.riddenByEntity == null && this.seat.riddenByEntity != null) {
         Entity passenger = this.seat.riddenByEntity;
         passenger.mountEntity(this);
         this.seat.setDead();
         this.seat = null;
         this.seatUuid = null;
      } else if (this.seat != null && this.seat.riddenByEntity == null) {
         this.seat.setDead();
         this.seat = null;
         this.seatUuid = null;
      }
   }

   public void updateRiderPosition() {
      if (this.riddenByEntity != null) {
         this.positionPassenger(this.riddenByEntity, this.seat != null && this.seat.riddenByEntity != null ? 0.2 : 0.05);
      }
   }

   void positionPassenger(Entity passenger, double offset) {
      if (passenger instanceof EntityAnimal) {
         offset += 0.2;
      }

      double angle = Math.toRadians(-this.rotationYaw) - (Math.PI / 2);
      passenger.setPosition(
         this.posX + Math.cos(angle) * offset,
         this.posY + this.getMountedYOffset() + passenger.getYOffset(),
         this.posZ + Math.sin(angle) * offset
      );
      boolean first = passenger == this.riddenByEntity;
      if (first
         ? this.firstYawPassenger != passenger || this.firstYawTick != this.ticksExisted
         : this.secondYawPassenger != passenger || this.secondYawTick != this.ticksExisted) {
         passenger.rotationYaw = passenger.rotationYaw + this.turn;
         if (first) {
            this.firstYawPassenger = passenger;
            this.firstYawTick = this.ticksExisted;
         } else {
            this.secondYawPassenger = passenger;
            this.secondYawTick = this.ticksExisted;
         }
      }

      float relative = MotorboatPhysics.wrap(passenger.rotationYaw - this.rotationYaw);
      float clamped = Math.max(-105.0F, Math.min(105.0F, relative));
      passenger.rotationYaw += clamped - relative;
      if (passenger instanceof EntityLivingBase) {
         ((EntityLivingBase)passenger).renderYawOffset = this.rotationYaw;
         ((EntityLivingBase)passenger).rotationYawHead = passenger.rotationYaw;
      }
   }

   private void ejectPassengers() {
      if (this.riddenByEntity != null) {
         this.riddenByEntity.mountEntity(null);
      }

      if (this.seat != null && this.seat.riddenByEntity != null) {
         this.seat.riddenByEntity.mountEntity(null);
      }

      this.input = 0;
   }

   public boolean attackEntityFrom(DamageSource source, float amount) {
      if (this.worldObj.isRemote) {
         return true;
      } else if (this.available()
         && source != null
         && MotorboatPhysics.finite(amount)
         && !(amount <= 0.0F)
         && !this.isEntityInvulnerable()
         && (!this.hasUpgrade(MotorboatUpgrade.REINFORCED_HULL) || !source.isFireDamage())) {
         Entity direct = source.getSourceOfDamage();
         if (!(source instanceof EntityDamageSourceIndirect) || direct != this.riddenByEntity && (this.seat == null || direct != this.seat.riddenByEntity)) {
            this.hurtTicks = 10;
            this.damage = Math.min(241.0F, this.damage + Math.min(amount, 25.0F) * 10.0F);
            this.setBeenAttacked();
            boolean creative = direct instanceof EntityPlayer && ((EntityPlayer)direct).capabilities.isCreativeMode;
            if ((creative || this.damage > 40.0F) && (!this.hasUpgrade(MotorboatUpgrade.REINFORCED_HULL) || direct instanceof EntityPlayer)
               || this.damage > 240.0F) {
               this.publishPickup(direct instanceof EntityPlayer ? (EntityPlayer)direct : null, creative);
            }

            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private boolean publishPickup(EntityPlayer player, boolean creative) {
      if (!this.available()) {
         return false;
      } else if (player == null || player.worldObj == this.worldObj && MotorboatTransactions.begin(player)) {
         this.busy = true;

         try {
            if (creative) {
               this.finishRemoval();
               return true;
            } else {
               ItemStack packed = ItemMotorboat.fromState(this.state);
               String rule = this.worldObj.getGameRules().hasRule("doEntityDrops") ? "doEntityDrops" : "doTileDrops";
               if (!this.worldObj.getGameRules().getGameRuleBooleanValue(rule)) {
                  this.finishRemoval();
                  return true;
               } else {
                  if (player != null && !player.isDead) {
                     for (int i = 0; i < player.inventory.mainInventory.length; i++) {
                        if (player.inventory.mainInventory[i] == null) {
                           player.inventory.mainInventory[i] = packed;
                           this.finishRemoval();
                           player.inventory.markDirty();
                           return true;
                        }
                     }
                  }

                  ItemStack expected = packed.copy();
                  EntityItem dropped = new EntityItem(
                     this.worldObj,
                     player == null ? this.posX : player.posX,
                     player == null ? this.posY : player.posY,
                     player == null ? this.posZ : player.posZ,
                     packed
                  );
                  dropped.delayBeforeCanPickup = player == null ? 10 : 0;

                  boolean accepted;
                  try {
                     accepted = this.worldObj.spawnEntityInWorld(dropped);
                  } catch (RuntimeException var13) {
                     this.freezeForRecovery("boat pickup publication uncertain");
                     this.sealOutput(dropped);
                     return false;
                  }

                  if (!ItemStack.areItemStacksEqual(expected, dropped.getEntityItem())) {
                     this.freezeForRecovery("boat pickup payload changed during publication");
                     this.sealOutput(dropped);
                     return false;
                  } else if (accepted) {
                     this.finishRemoval();
                     return true;
                  } else {
                     return false;
                  }
               }
            }
         } finally {
            this.busy = false;
            if (player != null) {
               MotorboatTransactions.end(player);
            }
         }
      } else {
         return false;
      }
   }

   protected void fall(float distance) {
      if (this.worldObj != null && !this.worldObj.isRemote && distance > 3.0F) {
         this.publishPickup(null, false);
      }
   }

   private void finishRemoval() {
      this.removing = true;

      try {
         this.setDead();
      } finally {
         this.removing = false;
      }
   }

   private void sealOutput(EntityItem output) {
      ItemStack retained = ItemMotorboat.fromState(this.state);
      NBTTagCompound tag = retained.getTagCompound();
      ItemStack observed = output.getEntityItem();
      if (observed != null) {
         NBTTagCompound raw = new NBTTagCompound();
         observed.writeToNBT(raw);
         tag.setTag("uncertainPublishedStack", raw);
      }

      output.setEntityItemStack(retained);
   }

   public void setDead() {
      if (this.busy && !this.removing) {
         this.freezeForRecovery("entity removal reentered a transaction");
      } else {
         this.ejectPassengers();
         if (this.seat != null) {
            this.seat.setDead();
            this.seat = null;
         }

         super.setDead();
      }
   }

   public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch, int ticks) {
      if (MotorboatPhysics.finite(x)
         && MotorboatPhysics.finite(y)
         && MotorboatPhysics.finite(z)
         && MotorboatPhysics.finite(yaw)
         && MotorboatPhysics.finite(pitch)) {
         this.targetX = x;
         this.targetY = y;
         this.targetZ = z;
         this.targetYaw = yaw;
         this.targetPitch = pitch;
         this.interpolation = Math.max(1, Math.min(10, ticks + 2));
      }
   }

   private void animate() {
      this.previousPropeller = this.propeller;
      this.previousSteering = this.steering;
      int flags = this.controls();
      if (!this.emergency() && this.fuelAmount() >= this.fuelRate() && this.fuelRate() > 0) {
         if ((flags & 4) != 0) {
            this.propellerSpeed += (flags & 16) != 0 ? 10.0F : 5.5F;
         }

         if ((flags & 8) != 0) {
            this.propellerSpeed -= 5.5F;
         }
      }

      this.propeller = MotorboatPhysics.propellerAngle(this.propeller + this.propellerSpeed);
      this.propellerSpeed *= 0.9F;
      if (Math.abs(this.propellerSpeed) < 0.1F) {
         this.propellerSpeed = 0.0F;
      }

      if ((flags & 1) != 0) {
         this.steering = Math.min(1.0F, this.steering + 0.2F);
      }

      if ((flags & 2) != 0) {
         this.steering = Math.max(-1.0F, this.steering - 0.2F);
      }

      if ((flags & 3) == 0) {
         this.steering *= 0.7F;
         if (Math.abs(this.steering) < 0.01F) {
            this.steering = 0.0F;
         }
      }

      if (this.worldObj.isRemote && (flags & 4) != 0 && !this.emergency() && this.engineAudible()) {
         double fx = Math.sin(Math.toRadians(-this.rotationYaw));
         double fz = Math.cos(Math.toRadians(-this.rotationYaw));
         this.worldObj
            .spawnParticle("bubble", this.posX - fx * 0.8, this.posY + 0.05, this.posZ - fz * 0.8, -fx * 0.1, 0.0, -fz * 0.1);
         if ((flags & 16) != 0) {
            this.worldObj.spawnParticle("smoke", this.posX - fx * 0.9, this.posY + 0.45, this.posZ - fz * 0.9, 0.0, 0.03, 0.0);
         }
      }

      if (!this.worldObj.isRemote && this.emergency() && (flags & 15) != 0 && this.ticksExisted % 16 == 0) {
         this.worldObj.playSoundAtEntity(this, "liquid.swim", 0.2F, 1.0F);
      }
   }

   private void sync() {
      if (this.worldObj == null || !this.worldObj.isRemote) {
         this.dataWatcher.updateObject(20, this.state.upgradeMask());
         this.dataWatcher.updateObject(21, this.state.amount());
         this.dataWatcher.updateObject(22, flaxbeard.immersivepetroleum.common.fluids.FluidIds.of(this.state.fuel()));
         this.dataWatcher.updateObject(23, (byte)this.input);
         this.dataWatcher.updateObject(24, this.turn);
         this.dataWatcher.updateObject(25, (byte)(this.state.isQuarantined() ? 1 : 0));
         this.dataWatcher.updateObject(26, this.seat == null ? -1 : this.seat.getEntityId());
         this.dataWatcher.updateObject(27, this.riddenByEntity instanceof EntityPlayer ? this.riddenByEntity.getEntityId() : -1);
         this.dataWatcher.updateObject(28, MotorboatContent.fuels().rate(this.state.fuel()));
         this.dataWatcher.updateObject(29, (byte)(this.inLava ? 1 : 0));
      }
   }

   protected void writeEntityToNBT(NBTTagCompound tag) {
      tag.setTag("motorboat", (NBTBase)(this.invalidState == null ? this.state.write() : this.invalidState.copy()));
      if (this.invalidRuntime != null) {
         tag.setTag("motorboatRuntime", this.invalidRuntime.copy());
      } else {
         NBTTagCompound runtime = new NBTTagCompound();
         runtime.setInteger("schema", 1);
         runtime.setFloat("damage", this.damage);
         runtime.setInteger("hurtTicks", this.hurtTicks);
         runtime.setInteger("submerged", this.submerged);
         if (this.seatUuid != null) {
            runtime.setString("seat", this.seatUuid.toString());
         }

         tag.setTag("motorboatRuntime", runtime);
      }
   }

   protected void readEntityFromNBT(NBTTagCompound tag) {
      this.invalidState = null;
      this.invalidRuntime = null;
      this.seat = null;
      this.seatUuid = null;
      this.inputOwner = null;
      this.input = 0;
      this.sequence = -1;
      this.inputAge = 100;
      if (tag.hasKey("motorboat", 10)) {
         this.state = MotorboatState.read(tag.getCompoundTag("motorboat"));
      } else {
         this.invalidState = (NBTBase)(tag.hasKey("motorboat") ? tag.getTag("motorboat").copy() : new NBTTagCompound());
         this.state = new MotorboatState();
         this.state.quarantine("missing or invalid entity payload");
      }

      try {
         if (!tag.hasKey("motorboatRuntime", 10)) {
            throw new IllegalArgumentException("runtime compound");
         }

         NBTTagCompound runtime = tag.getCompoundTag("motorboatRuntime");
         if (!runtime.hasKey("schema", 3)
            || runtime.getInteger("schema") != 1
            || !runtime.hasKey("damage", 5)
            || !runtime.hasKey("hurtTicks", 3)
            || !runtime.hasKey("submerged", 3)) {
            throw new IllegalArgumentException("runtime schema");
         }

         this.damage = runtime.getFloat("damage");
         this.hurtTicks = runtime.getInteger("hurtTicks");
         this.submerged = runtime.getInteger("submerged");
         if (!MotorboatPhysics.finite(this.damage)
            || this.damage < 0.0F
            || this.hurtTicks < 0
            || this.hurtTicks > 10
            || this.submerged < 0
            || this.submerged > 1000000) {
            throw new IllegalArgumentException("runtime range");
         }

         if (runtime.hasKey("seat")) {
            if (!runtime.hasKey("seat", 8)) {
               throw new IllegalArgumentException("seat identity");
            }

            this.seatUuid = UUID.fromString(runtime.getString("seat"));
         }
      } catch (RuntimeException var3) {
         this.invalidRuntime = (NBTBase)(tag.hasKey("motorboatRuntime") ? tag.getTag("motorboatRuntime").copy() : new NBTTagCompound());
         this.state.quarantine("invalid entity runtime");
      }

      this.sync();
   }
}
