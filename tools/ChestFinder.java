import java.awt.Dimension;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import javax.swing.*;

/** A standalone read-only Java Edition 1.20.1 region inventory inspector. */
public final class ChestFinder {
  static final int MAX = 16 * 1024 * 1024;

  record Tag(int type, Object obj) {
    Tag get(String key) {
      return obj instanceof Map<?, ?> m && m.get(key) instanceof Tag t ? t : NONE;
    }

    String str() {
      return obj instanceof String s ? s : "";
    }

    int num() {
      return obj instanceof Number n ? (int) Math.floor(n.doubleValue()) : 0;
    }

    @SuppressWarnings("unchecked")
    List<Tag> list() {
      return type == 9 ? (List<Tag>) obj : List.of();
    }

    void hash(MessageDigest d) {
      d.update((byte) type);
      if (obj instanceof Map<?, ?> m) {
        for (var e : m.entrySet()) {
          new Tag(8, e.getKey()).hash(d);
          ((Tag) e.getValue()).hash(d);
        }
        d.update((byte) 0);
      } else if (type == 9) {
        for (Tag t : list()) t.hash(d);
        d.update((byte) 0);
      } else {
        byte[] b =
            obj instanceof byte[] a ? a : String.valueOf(obj).getBytes(StandardCharsets.UTF_8);
        for (int n = 24; n >= 0; n -= 8) d.update((byte) (b.length >>> n));
        d.update(b);
      }
    }
  }

  static final Tag NONE = new Tag(0, null);

  static class Parser {
    DataInputStream d;
    int left = 500000;

    Parser(byte[] bytes) {
      d = new DataInputStream(new ByteArrayInputStream(bytes));
    }

    int size(int width) throws IOException {
      int n = d.readInt();
      if (n < 0 || n > d.available() / width) throw new IOException("NBT 长度错误");
      return n;
    }

    Tag read(int t, int depth) throws IOException {
      if (depth > 128 || --left < 0) throw new IOException("NBT 超出安全限制");
      Object v =
          switch (t) {
            case 1 -> d.readByte();
            case 2 -> d.readShort();
            case 3 -> d.readInt();
            case 4 -> d.readLong();
            case 5 -> d.readFloat();
            case 6 -> d.readDouble();
            case 7, 11, 12 -> {
              int w = t == 7 ? 1 : t == 11 ? 4 : 8;
              yield d.readNBytes(size(w) * w);
            }
            case 8 -> d.readUTF();
            case 9 -> {
              var a = new ArrayList<Tag>();
              int k = d.readUnsignedByte(), n = size(1);
              for (int i = 0; i < n; i++) a.add(read(k, depth + 1));
              yield a;
            }
            case 10 -> {
              var m = new TreeMap<String, Tag>();
              for (int k; (k = d.readUnsignedByte()) != 0; ) {
                String key = d.readUTF();
                if (m.put(key, read(k, depth + 1)) != null) throw new IOException("重复 NBT 字段");
              }
              yield m;
            }
            default -> throw new IOException("NBT 类型 " + t);
          };
      return new Tag(t, v);
    }

    Tag root() throws IOException {
      if (d.readUnsignedByte() != 10) throw new IOException("NBT 根节点错误");
      d.readUTF();
      return read(10, 0);
    }
  }

