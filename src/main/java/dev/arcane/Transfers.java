package dev.arcane;

import java.util.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.item.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;

/** Derives cosmetic routes from a committed transaction. No inventory reads or writes. */
final class Transfers {
  static final Identifier CHANNEL = new Identifier("arcane_repository", "flights_v1");
  static final int LIMIT = 48;

  record Move(Item item, BlockPos from, BlockPos to) {}

  private record Delta(BlockPos pos, int count) {}

  private static void count(Map<Stock.Key, int[]> changes, ItemStack stack, int half, int sign) {
    if (!stack.isEmpty())
      changes.computeIfAbsent(Stock.Key.of(stack), k -> new int[2])[half] +=
          sign * stack.getCount();
  }

  // Cancel slot changes inside a logical box first, including across double chest halves.
  // Retain the physical half for any remaining external movement.
  static List<Move> routes(int op, BlockPos desk, List<BlockPos> parts, Stock before, Stock after) {
    Map<Stock.Key, List<Delta>> flows = new LinkedHashMap<>();
    for (var group : before.groups) {
      Map<Stock.Key, int[]> changes = new LinkedHashMap<>();
      for (int i = group.start(); i < group.end(); i++) {
        var a = before.slots[i];
        var b = after.slots[i];
        if (ItemStack.areEqual(a, b)) continue;
        int half = (i - group.start()) / 27;
        count(changes, a, half, -1);
        count(changes, b, half, 1);
      }
      changes.forEach(
          (key, n) -> {
            int net = n[0] + n[1];
            if (net == 0) return;
            var list = flows.computeIfAbsent(key, k -> new ArrayList<>());
            for (int h = 0; h < 2; h++) {
              if (Integer.signum(n[h]) == Integer.signum(net))
                list.add(
                    new Delta(
                        parts.get((group.start() - 36) / 27 + h),
                        net > 0 ? Math.min(net, n[h]) : Math.max(net, n[h])));
            }
          });
    }
    // A desk-to-desk marker means a deposit. Its real origin is the player, and
    // the receiving container's position is deliberately absent from the packet.
    Map<BlockPos, Queue<Move>> bySource = new LinkedHashMap<>();
    Set<Move> seen = new LinkedHashSet<>();
    for (var entry : flows.entrySet()) {
      var item = entry.getKey().item();
      if (op == Sessions.PUT || op == Sessions.BULK) {
        seen.add(new Move(item, desk, desk));
        continue;
      }
      var incoming = entry.getValue().stream().filter(d -> d.count > 0).iterator();
      int space = 0;
      BlockPos target = desk;
      for (var delta : entry.getValue()) {
        int remaining = -delta.count;
        while (remaining > 0) {
          if (op == Sessions.TAKE) space = remaining;
          else if (space == 0) {
            var next = incoming.next();
            target = next.pos;
            space = next.count;
          }
          int amount = Math.min(remaining, space);
          space -= amount;
          remaining -= amount;
          var move = new Move(item, delta.pos, target);
          if (seen.add(move))
            bySource.computeIfAbsent(delta.pos, k -> new ArrayDeque<>()).add(move);
        }
      }
    }
    if (bySource.isEmpty()) return List.copyOf(seen);
    // Give each source a turn before showing a second stack from the same box.
    List<Move> result = new ArrayList<>();
    while (!bySource.isEmpty()) {
      for (var it = bySource.values().iterator(); it.hasNext(); ) {
        var queue = it.next();
        result.add(queue.remove());
        if (result.size() == LIMIT) return result;
        if (queue.isEmpty()) it.remove();
      }
    }
    return result;
  }

  static void publish(
      ServerPlayerEntity player, BlockPos desk, int op, Snapshot before, Stock after) {
    var world = player.getServerWorld();
    var moves =
        routes(op, desk, before.parts.stream().map(b -> b.getPos()).toList(), before.stock, after);
    if (moves.isEmpty()) return;
    for (var viewer : world.getPlayers()) {
      if (!desk.isWithinDistance(viewer.getPos(), 32)
          || !ServerPlayNetworking.canSend(viewer, CHANNEL)
          || !world.canPlayerModifyAt(viewer, desk)) continue;
      var allowed =
          moves.stream()
              .filter(
                  m ->
                      world.canPlayerModifyAt(viewer, m.from)
                          && world.canPlayerModifyAt(viewer, m.to))
              .toList();
      if (allowed.isEmpty()) continue;
      var buf = PacketByteBufs.create();
      buf.writeIdentifier(world.getRegistryKey().getValue());
      buf.writeBlockPos(desk);
      boolean deposit = op == Sessions.PUT || op == Sessions.BULK;
      buf.writeBoolean(deposit);
      if (deposit) {
        var start = player.getPos().add(0, player.getHeight() * .63, 0);
        buf.writeDouble(start.x).writeDouble(start.y).writeDouble(start.z);
      }
      buf.writeVarInt(allowed.size());
      for (var m : allowed) {
        buf.writeVarInt(Item.getRawId(m.item));
        buf.writeBlockPos(m.from);
        buf.writeBlockPos(m.to);
      }
      ServerPlayNetworking.send(viewer, CHANNEL, buf);
    }
  }
}
