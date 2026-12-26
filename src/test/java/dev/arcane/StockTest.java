package dev.arcane;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.item.*;
import net.minecraft.nbt.*;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
import org.junit.jupiter.api.*;

class StockTest {
  @BeforeAll
  static void init() {
    SharedConstants.createGameVersion();
    Bootstrap.initialize();
  }

  @Test
  void routesRespectPhysicalHalvesSplitsAndInternalReordering() {
    var desk = BlockPos.ORIGIN;
    var parts =
        List.of(desk.east(), desk.east(2), desk.west(), desk.west(2), desk.north(), desk.north(2));
    var a = warehouse(3);
    a.slots[36] = iron(20);
    a.slots[63] = iron(50);
    var b = a.copy();
    b.slots[36] = iron(40);
    b.slots[63] = iron(30);
    assertTrue(Transfers.routes(Sessions.SORT, desk, parts, a, b).isEmpty());
    b.slots[63] = ItemStack.EMPTY;
    b.slots[117] = iron(25);
    b.slots[144] = iron(5);
    assertEquals(
        List.of(
            new Transfers.Move(Items.IRON_INGOT, desk.east(2), desk.west(2)),
            new Transfers.Move(Items.IRON_INGOT, desk.east(2), desk.north())),
        Transfers.routes(Sessions.SORT, desk, parts, a, b));
    var c = b.copy();
    c.slots[117] = c.slots[144] = ItemStack.EMPTY;
    c.slots[9] = iron(30);
    assertEquals(
        List.of(
            new Transfers.Move(Items.IRON_INGOT, desk.west(2), desk),
            new Transfers.Move(Items.IRON_INGOT, desk.north(), desk)),
        Transfers.routes(Sessions.TAKE, desk, parts, b, c));
    for (int op : List.of(Sessions.PUT, Sessions.BULK))
      assertEquals(
          List.of(new Transfers.Move(Items.IRON_INGOT, desk, desk)),
          Transfers.routes(op, desk, parts, c, b));
    assertTrue(Transfers.routes(Sessions.SORT, desk, parts, b, b).isEmpty());
  }

  @Test
  void distinctNbtAndLargeSorts() {
    var desk = BlockPos.ORIGIN;
    var a = warehouse(60);
    var parts = new ArrayList<BlockPos>();
    for (int i = 1; i <= 120; i++) parts.add(desk.east(i));
    for (int i = 0; i < 60; i++) {
      var item = iron(1);
      item.setCustomName(Text.literal("id" + i));
      a.slots[36 + i * 54] = item;
    }
    var b = a.copy();
    for (int i = 0; i < 60; i++) b.slots[36 + i * 54] = a.slots[36 + ((i + 59) % 60) * 54];
    assertEquals(a.totals(), b.totals());
    var moves = Transfers.routes(Sessions.SORT, desk, parts, a, b);
    assertEquals(Transfers.LIMIT, moves.size());
    assertEquals(Transfers.LIMIT, moves.stream().map(Transfers.Move::from).distinct().count());
    for (var m : moves)
      assertEquals(m.from().equals(parts.get(118)) ? parts.get(0) : m.from().east(2), m.to());
  }

  @Test
  void arcDetoursAroundPillarsAndFallsBackThroughSealedFloor() {
    var a = new Vec3d(.5, .84, .5);
    var b = a.add(6, 0, 0);
    var normal = FlightPath.plan(a, b, 0, p -> false);
    assertEquals(a, normal.point(0));
    assertEquals(b, normal.point(1));
    assertTrue(normal.point(.5).y > 2);
    var low = FlightPath.plan(a, b, 0, p -> p.getY() >= 2);
    assertTrue(low.point(.5).y < 2);
    var detour = FlightPath.plan(a, b, 0, p -> p.getX() == 3 && p.getZ() == 0);
    for (int i = 0; i <= 100; i++) {
      var p = BlockPos.ofFloored(detour.point(i / 100.0));
      assertFalse(p.getX() == 3 && p.getZ() == 0);
    }
    var upstairs = a.add(0, 5, 0);
    assertEquals(
        FlightPath.plan(a, upstairs, 0, p -> false),
        FlightPath.plan(a, upstairs, 0, p -> p.getY() == 2));
  }

  Stock warehouse(int n) {
    List<Stock.Group> g = new ArrayList<>();
    for (int i = 0; i < n; i++) g.add(new Stock.Group(36 + i * 54, 90 + i * 54, false));
    ItemStack[] a = new ItemStack[36 + n * 54];
    Arrays.fill(a, ItemStack.EMPTY);
    return new Stock(a, g);
  }

