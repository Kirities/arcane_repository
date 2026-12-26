package dev.arcane;

import java.util.*;
import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.block.enums.ChestType;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.chunk.*;

final class Scan {
  record Box(
      LootableContainerBlockEntity first,
      LootableContainerBlockEntity second,
      boolean excluded,
      String label,
      int rights) {
    int type() {
      if (first instanceof BarrelBlockEntity) return 2;
      return first instanceof TrappedChestBlockEntity ? 4 : 1;
    }

    BlockPos last() {
      return second == null ? pos() : second.getPos();
    }

    boolean visible() {
      return !excluded && (rights & Links.VIEW) != 0;
    }

    boolean signed() {
      return label != null;
    }

    BlockPos pos() {
      return first.getPos();
    }

    int distanceSquared(BlockPos center) {
      int firstDistance = (int) center.getSquaredDistance(pos());
      return second == null
          ? firstDistance
          : Math.min(firstDistance, (int) center.getSquaredDistance(second.getPos()));
    }

    int size() {
      return second == null ? 27 : 54;
    }

    void toggle(Arcane.State desk) {
      for (var b : new LootableContainerBlockEntity[] {first, second})
        if (b != null) {
          long key = b.getPos().asLong();
          if (excluded) desk.excluded.remove(key);
          else desk.excluded.add(key);
        }
      desk.markDirty();
    }
  }

  // Null means no attached sign. Empty text is still a lock.
  private record Marker(boolean known, String label) {}

  static boolean attached(BlockState state, Direction fromBox) {
    Block block = state.getBlock();
    if (block instanceof WallSignBlock) return state.get(WallSignBlock.FACING) == fromBox;
    if (block instanceof WallHangingSignBlock)
      return fromBox.getAxis().isHorizontal()
          && state.get(WallHangingSignBlock.FACING).getAxis() != fromBox.getAxis();
    if (block instanceof HangingSignBlock) return fromBox == Direction.DOWN;
    return block instanceof SignBlock && fromBox == Direction.UP;
  }

  private static Marker marker(ServerPlayerEntity player, BlockPos pos) {
    var chunks = player.getServerWorld().getChunkManager();
    String label = null;
    for (Direction d : Direction.values()) {
      var at = pos.offset(d);
      var chunk = chunks.getWorldChunk(at.getX() >> 4, at.getZ() >> 4, false);
      // Don't include an unchecked container in automatic operations at a chunk edge.
      if (chunk == null) return new Marker(false, null);
      if (!attached(chunk.getBlockState(at), d)) continue;
      label = "";
      if (chunk.getBlockEntities().get(at) instanceof SignBlockEntity sign) {
        for (var side : List.of(sign.getFrontText(), sign.getBackText()))
          for (int i = 0; i < 4; i++) {
            String line =
                side.getMessage(i, player.shouldFilterText())
                    .getString()
                    .replaceAll("§.|[\\p{Cc}\\p{Cf}]", "")
                    .strip();
            if (!line.isEmpty())
              return new Marker(
                  true,
                  line.substring(
                      0,
                      line.offsetByCodePoints(
                          0, Math.min(256, line.codePointCount(0, line.length())))));
          }
      }
    }
    return new Marker(true, label);
  }

  static List<Box> find(ServerPlayerEntity player, Arcane.State desk) {
    if (desk.legacy) return List.of();
    var links = Links.of(player.getServerWorld());
    var result = new ArrayList<Box>();
    for (var b : candidates(player, desk, desk.auto() ? null : links, null)) {
      int access = links.access(desk, b);
      if (access == 0
          && desk.auto()
          && !desk.skipped.contains(b.pos().asLong())
          && !desk.skipped.contains(b.last().asLong())) {
        links.bind(desk, b, true);
        access = links.access(desk, b);
      }
      if (access > 0)
        result.add(new Box(b.first, b.second, b.excluded, b.label, access & Links.ALL));
      if (result.size() >= Arcane.rules.maxContainers) break;
    }
    return List.copyOf(result);
  }

