package dev.arcane;

import static dev.arcane.Terminal.*;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

/** A local overlay: keep the terminal open and receiving snapshots while looking at photos. */
final class Album {
  private record Photo(Identifier texture, int width, int height) {
    Photo(String name, int w, int h) {
      this(new Identifier("arcane_repository", "textures/gui/" + name + ".png"), w, h);
    }
  }

  private static final Photo[] PAGES = {
    new Photo("memory1", 512, 512), new Photo("memory2", 941, 1672)
  };
  private long last = -1000;
  private int page = -1;

  boolean open() {
    return page >= 0;
  }

  boolean click(boolean title, int button) {
    if (open()) {
      if (button == 0) page = (page + 1) % PAGES.length;
      if (button == 1) page = -1;
      return true;
    }
    long now = Util.getMeasuringTimeMs();
    if (!title || button != 0) {
      last = -1000;
      return false;
    }
    if (now - last <= 450) {
      page = 0;
      last = -1000;
    } else last = now;
    return true;
  }

  void key(int key) {
    if (key == GLFW.GLFW_KEY_ESCAPE) page = -1;
    else if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_SPACE)
      page = (page + 1) % PAGES.length;
  }

  void draw(DrawContext d, int width, int height) {
    var font = MinecraftClient.getInstance().textRenderer;
    var photo = PAGES[page];
    int mid = width / 2;
    float scale = Math.min((width - 32f) / photo.width, (height - 60f) / photo.height);
    int w = Math.round(photo.width * scale), h = Math.round(photo.height * scale);
    int x = (width - w) / 2, y = (height - h) / 2;
    d.fill(0, 0, width, height, 0xc0130e1a);
    d.fill(x - 5, y - 5, x + w + 5, y + h + 5, GOLD);
    d.fill(x - 4, y - 4, x + w + 4, y + h + 4, INK);
    d.drawTexture(
        photo.texture, x, y, w, h, 0f, 0f, photo.width, photo.height, photo.width, photo.height);
    d.drawCenteredTextWithShadow(font, tr("album", page + 1, PAGES.length), mid, y - 20, GOLD);
    d.drawCenteredTextWithShadow(font, tr("flip"), mid, y + h + 12, TEAL);
  }
}
