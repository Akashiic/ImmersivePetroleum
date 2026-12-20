package flaxbeard.immersivepetroleum.common.items;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirNoiseFieldV1;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirType;
import flaxbeard.immersivepetroleum.common.motorboat.EntityMotorboat;
import flaxbeard.immersivepetroleum.common.motorboat.MotorboatUpgrade;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRecord;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirResolver;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRuntime;
import java.util.List;
import java.util.Locale;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.Fluid;

/**
 * Port of upstream's DebugItem ("IP Debugging Tool"). Not in the creative tab; get it with
 * /give @p immersivepetroleum:debug. Sneak + right-click in the air cycles the mode (upstream
 * uses sneak + scroll, which would need a client packet here).
 */
public final class ItemDebug extends Item {
   public enum Mode {
      DISABLED("Disabled"),
      INFO_SPEEDBOAT("Info: Speedboat"),
      SEEDBASED_RESERVOIR("Seed-Based Reservoir: Noise."),
      SEEDBASED_RESERVOIR_AREA_TEST("Seed-Based Reservoir: Testing."),
      RESERVOIR_TYPES("Reservoir types valid here");

      public final String display;

      Mode(String display) {
         this.display = display;
      }

      static Mode fromId(int id) {
         return id >= 0 && id < values().length ? values()[id] : DISABLED;
      }
   }

   public ItemDebug() {
      this.setMaxStackSize(1);
      this.setUnlocalizedName("immersivepetroleum.debug");
      this.setTextureName("minecraft:stick");
   }

   public static Mode getMode(ItemStack stack) {
      return stack != null && stack.hasTagCompound() ? Mode.fromId(stack.getTagCompound().getInteger("mode")) : Mode.DISABLED;
   }

   private static void setMode(ItemStack stack, Mode mode) {
      if (!stack.hasTagCompound()) {
         stack.setTagCompound(new NBTTagCompound());
      }
      stack.getTagCompound().setInteger("mode", mode.ordinal());
   }

   @Override
   public String getItemStackDisplayName(ItemStack stack) {
      return EnumChatFormatting.LIGHT_PURPLE + "IP Debugging Tool";
   }

   @Override
   @SuppressWarnings({"rawtypes", "unchecked"})
   public void addInformation(ItemStack stack, EntityPlayer player, List tooltip, boolean advanced) {
      tooltip.add(EnumChatFormatting.GRAY + "[Sneak + Right-Click] Change mode (in Testing mode: refill, or change mode off a reservoir).");
      Mode mode = getMode(stack);
      tooltip.add(EnumChatFormatting.DARK_GRAY + "  " + (mode == Mode.DISABLED ? "Disabled." : mode.display));
      tooltip.add(EnumChatFormatting.DARK_RED + "You're not supposed to have this.");
   }