  ItemStack iron(int n) {
    return new ItemStack(Items.IRON_INGOT, n);
  }

  @Test
  void linkedBoxesRespectRightsAcrossAggregateAndBulkActions() {
    Stock s = warehouse(3);
    s.groups.set(0, new Stock.Group(36, 90, false, 1, Links.VIEW));
    s.groups.set(1, new Stock.Group(90, 144, false, 2, Links.VIEW | Links.TAKE));
    s.slots[40] = iron(32);
    s.slots[98] = iron(16);
    s.slots[150] = iron(12);
    var totals = s.totals();
    assertEquals(0, s.take(40, true, false, -1));
    assertEquals(28, s.take(40, false, false, -1));
    assertEquals(32, s.slots[40].getCount());
    assertEquals(0, s.bulk(true));
    assertEquals(28, s.deposit(9, 64, false));
    assertEquals(28, s.slots[144].getCount());
    s.slots[98] = s.slots[144].split(10);
    s.slots[155] = s.slots[144].split(8);
    s.arrange();
    assertEquals(32, s.slots[40].getCount());
    assertEquals(10, s.slots[98].getCount());
    assertEquals(18, s.slots[144].getCount());
    assertEquals(totals, s.totals());
  }

  @Test
  void categoriesAndFamilies() {
    assertEquals(2, Stock.category(new ItemStack(Items.DEEPSLATE_REDSTONE_ORE)));
    assertEquals(8, Stock.category(new ItemStack(Items.POWERED_RAIL)));
    assertEquals(4, Stock.category(new ItemStack(Items.WATER_BUCKET)));
    assertEquals(5, Stock.category(new ItemStack(Items.DIAMOND_HORSE_ARMOR)));
    assertEquals(9, Stock.category(new ItemStack(Items.CRIMSON_STEM)));
    assertEquals(6, Stock.category(new ItemStack(Items.CARROT)));
    assertEquals(7, Stock.category(new ItemStack(Items.SPLASH_POTION)));
    Stock s = warehouse(1);
    var input =
        List.of(
            Items.RED_WOOL,
            Items.DIAMOND_PICKAXE,
            Items.IRON_SHOVEL,
            Items.BLUE_WOOL,
            Items.OAK_STAIRS,
            Items.STONE_PICKAXE,
            Items.GOLD_INGOT,
            Items.IRON_INGOT,
            Items.DEEPSLATE_IRON_ORE,
            Items.RAW_IRON);
    for (int j = 0; j < input.size(); j++) s.slots[36 + j] = new ItemStack(input.get(j));
    var before = s.totals();
    s.arrange();
    assertEquals(before, s.totals());
    assertEquals(
        List.of(
            Items.OAK_STAIRS,
            Items.BLUE_WOOL,
            Items.RED_WOOL,
            Items.GOLD_INGOT,
            Items.DEEPSLATE_IRON_ORE,
            Items.IRON_INGOT,
            Items.RAW_IRON,
            Items.DIAMOND_PICKAXE,
            Items.STONE_PICKAXE,
            Items.IRON_SHOVEL),
        Arrays.stream(s.slots, 36, 46).map(ItemStack::getItem).toList());
  }

  @Test
  void depositPrefersFamilyButBulkRequiresExactMatch() {
    Stock s = warehouse(2);
    s.slots[36] = new ItemStack(Items.OAK_STAIRS);
    s.slots[90] = new ItemStack(Items.BLUE_WOOL);
    s.slots[9] = new ItemStack(Items.RED_WOOL, 17);
    var totals = s.totals();
    assertEquals(0, s.bulk(true));
    assertEquals(17, s.deposit(9, 64, false));
    assertTrue(s.slots[91].isOf(Items.RED_WOOL));
    assertEquals(totals, s.totals());
  }

  @Test
  void unifiedPassOrdersVariantsAndCombinesOnlyExactMatches() {
    var s = warehouse(2);
    var relic = iron(40);
    relic.setCustomName(Text.literal("Relic"));
    s.slots[90] = relic;
    s.slots[40] = relic.copyWithCount(18);
    s.slots[43] = iron(8);
    var plain = new ItemStack(Items.IRON_PICKAXE);
    var enchanted = plain.copy();
    enchanted.addEnchantment(net.minecraft.enchantment.Enchantments.EFFICIENCY, 3);
    enchanted.setDamage(50);
    s.slots[36] = plain;
    s.slots[92] = enchanted;
    var before = s.totals();
    s.arrange();
    assertEquals(before, s.totals());
    assertEquals(8, s.slots[36].getCount());
    assertEquals(58, s.slots[37].getCount());
    assertTrue(s.slots[38].hasEnchantments());
    assertFalse(s.slots[39].hasEnchantments());
    assertTrue(s.slots[90].isEmpty());
  }

