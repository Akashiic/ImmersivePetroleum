package flaxbeard.immersivepetroleum.client;

import blusunrize.immersiveengineering.api.ManualHelper;
import blusunrize.lib.manual.ManualElementItem;
import blusunrize.lib.manual.ManualElementTable;
import blusunrize.lib.manual.ManualEntry.EntryData;
import blusunrize.lib.manual.ManualEntry.ManualEntryBuilder;
import blusunrize.lib.manual.ManualEntry.SpecialElementData;
import blusunrize.lib.manual.ManualInstance;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirBiomeFilter;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirDimensionFilter;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirType;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirTypeRegistry;
import flaxbeard.immersivepetroleum.common.flarestack.FlarestackFuels;
import flaxbeard.immersivepetroleum.common.gasgenerator.GasGeneratorFuels;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRuntime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.world.WorldProvider;
import net.minecraftforge.common.DimensionManager;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

/** The entries of the manual that depend on what is registered. The others are files that the manual of Immersive Engineering loads itself */
public final class PetroleumManual {
   private static final String CATEGORY = "immersivepetroleum:petroleum";

   private PetroleumManual() {
   }

   public static void register() {
      ManualHelper.addConfigGetter(PetroleumManual::config);
      ManualInstance manual = ManualHelper.getManual();

      ManualEntryBuilder reservoirs = new ManualEntryBuilder(manual);
      reservoirs.setContent(() -> describeReservoirs(manual));
      reservoirs.setLocation("immersivepetroleum:reservoir");
      manual.addEntry(manual.getRoot().getOrCreateSubnode(CATEGORY, () -> 100), reservoirs.create(), () -> 0);

      ManualEntryBuilder flarestack = new ManualEntryBuilder(manual);
      flarestack.readFromFile("immersivepetroleum:flarestack");
      flarestack.appendText(() -> listFlarestackFuels(manual));
      manual.addEntry(manual.getRoot().getOrCreateSubnode(CATEGORY, () -> 100), flarestack.create(), () -> 12);
   }

   /** @return what the text of an entry shows for a setting, or null if it is not one of this mod */
   private static Object config(String name) {
      switch (name) {
         case "pumpjack_consumption":
            return PetroleumConfig.pumpjackConsumption;
         case "pumpjack_speed":
            return PetroleumConfig.pumpjackSpeed;
         case "pumpjack_days":
            long min = 1000000L;
            long max = 5000000L;
            ReservoirTypeRegistry registry = ReservoirRuntime.getRegistry();
            ReservoirType oil = registry == null ? null : registry.get("oil");
            if (oil != null) {
               min = oil.getMinSize();
               max = oil.getMaxSize();
            }
            return (int)Math.floor((min + max) / 2.0 / Math.max(1, PetroleumConfig.pumpjackSpeed) / 24000.0);
         case "autolubricant_speedup":
            return 1.25;
         case "portablegenerator_flux":
            GasGeneratorFuels.Fuel fuel = GasGeneratorFuels.get(FluidRegistry.getFluid("gasoline"));
            return fuel == null ? 0 : fuel.flux;
         default:
            return null;
      }
   }

   private static EntryData listFlarestackFuels(ManualInstance manual) {
      TreeSet<String> names = new TreeSet<>();
      for (String id : FlarestackFuels.snapshot()) {
         Fluid fluid = FluidRegistry.getFluid(id);
         if (fluid != null) {
            names.add(fluid.getLocalizedName(new FluidStack(fluid, 1)));
         }
      }

      List<String[]> rows = new ArrayList<>();
      for (String name : names) {
         rows.add(new String[]{"", name});
      }

      StringBuilder text = new StringBuilder();
      List<SpecialElementData> tables = new ArrayList<>();
      int next = 0;
      for (int page = 0; next < rows.size(); page++) {
         int end = Math.min(next + (page == 0 ? 12 : 14), rows.size());
         String key = "flarestack_table" + page;
         text.append("<&").append(key).append(">");
         tables.add(new SpecialElementData(key, 0, new ManualElementTable(manual, rows.subList(next, end).toArray(new String[0][]), false)));
         next = end;
      }
      return new EntryData("", "", text.toString(), tables);
   }

