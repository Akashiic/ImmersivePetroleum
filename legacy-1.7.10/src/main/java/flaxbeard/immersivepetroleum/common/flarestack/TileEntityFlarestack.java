package flaxbeard.immersivepetroleum.common.flarestack;

import blusunrize.immersiveengineering.common.blocks.IEBlockInterfaces.IBlockOverlayText;
import flaxbeard.immersivepetroleum.client.flarestack.FlarestackClient;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;

public final class TileEntityFlarestack extends TileEntity implements IFluidHandler, IBlockOverlayText {
   private static final DamageSource FLARE_DAMAGE = new DamageSource("immersivepetroleum.flarestack");
   private FlarestackState state = new FlarestackState();
   private NBTBase invalidState;
   private NBTTagCompound invalidEnvelope;
   private boolean published;
   private boolean publicationUncertain;
   private boolean quarantined;
   private String reason = "";
   private transient boolean busy;
   private boolean placing;
   private transient long tickStamp = Long.MIN_VALUE;
   private transient int lastDescription = Integer.MIN_VALUE;

   public int getAmount() {
      return this.state.getAmount();
   }

   public int getDrained() {
      return this.state.getDrained();
   }

   public boolean isInverted() {
      return this.state.isInverted();
   }

   public boolean isActive() {
      return this.state.isActive() && !this.isQuarantined() && !this.published;
   }

   public boolean isQuarantined() {
      return this.quarantined || this.invalidState != null || this.invalidEnvelope != null || this.publicationUncertain;
   }

   public boolean isBusy() {
      return this.busy || this.placing;
   }

   public boolean isPublished() {
      return this.published;
   }

   public String getReason() {
      return this.reason;
   }

   private boolean owned() {
      return this.worldObj != null
         && !this.isInvalid()
         && this.worldObj.blockExists(this.xCoord, this.yCoord, this.zCoord)
         && this.worldObj.getTileEntity(this.xCoord, this.yCoord, this.zCoord) == this
         && this.worldObj.getBlock(this.xCoord, this.yCoord, this.zCoord) == PetroleumFlarestackContent.BLOCK_FLARESTACK
         && this.worldObj.getBlockMetadata(this.xCoord, this.yCoord, this.zCoord) == 0;
   }

   public boolean complete() {
      return this.owned()
         && this.worldObj.blockExists(this.xCoord, this.yCoord + 1, this.zCoord)
         && this.worldObj.getBlock(this.xCoord, this.yCoord + 1, this.zCoord) == PetroleumFlarestackContent.BLOCK_FLARESTACK
         && this.worldObj.getBlockMetadata(this.xCoord, this.yCoord + 1, this.zCoord) == 1
         && this.worldObj.getTileEntity(this.xCoord, this.yCoord + 1, this.zCoord) == null;
   }

   private boolean usable() {
      return this.complete()
         && !this.worldObj.isRemote
         && !this.isBusy()
         && !this.published
         && !this.isQuarantined()
         && PetroleumConfig.enableFlarestack;
   }

   public boolean near(EntityPlayer player) {
      return this.owned()
         && player != null
         && player.worldObj == this.worldObj
         && player.getDistanceSq(this.xCoord + 0.5, this.yCoord + 1, this.zCoord + 0.5) <= 64.0;
   }

   public boolean invert(EntityPlayer player) {
      if (this.usable() && this.near(player)) {
         this.state.invert();
         this.changed();
         return true;
      } else {
         return false;
      }
   }

   void beginPlacement() {
      this.placing = true;
   }

   void endPlacement() {
      this.placing = false;
      this.markDirty();
   }

   void cancelPlacement() {
      this.published = true;
      this.placing = false;
      this.markDirty();
   }

   public void quarantine(String why) {
      this.quarantined = true;
      this.reason = why == null ? "unknown" : why;
      if (this.reason.length() > 512) {
         this.reason = this.reason.substring(0, 512);
      }

      this.markDirty();
   }