  @Test
  void consolidate() {
    Stock s = warehouse(3);
    s.slots[36] = iron(32);
    s.slots[90] = iron(50);
    s.slots[144] = iron(40);
    var totals = s.totals();
    s.arrange();
    assertEquals(totals, s.totals());
    assertEquals(64, s.slots[36].getCount());
    assertEquals(58, s.slots[37].getCount());
    assertTrue(s.slots[90].isEmpty() && s.slots[144].isEmpty());
  }

  @Test
  void nearestFirstWithOverflowAndNbt() {
    Stock s = warehouse(3);
    for (int j = 0; j < 53; j++) s.slots[36 + j] = iron(64);
    var named = iron(11);
    named.setCustomName(Text.literal("Relic"));
    named.getOrCreateNbt().putLongArray("LoreKey", new long[] {1, 2, 3});
    s.slots[144] = named;
    s.slots[145] = new ItemStack(Items.APPLE, 5);
    var totals = s.totals();
    s.arrange();
    assertEquals(totals, s.totals());
    for (int j = 36; j < 90; j++) assertFalse(s.slots[j].isEmpty());
    assertFalse(s.slots[90].isEmpty());
    for (int j = 91; j < s.slots.length; j++) assertTrue(s.slots[j].isEmpty());
    var once = s.copy();
    s.arrange();
    for (int j = 0; j < s.slots.length; j++)
      assertTrue(ItemStack.areEqual(s.slots[j], once.slots[j]));
  }

  @Test
  void physicalReadbackRejectionRollsBackBothSides() {
    var source = iron(57);
    var slots = new ArrayList<>(List.of(source, ItemStack.EMPTY));
    assertThrows(
        IllegalStateException.class,
        () ->
            Snapshot.apply(
                List.of(
                    new Snapshot.Write(slots, 0, source, ItemStack.EMPTY),
                    new Snapshot.Write(slots, 1, ItemStack.EMPTY, source.copy())),
                () -> false));
    assertSame(source, slots.get(0));
    assertTrue(slots.get(1).isEmpty());
  }

  @Test
  void virtualTake() {
    Stock s = warehouse(3);
    s.slots[36] = iron(32);
    s.slots[90] = iron(64);
    s.slots[144] = iron(20);
    var totals = s.totals();
    assertEquals(116L, totals.get(Stock.Key.of(iron(1))));
    assertEquals(64, s.take(36, false, false, -1));
    assertEquals(26, s.take(90, false, true, -1));
    assertEquals(0, s.take(36, false, false, -1));
    assertEquals(totals, s.totals());
  }

  @Test
  void exactTags() {
    Stock s = warehouse(2);
    for (int j = 0; j < 10; j++) {
      var a = iron(8);
      a.setCustomName(Text.literal("Drehmal"));
      NbtCompound tag = a.getOrCreateNbt();
      tag.putInt("CustomModelData", j);
      tag.putString("Quest", "卷宗" + j);
      tag.putIntArray("Data", new int[] {1, 3, j});
      tag.putInt("map", j);
      s.slots[36 + j] = a;
    }
    var totals = s.totals();
    s.arrange();
    s.arrange();
    assertEquals(10, s.totals().size());
    assertEquals(totals, s.totals());
  }

  @Test
  void noSpace() {
    Stock s = warehouse(1);
    for (int i = 0; i < s.slots.length; i++) s.slots[i] = iron(64);
    assertEquals(0, s.deposit(10, 64, false));
    assertEquals(0, s.take(36, false, false, -1));
    for (var stack : s.slots) assertEquals(64, stack.getCount());
  }

  @Test
  void protect() {
    Stock s = warehouse(2);
    s.slots[90] = iron(60);
    s.slots[0] = iron(8);
    s.slots[9] = iron(12);
    s.slots[10] = new ItemStack(Items.DIAMOND);
    assertEquals(12, s.bulk(true));
    assertEquals(8, s.slots[0].getCount());
    assertEquals(64, s.slots[90].getCount());
    assertEquals(8, s.slots[91].getCount());
    assertFalse(s.slots[10].isEmpty());
  }

