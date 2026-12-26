package dev.arcane;

import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.slf4j.*;

final class Sessions {
  static final net.minecraft.util.Identifier CHANNEL =
      new net.minecraft.util.Identifier("arcane_repository", "vault_v4");
  Scan.Box selected;
  static final Logger LOG = LoggerFactory.getLogger("arcane_repository");
  static final Map<ServerPlayerEntity, Sessions> active = new HashMap<>();
  static final int CLOSE = 0,
      TAKE = 1,
      PUT = 2,
      BULK = 3,
      SORT = 4,
      EXCLUDE = 6,
      SELECT = 7,
      TYPE = 8,
      RIGHTS = 9,
      UNLINK = 10,
      CONFIRM = 11,
      AUTO = 12,
      LOCATE = 13;

  static void init() {
    ServerLifecycleEvents.SERVER_STARTED.register(Stock::indexCreative);
    ServerPlayNetworking.registerGlobalReceiver(
        CHANNEL,
        (server, p, h, b, sender) -> {
          if (b.readableBytes() != 25) return;
          long token = b.readLong();
          int rev = b.readInt(),
              seq = b.readInt(),
              op = b.readByte(),
              index = b.readInt(),
              arg = b.readInt();
          server.execute(
              () -> {
                Sessions session = active.get(p);
                if (session == null || token != session.token || h != p.networkHandler) return;
                if (!connected(p)) {
                  active.remove(p, session);
                  return;
                }
                if (op == CLOSE) {
                  active.remove(p);
                  return;
                }
                if (op < TAKE || op > LOCATE || seq <= 0 || seq != session.last + 1) return;
                session.last = seq;
                session.update(rev, op, index, arg);
              });
        });
    ServerPlayConnectionEvents.DISCONNECT.register(
        (handler, server) -> active.remove(handler.player));
    ServerLifecycleEvents.SERVER_STOPPED.register(server -> active.clear());
    ServerTickEvents.END_SERVER_TICK.register(
        server -> {
          for (var session : List.copyOf(active.values()))
            if (!session.valid() || server.getTicks() % Arcane.rules.refreshTicks == 0)
              session.update(-1, -1, 0, 0);
        });
  }

  static void refresh(Arcane.State desk, Sessions except) {
    for (var session : List.copyOf(active.values()))
      if (session != except && session.desk == desk) session.update(-1, -1, 0, 0);
  }

  static void open(ServerPlayerEntity p, Arcane.State desk, boolean settings) {
    Sessions s = new Sessions(p, desk, settings);
    if (s.valid()) {
      active.put(p, s);
      s.update(-1, -1, 0, 0);
    }
  }

  final ServerPlayerEntity p;
  final Arcane.State desk;
  final long token = UUID.randomUUID().getLeastSignificantBits();
  final boolean settings;
  Snapshot view;
  int revision, last, sortTick = -100;

  Sessions(ServerPlayerEntity p, Arcane.State desk, boolean settings) {
    this.p = p;
    this.desk = desk;
    this.settings = settings;
  }

  static boolean connected(ServerPlayerEntity p) {
    return p.networkHandler != null
        && p.networkHandler.player == p
        && p.networkHandler.isConnectionOpen()
        && !p.isDisconnected()
        && p.getServerWorld().getServer().getPlayerManager().getPlayer(p.getUuid()) == p;
  }

  boolean valid() {
    return connected(p)
        && p.isAlive()
        && !p.isUsingItem()
        && !p.isRemoved()
        && !p.isSpectator()
        && p.getAbilities().allowModifyWorld
        && p.currentScreenHandler == p.playerScreenHandler
        && p.playerScreenHandler.getCursorStack().isEmpty()
        && desk.getWorld() == p.getWorld()
        && !desk.isRemoved()
        && desk.getPos().isWithinDistance(p.getPos(), 8)
        && p.getWorld().isChunkLoaded(desk.getPos())
        && p.getWorld().getBlockEntity(desk.getPos()) == desk
        && p.getWorld().canPlayerModifyAt(p, desk.getPos());
  }

  void stop() {
    active.remove(p, this);
    if (connected(p)) ServerPlayNetworking.send(p, CHANNEL, packet(0));
  }

