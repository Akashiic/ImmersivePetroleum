package flaxbeard.immersivepetroleum.common.multiblock;

import blusunrize.immersiveengineering.api.MultiblockHandler.IMultiblock;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerMaterials;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerStructure;
import flaxbeard.immersivepetroleum.common.tile.TileEntityCokerUnit;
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

public final class MultiblockCokerUnit implements IMultiblock {
   public static final MultiblockCokerUnit INSTANCE = new MultiblockCokerUnit();
   private ItemStack[][][] manual;
   private ItemStack[] totalMaterials;

   private MultiblockCokerUnit() {
   }

   public String getUniqueName() {
      return "IP:CokerUnit";
   }

   public boolean isBlockTrigger(Block block, int meta) {
      return block == CokerMaterials.getBlock(CokerStructure.Component.CONCRETE) && meta == CokerMaterials.getWorldMeta(CokerStructure.Component.CONCRETE);
   }

   public boolean createStructure(World world, int x, int y, int z, int side, EntityPlayer player) {
      if (world != null && PetroleumConfig.enableCokerUnit) {
         List<MultiblockCokerUnit.Candidate> matches = this.findCandidates(world, x, y, z);
         if (matches.size() != 1) {
            if (!world.isRemote && matches.size() > 1) {
               ImmersivePetroleum.logger.warn("CokerUnit formation at {},{},{} ambiguous across {} orientations", new Object[]{x, y, z, matches.size()});
            }

            return false;
         } else {
            if (world.isRemote) {
               return true;
            }
            boolean formed = this.formTransactional(world, matches.get(0));
            if (formed) {
               flaxbeard.immersivepetroleum.common.achievements.PetroleumAchievements.grant(player, "mb_cokerunit");
            }
            return formed;
         }
      } else {
         return false;
      }
   }

   private List<MultiblockCokerUnit.Candidate> findCandidates(World world, int x, int y, int z) {
      List<MultiblockCokerUnit.Candidate> matches = new ArrayList<>();
      ForgeDirection[] facings = new ForgeDirection[]{ForgeDirection.NORTH, ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.WEST};

      for (ForgeDirection facing : facings) {
         for (boolean mirrored : new boolean[]{false, true}) {
            CokerStructure.WorldPos master = CokerStructure.masterFromTrigger(x, y, z, facing, mirrored);
            MultiblockCokerUnit.Candidate candidate = new MultiblockCokerUnit.Candidate(master, facing, mirrored);
            if (this.matchesStructure(world, candidate)) {
               matches.add(candidate);
            }
         }
      }

      return matches;
   }

   private boolean matchesStructure(World world, MultiblockCokerUnit.Candidate candidate) {
      for (CokerStructure.Entry entry : CokerStructure.getEntries()) {
         CokerStructure.WorldPos pos = CokerStructure.toWorld(
            candidate.master.x, candidate.master.y, candidate.master.z, candidate.facing, candidate.mirrored, entry.getPos()
         );
         if (!world.blockExists(pos.x, pos.y, pos.z)) {
            return false;
         }

         if (!CokerMaterials.matches(world, pos, entry.getComponent())) {
            return false;
         }
      }

      return true;
   }

   private boolean formTransactional(World world, MultiblockCokerUnit.Candidate candidate) {
      List<MultiblockCokerUnit.Snapshot> snapshots;
      try {
         snapshots = this.capture(world, candidate);
      } catch (RuntimeException var9) {
         ImmersivePetroleum.logger.error("CokerUnit snapshot failed before formation: {}", new Object[]{var9.toString()});
         return false;
      }

      if (snapshots != null && snapshots.size() == CokerStructure.getEntries().size()) {
         List<MultiblockCokerUnit.Snapshot> committed = new ArrayList<>(snapshots.size());

         try {
            for (MultiblockCokerUnit.Snapshot snapshot : snapshots) {
               if (!world.blockExists(snapshot.world.x, snapshot.world.y, snapshot.world.z)
                  || world.getBlock(snapshot.world.x, snapshot.world.y, snapshot.world.z) != snapshot.originalBlock
                  || world.getBlockMetadata(snapshot.world.x, snapshot.world.y, snapshot.world.z) != snapshot.originalMeta
                  || !CokerMaterials.matches(world, snapshot.world, snapshot.entry.getComponent())
                  || !this.unchangedTile(world, snapshot)) {
                  throw new IllegalStateException("template changed during formation at " + snapshot.world);
               }

               committed.add(snapshot);
               boolean changed = world.setBlock(snapshot.world.x, snapshot.world.y, snapshot.world.z, PetroleumBlocks.COKER_UNIT_MULTIBLOCK, 0, 2);
               if (!changed) {
                  throw new IllegalStateException("setBlock rejected " + snapshot.world);
               }

               TileEntity tile = world.getTileEntity(snapshot.world.x, snapshot.world.y, snapshot.world.z);
               if (!(tile instanceof TileEntityCokerUnit)) {
                  throw new IllegalStateException("formed CokerUnit TileEntity missing at " + snapshot.world);
               }

               ((TileEntityCokerUnit)tile)
                  .configureFormed(
                     snapshot.entry, candidate.master.x, candidate.master.y, candidate.master.z, candidate.facing, candidate.mirrored, snapshot.originalTileNbt
                  );
            }
         } catch (RuntimeException var10) {
            this.rollbackFormation(world, committed);
            ImmersivePetroleum.logger
               .error(
                  "CokerUnit formation rollback at {},{},{}: {}", new Object[]{candidate.master.x, candidate.master.y, candidate.master.z, var10.toString()}
               );
            return false;
         }

         return this.publishFormation(world, snapshots, candidate);
      } else {
         return false;
      }
   }

