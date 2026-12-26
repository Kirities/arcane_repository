package dev.arcane;

import static dev.arcane.Terminal.*;

import java.util.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.*;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/** Coordinates are local to a 304 x 238 panel, centred on the existing bag. */
final class Ledger {
  static final int TRACK = 194;
  private static final int EDGE = 0xffae8050,
      PAPER = 0xff382831,
      HOVER = 0xff355550,
      LIGHT = 0xffebdccc,
      WARM = 0xffffb38a;
  private static final String[] FILTERS = {"back", "chest", "barrel", "trap", "auto"};
  private final Terminal t;
  private int selected, saved, locating;
  private boolean confirming;
  private Client.Box confirmed;
  private int x, y, mx, my;
  private TextRenderer font;
  private String tooltip;

  Ledger(Terminal owner) {
    t = owner;
  }

  boolean details() {
    return selected != 0;
  }

  int max() {
    return details() ? 0 : Math.max(0, t.boxes.size() - 4);
  }

  private Client.Box find(int id) {
    if (id != 0) for (var b : t.boxes) if (b.handle() == id) return b;
    return null;
  }

  private void list() {
    confirming = false;
    confirmed = null;
    selected = 0;
    t.offset = Math.min(saved, max());
  }

  boolean back() {
    if (confirming) {
      confirming = false;
      confirmed = null;
      return true;
    }
    if (!details()) return false;
    list();
    return true;
  }

  void reply(String status) {
    if (t.seq != t.ack) return;
    if (!status.equals("located")) locating = 0;
    if (status.equals("changed")) {
      confirming = false;
      confirmed = null;
    }
  }

  void sync() {
    if (details()) {
      var b = find(selected);
      if (b == null) list();
      else if (confirming && !b.equals(confirmed)) {
        confirming = false;
        confirmed = null;
      }
    }
    if (locating != 0 && t.seq == t.ack) {
      var box = find(locating);
      locating = 0;
      if (box != null) {
        Outlines.locate(box);
        t.close();
      }
    }
  }

  void click(int a, int b) {
    a += 32;
    if (details()) {
      if (confirming) {
        if (b >= 105 && b < 128) {
          if (a >= 56 && a < 144) back();
          else if (a >= 160 && a < 248) {
            back();
            t.request(Sessions.UNLINK, selected, 0);
          }
        }
        return;
      }
      if (a >= 238 && a < 296 && b >= 8 && b < 29) {
        back();
        return;
      }
      if (a >= 170 && a < 296 && b >= 124 && b < 143) {
        confirmed = find(selected);
        confirming = confirmed != null;
        return;
      }
      if (a >= 9 && a < 161 && b >= 54 && b < 144 && (b - 54) % 18 < 17) {
        int i = (b - 54) / 18;
        var box = find(selected);
        if (box != null && !(i == 4 && box.signed()))
          t.request(i == 0 ? Sessions.EXCLUDE : Sessions.RIGHTS, selected, Math.max(0, i - 1));
      }
      return;
    }
    if (a >= 238 && a < 296 && b >= 9 && b < 144 && (b - 9) % 27 < 24) {
      int i = (b - 9) / 27;
      if (i == 4) {
        long now = System.currentTimeMillis();
        if (t.confirmAuto > now) {
          t.confirmAuto = 0;
          t.request(Sessions.AUTO, 0, (t.flags & 8) == 0 ? 1 : 0);
        } else t.confirmAuto = now + 5000;
        return;
      }
      t.confirmAuto = 0;
      if (i == 0) {
        t.settings = false;
        t.offset = 0;
        t.rebuild();
      } else t.request(Sessions.TYPE, i - 1, 0);
      return;
    }
    t.confirmAuto = 0;
    if (a < 9 || a >= 223 || b < 35 || b >= 143 || (b - 35) % 27 >= 26) return;
    int row = t.offset + (b - 35) / 27;
    if (row >= t.boxes.size()) return;
    int id = t.boxes.get(row).handle();
    if (a >= 177) {
      if (a < 221 && (b - 35) % 27 >= 3 && (b - 35) % 27 < 23) {
        locating = id;
        t.request(Sessions.LOCATE, id, 0);
      }
    } else {
      selected = id;
      saved = t.offset;
      t.offset = 0;
      t.draggingThumb = false;
    }
  }

  private String type(Client.Box b) {
    return tr(
        b.type() == 2
            ? "cask"
            : b.type() == 4
                ? (b.size() == 54 ? "doubleTrap" : "trapped")
                : b.size() == 54 ? "pair" : "single");
  }

  private String name(Client.Box b) {
    return b.signed() && !b.label().isBlank() ? b.label() : type(b);
  }

