package flaxbeard.immersivepetroleum.common.projector;

import blusunrize.immersiveengineering.api.MultiblockHandler.IMultiblock;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerMaterials;
import flaxbeard.immersivepetroleum.common.machine.coker.CokerStructure;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickMaterials;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickStructure;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationMaterials;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStructure;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterMaterials;
import flaxbeard.immersivepetroleum.common.machine.hydrotreater.HydrotreaterStructure;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankMaterials;
import flaxbeard.immersivepetroleum.common.machine.oiltank.OilTankStructure;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackMaterials;
import flaxbeard.immersivepetroleum.common.machine.pumpjack.PumpjackStructure;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

public final class ProjectorTemplate {
   public final IMultiblock multiblock;
   public final String id;
   public final int sizeX;
   public final int sizeY;
   public final int sizeZ;
   public final boolean exact;
   public final List<ProjectorTemplate.Cell> cells;

   private ProjectorTemplate(IMultiblock mb, String name, int x, int y, int z, List<ProjectorTemplate.Cell> cells, boolean exact) {
      this.multiblock = mb;
      this.id = name;
      this.sizeX = x;
      this.sizeY = y;
      this.sizeZ = z;
      this.cells = Collections.unmodifiableList(cells);
      this.exact = exact;
   }

   public static ProjectorTemplate build(IMultiblock mb) {
      if (mb == null) {
         throw new IllegalArgumentException("multiblock source missing");
      } else {
         String name = mb.getUniqueName();
         if (ProjectorText.valid(name) && !name.isEmpty()) {
            List<ProjectorTemplate.Cell> cells = new ArrayList<>();
            if ("IP:Pumpjack".equals(name)) {
               for (final PumpjackStructure.Entry e : PumpjackStructure.getEntries()) {
                  PumpjackStructure.LocalPos p = e.getPos();
                  cells.add(
                     new ProjectorTemplate.Cell(
                        p.x,
                        p.y,
                        p.z,
                        PumpjackMaterials.stackFor(e.getComponent()),
                        PumpjackMaterials.getMeta(e.getComponent()),
                        new ProjectorTemplate.Rule() {
                           @Override
                           public boolean matches(World w, int x, int y, int z) {
                              return PumpjackMaterials.matches(w, new PumpjackStructure.WorldPos(x, y, z), e.getComponent());
                           }
                        }
                     )
                  );
               }

               return new ProjectorTemplate(mb, name, 3, 4, 6, cells, true);
            } else if ("IP:DistillationTower".equals(name)) {
               for (final DistillationStructure.Entry e : DistillationStructure.getEntries()) {
                  DistillationStructure.LocalPos p = e.getPos();
                  cells.add(
                     new ProjectorTemplate.Cell(
                        p.x,
                        p.y,
                        p.z,
                        DistillationMaterials.stackFor(e.getComponent()),
                        DistillationMaterials.getWorldMeta(e.getComponent()),
                        new ProjectorTemplate.Rule() {
                           @Override
                           public boolean matches(World w, int x, int y, int z) {
                              return DistillationMaterials.matches(w, new DistillationStructure.WorldPos(x, y, z), e.getComponent());
                           }
                        }
                     )
                  );
               }

               return new ProjectorTemplate(mb, name, 4, 16, 4, cells, true);
            } else if ("IP:Derrick".equals(name)) {
               for (final DerrickStructure.Entry e : DerrickStructure.getEntries()) {
                  DerrickStructure.LocalPos p = e.getPos();
                  cells.add(
                     new ProjectorTemplate.Cell(
                        p.x,
                        p.y,
                        p.z,
                        DerrickMaterials.stackFor(e.getComponent()),
                        DerrickMaterials.getWorldMeta(e.getComponent()),
                        new ProjectorTemplate.Rule() {
                           @Override
                           public boolean matches(World w, int x, int y, int z) {
                              return DerrickMaterials.matches(w, new DerrickStructure.WorldPos(x, y, z), e.getComponent());
                           }
                        }
                     )
                  );
               }

               return new ProjectorTemplate(mb, name, 5, 8, 5, cells, true);
            } else if ("IP:OilTank".equals(name)) {
               for (final OilTankStructure.Entry e : OilTankStructure.getEntries()) {
                  OilTankStructure.LocalPos p = e.getPos();
                  cells.add(
                     new ProjectorTemplate.Cell(
                        p.x,
                        p.y,
                        p.z,
                        OilTankMaterials.stackFor(e.getComponent()),
                        OilTankMaterials.getWorldMeta(e.getComponent()),
                        new ProjectorTemplate.Rule() {
                           @Override
                           public boolean matches(World w, int x, int y, int z) {
                              return OilTankMaterials.matches(w, new OilTankStructure.WorldPos(x, y, z), e.getComponent());
                           }
                        }
                     )
                  );
               }

               return new ProjectorTemplate(mb, name, 5, 4, 6, cells, true);
            } else if ("IP:Hydrotreater".equals(name)) {
               for (final HydrotreaterStructure.Entry e : HydrotreaterStructure.getEntries()) {
                  HydrotreaterStructure.LocalPos p = e.getPos();
                  cells.add(
                     new ProjectorTemplate.Cell(
                        p.x,
                        p.y,
                        p.z,
                        HydrotreaterMaterials.stackFor(e.getComponent()),
                        HydrotreaterMaterials.getWorldMeta(e.getComponent()),
                        new ProjectorTemplate.Rule() {
                           @Override
                           public boolean matches(World w, int x, int y, int z) {
                              return HydrotreaterMaterials.matches(w, new HydrotreaterStructure.WorldPos(x, y, z), e.getComponent());
                           }
                        }
                     )
                  );
               }

               return new ProjectorTemplate(mb, name, 3, 3, 4, cells, true);
            } else if ("IP:CokerUnit".equals(name)) {
               for (final CokerStructure.Entry e : CokerStructure.getEntries()) {
                  CokerStructure.LocalPos p = e.getPos();
                  cells.add(
                     new ProjectorTemplate.Cell(
                        p.x, p.y, p.z, CokerMaterials.stackFor(e.getComponent()), CokerMaterials.getWorldMeta(e.getComponent()), new ProjectorTemplate.Rule() {
                           @Override
                           public boolean matches(World w, int x, int y, int z) {
                              return CokerMaterials.matches(w, new CokerStructure.WorldPos(x, y, z), e.getComponent());
                           }
                        }
                     )
                  );
               }

               return new ProjectorTemplate(mb, name, 9, 23, 5, cells, true);
            } else {
               ItemStack[][][] manual = mb.getStructureManual();
               if (manual != null && manual.length != 0) {
                  int sx = 0;
                  int sz = 0;

                  for (int y = 0; y < manual.length; y++) {
                     if (manual[y] != null) {
                        sz = Math.max(sz, manual[y].length);

                        for (int z = 0; z < manual[y].length; z++) {
                           if (manual[y][z] != null) {
                              sx = Math.max(sx, manual[y][z].length);

                              for (int x = 0; x < manual[y][z].length; x++) {
                                 ItemStack material = manual[y][z][x];
                                 if (material != null && material.getItem() != null && material.stackSize > 0) {
                                    cells.add(
                                       new ProjectorTemplate.Cell(x, y, z, material, material.getItemDamage() == 32767 ? 0 : material.getItemDamage(), null)
                                    );
                                 }
                              }
                           }
                        }
                     }
                  }

                  if (sx != 0 && sz != 0 && !cells.isEmpty()) {
                     return new ProjectorTemplate(mb, name, sx, manual.length, sz, cells, false);
                  } else {
                     throw new IllegalArgumentException("empty template");
                  }
               } else {
                  throw new IllegalArgumentException("empty template");
               }
            }
         } else {
            throw new IllegalArgumentException("multiblock identity");
         }
      }
   }

