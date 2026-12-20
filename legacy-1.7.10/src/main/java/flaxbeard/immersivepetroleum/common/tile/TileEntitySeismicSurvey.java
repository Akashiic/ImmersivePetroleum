package flaxbeard.immersivepetroleum.common.tile;

import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.survey.PetroleumSurveyContent;
import flaxbeard.immersivepetroleum.common.survey.SurveyReport;
import flaxbeard.immersivepetroleum.common.survey.SurveyTickBudget;
import flaxbeard.immersivepetroleum.common.survey.SurveyWork;
import java.util.UUID;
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
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.WorldServer;

public final class TileEntitySeismicSurvey extends TileEntity {
   public static final int RECOIL_TICKS = 10;
   private int chamber;
   private int recoil;
   private int progress;
   private boolean pending;
   private boolean quarantined;
   private boolean deliveryUncertain;
   private boolean dispatching;
   private boolean packedPublished;
   private boolean packedUncertain;
   private boolean publishingPacked;
   private UUID pendingId;
   private int originX;
   private int originZ;
   private int originDimension;
   private SurveyReport report;
   private SurveyWork work;
   private NBTBase invalidState;
   private String failure = "";

   public boolean isMaster() {
      return this.worldObj != null && this.worldObj.getBlockMetadata(this.xCoord, this.yCoord, this.zCoord) == 0;
   }

   public TileEntitySeismicSurvey master() {
      if (this.worldObj == null) {
         return null;
      } else {
         int role = this.worldObj.getBlockMetadata(this.xCoord, this.yCoord, this.zCoord);
         if (role >= 0 && role <= 2 && this.worldObj.blockExists(this.xCoord, this.yCoord - role, this.zCoord)) {
            TileEntity tile = this.worldObj.getTileEntity(this.xCoord, this.yCoord - role, this.zCoord);
            return tile instanceof TileEntitySeismicSurvey
                  && this.worldObj.getBlockMetadata(this.xCoord, this.yCoord - role, this.zCoord) == 0
               ? (TileEntitySeismicSurvey)tile
               : null;
         } else {
            return null;
         }
      }
   }

   public boolean isPending() {
      return this.pending;
   }

   public boolean isQuarantined() {
      return this.quarantined;
   }

   public boolean isPackedPublished() {
      return this.packedPublished;
   }

   public int getChamber() {
      return this.chamber;
   }

   public int getRecoil() {
      return this.recoil;
   }

   public int getProgress() {
      return this.progress;
   }

   public SurveyReport getReport() {
      return this.report;
   }

   public String getFailure() {
      return this.failure;
   }

   public boolean interact(EntityPlayer player) {
      if (player != null
         && player.worldObj == this.worldObj
         && this.worldObj != null
         && !(player.getDistanceSq(this.xCoord + 0.5, this.yCoord + 0.5, this.zCoord + 0.5) > 64.0)) {
         TileEntitySeismicSurvey master = this.master();
         if (master == null) {
            return false;
         } else if (master != this) {
            return master.interact(player);
         } else if (this.worldObj.isRemote) {
            return true;
         } else if (this.dispatching) {
            return true;
         } else if (this.packedPublished || this.packedUncertain) {
            tell(player, "packed");
            return true;
         } else if (this.quarantined) {
            tell(player, "quarantined");
            return true;
         } else if (!this.pending && this.recoil <= 0) {
            ItemStack held = player.getCurrentEquippedItem();
            if (held == null) {
               if (this.report != null) {
                  return this.collect(player, true);
               } else if (this.chamber == 1 && !player.isSneaking()) {
                  if (!PetroleumConfig.enableSeismicSurvey) {
                     tell(player, "disabled");
                     return true;
                  } else {
                     this.chamber = 2;
                     this.recoil = 10;
                     this.pending = true;
                     this.pendingId = UUID.randomUUID();
                     this.originX = this.xCoord;
                     this.originZ = this.zCoord;
                     this.originDimension = this.worldObj.provider.dimensionId;
                     this.failure = "";
                     this.progress = 0;
                     this.work = null;
                     this.changed();
                     this.worldObj
                        .playSoundEffect(this.xCoord + 0.5, this.yCoord + 0.5, this.zCoord + 0.5, "random.explode", 0.6F, 0.65F);
                     this.worldObj.addBlockEvent(this.xCoord, this.yCoord, this.zCoord, this.getBlockType(), 1, 0);
                     return true;
                  }
               } else if (this.chamber != 0) {
                  return this.collect(player, false);
               } else {
                  tell(player, this.failure.isEmpty() ? "load" : "failed");
                  return true;
               }
            } else if (player.isSneaking() && this.chamber != 0) {
               return this.collect(player, false);
            } else if (!PetroleumSurveyContent.isBuckshot(held) || this.chamber != 0 || this.report != null) {
               tell(player, "load");
               return true;
            } else if (!PetroleumConfig.enableSeismicSurvey) {
               tell(player, "disabled");
               return true;
            } else {
               this.chamber = 1;
               if (!player.capabilities.isCreativeMode && --held.stackSize == 0) {
                  player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
               }

               player.inventory.markDirty();
               this.changed();
               tell(player, "armed");
               return true;
            }
         } else {
            player.addChatComponentMessage(new ChatComponentTranslation("survey.immersivepetroleum.busy", new Object[]{this.progress}));
            return true;
         }
      } else {
         return false;
      }
   }

