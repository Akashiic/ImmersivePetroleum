package flaxbeard.immersivepetroleum.common.multiblock;

import blusunrize.immersiveengineering.api.MultiblockHandler.IMultiblock;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackMaterials;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityPumpjack;
import flaxbeard.immersivepetroleum.common.compat.ie.IEParts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

public final class MultiblockPumpjack implements IMultiblock {
   public static final MultiblockPumpjack INSTANCE = new MultiblockPumpjack();
   private ItemStack[][][] manual;
   private ItemStack[] totalMaterials;

   private MultiblockPumpjack() {
   }

   public String getUniqueName() {
      return "IP:Pumpjack";
   }

   public boolean isBlockTrigger(Block block, int meta) {
      return block == PumpjackMaterials.getBlock(PumpjackStructure.Component.HEAVY_ENGINEERING)
         && meta == PumpjackMaterials.getMeta(PumpjackStructure.Component.HEAVY_ENGINEERING);
   }

   public boolean createStructure(World world, int x, int y, int z, int side, EntityPlayer player) {
      if (world == null) {
         return false;
      } else {
         List<MultiblockPumpjack.Candidate> matches = this.findCandidates(world, x, y, z);
         if (matches.size() != 1) {
            if (!world.isRemote && matches.size() > 1) {
               ImmersivePetroleum.logger.warn("Pumpjack formation at {},{},{} is ambiguous across {} orientations", new Object[]{x, y, z, matches.size()});
            }

            return false;
         } else {
            if (world.isRemote) {
               return true;
            }
            boolean formed = this.formTransactional(world, matches.get(0));
            if (formed) {
               flaxbeard.immersivepetroleum.common.achievements.PetroleumAchievements.grant(player, "mb_pumpjack");
            }
            return formed;
         }
      }
   }

   private List<MultiblockPumpjack.Candidate> findCandidates(World world, int triggerX, int triggerY, int triggerZ) {
      List<MultiblockPumpjack.Candidate> matches = new ArrayList<>();
      ForgeDirection[] facings = new ForgeDirection[]{ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.WEST};

      for (ForgeDirection facing : facings) {
         PumpjackStructure.WorldPos master = PumpjackStructure.masterFromTrigger(triggerX, triggerY, triggerZ, facing);

         for (boolean mirrored : new boolean[]{false, true}) {
            MultiblockPumpjack.Candidate candidate = new MultiblockPumpjack.Candidate(master, facing, mirrored);
            if (this.matchesStructure(world, candidate)) {
               matches.add(candidate);
            }
         }
      }

      return matches;
   }

   private boolean matchesStructure(World world, MultiblockPumpjack.Candidate candidate) {
      for (PumpjackStructure.Entry entry : PumpjackStructure.getEntries()) {
         PumpjackStructure.WorldPos pos = PumpjackStructure.toWorld(
            candidate.master.x, candidate.master.y, candidate.master.z, candidate.facing, candidate.mirrored, entry.getPos()
         );
         if (!world.blockExists(pos.x, pos.y, pos.z)) {
            return false;
         }

         if (!PumpjackMaterials.matches(world, pos, entry.getComponent())) {
            return false;
         }
      }

      return true;
   }

   private boolean formTransactional(World world, MultiblockPumpjack.Candidate candidate) {
      List<MultiblockPumpjack.Snapshot> snapshots = this.capture(world, candidate);
      if (snapshots != null && snapshots.size() == PumpjackStructure.getEntries().size()) {
         List<MultiblockPumpjack.Snapshot> committed = new ArrayList<>(snapshots.size());

         try {
            for (MultiblockPumpjack.Snapshot snapshot : snapshots) {
               if (!world.blockExists(snapshot.world.x, snapshot.world.y, snapshot.world.z)
                  || !PumpjackMaterials.matches(world, snapshot.world, snapshot.entry.getComponent())) {
                  throw new IllegalStateException("template changed during formation at " + snapshot.world);
               }

               boolean changed = world.setBlock(snapshot.world.x, snapshot.world.y, snapshot.world.z, PetroleumBlocks.PUMPJACK_MULTIBLOCK, 0, 2);
               if (!changed) {
                  throw new IllegalStateException("setBlock rejected " + snapshot.world);
               }

               committed.add(snapshot);
               TileEntity tile = world.getTileEntity(snapshot.world.x, snapshot.world.y, snapshot.world.z);
               if (!(tile instanceof TileEntityPumpjack)) {
                  throw new IllegalStateException("formed Pumpjack TileEntity missing at " + snapshot.world);
               }

               ((TileEntityPumpjack)tile)
                  .configureFormed(
                     snapshot.entry, candidate.master.x, candidate.master.y, candidate.master.z, candidate.facing, candidate.mirrored, snapshot.originalTileNbt
                  );
            }
         } catch (RuntimeException var9) {
            this.rollbackFormation(world, committed);
            ImmersivePetroleum.logger
               .error("Pumpjack formation rollback at {},{},{}: {}", new Object[]{candidate.master.x, candidate.master.y, candidate.master.z, var9.toString()});
            return false;
         }

         this.publishFormation(world, snapshots);
         return true;
      } else {
         return false;
      }
   }

