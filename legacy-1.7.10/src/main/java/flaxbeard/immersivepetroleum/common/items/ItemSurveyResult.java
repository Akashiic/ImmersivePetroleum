package flaxbeard.immersivepetroleum.common.items;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.client.gui.GuiSurveyReport;
import flaxbeard.immersivepetroleum.common.survey.SurveyReport;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

public final class ItemSurveyResult extends Item {
   public ItemSurveyResult() {
      this.setUnlocalizedName("immersivepetroleum.surveyResult");
      this.setTextureName("immersivepetroleum:survey_result");
      this.setMaxStackSize(1);
   }

   public static SurveyReport readReport(ItemStack stack) {
      if (stack != null && stack.hasTagCompound()) {
         SurveyReport.require(stack.getTagCompound(), "immersivepetroleumSurvey", 10);
         return SurveyReport.read(stack.getTagCompound().getCompoundTag("immersivepetroleumSurvey"));
      } else {
         throw new IllegalArgumentException("missing survey");
      }
   }

   public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
      if (world.isRemote) {
         open(stack);
      }

      return stack;
   }

   @SideOnly(Side.CLIENT)
   private static void open(ItemStack stack) {
      try {
         Minecraft.getMinecraft().displayGuiScreen(new GuiSurveyReport(readReport(stack)));
      } catch (RuntimeException var2) {
         Minecraft.getMinecraft().thePlayer.addChatMessage(new ChatComponentTranslation("survey.immersivepetroleum.invalid_report", new Object[0]));
      }
   }

   @SideOnly(Side.CLIENT)
   public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
      try {
         SurveyReport report = readReport(stack);
         lines.add(StatCollector.translateToLocal("survey.immersivepetroleum.open"));
         lines.add("X " + report.getX() + " / Z " + report.getZ() + " / DIM " + report.getDimension());
         if (!report.isMap()) {
            Fluid fluid = FluidRegistry.getFluid(report.getFluid());
            lines.add(fluid == null ? report.getFluid() : fluid.getLocalizedName(new FluidStack(fluid, 1)));
            lines.add(report.getPercentage() + "% / " + report.getExpected() + " mB/t");
         }

         if (advanced) {
            lines.add(report.getId().toString());
         }
      } catch (RuntimeException var7) {
         lines.add(StatCollector.translateToLocal("survey.immersivepetroleum.invalid_report"));
      }
   }
}
