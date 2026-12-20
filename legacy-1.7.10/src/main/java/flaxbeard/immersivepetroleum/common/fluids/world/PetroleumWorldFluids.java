package flaxbeard.immersivepetroleum.common.fluids.world;

import blusunrize.immersiveengineering.api.tool.ChemthrowerHandler;
import blusunrize.immersiveengineering.api.tool.ChemthrowerHandler.ChemthrowerEffect_Potion;
import blusunrize.immersiveengineering.common.util.IEPotions;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.eventhandler.Event.Result;
import cpw.mods.fml.common.registry.GameRegistry;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluid;
import flaxbeard.immersivepetroleum.common.fluids.PetroleumFluids;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class PetroleumWorldFluids {
   private static final Map<String, BlockPetroleumFluid> BLOCKS = new LinkedHashMap<>();
   private static final Map<String, ItemPetroleumBucket> BUCKETS = new LinkedHashMap<>();
   private static boolean registered;
   private static boolean initialized;

   private PetroleumWorldFluids() {
   }

   public static synchronized void registerAll() {
      if (!registered) {
         for (PetroleumFluids.RegisteredFluid fluid : PetroleumFluids.getRegisteredFluids()) {
            String name = fluid.getSpec().getRegistryName();
            BlockPetroleumFluid block = new BlockPetroleumFluid((PetroleumFluid)fluid.getCandidate());
            ItemPetroleumBucket bucket = new ItemPetroleumBucket(block, fluid.getSpec().getFallbackTint());
            GameRegistry.registerBlock(block, (Class)null, name + "_fluid_block");
            GameRegistry.registerItem(bucket, name + "_bucket");
            BLOCKS.put(name, block);
            BUCKETS.put(name, bucket);
            FluidContainerRegistry.registerFluidContainer(
               new FluidStack(fluid.getCurrentDefault(), 1000), new ItemStack(bucket), new ItemStack(Items.bucket)
            );
         }

         MinecraftForge.EVENT_BUS.register(new PetroleumWorldFluids());
         registered = true;
      }
   }

   public static synchronized void initializeEffects() {
      if (!initialized) {
         if (registered && IEPotions.flammable != null && IEPotions.slippery != null) {
            for (String name : new String[]{"crudeoil", "gasoline", "naphtha", "benzol", "napalm"}) {
               ChemthrowerHandler.registerEffect(name, new ChemthrowerEffect_Potion(null, 0.0F, IEPotions.flammable, 60, "napalm".equals(name) ? 2 : 1));
               ChemthrowerHandler.registerFlammable(name);
            }

            initialized = true;
         } else {
            throw new IllegalStateException("IE/Petroleum fluid effects initialized out of order");
         }
      }
   }

   public static BlockPetroleumFluid block(String name) {
      return BLOCKS.get(name);
   }

   public static ItemPetroleumBucket bucket(String name) {
      return BUCKETS.get(name);
   }

   public static Map<String, BlockPetroleumFluid> blocks() {
      return Collections.unmodifiableMap(BLOCKS);
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public void fillBucket(FillBucketEvent event) {
      if (!event.isCanceled()
         && event.getResult() == Result.DEFAULT
         && event.current != null
         && event.current.getItem() == Items.bucket
         && event.current.stackSize > 0
         && event.target != null
         && event.target.typeOfHit == MovingObjectType.BLOCK) {
         int x = event.target.blockX;
         int y = event.target.blockY;
         int z = event.target.blockZ;
         if (event.world.blockExists(x, y, z)) {
            Block raw = event.world.getBlock(x, y, z);
            if (raw instanceof BlockPetroleumFluid) {
               EntityPlayer player = event.entityPlayer;
               int heldCount = event.current.stackSize;
               if (event.world.getBlockMetadata(x, y, z) == 0
                  && player.worldObj == event.world
                  && !player.isDead
                  && player.getCurrentEquippedItem() == event.current
                  && !(player.getDistanceSq(x + 0.5, y + 0.5, z + 0.5) > 64.0)
                  && event.world.canMineBlock(player, x, y, z)
                  && player.canPlayerEdit(x, y, z, event.target.sideHit, event.current)
                  && hasDestination(player, event.current)) {
                  ItemPetroleumBucket bucket = BUCKETS.get(((BlockPetroleumFluid)raw).fluidName());
                  if (bucket == null || event.world.getBlock(x, y, z) != raw || event.world.getBlockMetadata(x, y, z) != 0) {
                     event.setCanceled(true);
                  } else if (player.getCurrentEquippedItem() != event.current
                     || event.current.stackSize != heldCount
                     || !hasDestination(player, event.current)
                     || !((BlockPetroleumFluid)raw).canDrain(event.world, x, y, z)) {
                     event.setCanceled(true);
                  } else if (!event.world.isRemote && ((BlockPetroleumFluid)raw).drain(event.world, x, y, z, true) == null) {
                     event.setCanceled(true);
                  } else {
                     event.result = new ItemStack(bucket);
                     event.setResult(Result.ALLOW);
                  }
               } else {
                  event.setCanceled(true);
               }
            }
         }
      }
   }

   private static boolean hasDestination(EntityPlayer player, ItemStack held) {
      if (held.stackSize != 1 && !player.capabilities.isCreativeMode) {
         for (int slot = 0; slot < 36; slot++) {
            if (player.inventory.getStackInSlot(slot) == null) {
               return true;
            }
         }

         return false;
      } else {
         return true;
      }
   }
}