   private boolean collect(EntityPlayer player, boolean collectReport) {
      ItemStack output;
      if (collectReport) {
         output = new ItemStack(PetroleumSurveyContent.ITEM_SURVEY_RESULT);
         NBTTagCompound tag = new NBTTagCompound();
         tag.setTag("immersivepetroleumSurvey", this.report.write());
         output.setTagCompound(tag);
      } else {
         output = PetroleumSurveyContent.ammunition(this.chamber == 2);
      }

      boolean room = false;

      for (ItemStack existing : player.inventory.mainInventory) {
         if (existing == null
            || existing.isItemEqual(output)
               && ItemStack.areItemStackTagsEqual(existing, output)
               && existing.stackSize < Math.min(existing.getMaxStackSize(), player.inventory.getInventoryStackLimit())) {
            room = true;
            break;
         }
      }

      if (!room) {
         tell(player, "inventory_full");
         return true;
      } else {
         this.dispatching = true;

         boolean var15;
         try {
            player.inventory.addItemStackToInventory(output);
            if (output.stackSize <= 0) {
               if (collectReport) {
                  this.report = null;
               } else {
                  this.chamber = 0;
               }

               player.inventory.markDirty();
               this.changed();
               return true;
            }

            tell(player, "inventory_full");
            var15 = true;
         } catch (RuntimeException var12) {
            this.deliveryUncertain = this.quarantined = true;
            this.failure = "inventory publication uncertain";
            this.changed();
            return true;
         } finally {
            this.dispatching = false;
         }

         return var15;
      }
   }

   private static void tell(EntityPlayer player, String key) {
      player.addChatComponentMessage(new ChatComponentTranslation("survey.immersivepetroleum." + key, new Object[0]));
   }

   public void updateEntity() {
      if (this.isMaster()) {
         if (this.worldObj.isRemote) {
            if (this.recoil > 0) {
               this.recoil--;
            }
         } else if (!this.dispatching && !this.quarantined && !this.packedPublished && !this.packedUncertain) {
            if (this.recoil > 0) {
               this.recoil--;
               this.persistOwnerChunk();
            }

            if (this.pending && PetroleumConfig.enableSeismicSurvey) {
               if (this.xCoord == this.originX
                  && this.zCoord == this.originZ
                  && this.worldObj.provider.dimensionId == this.originDimension) {
                  for (int i = 0; i < 3; i++) {
                     if (!this.worldObj.blockExists(this.xCoord, this.yCoord + i, this.zCoord)
                        || this.worldObj.getBlock(this.xCoord, this.yCoord + i, this.zCoord)
                           != PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY
                        || this.worldObj.getBlockMetadata(this.xCoord, this.yCoord + i, this.zCoord) != i) {
                        return;
                     }
                  }

                  if (this.worldObj instanceof WorldServer) {
                     if (SurveyTickBudget.tryAcquire((WorldServer)this.worldObj)) {
                        if (this.work == null) {
                           this.work = new SurveyWork((WorldServer)this.worldObj, this.originX, this.originZ, this.pendingId);
                        }

                        this.work.advance();
                        this.progress = this.work.getProgress();
                        if (this.work.isDone()) {
                           this.report = this.work.getReport();
                           this.failure = this.work.getFailure() == null ? "" : this.work.getFailure();
                           if (this.failure.length() > 256) {
                              this.failure = this.failure.substring(0, 256);
                           }

                           this.pending = false;
                           this.work = null;
                           this.changed();
                        } else if (this.worldObj.getTotalWorldTime() % 20L == 0L) {
                           this.changed();
                        }
                     }
                  }
               } else {
                  this.pending = false;
                  this.work = null;
                  this.failure = "instrument moved during survey";
                  this.changed();
               }
            }
         }
      }
   }

