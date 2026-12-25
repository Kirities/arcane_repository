package dev.arcane;

import java.util.*;
import net.minecraft.block.entity.*;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;

final class Snapshot {
  final List<Scan.Box> boxes;
  final List<LootableContainerBlockEntity> parts = new ArrayList<>();
  final Stock stock;
  final boolean smart;

  Snapshot(ServerPlayerEntity player, Arcane.State desk) {
    boxes = Scan.find(player, desk);
    smart = desk.smart && Arcane.rules.classification;
    List<Stock.Group> groups = new ArrayList<>();
    for (var box : boxes)
      if (!box.excluded()) {
        int start = 36 + 27 * parts.size();
        parts.add(box.first());
        if (box.second() != null) parts.add(box.second());
        groups.add(
            new Stock.Group(
                start, start + box.size(), box.first() instanceof ShulkerBoxBlockEntity));
      }
    var a = new ItemStack[36 + 27 * parts.size()];
    for (int i = 0; i < a.length; i++) a[i] = list(player, i).get(local(i)).copy();
    stock = new Stock(a, groups);
  }

  List<ItemStack> list(ServerPlayerEntity p, int i) {
    return i < 36 ? p.getInventory().main : parts.get((i - 36) / 27).getInvStackList();
  }

  static int local(int i) {
    return i < 36 ? i : (i - 36) % 27;
  }

  boolean matches(Snapshot other) {
    return other != null
        && smart == other.smart
        && boxes.equals(other.boxes)
        && Arrays.equals(
            stock.slots, other.stock.slots, (a, b) -> ItemStack.areEqual(a, b) ? 0 : 1);
  }

  boolean commit(ServerPlayerEntity p, Arcane.State desk, Stock after) {
    if (!stock.valid()
        || !after.valid()
        || !stock.totals().equals(after.totals())
        || !matches(new Snapshot(p, desk))) return false;
    var dirty = new LinkedHashSet<LootableContainerBlockEntity>();
    List<Integer> changes = new ArrayList<>();
    for (int i = 0; i < stock.slots.length; i++)
      if (!ItemStack.areEqual(stock.slots[i], after.slots[i])) {
        if (i >= 36) {
          var b = parts.get((i - 36) / 27);
          if (!after.slots[i].isEmpty() && !b.isValid(local(i), after.slots[i])) return false;
          dirty.add(b);
        }
        changes.add(i);
      }
    // Vanilla backing lists only. Delay comparator notifications until all writes finish.
    try {
      for (int i : changes) list(p, i).set(local(i), after.slots[i]);
    } catch (RuntimeException ex) {
      for (int i : changes) list(p, i).set(local(i), stock.slots[i].copy());
      throw ex;
    }
    dirty.forEach(b -> b.markDirty());
    p.getInventory().markDirty();
    p.playerScreenHandler.sendContentUpdates();
    return true;
  }
}
