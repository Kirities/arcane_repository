package dev.arcane;

import java.util.*;
import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.block.enums.ChestType;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.*;

final class Scan {
  record Box(
      LootableContainerBlockEntity first, LootableContainerBlockEntity second, boolean excluded) {
    BlockPos pos() {
      return first.getPos();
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

  static List<Box> find(ServerPlayerEntity player, Arcane.State desk) {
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
          if (!(r.chests && t == ChestBlockEntity.class
              || r.barrels && t == BarrelBlockEntity.class
              || r.trapped && t == TrappedChestBlockEntity.class
              || r.shulkers && t == ShulkerBoxBlockEntity.class)) continue;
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
      boxes.add(new Box(b, partner, excluded));
      if (boxes.size() >= r.maxContainers) break;
    }
    return boxes;
  }
}