   private void changed() {
      this.persistOwnerChunk();
      if (this.worldObj != null && !this.worldObj.isRemote) {
         this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
      }
   }

   private void persistOwnerChunk() {
      if (this.worldObj != null && !this.worldObj.isRemote) {
         this.worldObj.markTileEntityChunkModified(this.xCoord, this.yCoord, this.zCoord, this);
      }
   }

   public NBTTagCompound writeState() {
      if (this.invalidState instanceof NBTTagCompound) {
         return (NBTTagCompound)this.invalidState.copy();
      } else {
         NBTTagCompound tag = new NBTTagCompound();
         tag.setInteger("schema", 1);
         tag.setInteger("chamber", this.chamber);
         tag.setInteger("recoil", this.recoil);
         tag.setBoolean("pending", this.pending);
         tag.setBoolean("deliveryUncertain", this.deliveryUncertain);
         tag.setString("failure", this.failure);
         if (this.invalidState != null) {
            tag.setTag("invalid", this.invalidState.copy());
         }

         if (this.pending) {
            tag.setLong("idMost", this.pendingId.getMostSignificantBits());
            tag.setLong("idLeast", this.pendingId.getLeastSignificantBits());
            tag.setInteger("originX", this.originX);
            tag.setInteger("originZ", this.originZ);
            tag.setInteger("originDimension", this.originDimension);
         }

         if (this.report != null) {
            tag.setTag("report", this.report.write());
         }

         return tag;
      }
   }

   public ItemStack createPackedStack() {
      ItemStack stack = new ItemStack(PetroleumSurveyContent.BLOCK_SEISMIC_SURVEY);
      NBTTagCompound tag = new NBTTagCompound();
      tag.setTag("seismicState", this.writeState());
      stack.setTagCompound(tag);
      return stack;
   }

   public boolean preparePlayerBreak(EntityPlayer player) {
      if (this.worldObj == null || this.worldObj.isRemote) {
         return true;
      } else if (this.packedUncertain || this.publishingPacked || this.dispatching) {
         return false;
      } else if (this.packedPublished) {
         return true;
      } else if ((player == null || !player.capabilities.isCreativeMode) && this.worldObj.getGameRules().getGameRuleBooleanValue("doTileDrops")) {
         this.publishingPacked = this.dispatching = true;

         boolean ex;
         try {
            if (this.worldObj
               .spawnEntityInWorld(
                  new EntityItem(this.worldObj, this.xCoord + 0.5, this.yCoord + 0.5, this.zCoord + 0.5, this.createPackedStack())
               )) {
               this.packedPublished = true;
               this.changed();
               return true;
            }

            ex = false;
         } catch (RuntimeException var7) {
            this.packedUncertain = this.quarantined = true;
            this.failure = "packed item publication uncertain";
            this.changed();
            return false;
         } finally {
            this.publishingPacked = this.dispatching = false;
         }

         return ex;
      } else {
         this.packedPublished = true;
         this.changed();
         return true;
      }
   }

   public void readState(NBTBase raw) {
      this.invalidState = null;
      this.quarantined = false;
      this.work = null;
      this.pending = false;
      this.report = null;
      this.chamber = this.recoil = this.progress = 0;

      try {
         if (!(raw instanceof NBTTagCompound)) {
            throw new IllegalArgumentException("survey state missing/invalid");
         }

         NBTTagCompound tag = (NBTTagCompound)raw;
         SurveyReport.require(tag, "schema", 3);
         SurveyReport.require(tag, "chamber", 3);
         SurveyReport.require(tag, "recoil", 3);
         SurveyReport.requireBoolean(tag, "pending");
         SurveyReport.requireBoolean(tag, "deliveryUncertain");
         SurveyReport.require(tag, "failure", 8);
         if (tag.getInteger("schema") != 1 || tag.hasKey("invalid")) {
            throw new IllegalArgumentException("unsupported survey state");
         }

         int nextChamber = tag.getInteger("chamber");
         int nextRecoil = tag.getInteger("recoil");
         if (nextChamber < 0 || nextChamber > 2 || nextRecoil < 0 || nextRecoil > 10 || tag.getString("failure").length() > 256) {
            throw new IllegalArgumentException("survey state bounds");
         }

         boolean nextPending = tag.getBoolean("pending");
         if (nextPending) {
            if (nextChamber != 2 || tag.hasKey("report")) {
               throw new IllegalArgumentException("pending survey ownership");
            }

            SurveyReport.require(tag, "idMost", 4);
            SurveyReport.require(tag, "idLeast", 4);
            SurveyReport.require(tag, "originX", 3);
            SurveyReport.require(tag, "originZ", 3);
            SurveyReport.require(tag, "originDimension", 3);
            this.pendingId = new UUID(tag.getLong("idMost"), tag.getLong("idLeast"));
            this.originX = tag.getInteger("originX");
            this.originZ = tag.getInteger("originZ");
            this.originDimension = tag.getInteger("originDimension");
            SurveyReport.reservoir(this.originX, this.originZ, this.originDimension, this.pendingId, "water", 0L, 0L, 0, false);
         }

         if (tag.hasKey("report")) {
            SurveyReport.require(tag, "report", 10);
            this.report = SurveyReport.read(tag.getCompoundTag("report"));
         }

         this.chamber = nextChamber;
         this.recoil = nextRecoil;
         this.pending = nextPending;
         this.failure = tag.getString("failure");
         this.deliveryUncertain = tag.getBoolean("deliveryUncertain");
         this.quarantined = this.deliveryUncertain;
      } catch (RuntimeException var6) {
         this.invalidState = (NBTBase)(raw == null ? new NBTTagCompound() : raw.copy());
         this.quarantined = true;
         this.pending = false;
         this.report = null;
         this.failure = "invalid persisted survey";
      }
   }