   private List<MultiblockPumpjack.Snapshot> capture(World world, MultiblockPumpjack.Candidate candidate) {
      List<MultiblockPumpjack.Snapshot> snapshots = new ArrayList<>(32);

      for (PumpjackStructure.Entry entry : PumpjackStructure.getEntries()) {
         PumpjackStructure.WorldPos pos = PumpjackStructure.toWorld(
            candidate.master.x, candidate.master.y, candidate.master.z, candidate.facing, candidate.mirrored, entry.getPos()
         );
         if (!PumpjackMaterials.matches(world, pos, entry.getComponent())) {
            return null;
         }

         TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
         NBTTagCompound tileNbt = null;
         if (tile != null) {
            tileNbt = new NBTTagCompound();
            tile.writeToNBT(tileNbt);
         }

         snapshots.add(new MultiblockPumpjack.Snapshot(entry, pos, world.getBlock(pos.x, pos.y, pos.z), world.getBlockMetadata(pos.x, pos.y, pos.z), tileNbt));
      }

      return snapshots;
   }

   private void rollbackFormation(World world, List<MultiblockPumpjack.Snapshot> committed) {
      for (MultiblockPumpjack.Snapshot snapshot : committed) {
         TileEntity tile = world.getTileEntity(snapshot.world.x, snapshot.world.y, snapshot.world.z);
         if (tile instanceof TileEntityPumpjack) {
            ((TileEntityPumpjack)tile).prepareFormationRollback();
         }
      }

      for (int i = committed.size() - 1; i >= 0; i--) {
         this.restoreSnapshot(world, committed.get(i));
      }
   }

   private void restoreSnapshot(World world, MultiblockPumpjack.Snapshot snapshot) {
      world.setBlock(snapshot.world.x, snapshot.world.y, snapshot.world.z, snapshot.originalBlock, snapshot.originalMeta, 2);
      if (snapshot.originalTileNbt != null) {
         TileEntity restored = world.getTileEntity(snapshot.world.x, snapshot.world.y, snapshot.world.z);
         if (restored != null) {
            NBTTagCompound tag = (NBTTagCompound)snapshot.originalTileNbt.copy();
            tag.setInteger("x", snapshot.world.x);
            tag.setInteger("y", snapshot.world.y);
            tag.setInteger("z", snapshot.world.z);
            restored.readFromNBT(tag);
            restored.markDirty();
         }
      }

      world.markBlockForUpdate(snapshot.world.x, snapshot.world.y, snapshot.world.z);
      world.notifyBlocksOfNeighborChange(snapshot.world.x, snapshot.world.y, snapshot.world.z, snapshot.originalBlock);
   }

   private void publishFormation(World world, List<MultiblockPumpjack.Snapshot> snapshots) {
      for (MultiblockPumpjack.Snapshot snapshot : snapshots) {
         world.markBlockForUpdate(snapshot.world.x, snapshot.world.y, snapshot.world.z);
      }

      for (MultiblockPumpjack.Snapshot snapshot : snapshots) {
         world.notifyBlocksOfNeighborChange(snapshot.world.x, snapshot.world.y, snapshot.world.z, PetroleumBlocks.PUMPJACK_MULTIBLOCK);
      }
   }

   public ItemStack[][][] getStructureManual() {
      if (this.manual == null) {
         this.manual = new ItemStack[4][6][3];

         for (PumpjackStructure.Entry entry : PumpjackStructure.getEntries()) {
            PumpjackStructure.LocalPos p = entry.getPos();
            this.manual[p.y][p.z][p.x] = PumpjackMaterials.stackFor(entry.getComponent());
         }
      }

      return this.manual;
   }

   public ItemStack[] getTotalMaterials() {
      if (this.totalMaterials == null) {
         Map<PumpjackStructure.Component, Integer> counts = PumpjackStructure.countComponents();
         this.totalMaterials = new ItemStack[counts.size()];
         int i = 0;

         for (PumpjackStructure.Component component : PumpjackStructure.Component.values()) {
            ItemStack stack = PumpjackMaterials.stackFor(component);
            stack.stackSize = counts.get(component);
            this.totalMaterials[i++] = stack;
         }
      }

      return this.totalMaterials;
   }

   public String getManualName() {
      return "immersivepetroleum:multiblocks/pumpjack";
   }

   public void placeForManual(World world) {
      IEParts.placeForManual(world, this.getStructureManual());
   }

   public ChunkCoordinates getTriggerForManual() {
      return new ChunkCoordinates(PumpjackStructure.TRIGGER.x, PumpjackStructure.TRIGGER.y, PumpjackStructure.TRIGGER.z);
   }

   public float getManualScale() {
      return 12.0F;
   }

   @SideOnly(Side.CLIENT)
   public boolean canRenderFormedStructure() {
      return false;
   }

   @SideOnly(Side.CLIENT)
   public void renderFormedStructure() {
   }

   private static final class Candidate {
      private final PumpjackStructure.WorldPos master;
      private final ForgeDirection facing;
      private final boolean mirrored;

      private Candidate(PumpjackStructure.WorldPos master, ForgeDirection facing, boolean mirrored) {
         this.master = master;
         this.facing = facing;
         this.mirrored = mirrored;
      }
   }

   private static final class Snapshot {
      private final PumpjackStructure.Entry entry;
      private final PumpjackStructure.WorldPos world;
      private final Block originalBlock;
      private final int originalMeta;
      private final NBTTagCompound originalTileNbt;

      private Snapshot(PumpjackStructure.Entry entry, PumpjackStructure.WorldPos world, Block originalBlock, int originalMeta, NBTTagCompound originalTileNbt) {
         this.entry = entry;
         this.world = world;
         this.originalBlock = originalBlock;
         this.originalMeta = originalMeta;
         this.originalTileNbt = originalTileNbt;
      }
   }
}
