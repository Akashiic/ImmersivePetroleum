package flaxbeard.immersivepetroleum.client;

import blusunrize.immersiveengineering.api.ManualHelper;
import blusunrize.immersiveengineering.api.ManualPageMultiblock;
import blusunrize.immersiveengineering.api.MultiblockHandler.IMultiblock;
import blusunrize.lib.manual.IManualPage;
import blusunrize.lib.manual.ManualInstance;
import blusunrize.lib.manual.ManualPages.Crafting;
import blusunrize.lib.manual.ManualPages.ItemDisplay;
import blusunrize.lib.manual.ManualPages.Text;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirBiomeFilter;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirDimensionFilter;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirType;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirTypeRegistry;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import flaxbeard.immersivepetroleum.common.flarestack.FlarestackFuels;
import flaxbeard.immersivepetroleum.common.gasgenerator.GasGeneratorFuels;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockCokerUnit;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockDerrick;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockDistillationTower;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockHydrotreater;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockOilTank;
import flaxbeard.immersivepetroleum.common.multiblock.MultiblockPumpjack;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRuntime;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

/**
 * The Immersive Petroleum manual category, with upstream's canonical text.
 *
 * <p>Layout (multiblock, item and recipe pages, link anchors) comes from
 * {@code manual/structure.json}; the text comes from the lang files, both generated from upstream by
 * {@code tools/gen_manual.py}. Upstream's manual flows text across pages by itself; IE's 1.7.10 manual
 * does not, so each text block is cut into pages here with the manual's own font, again whenever the
 * language or resource packs change. The reservoir entry and the flarestack fuel list are built from the
 * live registries, as upstream does.</p>
 */
@SideOnly(Side.CLIENT)
public final class PetroleumManual implements IResourceManagerReloadListener {
   public static final String CATEGORY = "immersivepetroleum";
   private static final int WIDTH = 120;
   private static final int TEXT_LINES = 16;
   private static final int ITEM_LINES = 13;
   private static final int CRAFTING_LINES = 9;
   private static final Pattern TOKEN = Pattern.compile("<link;[^>]*>|<br>|<np>|\\s+|[^\\s<]+|<");
   private static final Pattern LINK_ANCHOR = Pattern.compile("<link;immersivepetroleum\\.([a-z_]+);([^;>]*);@([A-Za-z0-9_]+)>");
   private static final Pattern CONFIG = Pattern.compile("<ipconfig;([a-z_]+)>");
   private static final Pattern KEY = Pattern.compile("<ipkey;([^>]+)>");
   private static final Map<String, IMultiblock> MULTIBLOCKS = new HashMap<>();
   private static final List<String> ORDER = new ArrayList<>();
   private static final Map<String, List<Element>> ENTRIES = new LinkedHashMap<>();
   private static boolean registered;

   private PetroleumManual() {
   }

   public static void register() {
      if (registered) {
         return;
      }

      ManualInstance manual = ManualHelper.getManual();
      if (manual == null) {
         throw new IllegalStateException("Petroleum manual requires initialized IE client");
      }

      MULTIBLOCKS.put("derrick", MultiblockDerrick.INSTANCE);
      MULTIBLOCKS.put("pumpjack", MultiblockPumpjack.INSTANCE);
      MULTIBLOCKS.put("oiltank", MultiblockOilTank.INSTANCE);
      MULTIBLOCKS.put("distillationtower", MultiblockDistillationTower.INSTANCE);
      MULTIBLOCKS.put("hydrotreater", MultiblockHydrotreater.INSTANCE);
      MULTIBLOCKS.put("cokerunit", MultiblockCokerUnit.INSTANCE);
      Map<String, List<Element>> canonical = loadStructure();

      // Backport-only entries keep their own .0/.1 text: the journey overview, the IE drill
      // lubrication upgrade and napalm's 1.7.10 recipe (dry bucket and bottling).
      legacy("journey");
      ENTRIES.put("reservoir", null);
      for (Map.Entry<String, List<Element>> entry : canonical.entrySet()) {
         if (entry.getKey().equals("flarestack")) {
            legacy("drilloil", "toolupgrade_drill_lube");
         }
         if (entry.getKey().equals("molotov")) {
            legacy("napalm", "napalm_dry_bucket");
         }
         ENTRIES.put(entry.getKey(), entry.getValue());
      }

      for (String key : ENTRIES.keySet()) {
         ORDER.add(key);
         manual.addEntry("immersivepetroleum." + key, CATEGORY, new IManualPage[]{new Text(manual, "")});
      }

      registered = true;
      rebuild();
      ((IReloadableResourceManager)Minecraft.getMinecraft().getResourceManager()).registerReloadListener(new PetroleumManual());
   }

