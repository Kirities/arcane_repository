package dev.arcane;

import java.io.*;
import java.util.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import org.lwjgl.glfw.GLFW;

class Terminal extends Screen {
  static final Identifier PANEL = new Identifier("arcane_repository", "textures/gui/folio.png");
  static final int GOLD = 0xffefcc86, INK = 0xff201922, TEAL = 0xff92ddcc;
  final long token;
  int rev, seq, ack, cat, order, offset, x, y, inv, hover = -1, used, connected;
  long until;
  long pendingSince;
  long confirmAuto;
  int flags;
  boolean legacy;
  boolean settings, held, loading = true, detail, desc;
  int selected = -1;
  boolean chooser, scopeChanged;
  final List<Integer> signed = new ArrayList<>();

  boolean manual() {
    return selected >= 0;
  }

  boolean canSort() {
    return !settings && !chooser && !manual();
  }

  void resetScope() {
    offset = cat = 0;
    hover = -1;
    settings = chooser = false;
    until = 0;
    setFocused(null);
    search.setText("");
  }

  String boxName(Client.Box box) {
    return box.label().isBlank() ? tr("unnamed") : box.label();
  }

  String message = "";
  int occupied, firstOccupied;

  String sortReceipt() {
    if (firstOccupied < 0) return tr(message);
    var coords = boxes.get(firstOccupied).pos().toShortString();
    var receipt = tr(occupied == 1 ? "location" : "locations", coords, occupied);
    return textRenderer.getWidth(receipt) <= 162 ? receipt : textRenderer.trimToWidth(coords, 162);
  }

  ItemStack[] slots = new ItemStack[0];
  final List<Client.Box> boxes = new ArrayList<>();
  final List<Row> rows = new ArrayList<>();
  final Map<String, String> lexicon = new HashMap<>();
  TextFieldWidget search;
  String query = "";

  static class Row {
    final int slot, type;
    final ItemStack item;
    final Map<Integer, Integer> counts = new LinkedHashMap<>();
    int count;

    Row(int i, ItemStack s) {
      slot = i;
      item = s;
      type = Stock.category(s);
    }
  }

  Terminal(long token, boolean settings) {
    super(Text.translatable("ar.title"));
    this.token = token;
    this.settings = settings;
    detail = Client.prefs.details;
    desc = Client.prefs.descending;
    order = Math.floorMod(Client.prefs.sort, 4);
  }

  static String tr(String k, Object... args) {
    return I18n.translate("ar." + k, args);
  }

  protected void init() {
    draggingThumb = false;
    x = (width - 240) / 2;
    y = (height - 238) / 2;
    inv = y + 158;
    search =
        new TextFieldWidget(textRenderer, x + 9, y + 18, 160, 14, Text.translatable("ar.search"));
    search.setMaxLength(80);
    search.setText(query);
    search.setChangedListener(
        s -> {
          query = s;
          offset = 0;
          rebuild();
        });
    addSelectableChild(search);
    if (lexicon.isEmpty())
      for (String lang : List.of("en_us", "zh_cn"))
        for (String ns : client.getResourceManager().getAllNamespaces()) {
          var resource =
              client.getResourceManager().getResource(new Identifier(ns, "lang/" + lang + ".json"));
          if (resource.isPresent())
            try (InputStream in = resource.get().getInputStream()) {
              Language.load(
                  in,
                  (k, v) -> {
                    if (k.startsWith("item.") || k.startsWith("block."))
                      lexicon.merge(k, v, (a, b) -> a + " " + b);
                  });
            } catch (Exception ignored) {
            }
        }
  }