  void update(int rev, int op, int index, int arg) {
    try {
      if (!valid()) {
        stop();
        return;
      }
      Snapshot now = new Snapshot(p, desk, selected);
      if (selected != null && now.parts.isEmpty()) {
        stop();
        p.sendMessage(Text.translatable("ar.signChanged"), true);
        return;
      }
      boolean changed = !now.matches(view);
      String status = "";
      if (op >= 0) {
        // Navigation carries no inventory writes. Unrelated slot changes should not
        // block it when the displayed box index still identifies the same target.
        if (op == SELECT
            && view != null
            && (index == -1 || (rev == revision && now.boxes.equals(view.boxes)))) {
          status = act(now, op, index, arg);
          now = new Snapshot(p, desk, selected);
        } else if (rev != revision || changed) status = "changed";
        else {
          status = act(now, op, index, arg);
          now = new Snapshot(p, desk, selected);
        }
      } else if (!changed) return;
      send(now, status);
      view = now;
      if (op == EXCLUDE || (op >= TYPE && op <= AUTO)) refresh(desk, this);
    } catch (RuntimeException ex) {
      LOG.error("Terminal session stopped at {}", desk.getPos(), ex);
      stop();
      if (connected(p)) p.sendMessage(Text.translatable("ar.error"), false);
    }
  }

  String act(Snapshot before, int op, int i, int arg) {
    if (op == SELECT) {
      if (i == -1) selected = null;
      else if (i >= 0
          && i < before.boxes.size()
          && before.boxes.get(i).signed()
          && before.boxes.get(i).visible()) selected = before.boxes.get(i);
      else return "changed";
      return "scope";
    }
    if (before.selected != null && op != TAKE && op != PUT) return "manual";
    if (op == 5) return "changed"; // Retired mode operation from older clients.
    if (op == CONFIRM && desk.legacy) {
      desk.legacy = false;
      desk.markDirty();
      return "ok";
    }
    if (desk.legacy) return "legacy";
    if (op == AUTO) {
      if (i != 0 || arg != (desk.auto() ? 0 : 1)) return "changed";
      desk.flags ^= 8;
      if (!desk.auto()) Links.of(p.getServerWorld()).clear(desk.getPos(), true);
      desk.markDirty();
      return "ok";
    }
    if (op == TYPE) {
      if (i < 0 || i > 2) return "changed";
      desk.flags ^= 1 << i;
      desk.markDirty();
      return "ok";
    }
    if (op == EXCLUDE || op == RIGHTS || op == UNLINK || op == LOCATE) {
      int row = ledgerIds.indexOf(i);
      if (row < 0 || view == null || !before.boxes.equals(view.boxes)) return "changed";
      var box = before.boxes.get(row);
      if (op == LOCATE) return "located";
      if (op == RIGHTS && arg == 3 && box.signed()) return "manual";
      if (op == EXCLUDE) box.toggle(desk);
      else if (op == UNLINK) Quill.unlink(desk, box);
      else if (arg >= 0 && arg < 4) Links.of(p.getServerWorld()).toggle(desk, box, 1 << arg);
      else return "changed";
      return "ok";
    }
    Stock plan = before.stock.copy();
    int moved;
    switch (op) {
      case TAKE -> moved = plan.take(i, (arg & 1) != 0, (arg & 2) != 0, (arg >> 2) - 1);
      case PUT -> moved = plan.deposit(i, arg == 1 ? 1 : 64, false);
      case BULK -> moved = plan.bulk(Arcane.rules.protectHotbar);
      case SORT -> {
        int tick = p.getServer().getTicks();
        if (tick - sortTick < 6) return "wait";
        sortTick = tick;
        plan.arrange();
        if (plan.groups.isEmpty()) return "noBoxes";
        boolean different = false;
        for (int slot = 36; slot < plan.slots.length; slot++)
          if (!ItemStack.areEqual(before.stock.slots[slot], plan.slots[slot])) {
            different = true;
            break;
          }
        if (!different) return "inOrder";
        moved = 1;
      }
      default -> {
        return "error";
      }
    }
    if (moved == 0) return op == BULK ? "none" : "full";
    if (!valid()) return "unsafe";
    java.nio.file.Path record = null;
    if (op == SORT) {
      if (!plan.valid() || !before.stock.valid() || !before.stock.totals().equals(plan.totals()))
        return "unsafe";
      try {
        record = SortRecord.save(p, desk, before, plan);
      } catch (java.io.IOException | RuntimeException ex) {
        LOG.error("Sort cancelled before any writes at {}", desk.getPos(), ex);
        return "recordFailed";
      }
    }
    if (!before.commit(p, desk, plan)) return "unsafe";
    if (op == SORT) {
      // Neighbour notifications may have side effects. Never replay into the world here.
      if (!before.physicalMatches(p, plan)) {
        LOG.error(
            "Inventory changed during notifications at {}. Preserve {} and the world before"
                + " investigating.",
            desk.getPos(),
            record);
        p.sendMessage(Text.translatable("ar.inspect", record.toString()), false);
        return "verifyFailed";
      }
      LOG.info(
          "Sort verified at {} in {}. Slot changes: {}",
          desk.getPos(),
          p.getServerWorld().getRegistryKey().getValue(),
          record);
    }
    try {
      Transfers.publish(p, desk.getPos(), op, before, plan);
    } catch (RuntimeException ex) {
      LOG.warn("Skipping visual effect for a completed transfer at {}", desk.getPos(), ex);
    }
    if (Arcane.rules.debug)
      LOG.info("{} action {} at {} result {}", p.getName().getString(), op, desk.getPos(), moved);
    return op == SORT ? "sorted" : "ok";
  }