  static Tag chunk(Path folder, int x, int z) throws IOException {
    var file = folder.resolve("r." + (x >> 5) + "." + (z >> 5) + ".mca");
    if (Files.notExists(file)) return NONE;
    try (var f = new RandomAccessFile(file.toFile(), "r")) {
      if (f.length() == 0 && folder.getFileName().toString().equals("entities")) return NONE;
      f.seek(((x & 31) + (z & 31) * 32) * 4L);
      int loc = f.readInt();
      if (loc == 0) return NONE;
      long off = (loc >>> 8) * 4096L;
      if (off < 8192) throw new IOException("区块偏移无效");
      f.seek(off);
      int n = f.readInt(), kind = f.readUnsignedByte();
      if (n <= 0 || n > (loc & 255) * 4096 - 4 || off + 4 + n > f.length())
        throw new IOException("区块长度错误");
      byte[] data;
      if ((kind & 128) != 0) {
        Path ext = folder.resolve("c." + x + "." + z + ".mcc");
        try (var in = Files.newInputStream(ext)) {
          data = in.readNBytes(MAX + 1);
        }
        if (data.length > MAX) throw new IOException("外部区块过大");
      } else {
        data = new byte[n - 1];
        f.readFully(data);
      }
      var raw = new ByteArrayInputStream(data);
      try (InputStream in =
          switch (kind & 127) {
            case 1 -> new GZIPInputStream(raw);
            case 2 -> new InflaterInputStream(raw);
            case 3 -> raw;
            default -> throw new IOException("未知压缩格式 " + kind);
          }) {
        byte[] bytes = in.readNBytes(MAX + 1);
        if (bytes.length > MAX) throw new IOException("区块解压后过大");
        return new Parser(bytes).root();
      }
    }
  }

  record Entry(int d, String label, Map<String, Long> stacks) {}

  static final class Scan {
    TreeMap<String, Long> totals = new TreeMap<>();
    ArrayList<Entry> entries = new ArrayList<>();
    StringBuilder warnings = new StringBuilder();
    int loaded, missing;
    int[] c;

    Scan(Path path, int[] center) throws Exception {
      c = center;
      Path region = path.resolve("region");
      if (!Files.isDirectory(region)) throw new IOException("请选择包含 region 文件夹的维度目录");
      if (!Files.isDirectory(path.resolve("entities")))
        warnings.append("未提供 entities 目录，无法查找掉落物和矿车。\n");
      for (int cx = (c[0] - c[3]) >> 4; cx <= (c[0] + c[3]) >> 4; cx++)
        for (int cz = (c[2] - c[3]) >> 4; cz <= (c[2] + c[3]) >> 4; cz++)
          for (boolean entity : new boolean[] {false, true}) {
            var folder = entity ? path.resolve("entities") : region;
            try {
              Tag root = chunk(folder, cx, cz);
              if (root == NONE) {
                if (!entity) missing++;
                continue;
              }
              if (!entity) {
                if (root.get("xPos").num() != cx
                    || root.get("zPos").num() != cz
                    || root.get("block_entities").type != 9)
                  throw new IOException("位置不匹配或缺少方块实体列表");
                loaded++;
              }
              for (Tag t : root.get(entity ? "Entities" : "block_entities").list())
                collect(t, entity);
            } catch (Exception e) {
              warnings
                  .append("未完整读取 ")
                  .append(folder.getFileName())
                  .append(" 区块 ")
                  .append(cx)
                  .append(",")
                  .append(cz)
                  .append(" ")
                  .append(e)
                  .append("\n");
            }
          }
      entries.sort(Comparator.comparingInt(Entry::d).thenComparing(Entry::label));
    }

