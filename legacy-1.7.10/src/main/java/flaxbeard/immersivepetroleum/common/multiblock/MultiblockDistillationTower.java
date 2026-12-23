package flaxbeard.immersivepetroleum.common.multiblock;

import blusunrize.immersiveengineering.api.MultiblockHandler.IMultiblock;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationMaterials;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;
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

public final class MultiblockDistillationTower implements IMultiblock {
   public static final MultiblockDistillationTower INSTANCE = new MultiblockDistillationTower();
   private ItemStack[][][] manual;
   private ItemStack[] totalMaterials;

   private MultiblockDistillationTower() {
   }

   public String getUniqueName() {
      return "IP:DistillationTower";
   }

   public boolean isBlockTrigger(Block block, int meta) {
      return block == DistillationMaterials.getBlock(DistillationStructure.Component.REDSTONE_ENGINEERING)
         && meta == DistillationMaterials.getWorldMeta(DistillationStructure.Component.REDSTONE_ENGINEERING);
   }

   public boolean createStructure(World world, int x, int y, int z, int side, EntityPlayer player) {
      if (world == null) {
         return false;
      } else {
         List<MultiblockDistillationTower.Candidate> matches = this.findCandidates(world, x, y, z);
         if (matches.size() != 1) {
            if (!world.isRemote && matches.size() > 1) {
               ImmersivePetroleum.logger
                  .warn("Distillation Tower formation at {},{},{} ambiguous across {} orientations", new Object[]{x, y, z, matches.size()});
            }

            return false;
         } else {
            if (world.isRemote) {
               return true;
            }
            boolean formed = this.formTransactional(world, matches.get(0));
            if (formed) {
               flaxbeard.immersivepetroleum.common.achievements.PetroleumAchievements.grant(player, "mb_distillationtower");
            }
            return formed;
         }
      }
   }

   private List<MultiblockDistillationTower.Candidate> findCandidates(World world, int x, int y, int z) {
      List<MultiblockDistillationTower.Candidate> matches = new ArrayList<>();
      ForgeDirection[] facings = new ForgeDirection[]{ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.WEST};

      for (ForgeDirection facing : facings) {
         for (boolean mirrored : new boolean[]{false, true}) {
            DistillationStructure.WorldPos master = DistillationStructure.masterFromTrigger(x, y, z, facing, mirrored);
            MultiblockDistillationTower.Candidate candidate = new MultiblockDistillationTower.Candidate(master, facing, mirrored);
            if (this.matchesStructure(world, candidate)) {
               matches.add(candidate);
            }
         }
      }

      return matches;
   }

   private boolean matchesStructure(World world, MultiblockDistillationTower.Candidate candidate) {
      for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
         DistillationStructure.WorldPos pos = DistillationStructure.toWorld(
            candidate.master.x, candidate.master.y, candidate.master.z, candidate.facing, candidate.mirrored, entry.getPos()
         );
         if (!world.blockExists(pos.x, pos.y, pos.z)) {
            return false;
         }

         if (!DistillationMaterials.matches(world, pos, entry.getComponent())) {
            return false;
         }
      }