  @Test
  void shulkers() {
    Stock s = warehouse(2);
    s.groups.set(0, new Stock.Group(36, 90, true));
    s.slots[9] = new ItemStack(Items.SHULKER_BOX);
    s.deposit(9, 1, false);
    s.arrange();
    assertTrue(s.slots[90].isOf(Items.SHULKER_BOX));
    assertTrue(s.valid());
  }

  @Test
  void stress() {
    var rng = new Random(2026);
    var types =
        List.of(
            Items.IRON_INGOT,
            Items.DIRT,
            Items.APPLE,
            Items.ARROW,
            Items.REDSTONE,
            Items.ENDER_PEARL,
            Items.BOOK,
            Items.IRON_AXE);
    Stock s = warehouse(100);
    for (int i = 36; i < s.slots.length; i++) {
      var stack = new ItemStack(types.get(rng.nextInt(types.size())));
      stack.setCount(1 + rng.nextInt(stack.getMaxCount()));
      if (i % 4 == 0) stack.getOrCreateNbt().putInt("id", i % 125);
      s.slots[i] = stack;
    }
    var counts = s.totals();
    long start = System.nanoTime();
    s.arrange();
    System.out.println("5400 slots first arrange (ms) " + (System.nanoTime() - start) / 1e6);
    assertTrue(s.valid());
    assertEquals(counts, s.totals());
    Stock copy = s.copy();
    s.arrange();
    for (int i = 36; i < s.slots.length; i++)
      assertTrue(ItemStack.areEqual(s.slots[i], copy.slots[i]));
    for (int j = 0; j < 500; j++) {
      s.take(36 + rng.nextInt(5400), rng.nextBoolean(), rng.nextBoolean(), -1);
      s.deposit(rng.nextInt(36), 64, false);
    }
    assertTrue(s.valid());
    assertEquals(counts, s.totals());
  }

  @Test
  void rollbackEvenWhenRestoreThrows() {
    var a = iron(50);
    a.getOrCreateNbt().putByteArray("quest", new byte[] {0, 1, 2});
    var b = iron(14);
    var slots =
        new ArrayList<ItemStack>(List.of(a, b, ItemStack.EMPTY)) {
          @Override
          public ItemStack set(int i, ItemStack v) {
            ItemStack old = super.set(i, v);
            if (i == 1) throw new IllegalStateException("after write");
            return old;
          }
        };
    var failure =
        assertThrows(
            IllegalStateException.class,
            () ->
                Snapshot.apply(
                    List.of(
                        new Snapshot.Write(slots, 0, a, ItemStack.EMPTY),
                        new Snapshot.Write(slots, 1, b, ItemStack.EMPTY),
                        new Snapshot.Write(slots, 2, ItemStack.EMPTY, iron(64)))));
    assertEquals(1, failure.getSuppressed().length);
    assertSame(a, slots.get(0));
    assertSame(b, slots.get(1));
    assertTrue(slots.get(2).isEmpty());
    assertArrayEquals(new byte[] {0, 1, 2}, slots.get(0).getNbt().getByteArray("quest"));
  }

  @Test
  void silentRejectionRestoresPriorSlots() {
    var a = iron(32);
    var list =
        new ArrayList<ItemStack>(List.of(a, ItemStack.EMPTY)) {
          @Override
          public ItemStack set(int i, ItemStack v) {
            return i == 1 ? get(i) : super.set(i, v);
          }
        };
    assertThrows(
        IllegalStateException.class,
        () ->
            Snapshot.apply(
                List.of(
                    new Snapshot.Write(list, 0, a, ItemStack.EMPTY),
                    new Snapshot.Write(list, 1, ItemStack.EMPTY, iron(32)))));
    assertSame(a, list.get(0));
    assertTrue(list.get(1).isEmpty());
  }

  @Test
  void sameNameOnlyDeepTagDiffers() {
    var s = warehouse(2);
    for (int i = 0; i < 20; i++) {
      var item = iron(20);
      item.setCustomName(Text.literal("Quest relic"));
      var nested = new NbtCompound();
      nested.putLongArray("key", new long[] {1, i % 2});
      NbtList list = new NbtList();
      list.add(nested);
      item.getOrCreateNbt().put("story", list);
      s.slots[36 + i] = item;
    }
    var old = s.totals();
    s.arrange();
    s.arrange();
    assertEquals(2, old.size());
    assertEquals(old, s.totals());
    assertEquals(64, s.take(36, false, false, -1));
    assertEquals(64, s.deposit(9, 64, false));
    assertEquals(old, s.totals());
  }
}
