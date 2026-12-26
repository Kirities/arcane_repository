package dev.arcane;

import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;

final class Quill {
  static final Identifier CHANNEL = new Identifier("arcane_repository", "outlines");
  private static final Map<ServerPlayerEntity, Selection> selected = new HashMap<>();

  static class Selection {
    final Arcane.State desk;
    BlockPos first, last;
    List<Scan.Box> preview;

    Selection(Arcane.State desk) {
      this.desk = desk;
    }

    boolean valid(ServerPlayerEntity p) {
      return !desk.isRemoved()
          && desk.getWorld() == p.getWorld()
          && p.isAlive()
          && !p.isRemoved()
          && !p.isSpectator()
          && p.getAbilities().allowModifyWorld
          && p.getWorld().isChunkLoaded(desk.getPos())
          && p.getWorld().getBlockEntity(desk.getPos()) == desk
          && p.getWorld().canPlayerModifyAt(p, desk.getPos())
          && desk.getPos()
              .isWithinDistance(
                  p.getPos(), Arcane.rules.horizontal * 2 + Arcane.rules.vertical + 10);
    }
  }

  static void init() {
    ServerPlayConnectionEvents.DISCONNECT.register(
        (handler, server) -> selected.remove(handler.player));
    ServerLifecycleEvents.SERVER_STOPPED.register(server -> selected.clear());
    ServerTickEvents.END_SERVER_TICK.register(
        server -> {
          if (server.getTicks() % 20 != 0) return;
          selected.entrySet().removeIf(e -> !e.getValue().valid(e.getKey()));
          selected.forEach(
              (p, s) -> {
                if (p.isHolding(Arcane.QUILL)) show(p, s);
              });
        });
  }

  static void unlink(Arcane.State desk, Scan.Box b) {
    var links = Links.of((net.minecraft.server.world.ServerWorld) desk.getWorld());
    if (links.access(desk, b) <= 0) return;
    links.remove(b.pos());
    if (desk.auto()) {
      desk.skipped.add(b.pos().asLong());
      desk.skipped.add(b.last().asLong());
      desk.markDirty();
    }
  }

  private static void show(ServerPlayerEntity p, Selection s) {
    var marks = new LinkedHashMap<BlockPos, Integer>();
    var links = Links.of(p.getServerWorld());
    marks.put(s.desk.getPos(), 4);
    if (s.first != null) marks.put(s.first, 4);
    if (s.last != null) marks.put(s.last, 4);
    for (var b : Scan.candidates(p, s.desk, null, marks)) {
      int a = links.access(s.desk, b);
      int color = a < 0 ? 2 : b.excluded() || a > 0 && (a & Links.VIEW) == 0 ? 3 : a > 0 ? 1 : 0;

      marks.put(b.pos(), color);
      marks.put(b.last(), color);
      if (marks.size() >= 1024) break;
    }
    if (s.preview != null)
      for (var b : s.preview) {
        marks.put(b.pos(), 4);
        marks.put(b.last(), 4);
      }
    var buf = PacketByteBufs.create();
    buf.writeVarInt(marks.size());
    marks.forEach(
        (pos, c) -> {
          buf.writeBlockPos(pos);
          buf.writeByte(c);
        });
    ServerPlayNetworking.send(p, CHANNEL, buf);
  }

  static void use(ServerPlayerEntity p, BlockPos at) {
    if (p.isSpectator()
        || !p.getAbilities().allowModifyWorld
        || !at.isWithinDistance(p.getPos(), 7)
        || !p.getWorld().canPlayerModifyAt(p, at)) return;
    if (p.getWorld().getBlockEntity(at) instanceof Arcane.State desk) {
      if (desk.legacy) {
        tell(p, "legacy");
        return;
      }
      var s = new Selection(desk);
      selected.put(p, s);
      tell(p, "picked");
      show(p, s);
      return;
    }
    var s = selected.get(p);
    if (s == null || !s.valid(p)) {
      tell(p, "pick");
      return;
    }
    String result = edit(p, s, at);
    if (result.equals("linked") || result.equals("unlinked")) {
      Sessions.refresh(s.desk, null);
      p.getServerWorld()
          .spawnParticles(
              ParticleTypes.ENCHANT,
              at.getX() + .5,
              at.getY() + 1,
              at.getZ() + .5,
              12,
              .3,
              .2,
              .3,
              .2);
      p.playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1, 1);
    }
    if (result.equals("preview"))
      p.sendMessage(Text.translatable("ar.preview", s.preview.size()), true);
    else tell(p, result);
    show(p, s);
  }

  static void tell(ServerPlayerEntity p, String key) {
    p.sendMessage(Text.translatable("ar." + key), true);
  }

  static String edit(ServerPlayerEntity p, Selection s, BlockPos at) {
    var desk = s.desk;
    var links = Links.of(p.getServerWorld());
    var boxes = Scan.candidates(p, desk);
    long count = boxes.stream().filter(b -> links.access(desk, b) > 0).count();
    if (!p.isSneaking()) {
      s.first = s.last = null;
      s.preview = null;
      for (var b : boxes)
        if (b.pos().equals(at) || b.last().equals(at)) {
          int access = links.access(desk, b);
          if (access < 0) return "owned";
          if (access > 0) {
            unlink(desk, b);
            return "unlinked";
          }
          if (count >= Arcane.rules.maxContainers) return "limit";
          links.bind(desk, b, false);
          return "linked";
        }
      return "unavailable";
    }
    if (s.first == null) {
      s.first = at.toImmutable();
      return "corner";
    }
    if (s.last == null) s.last = at.toImmutable();
    var area = BlockBox.create(s.first, s.last);
    var free =
        boxes.stream()
            .filter(
                b ->
                    !b.excluded()
                        && area.contains(b.pos())
                        && area.contains(b.last())
                        && links.access(desk, b) == 0)
            .toList();
    if (free.isEmpty() || count + free.size() > Arcane.rules.maxContainers) {
      s.first = s.last = null;
      s.preview = null;
      return free.isEmpty() ? "unavailable" : "limit";
    }
    if (!free.equals(s.preview)) {
      s.preview = free;
      return "preview";
    }
    for (var b : free) links.bind(desk, b, false);
    s.first = s.last = null;
    s.preview = null;
    return "linked";
  }
}
