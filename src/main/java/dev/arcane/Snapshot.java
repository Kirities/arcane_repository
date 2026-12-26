package dev.arcane;

import java.util.*;
import net.minecraft.block.entity.*;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;

final class Snapshot {
  final List<Scan.Box> boxes;
  final List<LootableContainerBlockEntity> parts = new ArrayList<>();
  final Stock stock;
  private final ServerPlayerEntity owner;
  private final Arcane.State terminal;
  private boolean consumed;

  final Scan.Box selected;
  final int flags;

  Snapshot(ServerPlayerEntity player, Arcane.State desk) {
    this(player, desk, null);
  }

  Snapshot(ServerPlayerEntity player, Arcane.State desk, Scan.Box selected) {
    this.selected = selected;
    flags = desk.flags | (desk.legacy ? 16 : 0);
    owner = player;
    terminal = desk;
    boxes = Scan.find(player, desk);
    List<Stock.Group> groups = new ArrayList<>();
    for (var box : boxes)
      if (box.visible()
          && (selected == null ? !box.signed() : box.signed() && box.equals(selected))) {
        int start = 36 + 27 * parts.size();
        parts.add(box.first());
        if (box.second() != null) parts.add(box.second());
        groups.add(
            new Stock.Group(
                start,
                start + box.size(),
                box.first() instanceof ShulkerBoxBlockEntity,
                box.distanceSquared(desk.getPos()),
                box.rights()));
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
        && flags == other.flags
        && owner == other.owner
        && terminal == other.terminal
        && Objects.equals(selected, other.selected)
        && boxes.equals(other.boxes)
        && Arrays.equals(
            stock.slots, other.stock.slots, (a, b) -> ItemStack.areEqual(a, b) ? 0 : 1);
  }

  private boolean live(ServerPlayerEntity p, Arcane.State desk) {
    return owner == p
        && terminal == desk
        && p.getServerWorld().getServer().isOnThread()
        && p.isAlive()
        && !p.isRemoved()
        && !p.isDisconnected()
        && (p.networkHandler == null || Sessions.connected(p))
        && desk.getWorld() == p.getWorld()
        && !desk.isRemoved()
        && p.getWorld().isChunkLoaded(desk.getPos())
        && p.getWorld().getBlockEntity(desk.getPos()) == desk
        && p.currentScreenHandler == p.playerScreenHandler
        && p.playerScreenHandler.getCursorStack().isEmpty();
  }

  boolean commit(ServerPlayerEntity p, Arcane.State desk, Stock after) {
    if (selected != null && parts.isEmpty()) return false;
    if (consumed
        || !live(p, desk)
        || stock.slots.length != after.slots.length
        || !stock.groups.equals(after.groups)
        || !stock.valid()
        || !after.valid()
        || !stock.totals().equals(after.totals())) return false;
    var dirty = new LinkedHashSet<LootableContainerBlockEntity>();
    var chunks = new LinkedHashSet<net.minecraft.world.chunk.WorldChunk>();
    var journal = new ArrayList<Write>();
    for (int i = 0; i < stock.slots.length; i++) {
      var next = after.slots[i];
      if (ItemStack.areEqual(stock.slots[i], next)) continue;
      if (i >= 36) {
        var b = parts.get((i - 36) / 27);
        if (!next.isEmpty()
            && (!b.isValid(local(i), next) || next.getCount() > b.getMaxCountPerStack()))
          return false;
        if (dirty.add(b)) {
          var pos = b.getPos();
          var chunk =
              p.getServerWorld()
                  .getChunkManager()
                  .getWorldChunk(pos.getX() >> 4, pos.getZ() >> 4, false);
          if (chunk == null || chunk.getBlockEntities().get(pos) != b) return false;
          chunks.add(chunk);
        }
      }
      var list = list(p, i);
      journal.add(new Write(list, local(i), list.get(local(i)), next.copy()));
    }
    // Last check after all inventory callbacks. Never yield or notify during the writes.
    if (!matches(new Snapshot(p, desk, selected)) || !live(p, desk)) return false;
    consumed = true;
    apply(journal, () -> physicalMatches(p, after));
    // A neighbour callback can throw or destroy a block. All affected chunks must
    // already be scheduled for saving. Never undo a transfer after these callbacks start.
    for (var chunk : chunks) chunk.setNeedsSaving(true);
    p.getInventory().markDirty();
    for (var b : dirty)
      if (!b.isRemoved()) {
        try {
          b.markDirty();
        } catch (RuntimeException ex) {
          Sessions.LOG.error("Post-commit notification failed at {}", b.getPos(), ex);
        }
      }
    p.playerScreenHandler.sendContentUpdates();
    return true;
  }

  // Reacquire inventories instead of trusting writes to a potentially detached list.
  boolean physicalMatches(ServerPlayerEntity p, Stock expected) {
    for (var b : parts)
      if (b.isRemoved()
          || b.getWorld() != p.getWorld()
          || b.lootTableId != null
          || !p.getWorld().isChunkLoaded(b.getPos())
          || p.getWorld().getBlockEntity(b.getPos()) != b) return false;
    for (int i = 0; i < expected.slots.length; i++)
      if (!ItemStack.areEqual(list(p, i).get(local(i)), expected.slots[i])) return false;
    return true;
  }

  record Write(List<ItemStack> list, int slot, ItemStack old, ItemStack next) {}

  static void apply(List<Write> journal) {
    apply(journal, () -> true);
  }

  static void apply(List<Write> journal, java.util.function.BooleanSupplier readback) {
    int attempted = 0;
    try {
      for (var w : journal) {
        attempted++;
        w.list.set(w.slot, w.next);
      }
      for (var w : journal)
        if (!ItemStack.areEqual(w.list.get(w.slot), w.next))
          throw new IllegalStateException("Inventory rejected a write");
      if (!readback.getAsBoolean())
        throw new IllegalStateException("Physical inventory did not match transaction");
    } catch (RuntimeException failure) {
      for (int j = attempted - 1; j >= 0; j--) {
        var w = journal.get(j);
        try {
          w.list.set(w.slot, w.old);
        } catch (RuntimeException rollback) {
          if (rollback != failure) failure.addSuppressed(rollback);
        }
      }
      throw failure;
    }
  }
}