      return true;
   }

   private boolean formTransactional(World world, MultiblockDistillationTower.Candidate candidate) {
      List<MultiblockDistillationTower.Snapshot> snapshots = this.capture(world, candidate);
      if (snapshots != null && snapshots.size() == DistillationStructure.getEntries().size()) {
         List<MultiblockDistillationTower.Snapshot> committed = new ArrayList<>(snapshots.size());

         try {
            for (MultiblockDistillationTower.Snapshot snapshot : snapshots) {
               if (!world.blockExists(snapshot.world.x, snapshot.world.y, snapshot.world.z)
                  || !DistillationMaterials.matches(world, snapshot.world, snapshot.entry.getComponent())) {
                  throw new IllegalStateException("template changed during formation at " + snapshot.world);
               }

               boolean changed = world.setBlock(snapshot.world.x, snapshot.world.y, snapshot.world.z, PetroleumBlocks.DISTILLATION_TOWER_MULTIBLOCK, 0, 2);
               if (!changed) {
                  throw new IllegalStateException("setBlock rejected " + snapshot.world);
               }

               committed.add(snapshot);
               TileEntity tile = world.getTileEntity(snapshot.world.x, snapshot.world.y, snapshot.world.z);
               if (!(tile instanceof TileEntityDistillationTower)) {
                  throw new IllegalStateException("formed Distillation TileEntity missing at " + snapshot.world);
               }

               ((TileEntityDistillationTower)tile)
                  .configureFormed(
                     snapshot.entry, candidate.master.x, candidate.master.y, candidate.master.z, candidate.facing, candidate.mirrored, snapshot.originalTileNbt
                  );
            }
         } catch (RuntimeException var9) {
            this.rollbackFormation(world, committed);
            ImmersivePetroleum.logger
               .error(
                  "Distillation Tower formation rollback at {},{},{}: {}",
                  new Object[]{candidate.master.x, candidate.master.y, candidate.master.z, var9.toString()}
               );
            return false;
         }

         this.publishFormation(world, snapshots);
         return true;
      } else {
         return false;
      }
   }

   private List<MultiblockDistillationTower.Snapshot> capture(World world, MultiblockDistillationTower.Candidate candidate) {
      List<MultiblockDistillationTower.Snapshot> snapshots = new ArrayList<>(137);

      for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
         DistillationStructure.WorldPos pos = DistillationStructure.toWorld(
            candidate.master.x, candidate.master.y, candidate.master.z, candidate.facing, candidate.mirrored, entry.getPos()
         );
         if (!DistillationMaterials.matches(world, pos, entry.getComponent())) {
            return null;
         }

         TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
         NBTTagCompound tileNbt = null;
         if (tile != null) {
            tileNbt = new NBTTagCompound();
            tile.writeToNBT(tileNbt);
         }

         snapshots.add(
            new MultiblockDistillationTower.Snapshot(entry, pos, world.getBlock(pos.x, pos.y, pos.z), world.getBlockMetadata(pos.x, pos.y, pos.z), tileNbt)
         );
      }

      return snapshots;
   }

   private void rollbackFormation(World world, List<MultiblockDistillationTower.Snapshot> committed) {
      for (MultiblockDistillationTower.Snapshot snapshot : committed) {
         TileEntity tile = world.getTileEntity(snapshot.world.x, snapshot.world.y, snapshot.world.z);
         if (tile instanceof TileEntityDistillationTower) {
            ((TileEntityDistillationTower)tile).prepareFormationRollback();
         }
      }

      for (int i = committed.size() - 1; i >= 0; i--) {
         this.restoreSnapshot(world, committed.get(i));
      }
   }

   private void restoreSnapshot(World world, MultiblockDistillationTower.Snapshot snapshot) {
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
   }

   private void publishFormation(World world, List<MultiblockDistillationTower.Snapshot> snapshots) {
      for (MultiblockDistillationTower.Snapshot snapshot : snapshots) {
         world.markBlockForUpdate(snapshot.world.x, snapshot.world.y, snapshot.world.z);
      }

      for (MultiblockDistillationTower.Snapshot snapshot : snapshots) {
         world.notifyBlocksOfNeighborChange(snapshot.world.x, snapshot.world.y, snapshot.world.z, PetroleumBlocks.DISTILLATION_TOWER_MULTIBLOCK);
      }
   }

   public ItemStack[][][] getStructureManual() {
      if (this.manual == null) {
         this.manual = new ItemStack[16][4][4];

         for (DistillationStructure.Entry entry : DistillationStructure.getEntries()) {
            DistillationStructure.LocalPos p = entry.getPos();
            this.manual[p.y][p.z][p.x] = DistillationMaterials.stackFor(entry.getComponent());
         }
      }

      return this.manual;
   }

   public ItemStack[] getTotalMaterials() {
      if (this.totalMaterials == null) {
         Map<DistillationStructure.Component, Integer> counts = DistillationStructure.countComponents();
         this.totalMaterials = new ItemStack[counts.size()];
         int i = 0;

         for (DistillationStructure.Component component : DistillationStructure.Component.values()) {
            ItemStack stack = DistillationMaterials.stackFor(component);
            stack.stackSize = counts.get(component);
            this.totalMaterials[i++] = stack;
         }
      }

      return this.totalMaterials;
   }

   public String getManualName() {
      return "immersivepetroleum:multiblocks/distillationtower";
   }

   public void placeForManual(World world) {
      IEParts.placeForManual(world, this.getStructureManual());
   }

   public ChunkCoordinates getTriggerForManual() {
      return new ChunkCoordinates(DistillationStructure.TRIGGER.x, DistillationStructure.TRIGGER.y, DistillationStructure.TRIGGER.z);
   }

   public float getManualScale() {
      return 6.0F;
   }

   @SideOnly(Side.CLIENT)
   public boolean canRenderFormedStructure() {
      return false;
   }

   @SideOnly(Side.CLIENT)
   public void renderFormedStructure() {
   }

   private static final class Candidate {
      private final DistillationStructure.WorldPos master;
      private final ForgeDirection facing;
      private final boolean mirrored;

      private Candidate(DistillationStructure.WorldPos master, ForgeDirection facing, boolean mirrored) {
         this.master = master;
         this.facing = facing;
         this.mirrored = mirrored;
      }
   }

   private static final class Snapshot {
      private final DistillationStructure.Entry entry;
      private final DistillationStructure.WorldPos world;
      private final Block originalBlock;
      private final int originalMeta;
      private final NBTTagCompound originalTileNbt;

      private Snapshot(
         DistillationStructure.Entry entry, DistillationStructure.WorldPos world, Block originalBlock, int originalMeta, NBTTagCompound originalTileNbt
      ) {
         this.entry = entry;
         this.world = world;
         this.originalBlock = originalBlock;
         this.originalMeta = originalMeta;
         this.originalTileNbt = originalTileNbt;
      }
   }
}
