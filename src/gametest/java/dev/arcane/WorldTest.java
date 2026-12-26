package dev.arcane;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.block.enums.ChestType;
import net.minecraft.item.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.test.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;

public class WorldTest implements FabricGameTest {
  private void bindings(
      TestContext ctx, ServerPlayerEntity p, Arcane.State desk, Arcane.State other) {
    var world = ctx.getWorld();
    var base = desk.getPos();
    var single = base.west(3);
    var spare = base.west(5);
    var barrel = base.north(2);
    var trap = base.north(4);
    var marker = base.north(6);
    var chest = Blocks.CHEST.getDefaultState();
    world.setBlockState(single, chest, 2);
    world.setBlockState(spare, chest, 2);
    world.setBlockState(barrel, Blocks.BARREL.getDefaultState(), 2);
    world.setBlockState(trap, Blocks.TRAPPED_CHEST.getDefaultState(), 2);
    var source = (ChestBlockEntity) world.getBlockEntity(single);
    source.setStack(5, new ItemStack(Items.STONE, 12));
    var links = Links.of(world);
    var state = new Quill.Selection(desk);
    ctx.assertTrue(
        Scan.find(p, desk).isEmpty() && Scan.candidates(p, desk).size() == 2, "manual defaults");
    ctx.assertTrue(Quill.edit(p, state, single).equals("linked"), "link");
    ctx.assertTrue(
        Quill.edit(p, new Quill.Selection(other), single).equals("owned"), "exclusive owner");
    var box = Scan.find(p, desk).get(0);
    ctx.assertTrue(
        Links.load(links.writeNbt(new net.minecraft.nbt.NbtCompound())).access(desk, box) > 0,
        "link NBT");
    ctx.assertTrue(
        Scan.find(p, desk).size() == 1 && Scan.find(p, other).isEmpty(), "isolated desk");
    var pending = new Snapshot(p, desk);
    for (int bit : new int[] {Links.TAKE, Links.SORT, Links.DEPOSIT}) links.toggle(desk, box, bit);
    ctx.assertTrue(!pending.commit(p, desk, pending.stock.copy()), "stale policy");
    var plan = new Snapshot(p, desk).stock.copy();
    plan.slots[9] = new ItemStack(Items.STONE);
    ctx.assertTrue(
        plan.deposit(9, 1, false) == 0 && plan.take(41, false, false, -1) == 0, "transfer gates");
    plan.arrange();
    ctx.assertTrue(plan.slots[41].getCount() == 12, "sort gate");
    links.toggle(desk, box, Links.VIEW);
    ctx.assertTrue(new Snapshot(p, desk).parts.isEmpty(), "hidden");
    world.removeBlock(single, false);
    world.setBlockState(single, chest, 2);
    ctx.assertTrue(
        Scan.find(p, desk).isEmpty() && links.access(desk, box) == 0, "replacement unbound");
    p.setSneaking(true);
    ctx.assertTrue(
        Quill.edit(p, state, single).equals("corner")
            && Quill.edit(p, state, spare).equals("preview")
            && Scan.find(p, desk).isEmpty(),
        "preview only");
    world.removeBlock(spare, false);
    world.setBlockState(spare, chest, 2);
    ctx.assertTrue(
        Quill.edit(p, state, single).equals("preview") && Scan.find(p, desk).isEmpty(),
        "stale preview");
    ctx.assertTrue(
        Quill.edit(p, state, single).equals("linked") && Scan.find(p, desk).size() == 2, "confirm");
    p.setSneaking(false);
    ctx.assertTrue(
        Quill.edit(p, state, spare).equals("unlinked") && Scan.find(p, desk).size() == 1, "unlink");
    desk.flags = 9;
    ctx.assertTrue(Scan.find(p, desk).size() == 2, "auto");
    var keg = (BarrelBlockEntity) world.getBlockEntity(barrel);
    ctx.assertTrue(new Snapshot(p, desk).parts.size() == 2 && keg.isEmpty(), "ignore empty barrel");
    keg.setStack(2, new ItemStack(Items.IRON_INGOT, 5));
    ctx.assertTrue(new Snapshot(p, desk).parts.size() == 2, "ignore stocked barrel");
    desk.flags = 10;
    ctx.assertTrue(new Snapshot(p, desk).parts.equals(java.util.List.of(keg)), "barrels only");
    desk.flags = 12;
    ctx.assertTrue(
        Scan.find(p, desk).size() == 1 && Scan.find(p, desk).get(0).pos().equals(trap),
        "trapped only");
    ctx.assertTrue(
        keg.getStack(2).getCount() == 5 && other.flags == 1,
        "switch preserves inventory and neighbor");
    var saved = desk.createNbt();
    var restored = new Arcane.State(base, desk.getCachedState());
    restored.readNbt(saved);
    ctx.assertTrue(restored.flags == 12 && !restored.legacy, "flags persisted");
    saved.remove("Types");
    saved.putBoolean("shulkers", true);
    restored.readNbt(saved);
    ctx.assertTrue(
        restored.legacy && restored.flags == 1 && Scan.find(p, restored).isEmpty(),
        "old desk suspended");
    desk.flags = 15;
    int denied = 0;
    var rules = Arcane.rules;
    try {
      Arcane.rules =
          new com.google.gson.Gson().fromJson("{\"shulkers\":true,\"barrels\":true}", Rules.class);
      for (var block : net.minecraft.registry.Registries.BLOCK) {
        if (!(block instanceof ShulkerBoxBlock) && block != Blocks.ENDER_CHEST) continue;
        world.setBlockState(marker, block.getDefaultState(), 2);
        world.setBlockState(marker.up(), Blocks.BIRCH_SIGN.getDefaultState(), 2);
        ctx.assertTrue(
            Quill.edit(p, state, marker).equals("unavailable")
                && Scan.find(p, desk).size() == 4
                && new Snapshot(p, desk).parts.size() == 4,
            "forbidden " + block);
        world.removeBlock(marker.up(), false);
        denied++;
      }
    } finally {
      Arcane.rules = rules;
    }
    ctx.assertTrue(denied == 18, "all forbidden variants");
    for (var pos : java.util.List.of(single, spare, barrel, trap, marker))
      world.removeBlock(pos, false);
    System.out.println(
        "BINDINGS PASS manual, exclusive, stale preview, replacement, rights, migration, 18"
            + " forbidden types");
  }