    void collect(Tag t, boolean entity) throws Exception {
      String type = t.get("id").str();
      List<Tag> pos = t.get("Pos").list();
      if (entity && pos.size() < 3) return;
      int x = entity ? pos.get(0).num() : t.get("x").num(),
          y = entity ? pos.get(1).num() : t.get("y").num(),
          z = entity ? pos.get(2).num() : t.get("z").num();
      int dx = x - c[0], dy = y - c[1], dz = z - c[2];
      if (Math.abs(dx) > c[3] || Math.abs(dy) > c[4] || Math.abs(dz) > c[3]) return;
      String at = "(" + x + ", " + y + ", " + z + ") ";
      var items = new ArrayList<>(t.get("Items").list());
      if (entity && type.equals("minecraft:item")) items.add(t.get("Item"));
      String note = "";
      if (type.equals("arcane_repository:desk")) note = t.get("Smart").num() == 1 ? "分类" : "合并";
      else if (t.get("LootTable") != NONE) note = "含战利品表，未展开";
      else if (t.get("Items") == NONE
          && items.isEmpty()
          && !type.matches(
              "minecraft:(chest|trapped_chest|barrel|shulker_box|hopper|chest_minecart|hopper_minecart)"))
        return;
      if (t.get("CustomName") != NONE) note += " 自定义名称";
      if (!t.get("Lock").str().isBlank()) note += " 有锁";
      var stacks = new TreeMap<String, Long>();
      for (var item : items) {
        String id = item.get("id").str();
        long count = item.get("Count").num();
        if (count <= 0 || id.isEmpty()) {
          warnings.append(at).append("含空 ID 或异常数量，未计入\n");
          continue;
        }
        var tag = item.get("tag");
        if (tag != NONE) {
          MessageDigest digest = MessageDigest.getInstance("SHA-256");
          tag.hash(digest);
          id += "#" + HexFormat.of().formatHex(digest.digest());
          String name = tag.get("display").get("Name").str().replaceAll("[\\p{Cc}\\p{Cf}]", " ");
          if (!name.isEmpty()) id += " " + name.substring(0, Math.min(name.length(), 120));
        }
        stacks.merge(id, count, Long::sum);
        totals.merge(id, count, Long::sum);
      }
      entries.add(new Entry(dx * dx + dy * dy + dz * dz, at + type + " " + note, stacks));
    }

    String report() {
      StringBuilder out = new StringBuilder();
      out.append("已读区块 ")
          .append(loaded)
          .append("，无区块数据 ")
          .append(missing)
          .append("。可计入的物品 ")
          .append(totals.values().stream().mapToLong(Long::longValue).sum())
          .append(" 件。\n");
      if (missing != 0) out.append("缺少部分区块，可能未生成或未提供区域文件。\n");
      out.append(warnings);
      for (var e : entries) {
        out.append("\n").append(e.label);
        if (e.stacks.isEmpty()) out.append("  —");
        out.append("\n");
        e.stacks.forEach(
            (id, n) -> out.append("   ").append(n).append(" × ").append(shortId(id)).append("\n"));
      }
      return out.toString();
    }
  }

  static String shortId(String s) {
    return s.replaceFirst("#([0-9a-f]{12})[0-9a-f]{52}", "#$1");
  }

  static String inspect(Path current, int[] c, Path backup) throws Exception {
    if (Math.abs((long) c[0]) > 30000000
        || Math.abs((long) c[2]) > 30000000
        || Math.abs((long) c[1]) > 2048
        || c[3] < 0
        || c[3] > 64
        || c[4] < 0
        || c[4] > 64) throw new IOException("坐标无效或半径不在 0 到 64 之间");
    Scan now = new Scan(current, c);
    var out =
        new StringBuilder(
            "奥术典藏 · 只读查找   Minecraft Java 1.20.1\n中心 "
                + c[0]
                + ", "
                + c[1]
                + ", "
                + c[2]
                + "   X / Z 各 ±"
                + c[3]
                + "   Y ±"
                + c[4]
                + "\n");
    out.append("双箱分两半列出，含可被界面排除的容器、附近掉落物和带 Items 的实体。# 为物品 tag 的摘要。\n");
    out.append("不计玩家背包、末影箱和范围外的物品。潜影盒物品只计外层，内容参与摘要。差额不代表已删除。\n");
    String previous = "";
    if (backup != null) {
      var old = new Scan(backup, c);
      previous = "\n\n【整理前副本】\n" + old.report();
      var keys = new TreeSet<>(old.totals.keySet());
      keys.addAll(now.totals.keySet());
      int differences = 0;
      out.append("\n【前后数量差异，按 ID 和 NBT 分开】\n");
      if (old.loaded == 0
          || now.loaded == 0
          || old.missing + now.missing != 0
          || !old.warnings.isEmpty()
          || !now.warnings.isEmpty()) out.append("数据可能不完整，务必核对两份扫描的警告。\n");
      for (String key : keys) {
        long a = old.totals.getOrDefault(key, 0L), b = now.totals.getOrDefault(key, 0L);
        if (a == b) continue;
        differences++;
        out.append(a).append(" → ").append(b).append("    ").append(shortId(key)).append("\n");
      }
      if (differences == 0) out.append("已读取的范围内未见数量差异。\n");
    }
    return out + "\n【当前副本，由近到远】\n" + now.report() + previous;
  }