   @Override
   public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
      if (world.isRemote) {
         return stack;
      }
      Mode mode = getMode(stack);
      if (player.isSneaking() && mode != Mode.SEEDBASED_RESERVOIR_AREA_TEST) {
         mode = Mode.fromId((mode.ordinal() + 1) % Mode.values().length);
         setMode(stack, mode);
         player.addChatMessage(new ChatComponentText(mode.display));
         return stack;
      }
      int x = (int)Math.floor(player.posX);
      int z = (int)Math.floor(player.posZ);
      switch (mode) {
         case SEEDBASED_RESERVOIR:
            double noise = new ReservoirNoiseFieldV1(world.getSeed()).sample(x, z);
            player.addChatMessage(new ChatComponentText(x + " " + z + ": " + noise));
            break;
         case SEEDBASED_RESERVOIR_AREA_TEST:
            if (player.isSneaking() && !hasReservoir(world, x, z)) {
               mode = Mode.fromId((mode.ordinal() + 1) % Mode.values().length);
               setMode(stack, mode);
               player.addChatMessage(new ChatComponentText(mode.display));
            } else {
               areaTest(world, player, x, z);
            }
            break;
         case RESERVOIR_TYPES:
            listTypes(world, player, x, (int)Math.floor(player.posY), z);
            break;
         default:
            break;
      }
      return stack;
   }

   private static boolean hasReservoir(World world, int x, int z) {
      return ReservoirRuntime.getResolver().resolveOrCreate(world, x, z).isSuccess();
   }

   private static void areaTest(World world, EntityPlayer player, int x, int z) {
      ReservoirResolver.Result found = ReservoirRuntime.getResolver().resolveOrCreate(world, x, z);
      if (!found.isSuccess()) {
         player.addChatMessage(new ChatComponentText(EnumChatFormatting.RED + "No Reservoir Here."));
         return;
      }
      ReservoirRecord record = found.getRecord();
      if (player.isSneaking()) {
         record.setAmount(record.getCapacity());
         player.addChatMessage(new ChatComponentText("Reservoir Refilled."));
         return;
      }
      double strength = found.getFieldStrength();
      Fluid fluid = FluidRegistry.getFluid(found.getType().getFluidId());
      String out = String.format(Locale.ENGLISH, "N: %.3f, A: %d/%d, P: %.3f, F: %d, T: %s",
         new ReservoirNoiseFieldV1(world.getSeed()).sample(x, z), record.getAmount(), record.getCapacity(),
         record.getPressure(strength), record.getPressureLimitedFlow(strength),
         fluid != null ? fluid.getLocalizedName() : found.getType().getFluidId());
      if (record.isInfinite()) {
         out += " (" + EnumChatFormatting.LIGHT_PURPLE + "Infinite" + EnumChatFormatting.RESET + ")";
      }
      player.addChatMessage(new ChatComponentText(out));
   }

   private static void listTypes(World world, EntityPlayer player, int x, int y, int z) {
      BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
      player.addChatMessage(new ChatComponentText("DIM" + world.provider.dimensionId + " / " + (biome != null ? biome.biomeName : "?")));
      for (ReservoirType type : ReservoirRuntime.getRegistry().getTypes()) {
         boolean dim = type.getDimensions().isValid(world.provider.dimensionId);
         boolean bio = type.getBiomes().isValid(biome);
         String line = type.getName() + (dim ? EnumChatFormatting.GREEN : EnumChatFormatting.RED) + " Dimension"
            + (bio ? EnumChatFormatting.GREEN : EnumChatFormatting.RED) + " Biome" + EnumChatFormatting.RESET
            + (dim && bio ? " (can spawn here)" : "");
         player.addChatMessage(new ChatComponentText(line));
      }
   }

   /** Called from EntityMotorboat.interactFirst when the player holds this item. */
   public static boolean onMotorboatClick(EntityMotorboat boat, EntityPlayer player, ItemStack stack) {
      if (getMode(stack) != Mode.INFO_SPEEDBOAT) {
         return false;
      }
      if (!boat.worldObj.isRemote) {
         player.addChatMessage(new ChatComponentText("-- Speedboat --"));
         int amount = boat.fuelAmount();
         Fluid fluid = boat.stateCopy().fuel() == null ? null : FluidRegistry.getFluid(boat.stateCopy().fuel());
         player.addChatMessage(new ChatComponentText(amount <= 0 || fluid == null ? "Tank: Empty"
            : "Tank: " + amount + "/" + boat.stateCopy().capacity() + "mB of " + fluid.getLocalizedName()));
         int i = 0;
         for (MotorboatUpgrade upgrade : MotorboatUpgrade.values()) {
            if (boat.hasUpgrade(upgrade)) {
               player.addChatMessage(new ChatComponentText("Upgrade " + ++i + ": " + upgrade.id));
            }
         }
         if (i == 0) {
            player.addChatMessage(new ChatComponentText("Upgrades: none"));
         }
      }
      return true;
   }
}