  static List<Box> candidates(ServerPlayerEntity player, Arcane.State desk) {
    return candidates(player, desk, null, null);
  }

  static List<Box> candidates(
      ServerPlayerEntity player, Arcane.State desk, Links onlyBound, Map<BlockPos, Integer> marks) {
    var world = player.getServerWorld();
    var c = desk.getPos();
    Rules r = Arcane.rules;
    var eligible = new TreeMap<BlockPos, LootableContainerBlockEntity>();
    int h = r.horizontal;
    for (int x = (c.getX() - h) >> 4; x <= (c.getX() + h) >> 4; x++)
      for (int z = (c.getZ() - h) >> 4; z <= (c.getZ() + h) >> 4; z++) {
        var chunk = world.getChunkManager().getWorldChunk(x, z, false);
        if (chunk == null) continue;
        for (var entry : chunk.getBlockEntities().entrySet()) {
          BlockPos p = entry.getKey();
          if (onlyBound != null && !onlyBound.owns(desk, p)) continue;
          if (Math.abs(p.getX() - c.getX()) > h
              || Math.abs(p.getY() - c.getY()) > r.vertical
              || Math.abs(p.getZ() - c.getZ()) > h) continue;
          if (!(entry.getValue() instanceof LootableContainerBlockEntity b) || b.isRemoved())
            continue;
          if (b.getWorld() != world
              || !b.getPos().equals(p)
              || b.getCachedState() != chunk.getBlockState(p)
              || !b.getType().supports(b.getCachedState())) continue;
          Class<?> t = b.getClass();
          int kind =
              t == ChestBlockEntity.class
                  ? 1
                  : t == BarrelBlockEntity.class ? 2 : t == TrappedChestBlockEntity.class ? 4 : 0;
          if (kind == 0) continue;
          // The quill can mark unavailable vanilla containers without exposing their contents.
          if (marks != null
              && marks.size() < 512
              && world.canPlayerModifyAt(player, p)
              && world.getWorldBorder().contains(p)) marks.put(p, 3);
          if ((desk.flags & kind) == 0) continue;
          // Never call getStack, isEmpty or createMenu on an unrolled chest.
          if (b.lootTableId != null
              || !b.lock.canOpen(ItemStack.EMPTY)
              || r.skipNamed && b.hasCustomName()
              || !world.canPlayerModifyAt(player, p)
              || !world.getWorldBorder().contains(p)) continue;
          eligible.put(p, b);
        }
      }
    List<Box> boxes = new ArrayList<>();
    for (var b : eligible.values()) {
      var state = b.getCachedState();
      LootableContainerBlockEntity partner = null;
      if (b instanceof ChestBlockEntity && state.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE) {
        if (state.get(ChestBlock.CHEST_TYPE) != ChestType.RIGHT) continue;
        partner = eligible.get(b.getPos().offset(ChestBlock.getFacing(state)));
        if (partner == null || partner.getClass() != b.getClass()) continue;
        var other = partner.getCachedState();
        if (other.get(ChestBlock.CHEST_TYPE) != ChestType.LEFT
            || other.get(ChestBlock.FACING) != state.get(ChestBlock.FACING)) continue;
      }
      boolean excluded =
          desk.excluded.contains(b.getPos().asLong())
              || partner != null && desk.excluded.contains(partner.getPos().asLong());
      var first = marker(player, b.getPos());
      var other = partner == null ? new Marker(true, null) : marker(player, partner.getPos());
      if (!first.known || !other.known) continue;
      String label = first.label;
      if ((label == null || label.isEmpty()) && other.label != null) label = other.label;
      boxes.add(new Box(b, partner, excluded, label, Links.ALL));
    }
    // Rank whole boxes before imposing the cap. Keep vanilla half/slot order inside double chests.
    boxes.sort(
        Comparator.comparingInt((Box box) -> box.distanceSquared(c)).thenComparing(Box::pos));
    return boxes;
  }
}
