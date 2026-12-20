package flaxbeard.immersivepetroleum.common.projector;

import blusunrize.immersiveengineering.api.MultiblockHandler;
import blusunrize.immersiveengineering.api.MultiblockHandler.IMultiblock;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ProjectorCatalog {
   private static final Map<String, ProjectorTemplate> CACHE = new LinkedHashMap<>();
   private static List<IMultiblock> registry = Collections.emptyList();

   private ProjectorCatalog() {
   }

   private static void refresh() {
      List<IMultiblock> live = MultiblockHandler.getMultiblocks();
      if (!sameSources(registry, live)) {
         registry = new ArrayList<>(live);
         CACHE.clear();

         for (IMultiblock mb : registry) {
            if (mb != null) {
               try {
                  ProjectorTemplate template = ProjectorTemplate.build(mb);
                  if (!CACHE.containsKey(template.id)) {
                     CACHE.put(template.id, template);
                  }
               } catch (RuntimeException var4) {
                  if (ImmersivePetroleum.logger != null) {
                     ImmersivePetroleum.logger.warn("Projector cannot snapshot source {}: {}", new Object[]{mb.getClass().getName(), var4.toString()});
                  }
               }
            }
         }
      }
   }

   static boolean sameSources(List<IMultiblock> first, List<IMultiblock> second) {
      if (first.size() != second.size()) {
         return false;
      } else {
         for (int i = 0; i < first.size(); i++) {
            if (first.get(i) != second.get(i)) {
               return false;
            }
         }

         return true;
      }
   }

   public static synchronized ProjectorTemplate get(String id) {
      refresh();
      return CACHE.get(id);
   }

   public static synchronized List<ProjectorTemplate> all() {
      refresh();
      return new ArrayList<>(CACHE.values());
   }

   public static synchronized void invalidate() {
      registry = Collections.emptyList();
      CACHE.clear();
   }
}