   private void changed() {
      this.markDirty();
      if (this.worldObj != null && !this.worldObj.isRemote) {
         this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
      }
   }

   public void updateEntity() {
      if (this.worldObj != null) {
         if (this.worldObj.isRemote) {
            FlarestackClient.tick(this);
         } else {
            long now = this.worldObj.getTotalWorldTime();
            if (this.tickStamp != now && !this.isBusy()) {
               this.tickStamp = now;
               if (this.owned() && !this.published) {
                  this.busy = true;

                  try {
                     long before = this.state.getRevision();
                     boolean enabled = this.complete() && !this.isQuarantined() && PetroleumConfig.enableFlarestack;
                     if (enabled) {
                        for (int dx = -2; dx <= 2; dx++) {
                           for (int dz = -2; dz <= 2; dz++) {
                              if (Math.abs(dx) + Math.abs(dz) <= 2
                                 && !this.worldObj.blockExists(this.xCoord + dx, this.yCoord, this.zCoord + dz)) {
                                 enabled = false;
                              }
                           }
                        }
                     }

                     int signal = enabled ? this.worldObj.getStrongestIndirectPower(this.xCoord, this.yCoord, this.zCoord) : 0;
                     int consumed = this.state.tick(signal, enabled);
                     if (before != this.state.getRevision()) {
                        this.markDirty();
                     }

                     if (consumed > 0 && now % 10L == 0L) {
                        this.harmNearby(consumed);
                     }

                     int description = this.state.getAmount() << 10
                        | this.state.getDrained() << 2
                        | (this.isActive() ? 2 : 0)
                        | (this.state.isInverted() ? 1 : 0);
                     if (description != this.lastDescription) {
                        this.lastDescription = description;
                        this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
                     }
                  } catch (RuntimeException var12) {
                     this.quarantine("flare tick callback failed: " + var12.toString());
                  } finally {
                     this.busy = false;
                  }
               }
            }
         }
      }
   }

   private void harmNearby(int consumed) {
      for (Object raw : this.worldObj
         .getEntitiesWithinAABB(
            Entity.class,
            AxisAlignedBB.getBoundingBox(
               this.xCoord - 1,
               this.yCoord - 1,
               this.zCoord - 1,
               this.xCoord + 2,
               this.yCoord + 2,
               this.zCoord + 2
            )
         )) {
         if (!this.owned() || this.isQuarantined() || this.published) {
            return;
         }

         Entity entity = (Entity)raw;
         if (!entity.isDead && !entity.isImmuneToFire()) {
            entity.setFire(1);
            entity.attackEntityFrom(FLARE_DAMAGE, 6.0F * (consumed / 250.0F));
         }
      }
   }

   private static boolean port(ForgeDirection side) {
      return side == null || side == ForgeDirection.UNKNOWN || side == ForgeDirection.DOWN;
   }

   public FluidStack fluid() {
      Fluid fluid = FluidRegistry.getFluid(this.state.getFluid());
      if (fluid != null && this.state.getAmount() != 0) {
         FluidStack copy = new FluidStack(fluid, this.state.getAmount());
         copy.tag = this.state.getFluidTag();
         return copy;
      } else {
         return null;
      }
   }

   public int fill(ForgeDirection side, FluidStack offered, boolean execute) {
      if (port(side) && this.usable() && offered != null && offered.amount > 0) {
         this.busy = true;

         int var9;
         try {
            Fluid fluid = offered.getFluid();
            if (!FlarestackFuels.accepts(fluid)) {
               return 0;
            }

            String name = fluid.getName();
            int amount = offered.amount;
            NBTTagCompound tag = offered.tag == null ? null : (NBTTagCompound)offered.tag.copy();
            if (!this.complete() || this.published || this.isQuarantined()) {
               return 0;
            }

            int accepted = this.state.fill(name, tag, amount, execute);
            if (execute && accepted > 0) {
               this.changed();
            }

            var9 = accepted;
         } finally {
            this.busy = false;
         }

         return var9;
      } else {
         return 0;
      }
   }

