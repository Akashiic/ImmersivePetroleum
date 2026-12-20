package flaxbeard.immersivepetroleum.common.gasgenerator;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import blusunrize.immersiveengineering.common.IEContent;
import java.util.ArrayList;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

public final class BlockGasGenerator extends BlockContainer {
   public BlockGasGenerator() {
      super(Material.iron);
      this.setBlockName("immersivepetroleum.gasGenerator");
      this.setBlockTextureName("iron_block");
      this.setHardness(5.0F);
      this.setResistance(6.0F);
      this.setStepSound(soundTypeMetal);
      this.setHarvestLevel("pickaxe", 0);
      this.setLightOpacity(0);
      this.setCreativeTab(ImmersiveEngineering.creativeTab);
      this.setBlockBounds(1.0E-4F, 1.0E-4F, 1.0E-4F, 0.9999F, 0.9999F, 0.9999F);
   }

   public TileEntity createNewTileEntity(World world, int meta) {
      return new TileEntityGasGenerator();
   }

   public boolean isOpaqueCube() {
      return false;
   }

   public boolean renderAsNormalBlock() {
      return false;
   }

   public int getRenderType() {
      return -1;
   }

   public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hx, float hy, float hz) {
      TileEntity raw = world.getTileEntity(x, y, z);
      if (!(raw instanceof TileEntityGasGenerator) || player == null) {
         return false;
      } else if (world.isRemote) {
         return true;
      } else {
         TileEntityGasGenerator tile = (TileEntityGasGenerator)raw;
         ItemStack held = player.getCurrentEquippedItem();
         if (held != null && held.getItem() == IEContent.itemTool && held.getItemDamage() == 0 && tile.rotate()) {
            return true;
         } else if (tile.interactContainer(player)) {
            flaxbeard.immersivepetroleum.common.achievements.PetroleumAchievements.grant(player, "gas_generator");
            return true;
         } else if (player.isSneaking()) {
            return tile.pickup(player);
         } else {
            player.addChatComponentMessage(
               new ChatComponentTranslation(
                  "gasgenerator.immersivepetroleum.contents",
                  new Object[]{tile.getStoredEnergy(), TileEntityGasGenerator.storageCapacity(), tile.getFuelAmount(), tile.getPaidTicks()}
               )
            );
            return true;
         }
      }
   }

   public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean harvest) {
      TileEntity raw = world.getTileEntity(x, y, z);
      return !world.isRemote && raw instanceof TileEntityGasGenerator && !((TileEntityGasGenerator)raw).prepareBreak(player)
         ? false
         : super.removedByPlayer(world, player, x, y, z, false);
   }

   public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int meta, int fortune) {
      ArrayList<ItemStack> drops = new ArrayList<>();
      TileEntity raw = world.getTileEntity(x, y, z);
      if (raw instanceof TileEntityGasGenerator && !((TileEntityGasGenerator)raw).isPublished() && !((TileEntityGasGenerator)raw).isBusy()) {
         drops.add(((TileEntityGasGenerator)raw).packedStack());
      }

      return drops;
   }

   public boolean rotateBlock(World world, int x, int y, int z, ForgeDirection axis) {
      TileEntity raw = world.getTileEntity(x, y, z);
      return raw instanceof TileEntityGasGenerator && ((TileEntityGasGenerator)raw).rotate();
   }
}