   /** An introduction, then a page for each kind of reservoir */
   private static EntryData describeReservoirs(ManualInstance manual) {
      StringBuilder text = new StringBuilder();
      for (int i = 0; i < 5; i++) {
         String key = "ie.manual.entry.reservoirs.oil" + i;
         if (!StatCollector.canTranslate(key)) {
            break;
         }
         text.append(translate(key));
      }

      List<SpecialElementData> pictures = new ArrayList<>();
      ReservoirTypeRegistry registry = ReservoirRuntime.getRegistry();
      List<ReservoirType> types = registry == null ? Collections.<ReservoirType>emptyList() : new ArrayList<>(registry.getTypes());
      for (ReservoirType type : types) {
         if (type != types.get(0)) {
            text.append("<np>");
         }
         text.append("<&").append(type.getName()).append(">").append(describe(type));
         Fluid fluid = getFluid(type);
         ItemStack bucket = fluid == null ? null : FluidContainerRegistry.fillFluidContainer(new FluidStack(fluid, 1000), new ItemStack(Items.bucket));
         pictures.add(
            new SpecialElementData(
               type.getName(), 0, new ManualElementItem(manual, bucket == null ? Collections.<ItemStack>emptyList() : Collections.singletonList(bucket))
            )
         );
      }
      return new EntryData(translate("ie.manual.entry.reservoirs.title"), translate("ie.manual.entry.reservoirs.subtitle"), text.toString(), pictures);
   }

   private static Fluid getFluid(ReservoirType type) {
      String id = type.getFluidId();
      return FluidRegistry.getFluid(id.substring(id.indexOf(':') + 1));
   }

   /** The files of this game can not hold line breaks */
   private static String translate(String key, Object... parameters) {
      return StatCollector.translateToLocalFormatted(key, parameters).replace("<br>", "\n").replace("\\n", "\n");
   }

   private static String describe(ReservoirType type) {
      String nameKey = "desc.immersivepetroleum.info.reservoir." + type.getName();
      String name = StatCollector.canTranslate(nameKey) ? translate(nameKey) : type.getName();
      char c = name.isEmpty() ? 'x' : Character.toLowerCase(name.charAt(0));
      String article = translate(
         c == 'a' || c == 'e' || c == 'i' || c == 'o' || c == 'u' ? "ie.manual.entry.reservoirs.vowel" : "ie.manual.entry.reservoirs.consonant"
      );

      String dims;
      ReservoirDimensionFilter dimensions = type.getDimensions();
      if (dimensions.getDimensionIds().length > 0) {
         StringBuilder list = new StringBuilder();
         for (int id : dimensions.getDimensionIds()) {
            list.append(list.length() > 0 ? ", " : "").append(dimensionName(id));
         }
         dims = translate(
            dimensions.getMode() == ReservoirDimensionFilter.Mode.BLACKLIST ? "ie.manual.entry.reservoirs.dim.invalid" : "ie.manual.entry.reservoirs.dim.valid",
            name, list.toString(), article
         );
      } else {
         dims = translate("ie.manual.entry.reservoirs.dim.any", name, article);
      }

      String biomes;
      ReservoirBiomeFilter filter = type.getBiomes();
      TreeSet<String> names = new TreeSet<>();
      for (int id : filter.getBiomeIds()) {
         BiomeGenBase biome = id >= 0 && id < BiomeGenBase.getBiomeGenArray().length ? BiomeGenBase.getBiomeGenArray()[id] : null;
         names.add(biome == null ? Integer.toString(id) : biome.biomeName);
      }
      for (String dictionary : filter.getDictionaryTypes()) {
         names.add("#" + dictionary.toLowerCase());
      }
      if (!names.isEmpty()) {
         StringBuilder list = new StringBuilder();
         for (String biome : names) {
            list.append(list.length() > 0 ? ", " : "").append(biome);
         }
         biomes = translate(
            filter.getMode() == ReservoirBiomeFilter.Mode.BLACKLIST ? "ie.manual.entry.reservoirs.bio.invalid" : "ie.manual.entry.reservoirs.bio.valid",
            list.toString()
         );
      } else {
         biomes = translate("ie.manual.entry.reservoirs.bio.any");
      }

      Fluid fluid = getFluid(type);
      String fluidName = fluid == null ? type.getFluidId() : fluid.getLocalizedName(new FluidStack(fluid, 1));
      String replenish = "";
      if (type.getResidualPerTick() > 0) {
         replenish = type.getEquilibrium() > 0
            ? translate("ie.manual.entry.reservoirs.replenish", type.getResidualPerTick(), fluidName, (int)(type.getEquilibrium() / 1000))
            : translate("ie.manual.entry.reservoirs.replenish_depleted", type.getResidualPerTick(), fluidName);
      }
      return translate("ie.manual.entry.reservoirs.content", dims, fluidName, type.getMinSize() / 1000, type.getMaxSize() / 1000, replenish, biomes);
   }

   private static String dimensionName(int id) {
      return DimensionManager.isDimensionRegistered(id) ? WorldProvider.getProviderForDimension(id).getDimensionName() : String.valueOf(id);
   }
}