  private String state(Client.Box b) {
    if (!b.visible()) return tr("paused");
    return b.signed() ? tr("manualOnly") : "";
  }

  private String position(Client.Box b, boolean compact) {
    BlockPos delta = b.pos().subtract(t.desk);
    List<String> parts = new ArrayList<>();
    int[] offsets = {delta.getX(), delta.getZ(), delta.getY()};
    for (int i = 0; i < 3; i++)
      if (offsets[i] != 0)
        parts.add(
            tr(
                (compact ? "dir" : "direction") + (2 * i + (offsets[i] > 0 ? 1 : 0)),
                Math.abs(offsets[i])));
    return String.join(" · ", parts);
  }

  private String coords(Client.Box b) {
    return "XYZ  "
        + b.pos().toShortString()
        + (b.size() == 54 ? "\nXYZ  " + b.last().toShortString() : "");
  }

  private String info(Client.Box b) {
    return name(b)
        + "\n"
        + type(b)
        + " · "
        + position(b, false)
        + "\n"
        + coords(b)
        + (b.signed() ? "\n" + tr("manual") : "");
  }

  private String fit(String s, int w) {
    return font.getWidth(s) <= w
        ? s
        : font.trimToWidth(s, Math.max(0, w - font.getWidth("…"))) + "…";
  }

  private boolean over(int a, int b, int w, int h) {
    return !t.draggingThumb && mx >= a && mx < a + w && my >= b && my < b + h;
  }

  private void rect(DrawContext d, int a, int b, int w, int h, int c) {
    d.fill(x + a, y + b, x + a + w, y + b + h, c);
  }

  private void text(DrawContext d, String s, int a, int b, int c) {
    d.drawText(font, s, x + a, y + b, c, false);
  }

  private void centre(DrawContext d, String s, int a, int b, int c) {
    d.drawCenteredTextWithShadow(font, s, x + a, y + b, c);
  }

  private boolean button(DrawContext d, int a, int b, int w, int h, String label, int colour) {
    boolean hot = over(a, b, w, h);
    rect(d, a, b, w, h, hot ? TEAL : EDGE);
    rect(d, a + 1, b + 1, w - 2, h - 2, hot ? HOVER : PAPER);
    centre(d, label, a + w / 2, b + (h - 8) / 2, hot ? TEAL : colour);
    return hot;
  }

  private void wrap(DrawContext d, String s, int a, int b, int w, int c) {
    for (var line : font.wrapLines(Text.literal(s), w)) {
      d.drawText(font, line, x + a, y + b, c, false);
      b += 11;
    }
  }

  private void rows(DrawContext d) {
    int end = Math.min(t.offset + 4, t.boxes.size());
    text(d, tr("exclude"), 10, 9, GOLD);
    text(d, tr("rowHint"), 10, 22, TEAL);
    String count = (end == 0 ? "0" : (t.offset + 1) + "–" + end) + " / " + t.boxes.size();
    text(d, count, 221 - font.getWidth(count), 9, LIGHT);
    for (int i = 0; i < 5; i++) {
      int top = 9 + i * 27;
      if (i == 0) {
        button(d, 238, top, 58, 24, tr("back"), GOLD);
        continue;
      }
      boolean active = (t.flags & (1 << (i - 1))) != 0;
      if (button(d, 238, top, 58, 24, "", GOLD)) tooltip = tr("type" + i);
      centre(d, tr(FILTERS[i]), 267, top + 3, LIGHT);
      centre(
          d,
          tr(
              i == 4 && t.confirmAuto > System.currentTimeMillis()
                  ? "confirm"
                  : active ? "on" : "off"),
          267,
          top + 13,
          active ? TEAL : WARM);
    }
    if (end == 0) {
      centre(d, tr("empty"), 115, 65, GOLD);
      centre(d, tr("craft"), 115, 82, LIGHT);
      centre(d, tr("start"), 115, 98, TEAL);
    }
    for (int i = t.offset; i < end; i++) {
      var b = t.boxes.get(i);
      int top = 35 + (i - t.offset) * 27;
      boolean hot = over(9, top, 168, 26);
      rect(d, 9, top, 214, 26, hot ? HOVER : PAPER);
      rect(d, 9, top, 2, 26, b.visible() ? b.signed() ? GOLD : TEAL : WARM);
      d.drawItem(
          new ItemStack(
              b.type() == 2 ? Items.BARREL : b.type() == 4 ? Items.TRAPPED_CHEST : Items.CHEST),
          x + 14,
          y + top + 5);
      String tag = state(b);
      int right = 173 - font.getWidth(tag);
      text(d, fit(name(b), right - 38), 34, top + 3, GOLD);
      text(d, tag, right, top + 3, b.visible() ? TEAL : WARM);
      String pos = position(b, false);
      text(d, font.getWidth(pos) > 140 ? position(b, true) : pos, 34, top + 15, LIGHT);
      if (hot) tooltip = info(b);
      if (button(d, 177, top + 3, 44, 20, tr("locate"), TEAL))
        tooltip = tr("tip2") + "\n" + coords(b);
    }
    rect(d, 227, 35, 5, 108, 0xff100e14);
    int thumb = 35 + (int) Math.round(t.thumbPosition());
    rect(d, 227, thumb, 5, 12, t.draggingThumb ? TEAL : GOLD);
    rect(d, 228, thumb + 2, 3, 8, HOVER);
  }