   private boolean unchangedTile(World world, MultiblockCokerUnit.Snapshot snapshot) {
      TileEntity tile = world.getTileEntity(snapshot.world.x, snapshot.world.y, snapshot.world.z);
      if (snapshot.originalTileNbt == null) {
         return tile == null;
      } else if (tile == null) {
         return false;
      } else {
         NBTTagCompound current = new NBTTagCompound();
         tile.writeToNBT(current);
         return snapshot.originalTileNbt.equals(current);
      }
   }

   private List<MultiblockCokerUnit.Snapshot> capture(World world, MultiblockCokerUnit.Candidate candidate) {
      List<MultiblockCokerUnit.Snapshot> snapshots = new ArrayList<>(612);

      for (CokerStructure.Entry entry : CokerStructure.getEntries()) {
         CokerStructure.WorldPos pos = CokerStructure.toWorld(
            candidate.master.x, candidate.master.y, candidate.master.z, candidate.facing, candidate.mirrored, entry.getPos()
         );
         if (!world.blockExists(pos.x, pos.y, pos.z) || !CokerMaterials.matches(world, pos, entry.getComponent())) {
            return null;
         }

         TileEntity tile = world.getTileEntity(pos.x, pos.y, pos.z);
         NBTTagCompound tileNbt = null;
         if (tile != null) {
            tileNbt = new NBTTagCompound();
            tile.writeToNBT(tileNbt);
         }

         snapshots.add(new MultiblockCokerUnit.Snapshot(entry, pos, world.getBlock(pos.x, pos.y, pos.z), world.getBlockMetadata(pos.x, pos.y, pos.z), tileNbt));
      }

      return snapshots;
   }

   private void rollbackFormation(World world, List<MultiblockCokerUnit.Snapshot> committed) {
      for (MultiblockCokerUnit.Snapshot snapshot : committed) {
         if (world.blockExists(snapshot.world.x, snapshot.world.y, snapshot.world.z)) {
            TileEntity tile = world.getTileEntity(snapshot.world.x, snapshot.world.y, snapshot.world.z);
            if (tile instanceof TileEntityCokerUnit) {
               ((TileEntityCokerUnit)tile).prepareFormationRollback();
            }
         }
      }

      for (int i = committed.size() - 1; i >= 0; i--) {
         MultiblockCokerUnit.Snapshot snapshotx = committed.get(i);

         try {
            this.restoreSnapshot(world, snapshotx);
         } catch (RuntimeException var6) {
            ImmersivePetroleum.logger.error("CokerUnit rollback could not restore {}: {}", new Object[]{snapshotx.world, var6.toString()});
         }
      }
   }

   private void restoreSnapshot(World world, MultiblockCokerUnit.Snapshot snapshot) {
      if (!world.blockExists(snapshot.world.x, snapshot.world.y, snapshot.world.z)) {
         throw new IllegalStateException("rollback chunk unavailable at " + snapshot.world);
      } else {
         world.setBlock(snapshot.world.x, snapshot.world.y, snapshot.world.z, snapshot.originalBlock, snapshot.originalMeta, 2);
         if (world.getBlock(snapshot.world.x, snapshot.world.y, snapshot.world.z) == snapshot.originalBlock
            && world.getBlockMetadata(snapshot.world.x, snapshot.world.y, snapshot.world.z) == snapshot.originalMeta) {
            if (snapshot.originalTileNbt != null) {
               TileEntity restored = world.getTileEntity(snapshot.world.x, snapshot.world.y, snapshot.world.z);
               if (restored == null) {
                  throw new IllegalStateException("rollback original TileEntity missing at " + snapshot.world);
               }

               NBTTagCompound tag = (NBTTagCompound)snapshot.originalTileNbt.copy();
               tag.setInteger("x", snapshot.world.x);
               tag.setInteger("y", snapshot.world.y);
               tag.setInteger("z", snapshot.world.z);
               restored.readFromNBT(tag);
               restored.markDirty();
            }

            world.markBlockForUpdate(snapshot.world.x, snapshot.world.y, snapshot.world.z);
         } else {
            throw new IllegalStateException("rollback block rejected at " + snapshot.world);
         }
      }
   }