  @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
  public void warehouse(TestContext ctx) {
    var w = ctx.getWorld();
    ItemGroups.updateDisplayContext(w.getEnabledFeatures(), false, w.getRegistryManager());
    var functional = net.minecraft.registry.Registries.ITEM_GROUP.get(ItemGroups.FUNCTIONAL);
    var items = functional.getDisplayStacks().stream().map(ItemStack::getItem).toList();
    var colors =
        new java.util.ArrayList<>(
            java.util.List.of(
                new ItemStack(Items.BLACK_WOOL),
                new ItemStack(Items.WHITE_WOOL),
                new ItemStack(Items.RED_WOOL)));
    colors.sort(Stock.orderFor(colors));
    var expectedColors =
        ItemGroups.getSearchGroup().getDisplayStacks().stream()
            .map(ItemStack::getItem)
            .filter(i -> i == Items.WHITE_WOOL || i == Items.BLACK_WOOL || i == Items.RED_WOOL)
            .distinct()
            .toList();
    var actualColors = colors.stream().map(ItemStack::getItem).toList();
    ctx.assertTrue(
        expectedColors.size() == 3 && expectedColors.equals(actualColors),
        "creative color order " + expectedColors + " vs " + actualColors);
    System.out.println("CREATIVE ORDER PASS " + actualColors);
    var deskItem = Arcane.DESK.asItem();
    ctx.assertTrue(
        deskItem != Items.AIR
            && items.contains(Items.LECTERN)
            && items.indexOf(deskItem) == items.indexOf(Items.LECTERN) + 1,
        "desk after lectern");
    ctx.assertTrue(java.util.Collections.frequency(items, deskItem) == 1, "one creative entry");
    ctx.assertTrue(
        ItemGroups.getSearchGroup().getDisplayStacks().stream()
                .filter(stack -> stack.isOf(deskItem))
                .count()
            == 1,
        "search contains desk");
    System.out.println("CREATIVE PASS: functional after lectern + search");
    var p = new ServerPlayerEntity(w.getServer(), w, new GameProfile(UUID.randomUUID(), "Scribe"));
    for (int size : new int[] {2, 3}) {
      for (boolean reverse : new boolean[] {false, true}) {
        var stacks =
            net.minecraft.util.collection.DefaultedList.ofSize(size * size, ItemStack.EMPTY);
        var input =
            new net.minecraft.inventory.CraftingInventory(
                p.playerScreenHandler, size, size, stacks);
        stacks.set(0, new ItemStack(reverse ? Items.BOOK : Items.CHEST));
        stacks.set(size * size - 1, new ItemStack(reverse ? Items.CHEST : Items.BOOK));
        var recipe =
            w.getRecipeManager()
                .getFirstMatch(net.minecraft.recipe.RecipeType.CRAFTING, input, w)
                .orElseThrow();
        var result = recipe.craft(input, w.getRegistryManager());
        ctx.assertTrue(
            recipe.getId().equals(Arcane.ID) && result.isOf(deskItem) && result.getCount() == 1,
            "book and chest");
        stacks.set(1, new ItemStack(Items.STICK));
        ctx.assertTrue(!recipe.matches(input, w), "reject extra material");
      }
    }
    System.out.println("RECIPE PASS: 2x2, 3x3, both orders, reject extra");
    var q = new ServerPlayerEntity(w.getServer(), w, new GameProfile(UUID.randomUUID(), "Keeper"));
    BlockPos pos = ctx.getAbsolutePos(new BlockPos(1, 2, 1));
    w.setBlockState(pos, Arcane.DESK.getDefaultState());
    w.setBlockState(pos.south(), Arcane.DESK.getDefaultState());
    var desk = (Arcane.State) w.getBlockEntity(pos);
    var deskFacing = net.minecraft.state.property.Properties.HORIZONTAL_FACING;
    var hand = net.minecraft.util.Hand.MAIN_HAND;
    var hit =
        new net.minecraft.util.hit.BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false);
    desk.smart = true;
    desk.excluded.add(pos.asLong());
    q.setSneaking(true);
    q.setStackInHand(hand, new ItemStack(Items.STICK));
    for (Direction expected :
        new Direction[] {Direction.WEST, Direction.NORTH, Direction.EAST, Direction.SOUTH}) {
      Arcane.DESK.onUse(w.getBlockState(pos), w, pos, q, hand, hit);
      ctx.assertTrue(w.getBlockState(pos).get(deskFacing) == expected, "rotate " + expected);
      ctx.assertTrue(
          w.getBlockEntity(pos) == desk && desk.smart && desk.excluded.contains(pos.asLong()),
          "rotation retains desk settings");
      q.setYaw(expected.asRotation());
      var placement = new ItemPlacementContext(q, hand, new ItemStack(deskItem), hit);
      ctx.assertTrue(
          Arcane.DESK.getPlacementState(placement).get(deskFacing) == expected.getOpposite(),
          "face placer " + expected);
    }
    desk.excluded.clear();
    desk.smart = false; // A pre-upgrade desk.
    q.setSneaking(false);
    q.setStackInHand(hand, ItemStack.EMPTY);
    System.out.println("FACING PASS");
    var other = (Arcane.State) w.getBlockEntity(pos.south());
    bindings(ctx, p, desk, other);
    desk.flags = 11;
    var a = pos.east();
    var b = a.east();
    var chest = Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.NORTH);
    w.setBlockState(a, chest.with(ChestBlock.CHEST_TYPE, ChestType.LEFT), 2);
    w.setBlockState(b, chest.with(ChestBlock.CHEST_TYPE, ChestType.RIGHT), 2);
    var lootPos = pos.south(2);
    w.setBlockState(lootPos, Blocks.BARREL.getDefaultState());
    var loot = (BarrelBlockEntity) w.getBlockEntity(lootPos);
    loot.setLootTable(new Identifier("minecraft", "chests/simple_dungeon"), 42);
    var ca = (ChestBlockEntity) w.getBlockEntity(a);
    var cb = (ChestBlockEntity) w.getBlockEntity(b);
    ca.setStack(0, new ItemStack(Items.IRON_INGOT, 32));
    cb.setStack(0, new ItemStack(Items.IRON_INGOT, 50));
    int variants = 0;
    for (Block block : net.minecraft.registry.Registries.BLOCK) {
      if (!(block instanceof AbstractSignBlock)) continue;
      var state = block.getDefaultState();
      if (block instanceof WallSignBlock) {
        for (var d : Direction.Type.HORIZONTAL) {
          var facing = state.with(WallSignBlock.FACING, d);
          ctx.assertTrue(
              Scan.attached(facing, d) && !Scan.attached(facing, d.getOpposite()),
              "wall orientation");
        }
      } else if (block instanceof WallHangingSignBlock) {
        ctx.assertTrue(
            Scan.attached(state.with(WallHangingSignBlock.FACING, Direction.EAST), Direction.NORTH)
                && !Scan.attached(
                    state.with(WallHangingSignBlock.FACING, Direction.NORTH), Direction.NORTH),
            "side support");
      } else
        ctx.assertTrue(
            Scan.attached(state, block instanceof HangingSignBlock ? Direction.DOWN : Direction.UP),
            "vertical signs");
      variants++;
    }
    ctx.assertTrue(variants >= 44, "vanilla sign coverage");
    for (var half : java.util.List.of(a, b)) {
      var old = new Snapshot(p, desk);
      var signPos = half.north();
      w.setBlockState(
          signPos,
          Blocks.CHERRY_WALL_SIGN.getDefaultState().with(WallSignBlock.FACING, Direction.SOUTH),
          2);
      ctx.assertTrue(new Snapshot(p, desk).stock.slots.length == 90, "sign faces wrong way");
      w.setBlockState(
          signPos,
          Blocks.OAK_WALL_SIGN.getDefaultState().with(WallSignBlock.FACING, Direction.NORTH),
          2);
      var locked = new Snapshot(p, desk);
      ctx.assertTrue(
          locked.stock.slots.length == 36 && locked.boxes.get(0).signed(),
          "both halves protected by blank sign");
      var merge = old.stock.copy();
      merge.arrange();
      ctx.assertTrue(!old.commit(p, desk, merge), "late sign blocks plan");
      var sign = (SignBlockEntity) w.getBlockEntity(signPos);
      sign.setText(sign.getFrontText().withMessage(0, net.minecraft.text.Text.literal("卷轴")), true);
      var box = new Snapshot(p, desk).boxes.get(0);
      ctx.assertTrue("卷轴".equals(box.label()), "plain label");
      var manual = new Snapshot(p, desk, box);
      ctx.assertTrue(manual.stock.slots.length == 90, "selected double chest");
      w.setBlockState(signPos, Blocks.AIR.getDefaultState(), 2);
      ctx.assertTrue(!manual.commit(p, desk, manual.stock.copy()), "removed sign invalidates view");
    }
    // Two separately signed, identical items must never spill into each other.
    var one = pos.west();
    var two = pos.west(3);
    for (var location : java.util.List.of(one, two)) {
      w.setBlockState(location, Blocks.CHEST.getDefaultState(), 2);
      w.setBlockState(location.up(), Blocks.SPRUCE_SIGN.getDefaultState(), 2);
      var chestEntity = (ChestBlockEntity) w.getBlockEntity(location);
      for (int j = 0; j < 27; j++)
        chestEntity.setStack(j, new ItemStack(Items.IRON_INGOT, location.equals(one) ? 64 : 1));
    }
    var allBoxes = new Snapshot(p, desk);
    var selected =
        allBoxes.boxes.stream().filter(entry -> entry.pos().equals(one)).findFirst().orElseThrow();
    p.getInventory().setStack(9, new ItemStack(Items.IRON_INGOT, 5));
    var only = new Snapshot(p, desk, selected);
    ctx.assertTrue(
        only.stock.slots.length == 63 && only.stock.copy().deposit(9, 64, false) == 0,
        "full signed destination never overflows");
    ctx.assertTrue(
        allBoxes.stock.slots.length == 90 && new Snapshot(p, desk).stock.groups.size() == 1,
        "main excludes both signs");
    p.getInventory().setStack(9, ItemStack.EMPTY);
    for (var location : java.util.List.of(one, two)) {
      ((ChestBlockEntity) w.getBlockEntity(location)).clear();
      w.setBlockState(location.up(), Blocks.AIR.getDefaultState(), 2);
      w.setBlockState(location, Blocks.AIR.getDefaultState(), 2);
    }
    System.out.println("SIGN WORLD PASS variants=" + variants);
    var s = new Snapshot(p, desk);
    var stale = new Snapshot(q, desk);
    ctx.assertTrue(
        s.boxes.size() == 1 && s.stock.slots.length == 90,
        "one double chest " + s.boxes + " " + ca.getCachedState() + " " + cb.getCachedState());
    ctx.assertTrue(loot.lootTableId != null, "loot untouched");
    var plan = s.stock.copy();
    plan.take(36, false, false, -1);
    ctx.assertTrue(!s.commit(q, desk, plan), "cannot swap players with identical inventories");
    ctx.assertTrue(!s.commit(p, other, plan), "cannot swap desks with the same contents");
    var corrupt = s.stock.copy();
    corrupt.slots[36].getOrCreateNbt().putString("lore", "changed");
    ctx.assertTrue(!s.commit(p, desk, corrupt), "reject changed NBT");
    var extended = java.util.Arrays.copyOf(s.stock.slots, 91);
    extended[90] = extended[36];
    extended[36] = ItemStack.EMPTY;
    ctx.assertTrue(
        !s.commit(p, desk, new Stock(extended, s.stock.groups)),
        "reject destination outside physical capacity");
    Stock taken = s.stock.copy();
    ctx.assertTrue(taken.take(36, false, false, -1) == 64 && s.commit(p, desk, taken), "withdraw");
    taken.slots[9].decrement(1);
    ctx.assertTrue(p.getInventory().getStack(9).getCount() == 64, "no mutable plan alias");
    Stock duplicate = stale.stock.copy();
    duplicate.take(36, false, false, -1);
    ctx.assertTrue(!stale.commit(q, desk, duplicate), "reject stale terminal");
    ctx.assertTrue(
        q.getInventory().isEmpty()
            && p.getInventory().getStack(9).getCount() == 64
            && ca.getStack(0).getCount() == 18,
        "real inventories");
    var stored = ca.createNbt();
    var restoredChest = new ChestBlockEntity(a, ca.getCachedState());
    restoredChest.readNbt(stored);
    ctx.assertTrue(restoredChest.getStack(0).getCount() == 18, "chest NBT round trip");
    stored.putString("Lock", "test-key");
    ca.readNbt(stored);
    ctx.assertTrue(new Snapshot(p, desk).boxes.isEmpty(), "one locked half");
    stored.remove("Lock");
    ca.readNbt(stored);
    s.boxes.get(0).toggle(desk);
    ctx.assertTrue(new Snapshot(p, desk).stock.slots.length == 36, "excluded");
    var saved = desk.createNbt();
    var restored = new Arcane.State(pos, desk.getCachedState());
    restored.readNbt(saved);
    ctx.assertTrue(restored.excluded.equals(desk.excluded), "desk NBT");
    var remove = new Snapshot(q, desk);
    w.removeBlock(a, false);
    ctx.assertTrue(!remove.matches(new Snapshot(q, desk)), "invalidation");
    ctx.assertTrue(loot.lootTableId != null, "loot still untouched");
    // A different level in the same test world, kept intact for an offline region audit.
    var anchor = pos.up(24);
    var near = anchor.east();
    var far = anchor.add(-10, -7, 1);
    var seal = anchor.west();
    w.setBlockState(anchor, Arcane.DESK.getDefaultState(), 2);
    var auditDesk = (Arcane.State) w.getBlockEntity(anchor);
    auditDesk.flags = 11;
    auditDesk.smart = true;
    auditDesk.markDirty();
    w.setBlockState(near, chest, 2);
    w.setBlockState(far, Blocks.BARREL.getDefaultState(), 2);
    w.setBlockState(seal, chest, 2);
    w.setBlockState(seal.up(), Blocks.BIRCH_SIGN.getDefaultState(), 2);
    var visibleChest = (ChestBlockEntity) w.getBlockEntity(near);
    var buried = (BarrelBlockEntity) w.getBlockEntity(far);
    var lockedChest = (ChestBlockEntity) w.getBlockEntity(seal);
    ItemStack relic = new ItemStack(Items.DIAMOND, 42);
    relic.setCustomName(net.minecraft.text.Text.literal("遗物 A"));
    relic.getOrCreateNbt().putInt("CustomModelData", 1935);
    relic.getOrCreateNbt().putLongArray("Quest", new long[] {10, 7, -99});
    lockedChest.setStack(0, relic.copyWithCount(13));
    visibleChest.setStack(9, relic.copy());
    visibleChest.setStack(10, relic.copyWithCount(17));
    var before = new Snapshot(p, auditDesk);
    var sorting = before.stock.copy();
    sorting.arrange();
    ctx.assertTrue(before.commit(p, auditDesk, sorting), "incident commit");
    var back = new Snapshot(p, auditDesk);
    ctx.assertTrue(before.stock.totals().equals(back.stock.totals()), "incident readback");
    ctx.assertTrue(
        ItemStack.areEqual(lockedChest.getStack(0), relic.copyWithCount(13)), "sign preserved");
    System.out.println(
        "INCIDENT desk="
            + anchor
            + " near="
            + near
            + " far="
            + far
            + " signed="
            + seal
            + " chest="
            + visibleChest.getStack(0).getCount()
            + " buried="
            + buried.getStack(0).getCount()
            + " locked="
            + lockedChest.getStack(0).getCount());
    ctx.assertTrue(
        buried.isEmpty() && ItemStack.areEqual(visibleChest.getStack(0), relic.copyWithCount(59)),
        "prefer nearby chest");
    for (boolean classify : new boolean[] {false, true}) {
      buried.setStack(8, visibleChest.removeStack(0));
      var moving = new Snapshot(p, auditDesk);
      var sorted = moving.stock.copy();
      auditDesk.smart = classify;
      sorted.arrange();
      ctx.assertTrue(moving.commit(p, auditDesk, sorted), "bring back buried stack");
      ctx.assertTrue(
          buried.isEmpty() && ItemStack.areEqual(visibleChest.getStack(0), relic.copyWithCount(59)),
          "nearest destination");
      ctx.assertTrue(
          ItemStack.areEqual(lockedChest.getStack(0), relic.copyWithCount(13)), "sign untouched");
    }
    // The right half is farther than an intervening barrel, but the left half is closer.
    var l = anchor.east(3);
    var r = l.east();
    var between = anchor.add(3, 0, 1);
    w.setBlockState(l, chest.with(ChestBlock.CHEST_TYPE, ChestType.LEFT), 2);
    w.setBlockState(r, chest.with(ChestBlock.CHEST_TYPE, ChestType.RIGHT), 2);
    w.setBlockState(between, Blocks.BARREL.getDefaultState(), 2);
    int limit = Arcane.rules.maxContainers;
    Arcane.rules.maxContainers = 3;
    try {
      var ranked = Scan.find(p, auditDesk);
      ctx.assertTrue(
          ranked.size() == 3
              && ranked.get(2).pos().equals(r)
              && ranked.get(2).distanceSquared(anchor) == 9,
          "rank double by nearer half before cap");
    } finally {
      Arcane.rules.maxContainers = limit;
    }
    System.out.println("NEAREST PASS both legacy settings, sign isolation, double half, cap");
    // Exercise all 5,400 real slots, without involving a player's save.
    w.removeBlock(b, false);
    desk.excluded.clear();
    BlockPos origin = pos.add(-14, 4, -10);
    for (int i = 0; i < 100; i++) {
      var left = origin.add(i % 10 * 3, 0, i / 10 * 2);
      w.setBlockState(left, chest.with(ChestBlock.CHEST_TYPE, ChestType.LEFT), 2);
      w.setBlockState(left.east(), chest.with(ChestBlock.CHEST_TYPE, ChestType.RIGHT), 2);
      for (var part : new BlockPos[] {left, left.east()}) {
        var entity = (ChestBlockEntity) w.getBlockEntity(part);
        for (int k = 0; k < 27; k++)
          entity.setStack(k, new ItemStack(k % 2 == 0 ? Items.STONE : Items.IRON_INGOT, 32));
      }
    }
    var all = new Snapshot(p, desk);
    ctx.assertTrue(
        all.boxes.size() == 100 && all.stock.slots.length == 5436,
        "100 double chests " + all.boxes.size());
    long start = System.nanoTime();
    for (int i = 0; i < 20; i++) ctx.assertTrue(all.matches(new Snapshot(p, desk)), "refresh");
    long refresh = System.nanoTime() - start;
    start = System.nanoTime();
    Stock arranged = all.stock.copy();
    arranged.arrange();
    ctx.assertTrue(all.commit(p, desk, arranged), "commit 5400");
    long elapsed = System.nanoTime() - start;
    var result = new Snapshot(p, desk);
    ctx.assertTrue(result.stock.totals().equals(all.stock.totals()), "conservation");
    ctx.assertTrue(
        java.util.Arrays.stream(result.stock.slots, 36, 5436)
                .filter(stack -> !stack.isEmpty())
                .count()
            == 2700,
        "merge");
    System.out.println(
        "100 DOUBLE CHESTS: mean refresh ms "
            + refresh / 2e7
            + " arrange+commit ms "
            + elapsed / 1e6);
    var pending = new Snapshot(p, desk);
    w.removeBlock(pos, false);
    ctx.assertTrue(!pending.commit(p, desk, pending.stock.copy()), "no commit after removal");
    ctx.complete();
  }
}