   public static final class Cell {
      public final int x;
      public final int y;
      public final int z;
      public final int worldMeta;
      public final Block block;
      private final ItemStack material;
      private final ProjectorTemplate.Rule rule;

      Cell(int x, int y, int z, ItemStack material, int meta, ProjectorTemplate.Rule rule) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.material = material.copy();
         this.material.stackSize = 1;
         this.block = Block.getBlockFromItem(material.getItem());
         this.worldMeta = meta;
         this.rule = rule;
      }

      public ItemStack material() {
         return this.material.copy();
      }

      public boolean exactRule() {
         return this.rule != null;
      }

      public boolean matches(World world, int x, int y, int z) {
         return this.rule != null && this.rule.matches(world, x, y, z);
      }

      public boolean candidate(World world, int x, int y, int z) {
         return this.block != null
            && this.block != Blocks.air
            && world.getBlock(x, y, z) == this.block
            && (this.material.getItemDamage() == 32767 || this.block.getDamageValue(world, x, y, z) == this.material.getItemDamage());
      }

      public boolean heldMatches(ItemStack held) {
         return held != null
            && held.getItem() == this.material.getItem()
            && (this.material.getItemDamage() == 32767 || held.getItemDamage() == this.material.getItemDamage());
      }
   }

   public interface Rule {
      boolean matches(World var1, int var2, int var3, int var4);
   }
}