   private boolean publishFormation(World world, List<MultiblockCokerUnit.Snapshot> snapshots, MultiblockCokerUnit.Candidate candidate) {
      boolean clean = true;

      for (MultiblockCokerUnit.Snapshot snapshot : snapshots) {
         try {
            world.markBlockForUpdate(snapshot.world.x, snapshot.world.y, snapshot.world.z);
         } catch (RuntimeException var11) {
            clean = false;
            ImmersivePetroleum.logger.error("CokerUnit client publication failed at {}: {}", new Object[]{snapshot.world, var11.toString()});
         }
      }

      for (MultiblockCokerUnit.Snapshot snapshot : snapshots) {
         try {
            world.notifyBlocksOfNeighborChange(snapshot.world.x, snapshot.world.y, snapshot.world.z, PetroleumBlocks.COKER_UNIT_MULTIBLOCK);
         } catch (RuntimeException var10) {
            clean = false;
            ImmersivePetroleum.logger.error("CokerUnit neighbor publication failed at {}: {}", new Object[]{snapshot.world, var10.toString()});
         }
      }

      for (MultiblockCokerUnit.Snapshot snapshot : snapshots) {
         if (!world.blockExists(snapshot.world.x, snapshot.world.y, snapshot.world.z)) {
            return false;
         }

         TileEntity tile = world.getTileEntity(snapshot.world.x, snapshot.world.y, snapshot.world.z);
         if (!(tile instanceof TileEntityCokerUnit)) {
            return false;
         }

         TileEntityCokerUnit part = (TileEntityCokerUnit)tile;
         TileEntityCokerUnit master = part.master();
         if (!part.isFormed()
            || part.getEntry() != snapshot.entry
            || master == null
            || master.xCoord != candidate.master.x
            || master.yCoord != candidate.master.y
            || master.zCoord != candidate.master.z
            || part.getFacing() != candidate.facing
            || part.isMirrored() != candidate.mirrored) {
            ImmersivePetroleum.logger.warn("CokerUnit was altered during formation publication at {}", new Object[]{snapshot.world});
            return false;
         }
      }

      return clean;
   }

   public ItemStack[][][] getStructureManual() {
      if (this.manual == null) {
         this.manual = new ItemStack[23][5][9];

         for (CokerStructure.Entry entry : CokerStructure.getEntries()) {
            CokerStructure.LocalPos p = entry.getPos();
            this.manual[p.y][p.z][p.x] = CokerMaterials.stackFor(entry.getComponent());
         }
      }

      return this.manual;
   }

   public ItemStack[] getTotalMaterials() {
      if (this.totalMaterials == null) {
         Map<CokerStructure.Component, Integer> counts = CokerStructure.countComponents();
         this.totalMaterials = new ItemStack[counts.size()];
         int i = 0;

         for (CokerStructure.Component component : CokerStructure.Component.values()) {
            ItemStack stack = CokerMaterials.stackFor(component);
            stack.stackSize = counts.get(component);
            this.totalMaterials[i++] = stack;
         }
      }

      return this.totalMaterials;
   }

   public String getManualName() {
      return "immersivepetroleum:multiblocks/cokerunit";
   }

   public void placeForManual(World world) {
      IEParts.placeForManual(world, this.getStructureManual());
   }

   public ChunkCoordinates getTriggerForManual() {
      return new ChunkCoordinates(CokerStructure.TRIGGER.x, CokerStructure.TRIGGER.y, CokerStructure.TRIGGER.z);
   }

   public float getManualScale() {
      return 4.0F;
   }

   @SideOnly(Side.CLIENT)
   public boolean canRenderFormedStructure() {
      return false;
   }

   @SideOnly(Side.CLIENT)
   public void renderFormedStructure() {
   }

   private static final class Candidate {
      private final CokerStructure.WorldPos master;
      private final ForgeDirection facing;
      private final boolean mirrored;

      private Candidate(CokerStructure.WorldPos master, ForgeDirection facing, boolean mirrored) {
         this.master = master;
         this.facing = facing;
         this.mirrored = mirrored;
      }
   }

   private static final class Snapshot {
      private final CokerStructure.Entry entry;
      private final CokerStructure.WorldPos world;
      private final Block originalBlock;
      private final int originalMeta;
      private final NBTTagCompound originalTileNbt;

      private Snapshot(CokerStructure.Entry entry, CokerStructure.WorldPos world, Block originalBlock, int originalMeta, NBTTagCompound originalTileNbt) {
         this.entry = entry;
         this.world = world;
         this.originalBlock = originalBlock;
         this.originalMeta = originalMeta;
         this.originalTileNbt = originalTileNbt;
      }
   }
}