   public FluidStack drain(ForgeDirection side, FluidStack requested, boolean execute) {
      if (requested != null && port(side) && this.usable()) {
         this.busy = true;

         Object var5;
         try {
            FluidStack current = this.fluid();
            if (current != null && current.isFluidEqual(requested) && this.complete() && !this.published && !this.isQuarantined()) {
               return this.drainInternal(current, requested.amount, execute);
            }

            var5 = null;
         } finally {
            this.busy = false;
         }

         return (FluidStack)var5;
      } else {
         return null;
      }
   }

   public FluidStack drain(ForgeDirection side, int requested, boolean execute) {
      if (port(side) && this.usable() && requested > 0) {
         this.busy = true;

         Object var5;
         try {
            FluidStack result = this.fluid();
            if (result != null && this.complete() && !this.published && !this.isQuarantined()) {
               return this.drainInternal(result, requested, execute);
            }

            var5 = null;
         } finally {
            this.busy = false;
         }

         return (FluidStack)var5;
      } else {
         return null;
      }
   }

   private FluidStack drainInternal(FluidStack result, int amount, boolean execute) {
      result.amount = this.state.drain(amount, execute);
      if (execute && result.amount > 0) {
         this.changed();
      }

      return result.amount > 0 ? result : null;
   }

   public boolean canFill(ForgeDirection side, Fluid fluid) {
      return port(side) && this.usable() && FlarestackFuels.accepts(fluid) && (this.state.getAmount() == 0 || this.state.getFluid().equals(fluid.getName()));
   }

   public boolean canDrain(ForgeDirection side, Fluid fluid) {
      return port(side) && this.usable() && fluid != null && this.state.getFluid().equals(fluid.getName());
   }

   public FluidTankInfo[] getTankInfo(ForgeDirection side) {
      return port(side) && this.complete() && !this.isBusy() && !this.published && !this.isQuarantined()
         ? new FluidTankInfo[]{new FluidTankInfo(this.fluid(), 250)}
         : new FluidTankInfo[0];
   }

   public ItemStack packedStack() {
      ItemStack item = new ItemStack(PetroleumFlarestackContent.BLOCK_FLARESTACK);
      NBTTagCompound n = new NBTTagCompound();
      n.setTag("flarestack", (NBTBase)(this.invalidState == null ? this.state.write() : this.invalidState.copy()));
      if (this.invalidEnvelope != null) {
         n.setTag("invalidEnvelope", this.invalidEnvelope.copy());
      }

      n.setBoolean("quarantined", this.isQuarantined());
      n.setString("reason", this.reason);
      item.setTagCompound(n);
      return item;
   }

   public void readPacked(ItemStack item) {
      if (item.hasTagCompound()) {
         NBTTagCompound n = item.getTagCompound();
         this.invalidEnvelope = null;

         try {
            FlarestackState.strictKeys(n, "flarestack", "invalidEnvelope", "quarantined", "reason");
            if (n.hasKey("invalidEnvelope")) {
               if (!n.hasKey("invalidEnvelope", 10)) {
                  throw new IllegalArgumentException("invalid envelope type");
               }

               this.invalidEnvelope = (NBTTagCompound)n.getCompoundTag("invalidEnvelope").copy();
            }

            if (n.hasKey("flarestack")) {
               this.readState(n.getTag("flarestack"));
            } else if (this.invalidEnvelope == null) {
               throw new IllegalArgumentException("missing packed flarestack state");
            }

            if (n.hasKey("quarantined")) {
               this.quarantined = this.quarantined | FlarestackState.bool(n, "quarantined");
            }

            if (n.hasKey("reason") && (!n.hasKey("reason", 8) || n.getString("reason").length() > 512)) {
               throw new IllegalArgumentException("reason");
            }

            this.reason = n.getString("reason");
            if (this.invalidEnvelope != null) {
               this.quarantine("preserved invalid packed envelope");
            }
         } catch (RuntimeException var4) {
            if (this.invalidEnvelope == null) {
               this.invalidEnvelope = (NBTTagCompound)n.copy();
            }

            this.quarantine("invalid packed envelope");
         }
      }
   }

