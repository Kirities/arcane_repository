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

  record Group(int start, int end, boolean restricted, int distanceSquared, int rights) {
    Group(int start, int end, boolean restricted, int distanceSquared) {
      this(start, end, restricted, distanceSquared, Links.ALL);
    }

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
    return category(s.getItem());
  }

  private static int category(Item i) {
    String path = Registries.ITEM.getId(i).getPath();
    if (i instanceof SwordItem
        || i instanceof RangedWeaponItem
        || i instanceof TridentItem
        || i instanceof ArrowItem
        || path.endsWith("_sword")) return 3;
    if (i instanceof ArmorItem
        || i instanceof ShieldItem
        || i instanceof ElytraItem
        || i instanceof HorseArmorItem
        || path.endsWith("_helmet")
        || path.endsWith("_boots")
        || path.endsWith("_leggings")
        || path.endsWith("_chestplate")) return 5;
    if (i instanceof ToolItem
        || i instanceof FishingRodItem
        || i instanceof ShearsItem
        || i instanceof FlintAndSteelItem
        || i instanceof BrushItem
        || i instanceof BucketItem
        || i instanceof BoatItem
        || i instanceof MinecartItem
        || TOOLS.contains(path)
        || path.endsWith("_axe")
        || path.endsWith("_pickaxe")
        || path.endsWith("_shovel")
        || path.endsWith("_hoe")) return 4;
    if (i instanceof PotionItem || BREW.contains(path)) return 7;
    if (i.isFood()) return 6;
    // Mineral forms take precedence over circuitry (e.g. deepslate redstone ore).
    if (path.endsWith("_ore")
        || path.endsWith("_ingot")
        || path.endsWith("_nugget")
        || path.endsWith("_dust")
        || path.endsWith("_gem")
        || path.startsWith("raw_")
        || MATERIAL.contains(path)) return 2;
    if (path.contains("redstone")
        || path.contains("piston")
        || path.endsWith("_button")
        || path.endsWith("pressure_plate")
        || RED.contains(path)
        || path.endsWith("_rail")
        || path.endsWith("_trapdoor")) return 8;
    // Resolve tags per operation so /reload takes effect without stale global caches.
    if (i.getRegistryEntry()
        .streamTags()
        .anyMatch(
            tag -> {
              var id = tag.id();
              return (id.getNamespace().equals("c") || id.getNamespace().equals("forge"))
                  && RESOURCE_TAGS.contains(id.getPath().split("/", 2)[0]);
            })) return 2;
    if (i instanceof BlockItem b
        && (b.getBlock() instanceof PlantBlock
            || b.getBlock() instanceof LeavesBlock
            || b.getBlock() instanceof SaplingBlock
            || path.endsWith("_log")
            || path.endsWith("_wood")
            || path.endsWith("_stem")
            || path.endsWith("_hyphae")
            || path.endsWith("_sapling")
            || path.endsWith("_coral")
            || path.endsWith("_coral_fan")
            || path.endsWith("_coral_block")
            || NATURE.contains(path))) return 9;
    if (i instanceof BlockItem) return 1;
    return 10;
  }

  private static final Set<String> RESOURCE_TAGS =
      Set.of("ores", "gems", "ingots", "nuggets", "raw_materials", "dusts", "plates", "crystals");
  private static final Set<String> TOOLS =
      Set.of(
          "compass",
          "recovery_compass",
          "clock",
          "spyglass",
          "lead",
          "map",
          "filled_map",
          "carrot_on_a_stick",
          "warped_fungus_on_a_stick",
          "saddle",
          "name_tag");
  private static final Set<String> NATURE =
      Set.of(
          "cactus",
          "bamboo",
          "moss_block",
          "moss_carpet",
          "vine",
          "lily_pad",
          "sugar_cane",
          "spore_blossom",
          "hanging_roots",
          "grass_block",
          "podzol",
          "mycelium",
          "dirt",
          "rooted_dirt",
          "coarse_dirt",
          "bee_nest",
          "pumpkin",
          "melon");

  // Group variants before comparing registry IDs. Never use this key to merge stacks.
  private static final List<String> FAMILIES =
      List.of(
          "pickaxe",
          "axe",
          "shovel",
          "hoe",
          "sword",
          "helmet",
          "chestplate",
          "leggings",
          "boots",
          "horse_armor",
          "bucket",
          "arrow",
          "potion",
          "rail",
          "button",
          "pressure_plate",
          "log",
          "wood",
          "sapling",
          "leaves",
          "seeds",
          "dye",
          "carpet",
          "wool",
          "bed",
          "stained_glass_pane",
          "stained_glass",
          "concrete_powder",
          "concrete",
          "terracotta",
          "shulker_box",
          "spawn_egg",
          "banner",
          "boat",
          "minecart");

  record SortKey(int category, String family, String id) {
    static SortKey of(Item item) {
      var id = Registries.ITEM.getId(item);
      String path = id.getPath();
      String family = path;
      for (String suffix : FAMILIES) {
        if (path.equals(suffix) || path.endsWith("_" + suffix)) {
          family = suffix;
          break;
        }
      }
      if (path.endsWith("_ore")
          || path.endsWith("_ingot")
          || path.endsWith("_nugget")
          || path.endsWith("_dust")
          || path.startsWith("raw_")
          || path.endsWith("_block") && MATERIAL.contains(path))
        family =
            path.replaceFirst("^(deepslate_|nether_|raw_)", "")
                .replaceFirst("_(ore|ingot|nugget|dust|block)$", "");
      return new SortKey(Stock.category(item), family, id.toString());
    }
  }

  static final Set<String> RED =
      Set.of(
          "rail",
          "tnt",
          "note_block",
          "sculk_sensor",
          "calibrated_sculk_sensor",
          "trapped_chest",
          "lightning_rod",
          "iron_door",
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
          "iron_block",
          "gold_block",
          "diamond_block",
          "emerald_block",
          "copper_block",
          "netherite_block",
          "coal_block",
          "lapis_block",
          "bone",
          "bone_meal",
          "feather",
          "gunpowder",
          "slime_ball",
          "paper",
          "honeycomb",
          "brick",
          "nether_brick",
          "prismarine_shard",
          "prismarine_crystals",
          "ender_pearl",
          "blaze_rod",
          "wheat",
          "rabbit_hide",
          "scute",
          "ink_sac",
          "glow_ink_sac",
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
    var allowed = allowedSlots(Links.TAKE);
    int cap = sample.getMaxCount(), available = 0;
    for (int i = 36; i < slots.length && available < cap; i++)
      if (allowed[i] && (!detail || source == i) && same(sample, slots[i]))
        available += slots[i].getCount();
    int limit = Math.min(cap, available);
    if (half) limit = (limit + 1) / 2;
    int done = 0;
    for (int pass = 0; pass < 2; pass++)
      for (int k = 0; k < 36; k++) {
        int target = hotbar < 0 ? (k + 9) % 36 : hotbar;
        if (slots[target].isEmpty() != (pass == 1) || pass == 0 && !same(sample, slots[target]))
          continue;
        for (int i = 36; i < slots.length; i++) {
          if (allowed[i] && (!detail || source == i) && same(sample, slots[i]))
            done += move(i, target, limit - done);
          if (done == limit) return done;
        }
        if (hotbar >= 0) break;
      }
    return done;
  }

  // One detached Stock per transaction, including all slots of a bulk deposit.
  private final Map<Item, SortKey> keys = new IdentityHashMap<>();

  private SortKey sortKey(ItemStack stack) {
    return keys.computeIfAbsent(stack.getItem(), SortKey::of);
  }

  int deposit(int from, int limit, boolean matching) {
    if (from < 0 || from >= 36 || slots[from].isEmpty()) return 0;
    ItemStack sample = slots[from].copy();
    SortKey source = sortKey(sample);
    int done = 0, rank = 0, target = -1;
    boolean found = false;
    for (var g : groups) {
      if ((g.rights & Links.DEPOSIT) == 0) continue;
      if (g.restricted && !sample.getItem().canBeNested()) continue;
      int free = -1, score = 1;
      for (int i = g.start; i < g.end; i++) {
        ItemStack b = slots[i];
        if (b.isEmpty()) {
          if (free < 0) free = i;
        } else if (same(sample, b)) {
          found = true;
          score = 5;
          done += move(from, i, limit - done);
          if (done == limit || slots[from].isEmpty()) return done;
        } else if (score < 4) {
          if (b.isOf(sample.getItem())) score = 4;
          else if (score < 3) {
            SortKey other = sortKey(b);
            if (source.category == other.category)
              score = Math.max(score, source.family.equals(other.family) ? 3 : 2);
          }
        }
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

  private boolean[] allowedSlots(int right) {
    boolean[] allowed = new boolean[slots.length];
    for (var group : groups)
      if ((group.rights & right) != 0) Arrays.fill(allowed, group.start, group.end, true);
    return allowed;
  }

  private void combineStacks(boolean[] allowed) {
    Map<Key, List<Integer>> byKey = new LinkedHashMap<>();
    for (int i = 36; i < slots.length; i++)
      if (allowed[i] && slots[i].isStackable() && !slots[i].isEmpty())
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

  // Capture vanilla search order on server startup and on remote clients.
  // The sort never calls creative-tab callbacks during an inventory transaction.
  private static volatile Map<Item, Integer> creativeOrder = Map.of();

  static void indexCreative(net.minecraft.server.MinecraftServer server) {
    try {
      ItemGroups.updateDisplayContext(
          server.getOverworld().getEnabledFeatures(), false, server.getRegistryManager());
      captureCreativeOrder();
    } catch (RuntimeException e) {
      creativeOrder = Map.of();
      Sessions.LOG.warn("Using registry order because creative tabs are unavailable", e);
    }
  }

  static void captureCreativeOrder() {
    var index = new IdentityHashMap<Item, Integer>();
    for (var stack : ItemGroups.getSearchGroup().getDisplayStacks())
      index.putIfAbsent(stack.getItem(), index.size());
    creativeOrder = Map.copyOf(index);
  }

  private record Family(int category, String name) {}

  private record Variant(String name, int enchantments, int damage, String potion, String tag) {
    static Variant of(ItemStack s) {
      var tag = s.getNbt();
      int score = 0;
      if (tag != null)
        for (String key : List.of("Enchantments", "StoredEnchantments")) {
          var list = tag.getList(key, 10);
          for (int i = 0; i < list.size(); i++) score += list.getCompound(i).getShort("lvl");
        }
      return new Variant(
          s.hasCustomName() ? tag.getCompound("display").getString("Name") : "",
          -score,
          s.getDamage(),
          tag == null ? "" : tag.getString("Potion"),
          Objects.toString(tag, ""));
    }
  }

  // Derive each family's position from its earliest creative entry. This keeps
  // related forms adjacent even when vanilla puts them in different tabs.
  static Comparator<ItemStack> orderFor(Collection<ItemStack> items) {
    var order = creativeOrder;
    var keys = new IdentityHashMap<Item, SortKey>();
    var familyOrder = new HashMap<Family, Integer>();
    var variants = new IdentityHashMap<ItemStack, Variant>();
    for (var stack : items) {
      Item item = stack.getItem();
      if (keys.containsKey(item)) continue;
      var key = SortKey.of(item);
      keys.put(item, key);
      familyOrder.merge(
          new Family(key.category, key.family),
          order.getOrDefault(item, Integer.MAX_VALUE),
          Math::min);
    }
    java.util.function.Function<ItemStack, Variant> variant =
        s -> variants.computeIfAbsent(s, Variant::of);
    Comparator<SortKey> byFamily =
        Comparator.comparingInt(SortKey::category)
            .thenComparingInt(k -> familyOrder.get(new Family(k.category, k.family)))
            .thenComparing(SortKey::family);
    return Comparator.comparing((ItemStack s) -> keys.get(s.getItem()), byFamily)
        .thenComparingInt(s -> order.getOrDefault(s.getItem(), Integer.MAX_VALUE))
        .thenComparing(Stock::id)
        .thenComparing(
            variant,
            Comparator.comparing(Variant::name)
                .thenComparingInt(Variant::enchantments)
                .thenComparingInt(Variant::damage)
                .thenComparing(Variant::potion)
                .thenComparing(Variant::tag))
        .thenComparing(Comparator.comparingInt(ItemStack::getCount).reversed());
  }

  void arrange() {
    var allowed = allowedSlots(Links.SORT);
    combineStacks(allowed);
    List<ItemStack> items = new ArrayList<>();
    for (int i = 36; i < slots.length; i++)
      if (allowed[i] && !slots[i].isEmpty()) items.add(slots[i]);
    var order = orderFor(items);
    if (groups.stream().anyMatch(Group::restricted))
      order = Comparator.comparing((ItemStack s) -> s.getItem().canBeNested()).thenComparing(order);
    items.sort(order);
    int[] next = groups.stream().mapToInt(Group::start).toArray();
    int[] kind = new int[next.length];
    ItemStack[] plan = slots.clone();
    for (int i = 36; i < plan.length; i++) if (allowed[i]) plan[i] = ItemStack.EMPTY;
    for (var s : items) {
      int cat = 1 << sortKey(s).category(), choice = -1, score = 0;
      for (int j = 0; j < next.length; j++) {
        Group g = groups.get(j);
        // At equal distance prefer matching categories, then a new box.
        if (choice >= 0 && g.distanceSquared > groups.get(choice).distanceSquared) break;
        if ((g.rights & Links.SORT) == 0
            || next[j] >= g.end
            || g.restricted && !s.getItem().canBeNested()) continue;
        int rank = (kind[j] & cat) != 0 ? 3 : kind[j] == 0 ? 2 : 1;
        if (rank > score) {
          choice = j;
          score = rank;
        }
        if (score == 3) break;
      }
      if (choice < 0) throw new IllegalStateException("No valid layout");
      kind[choice] |= cat;
      plan[next[choice]++] = s;
    }
    System.arraycopy(plan, 36, slots, 36, slots.length - 36);
  }
}
