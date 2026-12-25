package dev.arcane;

import java.io.IOException;
import java.nio.file.*;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.BlockPos;

/** A bounded, server-only record of a proposed sort. No automatic inventory replay. */
final class SortRecord {
  private static final int LIMIT = 16;

  private static int[] xyz(BlockPos pos) {
    return new int[] {pos.getX(), pos.getY(), pos.getZ()};
  }

  private static NbtCompound stack(ItemStack stack) {
    return stack.isEmpty() ? new NbtCompound() : stack.writeNbt(new NbtCompound());
  }

  static Path save(ServerPlayerEntity p, Arcane.State desk, Snapshot before, Stock plan)
      throws IOException {
    NbtCompound root = new NbtCompound();
    root.putLong("Time", System.currentTimeMillis());
    root.putString("Dimension", p.getServerWorld().getRegistryKey().getValue().toString());
    root.putIntArray("Desk", xyz(desk.getPos()));
    root.putBoolean("Smart", before.smart);
    NbtList changes = new NbtList();
    for (int i = 36; i < plan.slots.length; i++) {
      var old = before.stock.slots[i];
      var next = plan.slots[i];
      if (ItemStack.areEqual(old, next)) continue;
      var row = new NbtCompound();
      row.putIntArray("Pos", xyz(before.parts.get((i - 36) / 27).getPos()));
      row.putInt("Slot", Snapshot.local(i));
      row.put("Before", stack(old));
      row.put("Planned", stack(next));
      changes.add(row);
    }
    root.put("Changes", changes);
    var dir =
        p.getServer().getSavePath(WorldSavePath.ROOT).resolve("arcane_repository").resolve("sorts");
    Files.createDirectories(dir);
    Path target = null;
    long oldest = Long.MAX_VALUE;
    for (int i = 0; i < LIMIT; i++) {
      var candidate = dir.resolve("sort-" + i + ".nbt");
      if (Files.notExists(candidate, LinkOption.NOFOLLOW_LINKS)) {
        target = candidate;
        break;
      }
      long time = Files.getLastModifiedTime(candidate, LinkOption.NOFOLLOW_LINKS).toMillis();
      if (target == null || time < oldest) {
        target = candidate;
        oldest = time;
      }
    }
    var temp = Files.createTempFile(dir, "pending-", ".tmp");
    try {
      NbtIo.writeCompressed(root, temp.toFile());
      Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
      return target.getFileName();
    } finally {
      Files.deleteIfExists(temp);
    }
  }
}
