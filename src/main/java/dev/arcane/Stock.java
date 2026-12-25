package dev.arcane;

import java.util.*;
import net.minecraft.block.*;
import net.minecraft.item.*;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;

/** A transaction-local, detached inventory. Slots 0..35 are the player's main inventory. */
final class Stock {
  record Key(Item item, NbtCompound nbt) {
    static Key of(ItemStack s) {
      return new Key(s.getItem(), s.getNbt());
    }
  }

  record Group(int start, int end, boolean restricted, int distanceSquared) {
    Group(int start, int end, boolean restricted) {
      this(start, end, restricted, start);
    }
  }

  final ItemStack[] slots;
  final List<Group> groups;

  Stock(ItemStack[] slots, List<Group> groups) {
    this.slots = slots;
    this.groups = groups;
  }

  Stock copy() {
    return new Stock(Arrays.stream(slots).map(ItemStack::copy).toArray(ItemStack[]::new), groups);
  }

  static String id(ItemStack s) {
    return Registries.ITEM.getId(s.getItem()).toString();
  }

  static int category(ItemStack s) {
    Item i = s.getItem();
    String path = Registries.ITEM.getId(i).getPath();
    if (i instanceof SwordItem
        || i instanceof RangedWeaponItem
        || i instanceof TridentItem
        || i instanceof ArrowItem) return 3;
    if (i instanceof ArmorItem || i instanceof ShieldItem || i instanceof ElytraItem) return 5;
    if (i instanceof ToolItem
        || i instanceof FishingRodItem
        || i instanceof ShearsItem
        || i instanceof FlintAndSteelItem
        || i instanceof BrushItem) return 4;
    if (i instanceof PotionItem || BREW.contains(path)) return 7;
    if (i.isFood()) return 6;
    if (path.contains("redstone")
        || path.contains("piston")
        || path.endsWith("_button")
        || path.endsWith("pressure_plate")
        || RED.contains(path)) return 8;
    if (i instanceof BlockItem b
        && (b.getBlock() instanceof PlantBlock
            || b.getBlock() instanceof LeavesBlock
            || path.endsWith("_log")
            || path.endsWith("_sapling")
            || path.endsWith("_coral"))) return 9;
    if (path.endsWith("_ore")
        || path.endsWith("_ingot")
        || path.endsWith("_nugget")
        || path.startsWith("raw_")
        || MATERIAL.contains(path)) return 2;
    if (i instanceof BlockItem) return 1;
    return 10;
  }

  static final Set<String> RED =
      Set.of(
          "hopper",
          "dispenser",
          "dropper",
          "lever",
          "repeater",
          "comparator",
          "observer",
          "target",
          "tripwire_hook",
          "daylight_detector");
  static final Set<String> BREW =
      Set.of(
          "glass_bottle",
          "nether_wart",
          "blaze_powder",
          "fermented_spider_eye",
          "spider_eye",
          "sugar",
          "magma_cream",
          "ghast_tear",
          "rabbit_foot",
          "glistering_melon_slice",
          "brewing_stand",
          "dragon_breath",
          "phantom_membrane",
          "glowstone_dust");
  static final Set<String> MATERIAL =
      Set.of(
          "diamond",
          "emerald",
          "amethyst_shard",
          "quartz",
          "lapis_lazuli",
          "coal",
          "charcoal",
          "leather",
          "string",
          "flint",
          "stick",
          "netherite_scrap",
          "ancient_debris",
          "clay_ball");

  Map<Key, Long> totals() {
    Map<Key, Long> m = new HashMap<>();
    for (var s : slots) if (!s.isEmpty()) m.merge(Key.of(s), (long) s.getCount(), Long::sum);
    return m;
  }

  boolean valid() {
    for (var s : slots)
      if (!s.isEmpty() && s.getCount() > Math.min(64, s.getMaxCount())) return false;
    for (var g : groups)
      if (g.restricted)
        for (int j = g.start; j < g.end; j++)
          if (!slots[j].isEmpty() && !slots[j].getItem().canBeNested()) return false;
    return true;
  }

  static boolean same(ItemStack a, ItemStack b) {
    return !a.isEmpty() && !b.isEmpty() && ItemStack.canCombine(a, b);
  }

  int move(int from, int to, int limit) {
    var a = slots[from];
    var b = slots[to];
    if (a.isEmpty() || !b.isEmpty() && (!same(a, b) || !a.isStackable())) return 0;
    int count =
        Math.min(limit, Math.min(a.getCount(), Math.min(64, a.getMaxCount()) - b.getCount()));
    if (count <= 0) return 0;
    if (b.isEmpty()) slots[to] = a.split(count);
    else {
      b.increment(count);
      a.decrement(count);
    }
    if (a.isEmpty()) slots[from] = ItemStack.EMPTY;
    return count;
  }

