package dev.arcane;

import java.util.*;
import net.minecraft.block.*;
import net.minecraft.nbt.*;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;

/** One record per logical container, indexed by both halves. Access only on the server thread. */
public final class Links extends PersistentState {
  static final int VIEW = 1, DEPOSIT = 2, TAKE = 4, SORT = 8, ALL = 15;

  record Link(BlockPos desk, BlockPos first, BlockPos last, int rights, boolean automatic) {}

  private final Map<BlockPos, Link> index = new HashMap<>();

  boolean owns(Arcane.State desk, BlockPos pos) {
    var entry = index.get(pos);
    return entry != null && entry.desk.equals(desk.getPos());
  }

  static Links of(ServerWorld w) {
    return w.getPersistentStateManager().getOrCreate(Links::load, Links::new, "arcane_links");
  }

  private void put(Link l) {
    index.put(l.first, l);
    index.put(l.last, l);
  }

  static Links load(NbtCompound n) {
    var result = new Links();
    for (var tag : n.getList("Links", NbtElement.COMPOUND_TYPE)) {
      var row = (NbtCompound) tag;
      result.put(
          new Link(
              BlockPos.fromLong(row.getLong("Desk")),
              BlockPos.fromLong(row.getLong("First")),
              BlockPos.fromLong(row.getLong("Last")),
              row.getInt("Rights") & ALL,
              row.getBoolean("Auto")));
    }
    return result;
  }

  public NbtCompound writeNbt(NbtCompound n) {
    var rows = new NbtList();
    for (var l : new HashSet<>(index.values())) {
      var row = new NbtCompound();
      row.putLong("Desk", l.desk.asLong());
      row.putLong("First", l.first.asLong());
      row.putLong("Last", l.last.asLong());
      row.putInt("Rights", l.rights);
      row.putBoolean("Auto", l.automatic);
      rows.add(row);
    }
    n.put("Links", rows);
    return n;
  }

  // -1 is another desk or an incomplete pair. Zero is a free box. A muted box retains ownership.
  int access(Arcane.State desk, Scan.Box b) {
    var l = index.get(b.pos());
    if (l != index.get(b.last())) return -1;
    if (l == null) return 0;
    return l.desk.equals(desk.getPos()) && l.first.equals(b.pos()) && l.last.equals(b.last())
        ? 16 | l.rights
        : -1;
  }

  void bind(Arcane.State desk, Scan.Box b, boolean automatic) {
    if (access(desk, b) != 0) return;
    put(new Link(desk.getPos(), b.pos(), b.last(), ALL, automatic));
    markDirty();
  }

  void toggle(Arcane.State desk, Scan.Box b, int bit) {
    if (access(desk, b) <= 0) return;
    var l = index.get(b.pos());
    put(new Link(l.desk, l.first, l.last, l.rights ^ bit, l.automatic));
    markDirty();
  }

  void remove(BlockPos p) {
    var l = index.get(p);
    if (l != null) {
      index.remove(l.first);
      index.remove(l.last);
      markDirty();
    }
  }

  void clear(BlockPos desk, boolean autoOnly) {
    if (index.values().removeIf(l -> l.desk.equals(desk) && (!autoOnly || l.automatic)))
      markDirty();
  }

  public static void replaced(ServerWorld world, BlockPos pos, BlockState old, BlockState next) {
    if (old.isOf(Arcane.DESK)) {
      if (!next.isOf(Arcane.DESK)) of(world).clear(pos, false);
    } else if (old.isOf(Blocks.CHEST)
        || old.isOf(Blocks.TRAPPED_CHEST)
        || old.isOf(Blocks.BARREL)) {
      if (!next.isOf(old.getBlock())
          || old.getBlock() instanceof ChestBlock
              && (old.get(ChestBlock.CHEST_TYPE) != next.get(ChestBlock.CHEST_TYPE)
                  || old.get(ChestBlock.FACING) != next.get(ChestBlock.FACING)))
        of(world).remove(pos);
    }
  }
}