   private void readState(NBTBase raw) {
      this.state = new FlarestackState();
      this.invalidState = null;

      try {
         if (!(raw instanceof NBTTagCompound)) {
            throw new IllegalArgumentException("state type");
         }

         this.state = FlarestackState.read((NBTTagCompound)raw);
         if (this.state.getAmount() > 0 && FluidRegistry.getFluid(this.state.getFluid()) == null) {
            throw new IllegalArgumentException("fluid unavailable");
         }
      } catch (RuntimeException var3) {
         this.invalidState = (NBTBase)(raw == null ? new NBTTagCompound() : raw.copy());
         this.quarantined = true;
         this.reason = "invalid flarestack state";
      }
   }

   public boolean prepareBreak(EntityPlayer player) {
      if (this.worldObj == null || this.worldObj.isRemote) {
         return true;
      } else if (this.isBusy() || this.publicationUncertain) {
         return false;
      } else if (this.published) {
         return true;
      } else if (this.owned() && (player == null || this.near(player))) {
         if ((player == null || !player.capabilities.isCreativeMode) && this.worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops")) {
            this.busy = true;

            boolean var9;
            try {
               EntityItem drop = new EntityItem(
                  this.worldObj, this.xCoord + 0.5, this.yCoord + 0.5, this.zCoord + 0.5, this.packedStack()
               );
               if (this.worldObj.spawnEntityInWorld(drop)) {
                  this.published = true;
                  this.changed();
                  return true;
               }

               var9 = false;
            } catch (RuntimeException var7) {
               this.publicationUncertain = true;
               this.quarantine("packed publication uncertain");
               return false;
            } finally {
               this.busy = false;
            }

            return var9;
         } else {
            this.published = true;
            this.changed();
            return true;
         }
      } else {
         return false;
      }
   }

   public boolean removeColumn() {
      if (this.published && this.worldObj != null && !this.worldObj.isRemote && !this.isBusy()) {
         this.busy = true;

         boolean var1;
         try {
            if (this.worldObj.blockExists(this.xCoord, this.yCoord + 1, this.zCoord)
               && this.worldObj.getBlock(this.xCoord, this.yCoord + 1, this.zCoord)
                  == PetroleumFlarestackContent.BLOCK_FLARESTACK
               && this.worldObj.getBlockMetadata(this.xCoord, this.yCoord + 1, this.zCoord) == 1) {
               this.worldObj.setBlockToAir(this.xCoord, this.yCoord + 1, this.zCoord);
            }

            var1 = this.worldObj.getBlock(this.xCoord, this.yCoord, this.zCoord)
                  != PetroleumFlarestackContent.BLOCK_FLARESTACK
               || this.worldObj.setBlockToAir(this.xCoord, this.yCoord, this.zCoord);
         } finally {
            this.busy = false;
         }

         return var1;
      } else {
         return false;
      }
   }

   public void invalidate() {
      if (this.busy && !this.published) {
         this.quarantine("removal during flare callback");
      }

      super.invalidate();
   }

   public void writeToNBT(NBTTagCompound n) {
      super.writeToNBT(n);
      n.setTag("flareState", (NBTBase)(this.invalidState == null ? this.state.write() : this.invalidState.copy()));
      n.setBoolean("placementPending", this.placing);
      n.setBoolean("published", this.published);
      n.setBoolean("publicationUncertain", this.publicationUncertain);
      n.setBoolean("quarantined", this.quarantined);
      n.setString("reason", this.reason);
      if (this.invalidEnvelope != null) {
         n.setTag("invalidEnvelope", this.invalidEnvelope.copy());
      }
   }

