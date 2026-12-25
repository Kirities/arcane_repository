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
  @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
  public void warehouse(TestContext ctx) {
    var w = ctx.getWorld();
    var p = new ServerPlayerEntity(w.getServer(), w, new GameProfile(UUID.randomUUID(), "Scribe"));
    var q = new ServerPlayerEntity(w.getServer(), w, new GameProfile(UUID.randomUUID(), "Keeper"));
    BlockPos pos = ctx.getAbsolutePos(new BlockPos(1, 2, 1));
    w.setBlockState(pos, Arcane.DESK.getDefaultState());
    w.setBlockState(pos.south(), Arcane.DESK.getDefaultState());
    var desk = (Arcane.State) w.getBlockEntity(pos);
    var other = (Arcane.State) w.getBlockEntity(pos.south());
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
    var s = new Snapshot(p, desk);
    var stale = new Snapshot(q, other);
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
    ctx.assertTrue(!stale.commit(q, other, duplicate), "reject stale terminal");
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
    var remove = new Snapshot(q, other);
    w.removeBlock(a, false);
    ctx.assertTrue(!remove.matches(new Snapshot(q, other)), "invalidation");
    ctx.assertTrue(loot.lootTableId != null, "loot still untouched");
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