  void rebuild() {
    rows.clear();
    signed.clear();
    hover = -1;
    for (int n = 0; n < boxes.size(); n++)
      if (boxes.get(n).signed() && boxes.get(n).visible()) signed.add(n);
    if (signed.isEmpty()) chooser = false;
    firstOccupied = -1;
    occupied = used = connected = 0;
    Map<Stock.Key, Row> map = new LinkedHashMap<>();
    int i = 36;
    String term = query.strip().toLowerCase(Locale.ROOT);
    for (int box = 0; box < boxes.size(); box++) {
      var container = boxes.get(box);
      if (!container.visible() || (manual() ? box != selected : container.signed())) continue;
      connected++;
      boolean hasItems = false;
      for (int end = i + container.size(); i < end; i++) {
        ItemStack s = slots[i];
        if (s.isEmpty()) continue;
        if (!hasItems) {
          hasItems = true;
          if (firstOccupied < 0) firstOccupied = box;
          occupied++;
        }
        used++;
        var key = Stock.Key.of(s);
        Row row = detail ? null : map.get(key);
        if (row == null) {
          row = new Row(i, s);
          if (!detail) map.put(key, row);
          if (cat != 0 && cat != row.type) continue;
          String id = Stock.id(s);
          if (!term.isEmpty()
              && !(term.startsWith("@")
                  ? id.split(":")[0].contains(term.substring(1))
                  : (s.getName().getString()
                          + " "
                          + id
                          + " "
                          + lexicon.getOrDefault(s.getTranslationKey(), ""))
                      .toLowerCase(Locale.ROOT)
                      .contains(term))) continue;
          rows.add(row);
        }
        row.count += s.getCount();
        row.counts.merge(box, s.getCount(), Integer::sum);
      }
    }
    Comparator<Row> cmp =
        switch (order) {
          case 1 -> Comparator.comparingInt(r -> r.count);
          case 2 ->
              Comparator.comparing(
                      (Row r) -> r.item, Stock.orderFor(rows.stream().map(r -> r.item).toList()))
                  .thenComparing(Comparator.comparingInt((Row r) -> r.count).reversed());
          case 3 -> Comparator.comparing(r -> Stock.id(r.item));
          default -> Comparator.comparing(r -> r.item.getName().getString());
        };
    rows.sort(desc ? cmp.reversed() : cmp);
    offset = Math.min(offset, max());
    if (max() == 0) draggingThumb = false;
  }

  int max() {
    return Math.max(
        0,
        chooser ? signed.size() + 1 - 6 : settings ? boxes.size() - 6 : (rows.size() + 8) / 9 - 6);
  }

  void request(int op, int index, int arg) {
    if (op != 0 && (loading || seq != ack)) return;
    var b = PacketByteBufs.create();
    b.writeLong(token);
    b.writeInt(rev);
    b.writeInt(++seq);
    b.writeByte(op);
    b.writeInt(index);
    b.writeInt(arg);
    pendingSince = System.currentTimeMillis();
    ClientPlayNetworking.send(Sessions.CHANNEL, b);
  }

  public void removed() {
    if (client.getNetworkHandler() != null) request(0, 0, 0);
  }

  public boolean shouldPause() {
    return false;
  }

  public void tick() {
    search.tick();
  }