   public void readFromNBT(NBTTagCompound n) {
      super.readFromNBT(n);
      this.placing = false;
      this.quarantined = false;
      this.reason = "";
      this.invalidEnvelope = null;
      if (n.hasKey("invalidEnvelope", 10)) {
         this.invalidEnvelope = (NBTTagCompound)n.getCompoundTag("invalidEnvelope").copy();
      }

      this.readState(n.getTag("flareState"));

      try {
         FlarestackState.strictKeys(
            n, "id", "x", "y", "z", "flareState", "placementPending", "published", "publicationUncertain", "quarantined", "reason", "invalidEnvelope"
         );
         if (n.hasKey("id") && !n.hasKey("id", 8)
            || n.hasKey("x") && !n.hasKey("x", 3)
            || n.hasKey("y") && !n.hasKey("y", 3)
            || n.hasKey("z") && !n.hasKey("z", 3)) {
            throw new IllegalArgumentException("vanilla tile envelope types");
         }

         if (n.hasKey("invalidEnvelope") && !n.hasKey("invalidEnvelope", 10)) {
            throw new IllegalArgumentException("invalid envelope type");
         }

         if (this.invalidEnvelope != null) {
            throw new IllegalArgumentException("preserved invalid envelope");
         }

         if (n.hasKey("placementPending")) {
            this.placing = FlarestackState.bool(n, "placementPending");
         }

         this.published = FlarestackState.bool(n, "published");
         this.publicationUncertain = FlarestackState.bool(n, "publicationUncertain");
         this.quarantined = this.quarantined | FlarestackState.bool(n, "quarantined");
         if (!n.hasKey("reason", 8) || n.getString("reason").length() > 512) {
            throw new IllegalArgumentException("reason");
         }

         this.reason = n.getString("reason");
      } catch (RuntimeException var3) {
         if (this.invalidEnvelope == null) {
            this.invalidEnvelope = (NBTTagCompound)n.copy();
         }

         this.quarantined = true;
         this.publicationUncertain = true;
         this.reason = "invalid flarestack envelope";
      }

      this.tickStamp = Long.MIN_VALUE;
      this.lastDescription = Integer.MIN_VALUE;
   }

   public Packet getDescriptionPacket() {
      NBTTagCompound n = new NBTTagCompound();
      n.setTag("state", this.state.write());
      n.setBoolean("quarantined", this.isQuarantined());
      n.setBoolean("published", this.published);
      return new S35PacketUpdateTileEntity(this.xCoord, this.yCoord, this.zCoord, 0, n);
   }

   public void onDataPacket(NetworkManager network, S35PacketUpdateTileEntity packet) {
      if (this.worldObj != null && this.worldObj.isRemote) {
         NBTTagCompound n = packet.func_148857_g();

         try {
            this.state = FlarestackState.read(n.getCompoundTag("state"));
            this.quarantined = FlarestackState.bool(n, "quarantined");
            this.published = FlarestackState.bool(n, "published");
         } catch (RuntimeException var5) {
            this.quarantined = true;
         }
      }
   }

   public AxisAlignedBB getRenderBoundingBox() {
      return AxisAlignedBB.getBoundingBox(
         this.xCoord - 1, this.yCoord - 1, this.zCoord - 1, this.xCoord + 2, this.yCoord + 3, this.zCoord + 2
      );
   }

   public String[] getOverlayText(EntityPlayer player, MovingObjectPosition hit, boolean hammer) {
      return new String[]{
         this.getAmount() + " / 250 mB",
         StatCollector.translateToLocal("flarestack.immersivepetroleum." + (this.isQuarantined() ? "quarantined" : (this.isActive() ? "active" : "idle"))),
         StatCollector.translateToLocal("flarestack.immersivepetroleum." + (this.isInverted() ? "inverted" : "normal"))
      };
   }

   public boolean useNixieFont(EntityPlayer player, MovingObjectPosition hit) {
      return false;
   }
}
