package dev.arcane;

import com.google.gson.*;
import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;

class Rules {
  int horizontal = 16, vertical = 8, maxContainers = 128, refreshTicks = 15;
  boolean chests = true,
      barrels = true,
      trapped = false,
      shulkers = false,
      smartDefault = false,
      classification = true,
      protectHotbar = true,
      sound = true,
      debug = false,
      skipNamed = true;
  static boolean fx = true;

  static class Preferences {
    boolean particles = true, details = false, descending = false;
    int sort = 0;
  }

  static <T> T load(boolean client, Class<T> cls) {
    Path path =
        FabricLoader.getInstance()
            .getConfigDir()
            .resolve("arcane_repository" + (client ? "-client" : "") + ".json");
    Gson gson = new GsonBuilder().setPrettyPrinting().create();
    try {
      T obj =
          Files.exists(path)
              ? gson.fromJson(Files.readString(path), cls)
              : cls.getDeclaredConstructor().newInstance();
      if (obj == null) throw new IllegalArgumentException();
      if (!Files.exists(path)) Files.writeString(path, gson.toJson(obj));
      if (obj instanceof Rules r) {
        r.horizontal = Math.max(0, Math.min(64, r.horizontal));
        r.vertical = Math.max(0, Math.min(64, r.vertical));
        r.maxContainers = Math.max(1, Math.min(256, r.maxContainers));
        r.refreshTicks = Math.max(5, Math.min(200, r.refreshTicks));
      }
      return obj;
    } catch (Exception e) {
      throw new IllegalStateException("Check " + path, e);
    }
  }
}