  public boolean keyPressed(int key, int scan, int mods) {
    if (chooser && key == GLFW.GLFW_KEY_ESCAPE) {
      chooser = false;
      offset = 0;
      return true;
    }
    if (search.isFocused()) {
      if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) setFocused(null);
      else search.keyPressed(key, scan, mods);
      return true;
    }
    if (Client.organize.matchesKey(key, scan)) {
      if (!held && canSort()) request(Sessions.SORT, 0, 0);
      held = true;
      return true;
    }
    if (client.options.inventoryKey.matchesKey(key, scan)) {
      close();
      return true;
    }
    if (!settings && !chooser && hover >= 0 && hover < rows.size())
      for (int i = 0; i < 9; i++)
        if (client.options.hotbarKeys[i].matchesKey(key, scan)) {
          request(Sessions.TAKE, rows.get(hover).slot, ((i + 1) << 2) | (detail ? 1 : 0));
          return true;
        }
    return super.keyPressed(key, scan, mods);
  }

  public boolean keyReleased(int k, int scan, int mods) {
    if (Client.organize.matchesKey(k, scan)) held = false;
    return super.keyReleased(k, scan, mods);
  }

  private static final int TRACK_TOP = 35, THUMB_HEIGHT = 12, TRAVEL = 108 - THUMB_HEIGHT;
  private boolean draggingThumb;
  private double grabOffset, dragPosition;

  double thumbPosition() {
    if (max() == 0) return 0;
    return draggingThumb ? dragPosition : (double) TRAVEL * offset / max();
  }

  // Keep the handle under the pointer, but move inventory slots in whole rows.
  private void scrollTo(double mouseY) {
    dragPosition = Math.max(0, Math.min(TRAVEL, mouseY - y - TRACK_TOP - grabOffset));
    offset = (int) Math.round(max() * dragPosition / TRAVEL);
    hover = -1;
  }

  @Override
  public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
    if (!draggingThumb || button != 0) return super.mouseDragged(mx, my, button, dx, dy);
    scrollTo(my);
    return true;
  }

  @Override
  public boolean mouseReleased(double mx, double my, int button) {
    if (!draggingThumb || button != 0) return super.mouseReleased(mx, my, button);
    scrollTo(my);
    draggingThumb = false;
    return true;
  }

  public boolean mouseScrolled(double mx, double my, double delta) {
    if (draggingThumb) return true;
    offset = Math.max(0, Math.min(max(), offset + (delta < 0 ? 1 : -1)));
    return true;
  }

  int cell(double a, double b) {
    if (a < 9 || a >= 171) return -1;
    if (b >= 35 && b < 143) return (int) ((b - 35) / 18) * 9 + (int) ((a - 9) / 18) + offset * 9;
    return -1;
  }

  int bag(double a, double b) {
    if (a < 9 || a >= 171) return -1;
    int col = (int) ((a - 9) / 18);
    return b >= 158 && b < 212
        ? 9 + 9 * (int) ((b - 158) / 18) + col
        : b >= 215 && b < 233 ? col : -1;
  }

  public boolean mouseClicked(double mx, double my, int button) {
    double a = mx - x, b = my - y;
    if (loading) return true;
    if (!settings && !chooser && search.isMouseOver(mx, my)) {
      setFocused(search);
      search.mouseClicked(mx, my, button);
      if (button == 1) search.setText("");
      return true;
    }
    setFocused(null);
    if (button == 0 && a >= 172 && a <= 180 && b >= TRACK_TOP && b < TRACK_TOP + 108) {
      if (max() > 0) {
        double hit = b - TRACK_TOP - thumbPosition();
        grabOffset = hit >= 0 && hit < THUMB_HEIGHT ? hit : THUMB_HEIGHT / 2.0;
        draggingThumb = true;
        scrollTo(my);
      }
      return true;
    }
    if (Client.organize.matchesMouse(button)) {
      if (canSort()) request(Sessions.SORT, 0, 0);
      return true;
    }
    if (button > 1) return false;
    if (!settings && !signed.isEmpty() && a >= 110 && a < 172 && b >= 5 && b < 17) {
      chooser = !chooser;
      offset = 0;
      hover = -1;
      return true;
    }
    if (chooser) {
      int n = cell(a, b);
      if (n >= 0 && n / 9 <= signed.size())
        request(Sessions.SELECT, n / 9 == 0 ? -1 : signed.get(n / 9 - 1), 0);
      return true;
    }
    if (a >= 182 && a < 232 && b >= 9 && b < 225) {
      int n = (int) ((b - 9) / 27);
      if ((b - 9) % 27 >= 21) return true;
      if (settings) {
        if (legacy) {
          if (n == 0) request(Sessions.CONFIRM, 0, 0);
          return true;
        }
        if (n == 0) {
          settings = false;
          offset = 0;
          confirmAuto = 0;
        } else if (n <= 4) {
          if (n == 4 && (flags & 8) == 0 && System.currentTimeMillis() > confirmAuto)
            confirmAuto = System.currentTimeMillis() + 5000;
          else {
            confirmAuto = 0;
            if (n == 4) request(Sessions.AUTO, 0, (flags & 8) == 0 ? 1 : 0);
            else request(Sessions.TYPE, n - 1, 0);
          }
        }
        return true;
      }
      if ((n >= 5 && n <= 6) && !canSort()) return true;
      if (n == 0 && manual()) {
        request(Sessions.SELECT, -1, 0);
        return true;
      }
      switch (n) {
        case 0 -> {
          settings = !settings;
          offset = 0;
        }
        case 1 -> {
          detail = !detail;
          offset = 0;
          rebuild();
        }
        case 2 -> {
          cat = Math.floorMod(cat + (button == 0 ? 1 : -1), 11);
          offset = 0;
          rebuild();
        }
        case 3 -> {
          order = (order + 1) % 4;
          rebuild();
        }
        case 4 -> {
          desc = !desc;
          rebuild();
        }
        case 5 -> request(Sessions.SORT, 0, 0);
        case 6 -> request(Sessions.BULK, 0, 0);
        case 7 -> {
          cat = 0;
          offset = 0;
          search.setText("");
          rebuild();
        }
      }
    } else {
      int k = cell(a, b), j = bag(a, b);
      if (settings && k >= 0 && k / 9 < boxes.size()) {
        int col = k % 9;
        if (col < 3) {
          Outlines.locate(boxes.get(k / 9));
          close();
        } else if (col == 3) request(Sessions.EXCLUDE, k / 9, 0);
        else if (col == 8) {
          if (button == 1) request(Sessions.UNLINK, k / 9, 0);
        } else request(Sessions.RIGHTS, k / 9, col - 4);
      } else if (!settings && k >= 0 && k < rows.size())
        request(Sessions.TAKE, rows.get(k).slot, (detail ? 1 : 0) + (button == 1 ? 2 : 0));
      else if (!settings && j >= 0) request(Sessions.PUT, j, button);
    }
    return true;
  }

  boolean showEmptyPanel() {
    return boxes.isEmpty() && !chooser;
  }

  private void drawEmptyPanel(DrawContext d) {
    d.fill(x + 9, y + 35, x + 179, y + 143, 0xff966e49);
    d.fill(x + 10, y + 36, x + 178, y + 142, INK);
    var title = textRenderer.wrapLines(Text.literal(tr(legacy ? "upgrade" : "empty")), 156);
    var recipe = textRenderer.wrapLines(Text.literal(tr(legacy ? "safe" : "craft")), 156);
    var steps = textRenderer.wrapLines(Text.literal(tr(legacy ? "safe2" : "start")), 156);
    int lineHeight = textRenderer.fontHeight + 2;
    int top = y + 89 - ((title.size() + recipe.size() + steps.size()) * lineHeight + 18) / 2;
    for (var line : title) {
      d.drawCenteredTextWithShadow(textRenderer, line, x + 94, top, GOLD);
      top += lineHeight;
    }
    d.fill(x + 68, top + 4, x + 120, top + 5, 0xff966e49);
    top += 12;
    for (var line : recipe) {
      d.drawCenteredTextWithShadow(textRenderer, line, x + 94, top, 0xffe1cdb6);
      top += lineHeight;
    }
    top += 6;
    for (var line : steps) {
      d.drawCenteredTextWithShadow(textRenderer, line, x + 94, top, TEAL);
      top += lineHeight;
    }
  }

  void label(DrawContext d, String str, int a, int b, int color) {
    d.drawText(textRenderer, str, x + a, y + b, color, false);
  }

  void slot(DrawContext d, int a, int b, ItemStack s, int count, boolean over) {
    a += x;
    b += y;
    d.fill(a, b, a + 18, b + 18, 0xff966e49);
    d.fill(a, b, a + 17, b + 17, 0xff171419);
    d.fill(a + 1, b + 1, a + 17, b + 17, over ? 0xff877558 : 0xff433537);
    if (s.isEmpty()) return;
    d.drawItem(s, a + 1, b + 1);
    String number = count > 9999 ? (count / 1000) + "k" : String.valueOf(count);
    if (count < 100) d.drawItemInSlot(textRenderer, s, a + 1, b + 1, count > 1 ? number : null);
    else {
      d.getMatrices().push();
      d.getMatrices().translate(a + 17, b + 11, 220);
      float scale = Math.min(.8f, 16f / textRenderer.getWidth(number));
      d.getMatrices().scale(scale, scale, 1);
      d.drawTextWithShadow(textRenderer, number, -textRenderer.getWidth(number), 0, 0xffffff);
      d.getMatrices().pop();
    }
  }

  public void render(DrawContext d, int mx, int my, float dt) {
    renderBackground(d);
    d.drawTexture(PANEL, x, y, 0, 0, 240, 238, 256, 256);
    if (loading) {
      label(d, "...", 112, 112, GOLD);
      return;
    }
    String title =
        settings
            ? tr("exclude")
            : chooser ? tr("choose") : manual() ? "◆ " + boxName(boxes.get(selected)) : tr("title");
    label(d, textRenderer.trimToWidth(title, 99), 10, 7, manual() ? TEAL : GOLD);
    boolean overTab =
        !settings
            && !signed.isEmpty()
            && mx >= x + 110
            && mx < x + 172
            && my >= y + 5
            && my < y + 17;
    if (!settings && !signed.isEmpty()) {
      d.fill(x + 110, y + 5, x + 172, y + 17, overTab ? TEAL : 0xffac8149);
      d.fill(x + 111, y + 6, x + 171, y + 16, overTab ? 0xff345752 : INK);
      d.drawCenteredTextWithShadow(
          textRenderer, chooser ? tr("back") : tr("signs", signed.size()), x + 141, y + 7, TEAL);
    }
    if (chooser) label(d, tr("chooseHint"), 10, 21, TEAL);
    else if (!settings) {
      search.render(d, mx, my, dt);
      if (query.isEmpty() && !search.isFocused()) label(d, tr("search"), 14, 21, 0xff958d80);
    } else label(d, tr(legacy ? "oldHint" : "hint"), 10, 21, TEAL);
    String[] labels = {
      manual() ? "main" : settings ? "back" : "settings",
      detail ? "detail" : "sum",
      "c" + cat,
      "s" + order,
      desc ? "down" : "up",
      "sort",
      "bulk",
      "reset"
    };
    if (settings) {
      labels =
          legacy
              ? new String[] {"confirm"}
              : new String[] {"back", "chest", "barrel", "trap", "auto"};
      if (!legacy && confirmAuto > System.currentTimeMillis()) labels[4] = "confirm";
    }
    int button = -1;
    for (int i = 0; i < labels.length; i++) {
      int top = y + 9 + i * 27;
      boolean disabled = chooser || i >= 5 && i <= 6 && !canSort();
      boolean over = !disabled && mx >= x + 182 && mx < x + 232 && my >= top && my < top + 21;
      if (over) button = i;
      d.fill(x + 182, top, x + 232, top + 21, over ? TEAL : 0xffaa7841);
      d.fill(x + 183, top + 1, x + 231, top + 20, over ? 0xff345752 : 0xff39282b);
      d.fill(x + 184, top + 2, x + 230, top + 3, over ? 0xff609384 : 0xff684638);
      if (settings && i > 0)
        d.fill(
            x + 183, top + 1, x + 186, top + 20, (flags & (1 << (i - 1))) != 0 ? TEAL : 0xffbd6252);
      d.drawCenteredTextWithShadow(
          textRenderer,
          manual() && i >= 5 && i <= 6 ? (i == 5 ? tr("locked") : "—") : tr(labels[i]),
          x + 207,
          top + 6,
          disabled ? 0xff888888 : i == 5 ? TEAL : GOLD);
    }
    boolean empty = showEmptyPanel();
    if (empty) {
      drawEmptyPanel(d);
    } else {
      int thumb = y + TRACK_TOP + (int) Math.round(thumbPosition());
      d.fill(x + 173, y + 35, x + 178, y + 143, INK);
      d.fill(x + 173, thumb, x + 178, thumb + THUMB_HEIGHT, draggingThumb ? TEAL : GOLD);
      d.fill(x + 174, thumb + 2, x + 177, thumb + 10, 0xff42746b);
    }
    hover = draggingThumb || empty || settings || chooser ? -1 : cell(mx - x, my - y);
    int bagIndex = bag(mx - x, my - y);
    for (int k = 0; !empty && k < 54; k++) {
      int j = offset * 9 + k;
      int top = 35 + 18 * (k / 9);
      if (chooser) {
        int n = j / 9;
        if (k % 9 == 0 && n <= signed.size()) {
          int ix = n == 0 ? -1 : signed.get(n - 1);
          boolean over = cell(mx - x, my - y) >= 0 && cell(mx - x, my - y) / 9 == n;
          d.fill(x + 9, y + top, x + 171, y + top + 17, over ? 0xff61493b : INK);
          String coords = ix < 0 ? "" : boxes.get(ix).pos().toShortString();
          int cw = textRenderer.getWidth(coords);
          String name = ix < 0 ? tr("main") : boxName(boxes.get(ix));
          label(
              d,
              (ix == selected ? "◆ " : "  ")
                  + textRenderer.trimToWidth(name, Math.max(8, 143 - cw)),
              12,
              top + 4,
              ix == selected ? TEAL : GOLD);
          label(d, coords, 168 - cw, top + 4, 0xffd1bca4);
        }
      } else if (settings) {
        if (k % 9 == 0 && j / 9 < boxes.size()) {
          var box = boxes.get(j / 9);
          boolean over = cell(mx - x, my - y) >= 0 && cell(mx - x, my - y) / 9 == j / 9;
          d.fill(x + 9, y + top, x + 171, y + top + 17, over ? 0xff61493b : INK);
          String name = box.signed() ? boxName(box) : box.pos().toShortString();
          label(d, textRenderer.trimToWidth(name, 50), 11, top + 4, box.visible() ? TEAL : GOLD);
          for (int col = 3; col < 9; col++) {
            int left = 9 + col * 18;
            boolean enabled =
                col == 3 ? !box.excluded() : col < 8 && (box.rights() & (1 << (col - 4))) != 0;
            d.fill(
                x + left, y + top, x + left + 17, y + top + 17, enabled ? 0xff26504d : 0xff502e30);
            d.drawCenteredTextWithShadow(
                textRenderer,
                col == 3 ? (enabled ? "+" : "–") : tr("short" + col),
                x + left + 8,
                y + top + 4,
                enabled ? TEAL : 0xffffa78b);
          }
        }
      } else {
        Row row = j < rows.size() ? rows.get(j) : null;
        slot(
            d,
            9 + 18 * (k % 9),
            top,
            row == null ? ItemStack.EMPTY : row.item,
            row == null ? 0 : row.count,
            hover == j);
      }
    }
    int cap = slots.length - 36;
    label(
        d,
        seq != ack && System.currentTimeMillis() - pendingSince > 450
            ? tr(System.currentTimeMillis() - pendingSince > 5000 ? "timeout" : "syncing")
            : System.currentTimeMillis() < until && message.equals("changed")
                ? tr(message)
                : chooser
                    ? tr("manual")
                    : System.currentTimeMillis() < until
                        ? message.equals("sorted") ? sortReceipt() : tr(message)
                        : !settings && used > 0 && rows.isEmpty()
                            ? tr("filtered")
                            : manual()
                                ? textRenderer.trimToWidth(
                                    boxes.get(selected).pos().toShortString()
                                        + "   "
                                        + used
                                        + "/"
                                        + cap,
                                    162)
                                : tr(
                                    "capacity",
                                    connected,
                                    used,
                                    cap,
                                    cap == 0 ? 0 : 100 * used / cap),
        9,
        146,
        GOLD);
    for (int i = 0; i < 36; i++)
      slot(
          d,
          9 + i % 9 * 18,
          i < 9 ? 215 : 158 + (i - 9) / 9 * 18,
          slots[i],
          slots[i].getCount(),
          bagIndex == i);
    if (settings && cell(mx - x, my - y) >= 0 && cell(mx - x, my - y) / 9 < boxes.size()) {
      int ix = cell(mx - x, my - y);
      var box = boxes.get(ix / 9);
      d.drawTooltip(
          textRenderer,
          List.of(
              Text.literal(box.pos().toShortString() + " · " + box.size()),
              Text.literal(tr("tip" + Math.max(2, ix % 9))).formatted(Formatting.GRAY)),
          Optional.empty(),
          mx,
          my);
    } else if (settings && button >= 0) {
      d.drawTooltip(
          textRenderer,
          Text.literal(
              tr(legacy ? "safe" : button == 0 ? "back" : "type" + button)
                  + (button == 0 ? "" : tr((flags & (1 << (button - 1))) != 0 ? "yes" : "no"))),
          mx,
          my);
    } else if (overTab) d.drawTooltip(textRenderer, Text.literal(tr("tabHint")), mx, my);
    else if (chooser) {
      int n = cell(mx - x, my - y);
      if (n >= 9 && n / 9 <= signed.size()) {
        var box = boxes.get(signed.get(n / 9 - 1));
        d.drawTooltip(
            textRenderer,
            List.of(
                Text.literal(boxName(box)),
                Text.literal(box.pos().toShortString() + " · " + box.size())
                    .formatted(Formatting.GRAY)),
            Optional.empty(),
            mx,
            my);
      }
    } else if (button >= 0)
      d.drawTooltip(
          textRenderer, Text.literal(tr(manual() && button == 0 ? "main" : "h" + button)), mx, my);
    else if (!settings && hover >= 0 && hover < rows.size()) {
      Row row = rows.get(hover);
      var tip = new ArrayList<>(getTooltipFromItem(client, row.item));
      tip.add(
          Text.literal(tr("distribution", row.count, row.counts.size()))
              .formatted(Formatting.AQUA));
      int n = 0;
      for (var e : row.counts.entrySet()) {
        if (n++ >= 6) {
          tip.add(Text.literal("…"));
          break;
        }
        tip.add(
            Text.literal(boxes.get(e.getKey()).pos().toShortString() + " × " + e.getValue())
                .formatted(Formatting.GRAY));
      }
      tip.add(Text.literal(tr("take")).formatted(Formatting.GOLD));
      d.drawTooltip(textRenderer, tip, Optional.empty(), mx, my);
    } else if (bagIndex >= 0 && !slots[bagIndex].isEmpty()) {
      var tip = new ArrayList<>(getTooltipFromItem(client, slots[bagIndex]));
      tip.add(Text.literal(tr("put")).formatted(Formatting.GOLD));
      d.drawTooltip(textRenderer, tip, Optional.empty(), mx, my);
    }
  }
}
