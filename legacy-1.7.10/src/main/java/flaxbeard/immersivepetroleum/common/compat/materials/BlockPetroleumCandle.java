package flaxbeard.immersivepetroleum.common.compat.materials;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;

public final class BlockPetroleumCandle extends Block {
   private static volatile int renderId;

   public BlockPetroleumCandle() {
      super(Material.clay);
      this.setHardness(0.1F);
      this.setStepSound(soundTypeCloth);
      this.setLightOpacity(0);
      this.setBlockName("immersivepetroleum.candle");
      this.setBlockTextureName("minecraft:hardened_clay");
      this.setCreativeTab(ImmersiveEngineering.creativeTab);
   }

   public static void setRenderId(int id) {
      if (id > 0) {
         renderId = id;
      }
   }

   public int getRenderType() {
      return renderId;
   }

   public boolean isOpaqueCube() {
      return false;
   }

   public boolean renderAsNormalBlock() {
      return false;
   }

   public int getRenderColor(int metadata) {
      return 15917220;
   }

   public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
      return 15917220;
   }

   public int getLightValue(IBlockAccess world, int x, int y, int z) {
      return PetroleumCandleGeometry.light(world.getBlockMetadata(x, y, z));
   }

   public boolean canPlaceBlockAt(World world, int x, int y, int z) {
      return super.canPlaceBlockAt(world, x, y, z) && world.blockExists(x, y - 1, z) && world.isSideSolid(x, y - 1, z, ForgeDirection.UP);
   }

   public void setBlockBoundsBasedOnState(IBlockAccess world, int x, int y, int z) {
      double[] box = PetroleumCandleGeometry.bounds(PetroleumCandleGeometry.count(world.getBlockMetadata(x, y, z)));
      this.setBlockBounds((float)box[0], (float)box[1], (float)box[2], (float)box[3], (float)box[4], (float)box[5]);
   }

   public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
      this.setBlockBoundsBasedOnState(world, x, y, z);
      return super.getCollisionBoundingBoxFromPool(world, x, y, z);
   }

   public Item getItemDropped(int metadata, Random random, int fortune) {
      return Item.getItemFromBlock(this);
   }

   public int quantityDropped(int metadata, int fortune, Random random) {
      return PetroleumCandleGeometry.count(metadata);
   }

   public int damageDropped(int metadata) {
      return 0;
   }

   public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX, float hitY, float hitZ) {
      int metadata = world.getBlockMetadata(x, y, z);
      ItemStack held = player.getCurrentEquippedItem();
      boolean extinguish = held == null && PetroleumCandleGeometry.lit(metadata);
      boolean ignition = held != null && (held.getItem() == Items.flint_and_steel || held.getItem() == Items.fire_charge);
      if (!extinguish && !ignition) {
         return false;
      } else if (!world.canMineBlock(player, x, y, z) || !player.canPlayerEdit(x, y, z, side, held)) {
         return false;
      } else if (world.isRemote) {
         return true;
      } else if (extinguish) {
         setLit(world, x, y, z, metadata, false);
         emitSmoke(world, x, y, z, PetroleumCandleGeometry.count(metadata));
         world.playSoundEffect(x + 0.5, y + 0.5, z + 0.5, "random.fizz", 0.5F, 1.8F);
         return true;
      } else {
         if (!PetroleumCandleGeometry.lit(metadata)) {
            setLit(world, x, y, z, metadata, true);
            if (!player.capabilities.isCreativeMode) {
               if (held.getItem() == Items.flint_and_steel) {
                  held.damageItem(1, player);
               } else {
                  held.stackSize--;
               }
            }

            player.inventory.markDirty();
            world.playSoundEffect(x + 0.5, y + 0.5, z + 0.5, "fire.ignite", 1.0F, 1.0F);
         }

         return true;
      }
   }

   @SideOnly(Side.CLIENT)
   public void randomDisplayTick(World world, int x, int y, int z, Random random) {
      int metadata = world.getBlockMetadata(x, y, z);
      if (PetroleumCandleGeometry.lit(metadata)) {
         int count = PetroleumCandleGeometry.count(metadata);

         for (int i = 0; i < PetroleumCandleGeometry.flames(count); i++) {
            double px = x + PetroleumCandleGeometry.flameX(count, i);
            double py = y + PetroleumCandleGeometry.flameY(count, i);
            double pz = z + PetroleumCandleGeometry.flameZ(count, i);
            world.spawnParticle("flame", px, py, pz, 0.0, 0.0, 0.0);
            if (random.nextFloat() < 0.3F) {
               world.spawnParticle("smoke", px, py, pz, 0.0, 0.0, 0.0);
            }
         }

         if (random.nextInt(20) == 0) {
            world.playSound(x + 0.5, y + 0.5, z + 0.5, "fire.fire", 0.12F + random.nextFloat() * 0.08F, 0.8F + random.nextFloat() * 0.35F, false);
         }
      }
   }

   private static void setLit(World world, int x, int y, int z, int oldMetadata, boolean lit) {
      int next = PetroleumCandleGeometry.metadata(PetroleumCandleGeometry.count(oldMetadata), lit);
      if (oldMetadata != next) {
         if (!world.setBlockMetadataWithNotify(x, y, z, next, 3)) {
            throw new IllegalStateException("candle metadata update failed");
         } else {
            world.func_147451_t(x, y, z);
         }
      }
   }

   private static void emitSmoke(World world, int x, int y, int z, int count) {
      if (world instanceof WorldServer) {
         WorldServer server = (WorldServer)world;

         for (int i = 0; i < PetroleumCandleGeometry.flames(count); i++) {
            server.func_147487_a(
               "smoke",
               x + PetroleumCandleGeometry.flameX(count, i),
               y + PetroleumCandleGeometry.flameY(count, i),
               z + PetroleumCandleGeometry.flameZ(count, i),
               2,
               0.0,
               0.035,
               0.0,
               0.005
            );
         }
      }
   }
}