  static Path choose(String title) {
    JFileChooser picker = new JFileChooser();
    picker.setDialogTitle(title);
    picker.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
    return picker.showOpenDialog(null) == JFileChooser.APPROVE_OPTION
        ? picker.getSelectedFile().toPath()
        : null;
  }

  static int[] parse(String line) {
    var a = line.trim().split("[,，\\s]+");
    if (a.length != 3 && a.length != 5)
      throw new IllegalArgumentException("请输入 X Y Z 三个整数。也可在后面追加水平、垂直两个半径。");
    int[] c = {0, 0, 0, 16, 8};
    for (int i = 0; i < a.length; i++) c[i] = Integer.parseInt(a[i]);
    return c;
  }

  public static void main(String[] args) throws Exception {
    if (args.length > 0) {
      if (args.length != 4 && args.length != 5 && args.length != 7)
        throw new IllegalArgumentException(
            "ChestFinder world X Y Z [previous|- [horizontal vertical]]");
      var c =
          parse(
              args[1]
                  + " "
                  + args[2]
                  + " "
                  + args[3]
                  + (args.length == 7 ? " " + args[5] + " " + args[6] : ""));
      String report =
          inspect(
              Path.of(args[0]),
              c,
              args.length >= 5 && !args[4].equals("-") ? Path.of(args[4]) : null);
      System.out.write(report.getBytes(StandardCharsets.UTF_8));
      System.out.flush();
      return;
    }
    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
    SwingUtilities.invokeLater(
        () -> {
          try {
            Path current = choose("选择当前存档副本中包含 region 文件夹的维度目录");
            if (current == null) return;
            String answer =
                JOptionPane.showInputDialog(
                    null,
                    "请输入典藏台的 X Y Z 坐标，用空格分开。\n默认水平 16、垂直 8。扩大搜索可输入五个数，例如 120 65 -8 64 64。",
                    "奥术典藏 · 只读查找",
                    JOptionPane.QUESTION_MESSAGE);
            if (answer == null) return;
            int[] c = parse(answer);
            int opt =
                JOptionPane.showConfirmDialog(
                    null, "是否同时与整理前的存档副本比较？", "只读查找", JOptionPane.YES_NO_CANCEL_OPTION);
            if (opt != 0 && opt != 1) return;
            Path old = opt == 0 ? choose("选择整理前副本的同一维度目录") : null;
            if (opt == 0 && old == null) return;
            var frame = new JFrame("奥术典藏 · 只读查找（可按 Ctrl+A、Ctrl+C 复制报告）");
            var area = new JTextArea("正在读取存档副本…");
            area.setEditable(false);
            area.setFont(new java.awt.Font("Dialog", java.awt.Font.PLAIN, 15));
            frame.add(new JScrollPane(area));
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.setPreferredSize(new Dimension(880, 600));
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            new SwingWorker<String, Void>() {
              protected String doInBackground() throws Exception {
                return inspect(current, c, old);
              }

              protected void done() {
                try {
                  area.setText(get());
                  area.setCaretPosition(0);
                } catch (Exception e) {
                  area.setText("读取失败 " + e.getCause());
                }
              }
            }.execute();
          } catch (Exception e) {
            JOptionPane.showMessageDialog(null, e.getMessage(), "无法读取", JOptionPane.ERROR_MESSAGE);
          }
        });
  }
}
