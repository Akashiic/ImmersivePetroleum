package flaxbeard.immersivepetroleum.common.blocks;

import cpw.mods.fml.common.registry.GameRegistry;
import flaxbeard.immersivepetroleum.common.tile.TileEntityCokerUnit;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDerrick;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDistillationTower;
import flaxbeard.immersivepetroleum.common.tile.TileEntityHydrotreater;
import flaxbeard.immersivepetroleum.common.tile.TileEntityOilTank;
import flaxbeard.immersivepetroleum.common.tile.TileEntityPumpjack;
import flaxbeard.immersivepetroleum.common.tile.TileEntityWell;
import flaxbeard.immersivepetroleum.common.tile.TileEntityWellPipe;
import net.minecraft.item.ItemBlock;

public final class PetroleumBlocks {
   public static final BlockWell WELL = new BlockWell();
   public static final BlockOilTankMultiblock OIL_TANK_MULTIBLOCK = new BlockOilTankMultiblock();
   public static final BlockHydrotreaterMultiblock HYDROTREATER_MULTIBLOCK = new BlockHydrotreaterMultiblock();
   public static final BlockCokerUnitMultiblock COKER_UNIT_MULTIBLOCK = new BlockCokerUnitMultiblock();
   public static final BlockDerrickMultiblock DERRICK_MULTIBLOCK = new BlockDerrickMultiblock();
   public static final BlockWellPipe WELL_PIPE = new BlockWellPipe();
   public static final BlockPumpjackMultiblock PUMPJACK_MULTIBLOCK = new BlockPumpjackMultiblock();
   public static final BlockDistillationTowerMultiblock DISTILLATION_TOWER_MULTIBLOCK = new BlockDistillationTowerMultiblock();
   private static boolean registered;

   private PetroleumBlocks() {
   }

   public static synchronized void registerAll() {
      if (!registered) {
         Class<? extends ItemBlock> noItem = null;
         GameRegistry.registerBlock(WELL, noItem, "well");
         GameRegistry.registerBlock(OIL_TANK_MULTIBLOCK, noItem, "oil_tank_multiblock");
         GameRegistry.registerBlock(HYDROTREATER_MULTIBLOCK, noItem, "hydrotreater_multiblock");
         GameRegistry.registerBlock(COKER_UNIT_MULTIBLOCK, noItem, "coker_unit_multiblock");
         GameRegistry.registerTileEntity(TileEntityCokerUnit.class, "immersivepetroleum:coker_unit");
         GameRegistry.registerTileEntity(TileEntityHydrotreater.class, "immersivepetroleum:hydrotreater");
         GameRegistry.registerTileEntity(TileEntityOilTank.class, "immersivepetroleum:oil_tank");
         GameRegistry.registerBlock(DERRICK_MULTIBLOCK, noItem, "derrick_multiblock");
         GameRegistry.registerBlock(WELL_PIPE, noItem, "well_pipe");
         GameRegistry.registerBlock(PUMPJACK_MULTIBLOCK, noItem, "pumpjack_multiblock");
         GameRegistry.registerBlock(DISTILLATION_TOWER_MULTIBLOCK, noItem, "distillation_tower_multiblock");
         GameRegistry.registerTileEntity(TileEntityWell.class, "immersivepetroleum:well");
         GameRegistry.registerTileEntity(TileEntityDerrick.class, "immersivepetroleum:derrick");
         GameRegistry.registerTileEntity(TileEntityWellPipe.class, "immersivepetroleum:well_pipe");
         GameRegistry.registerTileEntity(TileEntityPumpjack.class, "immersivepetroleum:pumpjack");
         GameRegistry.registerTileEntity(TileEntityDistillationTower.class, "immersivepetroleum:distillation_tower");
         registered = true;
      }
   }

   public static boolean isRegistered() {
      return registered;
   }
}