  int take(int source, boolean detail, boolean half, int hotbar) {
    if (source < 36
        || source >= slots.length
        || slots[source].isEmpty()
        || hotbar < -1
        || hotbar > 8) return 0;
    ItemStack sample = slots[source].copy();
    int cap = sample.getMaxCount(), available = 0;
    for (int i = 36; i < slots.length && available < cap; i++)
      if ((!detail || source == i) && same(sample, slots[i])) available += slots[i].getCount();
    int limit = Math.min(cap, available);
    if (half) limit = (limit + 1) / 2;
    int done = 0;
    for (int pass = 0; pass < 2; pass++)
      for (int k = 0; k < 36; k++) {
        int target = hotbar < 0 ? (k + 9) % 36 : hotbar;
        if (slots[target].isEmpty() != (pass == 1) || pass == 0 && !same(sample, slots[target]))
          continue;
        for (int i = 36; i < slots.length; i++) {
          if ((!detail || source == i) && same(sample, slots[i]))
            done += move(i, target, limit - done);
          if (done == limit) return done;
        }
        if (hotbar >= 0) break;
      }
    return done;
  }

  int deposit(int from, int limit, boolean matching) {
    if (from < 0 || from >= 36 || slots[from].isEmpty()) return 0;
    ItemStack sample = slots[from].copy();
    int cat = category(sample), done = 0, rank = 0, target = -1;
    boolean found = false;
    for (var g : groups) {
      if (g.restricted && !sample.getItem().canBeNested()) continue;
      int free = -1, score = 1;
      for (int i = g.start; i < g.end; i++) {
        ItemStack b = slots[i];
        if (b.isEmpty()) {
          if (free < 0) free = i;
        } else if (same(sample, b)) {
          found = true;
          score = 3;
          done += move(from, i, limit - done);
          if (done == limit || slots[from].isEmpty()) return done;
        } else if (score < 2 && category(b) == cat) score = 2;
      }
      if (free >= 0 && score > rank) {
        target = free;
        rank = score;
      }
    }
    if (target >= 0 && (!matching || found)) done += move(from, target, limit - done);
    return done;
  }

  int bulk(boolean protect) {
    int done = 0;
    for (int i = protect ? 9 : 0; i < 36; i++) done += deposit(i, 64, true);
    return done;
  }

  private void combineStacks() {
    Map<Key, List<Integer>> byKey = new LinkedHashMap<>();
    for (int i = 36; i < slots.length; i++)
      if (slots[i].isStackable() && !slots[i].isEmpty())
        byKey.computeIfAbsent(Key.of(slots[i]), k -> new ArrayList<>()).add(i);
    for (var indexes : byKey.values()) {
      if (indexes.size() < 2) continue;
      int head = 0;
      for (int k = 1; k < indexes.size(); k++) {
        int src = indexes.get(k);
        while (head < k && !slots[src].isEmpty()) {
          int dst = indexes.get(head);
          move(src, dst, 64);
          if (slots[dst].getCount() >= slots[dst].getMaxCount()) head++;
          else break;
        }
      }
    }
  }

  void merge() {
    combineStacks();
    // Preserve slots within each box. Only move whole remaining stacks towards the desk.
    var normal = new ArrayDeque<Integer>();
    var restricted = new ArrayDeque<Integer>();
    for (Group group : groups) {
      for (int src = group.start; src < group.end; src++) {
        var stack = slots[src];
        if (stack.isEmpty()) continue;
        var queue =
            stack.getItem().canBeNested()
                    && !restricted.isEmpty()
                    && (normal.isEmpty() || restricted.peekFirst() < normal.peekFirst())
                ? restricted
                : normal;
        if (!queue.isEmpty()) move(src, queue.removeFirst(), stack.getCount());
      }
      var free = group.restricted ? restricted : normal;
      for (int slot = group.start; slot < group.end; slot++)
        if (slots[slot].isEmpty()) free.addLast(slot);
    }
    // A free slot earlier in a box can precede a full stack of the same item.
    // Normalize once so repeating the command does not reshuffle that box.
    combineStacks();
  }

  void arrange() {
    combineStacks();
    List<ItemStack> items = new ArrayList<>();
    for (int i = 36; i < slots.length; i++) if (!slots[i].isEmpty()) items.add(slots[i]);
    items.sort(
        Comparator.comparing((ItemStack s) -> s.getItem().canBeNested())
            .thenComparingInt(Stock::category)
            .thenComparing(Stock::id)
            .thenComparing(s -> Objects.toString(s.getNbt(), ""))
            .thenComparing(Comparator.comparingInt(ItemStack::getCount).reversed()));
    int[] next = groups.stream().mapToInt(Group::start).toArray();
    int[] kind = new int[next.length];
    ItemStack[] plan = slots.clone();
    Arrays.fill(plan, 36, plan.length, ItemStack.EMPTY);
    for (var s : items) {
      int cat = category(s), choice = -1, score = 0;
      for (int j = 0; j < next.length; j++) {
        Group g = groups.get(j);
        // At equal distance prefer matching categories, then a new box.
        if (choice >= 0 && g.distanceSquared > groups.get(choice).distanceSquared) break;
        if (next[j] >= g.end || g.restricted && !s.getItem().canBeNested()) continue;
        int rank = kind[j] == cat ? 3 : kind[j] == 0 ? 2 : 1;
        if (rank > score) {
          choice = j;
          score = rank;
        }
        if (score == 3) break;
      }
      if (choice < 0) throw new IllegalStateException("No valid layout");
      kind[choice] = cat;
      plan[next[choice]++] = s;
    }
    System.arraycopy(plan, 36, slots, 36, slots.length - 36);
  }
}