   @Override
   public void onResourceManagerReload(IResourceManager manager) {
      rebuild();
   }

   private static void legacy(String key, String... recipes) {
      List<Element> elements = new ArrayList<>();
      elements.add(Element.text("ie.manual.entry.immersivepetroleum." + key + ".0"));
      elements.add(Element.text("ie.manual.entry.immersivepetroleum." + key + ".1"));
      for (String recipe : recipes) {
         elements.add(Element.crafting(new String[]{"immersivepetroleum:" + recipe}));
      }
      ENTRIES.put(key, elements);
   }

   private static Map<String, List<Element>> loadStructure() {
      Map<String, List<Element>> out = new LinkedHashMap<>();
      ResourceLocation location = new ResourceLocation("immersivepetroleum", "manual/structure.json");
      try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(location).getInputStream()) {
         JsonArray entries = new JsonParser().parse(new InputStreamReader(in, "UTF-8")).getAsJsonArray();
         for (JsonElement raw : entries) {
            JsonObject entry = raw.getAsJsonObject();
            String key = entry.get("key").getAsString();
            List<Element> elements = new ArrayList<>();
            for (JsonElement rawPage : entry.getAsJsonArray("pages")) {
               JsonObject page = rawPage.getAsJsonObject();
               if (page.has("anchor")) {
                  elements.add(Element.anchor(page.get("anchor").getAsString()));
               }
               if (page.has("text")) {
                  elements.add(Element.text("ie.manual.entry.immersivepetroleum." + key + "." + page.get("text").getAsString()));
               } else if (page.has("multiblock")) {
                  elements.add(Element.multiblock(page.get("multiblock").getAsString()));
               } else if (page.has("crafting")) {
                  elements.add(Element.crafting(strings(page.getAsJsonArray("crafting"))));
               } else if (page.has("items")) {
                  elements.add(Element.items(strings(page.getAsJsonArray("items"))));
               }
            }
            if (key.equals("flarestack")) {
               elements.add(Element.flarestackFuels());
            }
            // The machines' "Connections" pages written for the backport stay at the end.
            elements.add(Element.text("ie.manual.entry.immersivepetroleum." + key + ".2").onNewPage());
            out.put(key, elements);
         }
      } catch (Exception e) {
         throw new IllegalStateException("Unreadable manual structure " + location, e);
      }
      return out;
   }

   private static String[] strings(JsonArray array) {
      String[] out = new String[array.size()];
      for (int i = 0; i < out.length; i++) {
         out[i] = array.get(i).getAsString();
      }
      return out;
   }

   /** Lays every entry out for the current language and font, then installs the pages. */
   public static synchronized void rebuild() {
      ManualInstance manual = ManualHelper.getManual();
      if (!registered || manual == null || manual.fontRenderer == null) {
         return;
      }

      FontRenderer font = manual.fontRenderer;
      boolean unicode = font.getUnicodeFlag();
      font.setUnicodeFlag(true);
      Map<String, Map<String, Integer>> anchors = new HashMap<>();
      Map<String, List<PageSpec>> layouts = new LinkedHashMap<>();
      try {
         for (String key : ORDER) {
            List<Element> elements = key.equals("reservoir") ? reservoirElements() : ENTRIES.get(key);
            Map<String, Integer> entryAnchors = new HashMap<>();
            layouts.put(key, layout(font, elements, entryAnchors));
            anchors.put(key, entryAnchors);
         }
      } finally {
         font.setUnicodeFlag(unicode);
      }

      for (Map.Entry<String, List<PageSpec>> layout : layouts.entrySet()) {
         List<IManualPage> pages = new ArrayList<>();
         for (PageSpec spec : layout.getValue()) {
            IManualPage page = spec.create(manual, resolveAnchors(spec.text, anchors));
            if (page != null) {
               pages.add(page);
            }
         }
         if (pages.isEmpty()) {
            pages.add(new Text(manual, ""));
         }
         ManualInstance.ManualEntry entry = manual.getEntry("immersivepetroleum." + layout.getKey());
         if (entry != null) {
            entry.setPages(pages.toArray(new IManualPage[0]));
         }
      }
   }

   private static String resolveAnchors(String text, Map<String, Map<String, Integer>> anchors) {
      Matcher m = LINK_ANCHOR.matcher(text);
      StringBuffer out = new StringBuffer();
      while (m.find()) {
         Map<String, Integer> entry = anchors.get(m.group(1));
         Integer page = entry == null ? null : entry.get(m.group(3));
         m.appendReplacement(out, Matcher.quoteReplacement("<link;immersivepetroleum." + m.group(1) + ";" + m.group(2) + ";" + (page == null ? 0 : page) + ">"));
      }
      m.appendTail(out);
      return out.toString();
   }

   private static List<PageSpec> layout(FontRenderer font, List<Element> elements, Map<String, Integer> anchors) {
      List<PageSpec> pages = new ArrayList<>();
      PageSpec open = null;
      for (Element element : elements) {
         switch (element.kind) {
            case ANCHOR:
               anchors.put(element.value, open != null && open.room > 0 ? pages.size() - 1 : pages.size());
               break;
            case TEXT:
               String text = element.value == null ? element.literal : translate(element.value);
               if (text == null || text.isEmpty()) {
                  break;
               }
               if (element.fresh) {
                  open = null;
               }
               boolean first = true;
               for (String chunk : text.split("<np>")) {
                  if (!first) {
                     open = null;
                  }
                  first = false;
                  List<String> tokens = tokens(chunk);
                  while (!tokens.isEmpty()) {
                     if (open == null || open.room <= 0) {
                        open = PageSpec.text();
                        pages.add(open);
                     }
                     // Text after text on the same page is a new paragraph.
                     String prefix = open.text.isEmpty() ? "" : open.text + "<br><br>";
                     int room = open.room;
                     int taken = fit(font, prefix, tokens, room);
                     if (taken == 0 && !open.text.isEmpty() || taken == 0 && open.kind != PageSpec.Kind.TEXT) {
                        open.room = 0;
                        continue;
                     }
                     taken = Math.max(1, taken);
                     open.text = prefix + join(tokens.subList(0, taken));
                     tokens = trim(tokens.subList(taken, tokens.size()));
                     // A text page that still has room takes the next text block too.
                     open.room = tokens.isEmpty() && open.kind == PageSpec.Kind.TEXT ? TEXT_LINES : 0;
                  }
               }
               break;
            default:
               open = element.page();
               if (open != null) {
                  pages.add(open);
               }
         }
      }
      return pages;
   }

   /** How many leading tokens fit into {@code lines} lines of the manual's text column. */
   private static int fit(FontRenderer font, String prefix, List<String> tokens, int lines) {
      if (lines <= 0) {
         return 0;
      }
      int low = 0;
      int high = tokens.size();
      while (low < high) {
         int mid = (low + high + 1) / 2;
         if (lines(font, prefix + join(tokens.subList(0, mid))) <= lines) {
            low = mid;
         } else {
            high = mid - 1;
         }
      }
      // Never end a page halfway through a word group: back off to the last whitespace.
      if (low < tokens.size()) {
         int cut = low;
         while (cut > 0 && !tokens.get(cut).trim().isEmpty() && !tokens.get(cut).equals("<br>")) {
            cut--;
         }
         if (cut > 0) {
            low = cut;
         }
      }
      return low;
   }

   private static int lines(FontRenderer font, String text) {
      return font.listFormattedStringToWidth(render(text), WIDTH).size();
   }

   private static List<String> tokens(String text) {
      List<String> out = new ArrayList<>();
      Matcher m = TOKEN.matcher(text);
      while (m.find()) {
         out.add(m.group());
      }
      return trim(out);
   }

   private static List<String> trim(List<String> tokens) {
      int start = 0;
      while (start < tokens.size() && (tokens.get(start).trim().isEmpty() || tokens.get(start).equals("<br>"))) {
         start++;
      }
      return new ArrayList<>(tokens.subList(start, tokens.size()));
   }

   private static String join(List<String> tokens) {
      StringBuilder out = new StringBuilder();
      for (String token : tokens) {
         out.append(token);
      }
      return out.toString();
   }

   /** The text as the manual draws it: line breaks, link labels, dimension placeholders. */
   private static String render(String text) {
      return text.replace("<br>", "\n").replaceAll("<link;[^;>]*;([^;>]*)(;[^>]*)?>", "$1").replaceAll("<dim;(-?[0-9]+)>", "Dimension $1");
   }

   private static String translate(String key) {
      if (!StatCollector.canTranslate(key)) {
         return null;
      }
      String text = StatCollector.translateToLocal(key);
      Matcher m = CONFIG.matcher(text);
      StringBuffer out = new StringBuffer();
      while (m.find()) {
         m.appendReplacement(out, Matcher.quoteReplacement(config(m.group(1))));
      }
      m.appendTail(out);
      text = out.toString();
      m = KEY.matcher(text);
      out = new StringBuffer();
      while (m.find()) {
         m.appendReplacement(out, Matcher.quoteReplacement(keyName(m.group(1))));
      }
      m.appendTail(out);
      return out.toString();
   }

   /** Upstream's manual config getters (ClientProxy.completed). */
   private static String config(String name) {
      if (name.equals("pumpjack_consumption")) {
         return Integer.toString(PetroleumConfig.pumpjackConsumption);
      } else if (name.equals("pumpjack_speed")) {
         return Integer.toString(PetroleumConfig.pumpjackSpeed);
      } else if (name.equals("pumpjack_days")) {
         long min = 1000000L;
         long max = 5000000L;
         ReservoirTypeRegistry registry = ReservoirRuntime.getRegistry();
         ReservoirType oil = registry == null ? null : registry.get("oil");
         if (oil != null) {
            min = oil.getMinSize();
            max = oil.getMaxSize();
         }
         return Integer.toString((int)Math.floor((min + max) / 2.0 / Math.max(1, PetroleumConfig.pumpjackSpeed) / 24000.0));
      } else if (name.equals("portablegenerator_flux")) {
         Fluid gasoline = FluidRegistry.getFluid("gasoline");
         GasGeneratorFuels.Fuel fuel = gasoline == null ? null : GasGeneratorFuels.get(gasoline);
         return fuel == null ? "0" : Integer.toString(fuel.flux);
      }
      return "?";
   }

   private static String keyName(String description) {
      for (KeyBinding binding : Minecraft.getMinecraft().gameSettings.keyBindings) {
         if (binding.getKeyDescription().equals(description)) {
            return GameSettings.getKeyDisplayString(binding.getKeyCode());
         }
      }
      return description;
   }

   /** Upstream ClientProxy.handleReservoirManual: introduction, then a page per reservoir type. */
   private static List<Element> reservoirElements() {
      List<Element> out = new ArrayList<>();
      StringBuilder intro = new StringBuilder();
      for (int i = 0; i < 5; i++) {
         String key = "ie.manual.entry.reservoirs.oil" + i;
         if (!StatCollector.canTranslate(key)) {
            break;
         }
         intro.append(intro.length() > 0 ? "<np>" : "").append(StatCollector.translateToLocal(key));
      }
      out.add(Element.literal(intro.toString()));

      ReservoirTypeRegistry registry = ReservoirRuntime.getRegistry();
      if (registry == null) {
         return out;
      }
      for (ReservoirType type : registry.getTypes()) {
         String nameKey = "desc.immersivepetroleum.info.reservoir." + type.getName();
         String name = StatCollector.canTranslate(nameKey) ? StatCollector.translateToLocal(nameKey) : type.getName();
         char c = name.isEmpty() ? 'x' : Character.toLowerCase(name.charAt(0));
         String article = StatCollector.translateToLocal(
            c == 'a' || c == 'e' || c == 'i' || c == 'o' || c == 'u' ? "ie.manual.entry.reservoirs.vowel" : "ie.manual.entry.reservoirs.consonant"
         );

         String dims;
         ReservoirDimensionFilter dimensions = type.getDimensions();
         if (dimensions.getDimensionIds().length > 0) {
            StringBuilder list = new StringBuilder();
            for (int id : dimensions.getDimensionIds()) {
               list.append(list.length() > 0 ? ", " : "").append("<dim;").append(id).append(">");
            }
            dims = StatCollector.translateToLocalFormatted(
               dimensions.getMode() == ReservoirDimensionFilter.Mode.BLACKLIST ? "ie.manual.entry.reservoirs.dim.invalid" : "ie.manual.entry.reservoirs.dim.valid",
               name, list.toString(), article
            );
         } else {
            dims = StatCollector.translateToLocalFormatted("ie.manual.entry.reservoirs.dim.any", name, article);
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
            biomes = StatCollector.translateToLocalFormatted(
               filter.getMode() == ReservoirBiomeFilter.Mode.BLACKLIST ? "ie.manual.entry.reservoirs.bio.invalid" : "ie.manual.entry.reservoirs.bio.valid",
               list.toString()
            );
         } else {
            biomes = StatCollector.translateToLocal("ie.manual.entry.reservoirs.bio.any");
         }

         String fluidId = type.getFluidId();
         Fluid fluid = FluidRegistry.getFluid(fluidId.substring(fluidId.indexOf(':') + 1));
         String fluidName = fluid == null ? fluidId : fluid.getLocalizedName(new FluidStack(fluid, 1));
         String replenish = "";
         if (type.getResidualPerTick() > 0) {
            replenish = type.getEquilibrium() > 0
               ? StatCollector.translateToLocalFormatted("ie.manual.entry.reservoirs.replenish", type.getResidualPerTick(), fluidName, (int)(type.getEquilibrium() / 1000))
               : StatCollector.translateToLocalFormatted("ie.manual.entry.reservoirs.replenish_depleted", type.getResidualPerTick(), fluidName);
         }

         ItemStack bucket = fluid == null ? null : FluidContainerRegistry.fillFluidContainer(new FluidStack(fluid, 1000), new ItemStack(net.minecraft.init.Items.bucket));
         out.add(bucket == null ? Element.pageBreak() : Element.stacks(new ItemStack[]{bucket}));
         out.add(Element.literal(StatCollector.translateToLocalFormatted(
            "ie.manual.entry.reservoirs.content", dims, fluidName, type.getMinSize() / 1000, type.getMaxSize() / 1000, replenish, biomes
         ).replace("\n", "<br>")));
      }
      return out;
   }

   private static ItemStack[] resolveStacks(String[] ids) {
      List<ItemStack> out = new ArrayList<>();
      for (String id : ids) {
         int colon = id.indexOf(':');
         String mod = id.substring(0, colon).equals("immersiveengineering") ? "ImmersiveEngineering" : id.substring(0, colon);
         Item item = GameRegistry.findItem(mod, id.substring(colon + 1));
         if (item == null) {
            Block block = GameRegistry.findBlock(mod, id.substring(colon + 1));
            item = block == null ? null : Item.getItemFromBlock(block);
         }
         if (item != null) {
            out.add(new ItemStack(item));
         }
      }
      return out.toArray(new ItemStack[0]);
   }

   private static final class Element {
      enum Kind { TEXT, ANCHOR, MULTIBLOCK, CRAFTING, ITEMS, STACKS, BREAK }

      final Kind kind;
      final String value;
      String literal;
      boolean fresh;
      String[] ids;
      ItemStack[] stacks;

      private Element(Kind kind, String value) {
         this.kind = kind;
         this.value = value;
      }

      static Element text(String key) {
         return new Element(Kind.TEXT, key);
      }

      Element onNewPage() {
         this.fresh = true;
         return this;
      }

      static Element literal(String text) {
         Element e = new Element(Kind.TEXT, null);
         e.literal = text;
         return e;
      }

      static Element anchor(String name) {
         return new Element(Kind.ANCHOR, name);
      }

      static Element multiblock(String name) {
         return new Element(Kind.MULTIBLOCK, name);
      }

      static Element crafting(String[] ids) {
         Element e = new Element(Kind.CRAFTING, null);
         e.ids = ids;
         return e;
      }

      static Element items(String[] ids) {
         Element e = new Element(Kind.ITEMS, null);
         e.ids = ids;
         return e;
      }

      static Element stacks(ItemStack[] stacks) {
         Element e = new Element(Kind.STACKS, null);
         e.stacks = stacks;
         return e;
      }

      static Element pageBreak() {
         return new Element(Kind.BREAK, null);
      }

      /** Upstream FlarestackHandler table: the fluids a flarestack burns, as extra text pages. */
      static Element flarestackFuels() {
         TreeSet<String> names = new TreeSet<>();
         for (String id : FlarestackFuels.snapshot()) {
            Fluid fluid = FluidRegistry.getFluid(id);
            if (fluid != null) {
               names.add(fluid.getLocalizedName(new FluidStack(fluid, 1)));
            }
         }
         StringBuilder out = new StringBuilder();
         for (String name : names) {
            out.append(out.length() > 0 ? "<br>" : "").append("- ").append(name);
         }
         return literal(out.toString());
      }

      /** The non-text page this element stands for, open for {@code room} lines of following text. */
      PageSpec page() {
         switch (this.kind) {
            case MULTIBLOCK:
               IMultiblock multiblock = MULTIBLOCKS.get(this.value);
               return multiblock == null ? null : PageSpec.multiblock(multiblock);
            case CRAFTING:
               ItemStack[] crafted = resolveStacks(this.ids);
               return crafted.length == 0 ? null : PageSpec.crafting(crafted);
            case ITEMS:
               ItemStack[] items = resolveStacks(this.ids);
               return items.length == 0 ? null : PageSpec.items(items);
            case STACKS:
               return PageSpec.items(this.stacks);
            default:
               return null;
         }
      }
   }

   private static final class PageSpec {
      enum Kind { TEXT, MULTIBLOCK, CRAFTING, ITEMS }

      final Kind kind;
      int room;
      String text = "";
      IMultiblock multiblock;
      ItemStack[] stacks;

      private PageSpec(Kind kind, int room) {
         this.kind = kind;
         this.room = room;
      }

      static PageSpec text() {
         return new PageSpec(Kind.TEXT, TEXT_LINES);
      }

      static PageSpec multiblock(IMultiblock multiblock) {
         PageSpec spec = new PageSpec(Kind.MULTIBLOCK, 0);
         spec.multiblock = multiblock;
         return spec;
      }

      static PageSpec crafting(ItemStack[] stacks) {
         PageSpec spec = new PageSpec(Kind.CRAFTING, CRAFTING_LINES);
         spec.stacks = stacks;
         return spec;
      }

      static PageSpec items(ItemStack[] stacks) {
         PageSpec spec = new PageSpec(Kind.ITEMS, stacks.length > 7 ? ITEM_LINES - 2 : ITEM_LINES);
         spec.stacks = stacks;
         return spec;
      }

      IManualPage create(ManualInstance manual, String text) {
         switch (this.kind) {
            case MULTIBLOCK:
               return new ManualPageMultiblock(manual, text, this.multiblock);
            case CRAFTING:
               return new Crafting(manual, text, (Object[])this.stacks);
            case ITEMS:
               return new ItemDisplay(manual, text, this.stacks);
            default:
               return text.isEmpty() ? null : new Text(manual, text);
         }
      }
   }

}
