package flaxbeard.immersivepetroleum.common.diagnostics;

import blusunrize.immersiveengineering.common.IEContent;
import cpw.mods.fml.common.registry.GameRegistry;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.PetroleumItems;
import flaxbeard.immersivepetroleum.common.blocks.BlockSteelGratingSlabCompat;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationMaterials;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationRecipeBook;
import flaxbeard.immersivepetroleum.common.machine.distillation.DistillationStructure;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidRegistry;

public final class DistillationFoundationProbe {
   public static final String PROPERTY = "immersivepetroleum.distillationFoundationProbe";

   private DistillationFoundationProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.distillationFoundationProbe", "").trim();
      if (!mode.isEmpty()) {
         if (!"verify".equals(mode)) {
            throw new IllegalArgumentException("Unknown distillation foundation probe: " + mode);
         } else if (server == null) {
            throw new IllegalStateException("Distillation probe requires server");
         } else {
            verifyRegistries();
            verifyMaterialMappings();
            verifySlabPlacement();
            verifyCompatibilityRecipes(server.worldServerForDimension(0));
            verifyModernRecipeFluids();
            ImmersivePetroleum.logger.info("DISTILLATION_FOUNDATION_PROBE_PASS blocks=1 items=1 template=137");
            server.initiateShutdown();
         }
      }
   }

   private static void verifyRegistries() {
      if (PetroleumBlocks.isRegistered() && PetroleumItems.isRegistered()) {
         if (GameRegistry.findItem("immersivepetroleum", "bitumen") != PetroleumItems.BITUMEN) {
            throw new IllegalStateException("Bitumen registry mismatch");
         } else if (GameRegistry.findBlock("immersivepetroleum", "steel_grating_slab") != PetroleumBlocks.STEEL_GRATING_SLAB) {
            throw new IllegalStateException("Grated slab registry mismatch");
         } else if (Item.getItemFromBlock(PetroleumBlocks.STEEL_GRATING_SLAB) == null) {
            throw new IllegalStateException("Grated slab has no ItemBlock");
         }
      } else {
         throw new IllegalStateException("Petroleum content registries not initialized");
      }
   }

   private static void verifyMaterialMappings() {
      requireMapping(DistillationStructure.Component.STEEL_SCAFFOLDING, IEContent.blockMetalDecoration, 1);
      requireMapping(DistillationStructure.Component.HEAVY_ENGINEERING, IEContent.blockMetalDecoration, 5);
      requireMapping(DistillationStructure.Component.REDSTONE_ENGINEERING, IEContent.blockMetalDecoration2, 3);
      requireMapping(DistillationStructure.Component.IRON_SHEETMETAL, IEContent.blockMetalDecoration, 10);
      requireMapping(DistillationStructure.Component.FLUID_PIPE, IEContent.blockMetalDevice2, 5);
      requireMapping(DistillationStructure.Component.STEEL_GRATING_SLAB_TOP, PetroleumBlocks.STEEL_GRATING_SLAB, 8);
   }

   private static void requireMapping(DistillationStructure.Component component, Block block, int meta) {
      if (DistillationMaterials.getBlock(component) != block || DistillationMaterials.getWorldMeta(component) != meta) {
         throw new IllegalStateException("Distillation material mapping drifted: " + component);
      }
   }

   private static void verifySlabPlacement() {
      BlockSteelGratingSlabCompat slab = PetroleumBlocks.STEEL_GRATING_SLAB;
      if (slab.onBlockPlaced(null, 0, 0, 0, 1, 0.5F, 0.8F, 0.5F, 0) != 0) {
         throw new IllegalStateException("Grating slab UP placement must be bottom-half");
      } else if (slab.onBlockPlaced(null, 0, 0, 0, 0, 0.5F, 0.2F, 0.5F, 0) != 8) {
         throw new IllegalStateException("Grating slab DOWN placement must be top-half");
      }
   }

   private static void verifyCompatibilityRecipes(World world) {
      if (world == null) {
         throw new IllegalStateException("Overworld missing");
      } else {
         Container dummy = new Container() {
            public boolean canInteractWith(EntityPlayer player) {
               return true;
            }
         };
         InventoryCrafting forward = new InventoryCrafting(dummy, 3, 3);
         forward.setInventorySlotContents(0, new ItemStack(IEContent.blockMetalDecoration, 1, 1));
         ItemStack slabResult = CraftingManager.getInstance().findMatchingRecipe(forward, world);
         if (slabResult != null && slabResult.getItem() == Item.getItemFromBlock(PetroleumBlocks.STEEL_GRATING_SLAB) && slabResult.stackSize == 2) {
            InventoryCrafting reverse = new InventoryCrafting(dummy, 3, 3);
            reverse.setInventorySlotContents(0, new ItemStack(PetroleumBlocks.STEEL_GRATING_SLAB));
            reverse.setInventorySlotContents(1, new ItemStack(PetroleumBlocks.STEEL_GRATING_SLAB));
            ItemStack scaffoldResult = CraftingManager.getInstance().findMatchingRecipe(reverse, world);
            if (scaffoldResult == null
               || scaffoldResult.getItem() != Item.getItemFromBlock(IEContent.blockMetalDecoration)
               || scaffoldResult.getItemDamage() != 1
               || scaffoldResult.stackSize != 1) {
               throw new IllegalStateException("2 grating slabs -> scaffolding recipe missing/drifted");
            }
         } else {
            throw new IllegalStateException("Scaffolding -> 2 grating slabs recipe missing/drifted");
         }
      }
   }

   private static void verifyModernRecipeFluids() {
      String[] required = new String[]{"crudeoil", "naphtha", "kerosene", "diesel_sulfur", "lubricant", "benzol"};

      for (String name : required) {
         if (!FluidRegistry.isFluidRegistered(name)) {
            throw new IllegalStateException("Required distillation fluid missing: " + name);
         }
      }

      DistillationRecipeBook book = DistillationRecipeBook.modernDefaults();
      if (book.findForInput("crudeoil") == null || book.findForInput("oil") == null) {
         throw new IllegalStateException("Modern crude-oil compatibility aliases missing");
      } else if (book.findForInput("kerosene") == null) {
         throw new IllegalStateException("Modern kerosene recipe missing");
      }
   }
}
