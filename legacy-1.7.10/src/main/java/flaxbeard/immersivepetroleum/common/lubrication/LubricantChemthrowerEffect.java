package flaxbeard.immersivepetroleum.common.lubrication;

import blusunrize.immersiveengineering.api.tool.ChemthrowerHandler.ChemthrowerEffect;
import blusunrize.immersiveengineering.common.Config;
import blusunrize.immersiveengineering.common.util.IEPotions;
import flaxbeard.immersivepetroleum.api.crafting.LubricantHandler;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;

public final class LubricantChemthrowerEffect extends ChemthrowerEffect {
   private final boolean slippery;

   public LubricantChemthrowerEffect(boolean slippery) {
      this.slippery = slippery;
   }

   public void applyToEntity(EntityLivingBase target, EntityPlayer shooter, ItemStack thrower, Fluid fluid) {
      if (target != null && !target.worldObj.isRemote && LubricantHandler.isValidLube(fluid)) {
         if (this.slippery && IEPotions.slippery != null) {
            target.addPotionEffect(new PotionEffect(IEPotions.slippery.id, 60, 1));
         }

         if (PetroleumConfig.enableOilCan && target instanceof EntityIronGolem) {
            int amount = Math.max(1, Config.getInt("chemthrower_consumption") / LubricantHandler.getLubeAmount(fluid)) * 4 / 3;
            extend(target, Potion.moveSpeed, amount);
            extend(target, Potion.damageBoost, amount);
         }
      }
   }

   private static void extend(EntityLivingBase target, Potion potion, int amount) {
      PotionEffect previous = target.getActivePotionEffect(potion);
      if (previous == null || previous.getAmplifier() <= 1) {
         int ticks = Math.min(1200, amount + (previous == null ? 0 : previous.getDuration()));
         if (ticks > 0) {
            target.addPotionEffect(new PotionEffect(potion.id, ticks, 1));
         }
      }
   }

   public void applyToBlock(World world, MovingObjectPosition hit, EntityPlayer shooter, ItemStack thrower, Fluid fluid) {
      if (world != null && !world.isRemote && hit != null && PetroleumConfig.enableOilCan && LubricantHandler.isValidLube(fluid)) {
         int ticks = Math.max(1, Config.getInt("chemthrower_consumption") / LubricantHandler.getLubeAmount(fluid)) * 2 / 3;
         LubricationMachines.Target target = LubricationMachines.resolve(world, hit.blockX, hit.blockY, hit.blockZ);
         if (target != null && ticks > 0) {
            LubricationWorldData.get(world).apply(target, fluid.getName(), ticks, true, 1200);
         }
      }
   }
}