  private void detail(DrawContext d, Client.Box b) {
    if (confirming) {
      tooltip = null;
      rect(d, 5, 5, 294, 141, 0xff1e1720);
      centre(d, tr("unlinkAsk"), 152, 25, WARM);
      centre(d, fit(name(b), 278), 152, 44, GOLD);
      wrap(d, coords(b), 56, 60, 200, TEAL);
      centre(d, tr("remain"), 152, 88, LIGHT);
      button(d, 56, 105, 88, 23, tr("cancel"), TEAL);
      button(d, 160, 105, 88, 23, tr("unlink"), WARM);
      return;
    }
    text(d, fit(name(b), 222), 10, 8, GOLD);
    String heading = type(b) + " · " + position(b, false);
    text(
        d,
        font.getWidth(heading) > 225 ? type(b) + " · " + position(b, true) : heading,
        10,
        19,
        TEAL);
    wrap(d, coords(b), 10, 30, 222, LIGHT);
    if (over(9, 6, 224, 46)) tooltip = info(b);
    button(d, 238, 8, 58, 21, tr("back"), GOLD);
    centre(d, state(b), 267, 35, WARM);
    for (int i = 0; i < 5; i++) {
      int top = 54 + 18 * i;
      boolean locked = i == 4 && b.signed();
      boolean enabled = i == 0 ? !b.excluded() : !locked && (b.rights() & (1 << (i - 1))) != 0;
      boolean hot = over(9, top, 152, 17);
      rect(d, 9, top, 152, 17, hot && !locked ? HOVER : PAPER);
      text(d, tr("switch" + i), 14, top + 4, locked ? 0xffb5a9a6 : LIGHT);
      String s = tr(enabled ? "on" : "off");
      text(d, s, 155 - font.getWidth(s), top + 4, enabled ? TEAL : WARM);
      if (hot && locked) tooltip = tr("manual");
    }
    wrap(d, tr("consequences"), 171, 56, 124, LIGHT);
    button(d, 170, 124, 126, 19, tr("unlink"), WARM);
  }

  void render(DrawContext d, int mouseX, int mouseY) {
    var mc = MinecraftClient.getInstance();
    font = mc.textRenderer;
    x = t.x - 32;
    y = t.y;
    mx = mouseX - x;
    my = mouseY - y;
    tooltip = null;
    t.hover = -1;
    rect(d, 0, 0, 304, 238, INK);
    rect(d, 2, 2, 300, 234, EDGE);
    rect(d, 3, 3, 298, 232, 0xff251c26);
    rect(d, 8, 146, 288, 1, EDGE);
    for (int a : new int[] {2, 297})
      for (int b : new int[] {2, 231}) {
        rect(d, a, b, 5, 5, GOLD);
        rect(d, a + 1, b + 1, 3, 3, HOVER);
        rect(d, a + 2, b + 2, 1, 1, TEAL);
      }
    Client.Box box = find(selected);
    if (box == null) rows(d);
    else detail(d, box);
    int bag = t.bag(mouseX - t.x, my);
    for (int i = 0; i < 36; i++)
      t.slot(
          d,
          9 + i % 9 * 18,
          i < 9 ? 215 : 158 + (i - 9) / 9 * 18,
          t.slots[i],
          t.slots[i].getCount(),
          bag == i);
    long now = System.currentTimeMillis();
    String status =
        t.seq != t.ack
            ? tr(now - t.pendingSince > 5000 ? "timeout" : "syncing")
            : now < t.until && Set.of("changed", "ok", "manual").contains(t.message)
                ? tr(t.message)
                : "";
    text(d, fit(status, 275), 10, 148, GOLD);
    wrap(d, tr(details() ? "backHint" : "locateHint"), 215, 165, 78, TEAL);
    if (bag >= 0 && !t.slots[bag].isEmpty()) d.drawItemTooltip(font, t.slots[bag], mouseX, mouseY);
    else if (tooltip != null)
      d.drawOrderedTooltip(
          font, font.wrapLines(Text.literal(tooltip), Math.min(t.width - 26, 256)), mouseX, mouseY);
  }
}