  PacketByteBuf packet(int kind) {
    var b = PacketByteBufs.create();
    b.writeLong(token);
    b.writeByte(kind);
    return b;
  }

  // Handles are valid only within this session, at the same row and for the
  // very same block entities. Never recycle one after removal or replacement.
  private List<Integer> ledgerIds = List.of();
  private int serial;

  private void updateIds(List<Scan.Box> boxes) {
    List<Integer> next = new ArrayList<>();
    for (int i = 0; i < boxes.size(); i++) {
      var b = boxes.get(i);
      var old = i < ledgerIds.size() ? view.boxes.get(i) : null;
      boolean same =
          old != null
              && b.first() == old.first()
              && b.second() == old.second()
              && Objects.equals(b.label(), old.label());
      if (!same) serial = Math.incrementExact(serial);
      next.add(same ? ledgerIds.get(i) : serial);
    }
    ledgerIds = next;
  }

  void send(Snapshot now, String status) {
    boolean reset =
        view == null
            || !Objects.equals(now.selected, view.selected)
            || !now.boxes.equals(view.boxes);
    var header = packet(1);
    header.writeInt(++revision);
    header.writeInt(last);
    header.writeBoolean(view == null);
    header.writeBoolean(settings);
    header.writeByte(desk.flags);
    header.writeBoolean(desk.legacy);
    header.writeString(status);
    header.writeBoolean(reset);
    if (reset) {
      header.writeInt(now.stock.slots.length);
      header.writeInt(now.boxes.size());
      header.writeInt(now.selected == null ? -1 : now.boxes.indexOf(now.selected));
      updateIds(now.boxes);
      header.writeBlockPos(desk.getPos());
      int row = 0;
      for (var box : now.boxes) {
        header.writeInt(ledgerIds.get(row++));
        header.writeByte(box.type());
        header.writeBlockPos(box.pos());
        header.writeInt(box.size());
        header.writeBoolean(box.excluded());
        header.writeByte(box.rights());
        header.writeBlockPos(box.last());
        header.writeBoolean(box.signed());
        if (box.signed()) header.writeString(box.label());
      }
    }
    ServerPlayNetworking.send(p, CHANNEL, header);
    var part = packet(2);
    int bytes = 0;
    for (int i = 0; i < now.stock.slots.length; i++) {
      var s = now.stock.slots[i];
      if (!reset && ItemStack.areEqual(s, view.stock.slots[i]) || reset && s.isEmpty()) continue;
      int at = part.writerIndex();
      part.writeInt(i);
      part.writeItemStack(s);
      if (part.writerIndex() - at > 131072)
        throw new IllegalArgumentException("Oversized display item");
      if (part.writerIndex() > 24576) {
        bytes += part.writerIndex();
        if (bytes > 4000000) throw new IllegalArgumentException("Oversized view");
        ServerPlayNetworking.send(p, CHANNEL, part);
        part = packet(2);
      }
    }
    ServerPlayNetworking.send(p, CHANNEL, part);
    ServerPlayNetworking.send(p, CHANNEL, packet(3));
  }
}