   public void writeToNBT(NBTTagCompound tag) {
      super.writeToNBT(tag);
      tag.setTag("surveyState", this.writeState());
      tag.setBoolean("packedPublished", this.packedPublished);
      tag.setBoolean("packedUncertain", this.packedUncertain);
   }

   public void readFromNBT(NBTTagCompound tag) {
      super.readFromNBT(tag);
      this.readState(tag.getTag("surveyState"));

      try {
         SurveyReport.requireBoolean(tag, "packedPublished");
         SurveyReport.requireBoolean(tag, "packedUncertain");
         this.packedPublished = tag.getBoolean("packedPublished");
         this.packedUncertain = tag.getBoolean("packedUncertain");
         if (this.packedUncertain) {
            this.quarantined = true;
         }
      } catch (RuntimeException var3) {
         this.packedUncertain = this.quarantined = true;
      }
   }

   public Packet getDescriptionPacket() {
      NBTTagCompound tag = new NBTTagCompound();
      tag.setInteger("chamber", this.chamber);
      tag.setInteger("recoil", this.recoil);
      tag.setInteger("progress", this.progress);
      tag.setBoolean("pending", this.pending);
      tag.setBoolean("quarantined", this.quarantined);
      tag.setBoolean("ready", this.report != null);
      return new S35PacketUpdateTileEntity(this.xCoord, this.yCoord, this.zCoord, 0, tag);
   }

   public void onDataPacket(NetworkManager network, S35PacketUpdateTileEntity packet) {
      NBTTagCompound tag = packet.func_148857_g();
      this.chamber = Math.max(0, Math.min(2, tag.getInteger("chamber")));
      this.recoil = Math.max(0, Math.min(10, tag.getInteger("recoil")));
      this.progress = Math.max(0, Math.min(100, tag.getInteger("progress")));
      this.pending = tag.getBoolean("pending");
      this.quarantined = tag.getBoolean("quarantined");
   }

   public boolean receiveClientEvent(int id, int value) {
      if (id != 1) {
         return super.receiveClientEvent(id, value);
      } else {
         this.recoil = 10;
         if (this.worldObj != null && this.worldObj.isRemote) {
            for (int i = 0; i < 16; i++) {
               double angle = i * Math.PI / 8.0;
               this.worldObj
                  .spawnParticle(
                     "smoke",
                     this.xCoord + 0.5 + 0.4 * Math.cos(angle),
                     this.yCoord + 0.2,
                     this.zCoord + 0.5 + 0.4 * Math.sin(angle),
                     0.04 * Math.cos(angle),
                     0.025,
                     0.04 * Math.sin(angle)
                  );
            }
         }

         return true;
      }
   }

   public AxisAlignedBB getRenderBoundingBox() {
      return AxisAlignedBB.getBoundingBox(
         this.xCoord, this.yCoord, this.zCoord, this.xCoord + 1, this.yCoord + 3, this.zCoord + 1
      );
   }

   public void onChunkUnload() {
      this.work = null;
      super.onChunkUnload();
   }

   public void invalidate() {
      this.work = null;
      super.invalidate();
   }
}
