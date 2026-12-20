package flaxbeard.immersivepetroleum.common.diagnostics;

import blusunrize.immersiveengineering.common.IEContent;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.blocks.PetroleumBlocks;
import flaxbeard.immersivepetroleum.common.fluids.DerrickCompatFluids;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickMaterials;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickStructure;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

public final class DerrickFoundationProbe {
   public static final String PROPERTY = "immersivepetroleum.derrickFoundationProbe";

   private DerrickFoundationProbe() {
   }

   public static void runIfRequested(MinecraftServer server) {
      String mode = System.getProperty("immersivepetroleum.derrickFoundationProbe", "").trim();
      if (!mode.isEmpty()) {
         if (!"verify".equals(mode)) {
            throw new IllegalArgumentException("Unknown Derrick foundation probe: " + mode);
         } else if (server == null) {
            throw new IllegalStateException("Derrick foundation probe requires server");
         } else {
            verifyConcreteRegistry();
            verifyMaterials();
            verifyPipeItem();
            FluidRegistry.validateFluidRegistry();
            ImmersivePetroleum.logger
               .info(
                  "DERRICK_FOUNDATION_PROBE_PASS concreteOwner={} ownDefault={} blocks={}",
                  new Object[]{DerrickCompatFluids.getOwnerId(), DerrickCompatFluids.isCurrentDefaultOwnedByPetroleum(), DerrickStructure.getEntries().size()}
               );
            server.initiateShutdown();
         }
      }
   }

   private static void verifyConcreteRegistry() {
      if (!DerrickCompatFluids.isRegistered()) {
         throw new IllegalStateException("Derrick concrete compatibility fluid is not registered");
      } else {
         DerrickCompatFluids.registerAll();
         Fluid candidate = DerrickCompatFluids.getCandidate();
         Fluid effective = DerrickCompatFluids.getCurrentDefault();
         if (candidate == null || effective == null) {
            throw new IllegalStateException("Concrete candidate/default missing");
         } else if (!FluidRegistry.isFluidRegistered(candidate)) {
            throw new IllegalStateException("Concrete candidate not registered");
         } else if (candidate.getDensity() == 2400 && candidate.getViscosity() == 4000) {
            String owner = DerrickCompatFluids.getOwnerId();
            if (owner == null || !owner.endsWith(":concrete")) {
               throw new IllegalStateException("Concrete owner id mismatch: " + owner);
            } else if (effective != FluidRegistry.getFluid("concrete")) {
               throw new IllegalStateException("Concrete effective default mismatch");
            }
         } else {
            throw new IllegalStateException("Concrete physical properties drifted");
         }
      }
   }

   private static void verifyMaterials() {
      if (DerrickStructure.getEntries().size() != 59) {
         throw new IllegalStateException("Derrick structure size drifted");
      } else {
         for (DerrickStructure.Entry entry : DerrickStructure.getEntries()) {
            if (DerrickMaterials.getBlock(entry.getComponent()) == null) {
               throw new IllegalStateException("Missing Derrick material block for " + entry.getComponent());
            }

            ItemStack stack = DerrickMaterials.stackFor(entry.getComponent());
            if (stack == null || stack.getItem() == null || stack.stackSize != 1) {
               throw new IllegalStateException("Invalid Derrick material stack for " + entry.getComponent());
            }
         }

         if (DerrickMaterials.getWorldMeta(DerrickStructure.Component.STEEL_FENCE) != 0) {
            throw new IllegalStateException("Steel fence meta drifted");
         } else if (DerrickMaterials.getWorldMeta(DerrickStructure.Component.LIGHT_ENGINEERING) != 7) {
            throw new IllegalStateException("Light engineering meta drifted");
         }
      }
   }

   private static void verifyPipeItem() {
      Item pipeItem = Item.getItemFromBlock(IEContent.blockMetalDevice2);
      if (pipeItem == null) {
         throw new IllegalStateException("IE Fluid Pipe ItemBlock is missing");
      } else {
         ItemStack pipe = new ItemStack(IEContent.blockMetalDevice2, 1, 5);
         if (pipe.getItem() != pipeItem || pipe.getItemDamage() != 5) {
            throw new IllegalStateException("IE Fluid Pipe item mapping mismatch");
         } else if (Item.getItemFromBlock(PetroleumBlocks.WELL_PIPE) != null) {
            throw new IllegalStateException("Well Pipe unexpectedly became player-placeable");
         }
      }
   }
}
