package dev.arcane;

import java.lang.reflect.Proxy;
import java.net.*;
import java.util.*;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.*;
import net.minecraft.nbt.*;
import net.minecraft.network.*;
import net.minecraft.network.listener.*;
import net.minecraft.network.packet.c2s.handshake.*;
import net.minecraft.network.packet.c2s.login.*;
import net.minecraft.network.packet.c2s.play.*;
import net.minecraft.network.packet.s2c.login.*;
import net.minecraft.network.packet.s2c.play.*;
import net.minecraft.server.PlayerManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.*;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.GameMode;

public class NetworkTest implements FabricGameTest {
  static class Bot {
    final ClientConnection link;
    final String name;
    volatile long token;
    volatile int batches;
    int beforeRace;
    final boolean effects;
    volatile int[] handles;
    volatile int revision, ack;
    int pendingRev, pendingAck;
    ItemStack[] frame;
    volatile ItemStack[] visible;
    volatile String status = "";
    volatile boolean closed;
    volatile int screen, physicalRevision = -1;
    int seq;

    Bot(int i, int port) {
      name = "Archivist" + i;
      effects = i != 3;
      link = new ClientConnection(NetworkSide.CLIENTBOUND);
      var channel =
          ClientConnection.connect(new InetSocketAddress("127.0.0.1", port), false, link)
              .syncUninterruptibly()
              .channel();
      channel.eventLoop().submit(() -> {}).syncUninterruptibly();
      link.setPacketListener(listener(ClientLoginPacketListener.class));
      link.send(new HandshakeC2SPacket("127.0.0.1", port, NetworkState.LOGIN));
      link.send(new LoginHelloC2SPacket(name, Optional.empty()));
    }

    <T extends PacketListener> T listener(Class<T> type) {
      return type.cast(
          Proxy.newProxyInstance(
              type.getClassLoader(),
              new Class<?>[] {type},
              (obj, method, args) -> {
                if (method.getName().equals("isConnectionOpen")) return link.isOpen();
                if (method.getName().equals("toString")) return name;
                if (method.getName().equals("hashCode")) return System.identityHashCode(obj);
                if (method.getName().equals("equals")) return obj == args[0];
                Object packet = args == null ? null : args[0];
                if (packet instanceof LoginCompressionS2CPacket c)
                  link.setCompressionThreshold(c.getCompressionThreshold(), false);
                if (packet instanceof LoginQueryRequestS2CPacket q)
                  link.send(new LoginQueryResponseC2SPacket(q.getQueryId(), null));
                if (packet instanceof LoginSuccessS2CPacket) {
                  link.setState(NetworkState.PLAY);
                  link.setPacketListener(listener(ClientPlayPacketListener.class));
                }
                if (packet instanceof Text reason) System.out.println(name + " reason " + reason);
                if (packet instanceof LoginDisconnectS2CPacket d)
                  System.out.println(name + " login refused " + d.getReason());
                if (packet instanceof DisconnectS2CPacket d)
                  System.out.println(name + " disconnected " + d.getReason());
                if (packet instanceof GameJoinS2CPacket && effects) {
                  var registration = PacketByteBufs.create();
                  registration.writeBytes(
                      Transfers.CHANNEL
                          .toString()
                          .getBytes(java.nio.charset.StandardCharsets.UTF_8));
                  link.send(
                      new CustomPayloadC2SPacket(
                          new net.minecraft.util.Identifier("minecraft", "register"),
                          registration));
                }
                if (packet instanceof CustomPayloadS2CPacket payload
                    && payload.getChannel().equals(Transfers.CHANNEL)) {
                  var data = payload.getData();
                  try {
                    data.readIdentifier();
                    var desk = data.readBlockPos();
                    boolean deposit = data.readBoolean();
                    if (deposit) data.skipBytes(24);
                    int n = data.readVarInt();
                    if (n < 1 || n > Transfers.LIMIT) throw new AssertionError("batch size");
                    for (int j = 0; j < n; j++) {
                      if (data.readVarInt() <= 0) throw new AssertionError("missing item ID");
                      var from = data.readBlockPos();
                      var to = data.readBlockPos();
                      if (deposit && !(from.equals(desk) && to.equals(desk)))
                        throw new AssertionError("exposed deposit destination");
                    }
                    if (data.isReadable()) throw new AssertionError("unexpected model data");
                    batches++;
                  } finally {
                    data.release();
                  }
                }
                if (packet instanceof PlayerPositionLookS2CPacket p)
                  link.send(new TeleportConfirmC2SPacket(p.getTeleportId()));
                if (packet instanceof KeepAliveS2CPacket k)
                  link.send(new KeepAliveC2SPacket(k.getId()));
                if (packet instanceof OpenScreenS2CPacket s) screen = s.getSyncId();
                if (packet instanceof InventoryS2CPacket s
                    && s.getSyncId() != 0
                    && s.getSyncId() == screen) physicalRevision = s.getRevision();
                if (packet instanceof CustomPayloadS2CPacket payload
                    && payload.getChannel().equals(Sessions.CHANNEL)) {
                  var data = payload.getData();
                  try {
                    long id = data.readLong();
                    int kind = data.readByte();
                    if (kind == 0) closed = true;
                    if (kind == 1) {
                      token = id;
                      pendingRev = data.readInt();
                      pendingAck = data.readInt();
                      data.skipBytes(4);
                      String msg = data.readString();
                      if (!msg.isEmpty()) status = msg;
                      if (data.readBoolean()) {
                        frame = new ItemStack[data.readInt()];
                        int[] ids = new int[data.readInt()];
                        data.readInt();
                        data.readBlockPos();
                        for (int n = 0; n < ids.length; n++) {
                          ids[n] = data.readInt();
                          int boxType = data.readUnsignedByte();
                          if (boxType != 1 && boxType != 2 && boxType != 4)
                            throw new AssertionError("invalid type");
                          data.readBlockPos();
                          data.readInt();
                          data.readBoolean();
                          data.readUnsignedByte();
                          data.readBlockPos();
                          if (data.readBoolean()) data.readString();
                        }
                        handles = ids;
                        Arrays.fill(frame, ItemStack.EMPTY);
                      } else frame = visible.clone();
                    }
                    if (kind == 2)
                      while (data.isReadable()) {
                        frame[data.readInt()] = data.readItemStack();
                      }
                    if (kind == 3) {
                      visible = frame;
                      ack = pendingAck;
                      revision = pendingRev;
                    }
                  } finally {
                    data.release();
                  }
                }
                return null;
              }));
    }

    void open(BlockPos pos) {
      link.send(
          new PlayerInteractBlockC2SPacket(
              Hand.MAIN_HAND,
              new BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false),
              1));
    }

    void send(long id, int rev, int number, int op, int slot, int arg) {
      var data = PacketByteBufs.create();
      data.writeLong(id);
      data.writeInt(rev);
      data.writeInt(number);
      data.writeByte(op);
      data.writeInt(slot);
      data.writeInt(arg);
      link.send(new CustomPayloadC2SPacket(Sessions.CHANNEL, data));
    }

    void act(int op, int slot) {
      send(token, revision, ++seq, op, slot, 0);
    }

    void disconnect() {
      link.disconnect(Text.literal("disconnect test"));
    }
  }

  Bot[] bots = new Bot[4];
  TestContext ctx;
  ServerWorld w;
  PlayerManager manager;
  BlockPos base;
  int port, stage;

  ServerPlayerEntity player(int index) {
    return manager.getPlayer(bots[index].name);
  }

  @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 3200)
  public void loopback(TestContext context) throws Exception {
    ctx = context;
    w = ctx.getWorld();
    base = ctx.getAbsolutePos(new BlockPos(2, 3, 2));
    var server = w.getServer();
    manager = server.getPlayerManager();
    // The isolated TestServer normally admits a single player.
    var field = PlayerManager.class.getDeclaredField("maxPlayers");
    field.setAccessible(true);
    field.setInt(manager, 4);
    manager.setViewDistance(2);
    manager.setSimulationDistance(2);
    var ip = InetAddress.getByName("127.0.0.1");
    try (ServerSocket ss = new ServerSocket(0, 1, ip)) {
      port = ss.getLocalPort();
    }
    server.getNetworkIo().bind(ip, port);
    System.out.println("TCP TEST port " + port);
    bots[0] = new Bot(0, port);
    ctx.waitAndRun(2, this::step);
  }

  void stage(int n) {
    stage = n;
    System.out.println("TCP stage " + stage + " tick " + ctx.getTick());
  }

  ItemStack[] protectedSlots;
  int round, checks, reconnects;
  java.nio.file.Path probe;
  Snapshot preSort;
  long retryTick;
  long oldToken;
  int oldRev, stale;
  Snapshot orphan;
  ServerPlayerEntity departed;
  Map<NbtCompound, Integer> baseline;
  final Set<BlockPos> containers = new LinkedHashSet<>();

  ItemStack tagged(int kind, int count) {
    var s = new ItemStack(Items.IRON_INGOT, count);
    s.setCustomName(Text.literal("Relic"));
    var tag = s.getOrCreateNbt();
    tag.putInt("CustomModelData", 700 + kind);
    NbtCompound story = new NbtCompound();
    story.putString("quest", "遗迹·密钥" + kind);
    story.putLongArray("uuid", new long[] {12345L, Long.MAX_VALUE - kind});
    story.putByteArray("payload", kind == 0 ? new byte[28672] : new byte[] {0, 1, -1});
    tag.put("Drehmal", story);
    tag.putInt("map", kind);
    NbtList lore = new NbtList();
    lore.add(NbtString.of("{\"text\":\"chapter " + kind + "\"}"));
    tag.getCompound("display").put("Lore", lore);
    return s;
  }

  void count(Map<NbtCompound, Integer> all, ItemStack stack) {
    if (stack.isEmpty()) return;
    ctx.assertTrue(stack.getCount() <= stack.getMaxCount(), "overstack");
    var key = stack.writeNbt(new NbtCompound());
    key.remove("Count");
    all.merge(key, stack.getCount(), Integer::sum);
  }

  Map<NbtCompound, Integer> ledger() {
    var all = new HashMap<NbtCompound, Integer>();
    for (var pos : containers)
      if (w.getBlockEntity(pos) instanceof LootableContainerBlockEntity be)
        for (int i = 0; i < be.size(); i++) count(all, be.getStack(i));
    for (var p : manager.getPlayerList()) {
      var inv = p.getInventory();
      for (int i = 0; i < inv.size(); i++) count(all, inv.getStack(i));
      count(all, p.currentScreenHandler.getCursorStack());
    }
    for (var drop :
        w.getEntitiesByClass(ItemEntity.class, new Box(base).expand(20), e -> e.isAlive()))
      count(all, drop.getStack());
    return all;
  }

  void verify() {
    ctx.assertTrue(manager.getCurrentPlayerCount() == 4, "missing network player");
    var now = ledger();
    if (!now.equals(baseline))
      throw new GameTestException("stage " + stage + " ledger mismatch " + now + " vs " + baseline);
    checks++;
  }

  boolean synced() {
    for (int i = 0; i < 4; i++) {
      var session = Sessions.active.get(player(i));
      var b = bots[i];
      if (session == null
          || b.ack != b.seq
          || b.revision != session.revision
          || b.token != session.token
          || !new Snapshot(player(i), session.desk, session.selected).matches(session.view))
        return false;
      var shown = b.visible;
      var actual = session.view.stock.slots;
      ctx.assertTrue(shown != null && shown.length == actual.length, "wire size");
      for (int j = 0; j < shown.length; j++)
        if (!ItemStack.areEqual(shown[j], actual[j]))
          throw new GameTestException("client " + i + " NBT mismatch at " + j);
    }
    return true;
  }

  void step() {
    for (var bot : bots) if (bot != null && bot.link.isOpen()) bot.link.tick();
    java.util.concurrent.locks.LockSupport.parkNanos(4_000_000);
    if (ctx.getTick() % 100 == 0)
      System.out.println(
          "TCP waiting "
              + stage
              + " players "
              + manager.getCurrentPlayerCount()
              + " "
              + Arrays.stream(bots)
                  .filter(Objects::nonNull)
                  .map(b -> b.revision + "/" + b.ack + "/" + b.status)
                  .toList());
    switch (stage) {
      case 0 -> {
        // Stagger vanilla login handshakes. Inventory traffic remains concurrent.
        int n = manager.getCurrentPlayerCount();
        if (n < 4 && bots[n] == null) bots[n] = new Bot(n, port);
        if (n == 4) {
          for (int x = -2; x < 5; x++)
            for (int z = -2; z < 5; z++)
              w.setBlockState(base.add(x, -1, z), Blocks.STONE.getDefaultState());
          w.setBlockState(base, Arcane.DESK.getDefaultState());
          ((Arcane.State) w.getBlockEntity(base)).flags = 11;
          w.setBlockState(base.east(), Arcane.DESK.getDefaultState());
          w.setBlockState(base.north(), Blocks.BARREL.getDefaultState());
          var box = (BarrelBlockEntity) w.getBlockEntity(base.north());
          containers.add(base.north());
          box.setStack(0, tagged(0, 64));
          box.setStack(1, tagged(1, 22));
          var left = base.north(2);
          var right = left.east();
          var chest = Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.NORTH);
          w.setBlockState(
              left, chest.with(ChestBlock.CHEST_TYPE, net.minecraft.block.enums.ChestType.LEFT), 2);
          w.setBlockState(
              right,
              chest.with(ChestBlock.CHEST_TYPE, net.minecraft.block.enums.ChestType.RIGHT),
              2);
          containers.add(left);
          containers.add(right);
          for (var pos : List.of(left, right)) {
            var c = (ChestBlockEntity) w.getBlockEntity(pos);
            for (int k = 0; k < 25; k++) c.setStack(k, tagged(1 + k % 6, 15 + k));
            var sword = new ItemStack(Items.DIAMOND_SWORD);
            sword.setDamage(pos.equals(left) ? 7 : 8);
            sword.addEnchantment(net.minecraft.enchantment.Enchantments.SHARPNESS, 3);
            sword.setCustomName(Text.literal("Relic"));
            c.setStack(25, sword);
            c.setStack(
                26,
                net.minecraft.potion.PotionUtil.setPotion(
                    new ItemStack(Items.POTION),
                    pos.equals(left)
                        ? net.minecraft.potion.Potions.HEALING
                        : net.minecraft.potion.Potions.HARMING));
          }
          for (int i = 0; i < 4; i++) {
            var p = player(i);
            p.changeGameMode(GameMode.SURVIVAL);
            p.getInventory().clear();
            p.getInventory().setStack(10, tagged(2 + i, 32 + i));
            p.teleport(w, base.getX() + .5 + i % 2, base.getY(), base.getZ() + 1.5 + i / 2, 0, 0);
          }
          var user = player(0);
          user.getAbilities().allowModifyWorld = false;
          Sessions.open(user, (Arcane.State) w.getBlockEntity(base), true);
          ctx.assertTrue(!Sessions.active.containsKey(user), "deny unauthorized settings access");
          user.getAbilities().allowModifyWorld = true;
          baseline = ledger();
          Arcane.rules.refreshTicks = 5;
          stage(1);
        }
      }
      case 1 -> {
        for (int i = 0; i < 4; i++) bots[i].open(base);
        stage(2);
      }
      case 2 -> {
        if (ctx.getTick() % 40 == 0)
          for (int i = 0; i < 4; i++) {
            if (!Sessions.active.containsKey(player(i))) bots[i].open(base);
          }
        if (Arrays.stream(bots).allMatch(b -> b.revision > 0)) {
          stale = bots[1].handles[1];
          bots[1].act(Sessions.LOCATE, stale);
          stage(50);
        }
      }
      case 50 -> {
        if (synced()) {
          ctx.assertTrue("located".equals(bots[1].status), "locate double chest");
          verify();
          w.setBlockState(base.up(), Blocks.BARREL.getDefaultState());
          stage(51);
        }
      }
      case 51 -> {
        if (synced()) {
          ctx.assertTrue(bots[1].handles.length == 3 && bots[1].handles[2] != stale, "moved row");
          bots[1].act(Sessions.UNLINK, stale);
          stage(52);
        }
      }
      case 52 -> {
        if (synced()) {
          ctx.assertTrue(
              "changed".equals(bots[1].status) && bots[1].handles.length == 3,
              "reject stale unlink");
          stale = bots[1].handles[1];
          w.removeBlock(base.up(), false);
          w.setBlockState(base.up(), Blocks.BARREL.getDefaultState());
          stage(53);
        }
      }
      case 53 -> {
        if (synced()) {
          ctx.assertTrue(bots[1].handles[1] != stale, "same-position replacement");
          bots[1].act(Sessions.RIGHTS, stale);
          stage(54);
        }
      }
      case 54 -> {
        if (synced()) {
          ctx.assertTrue("changed".equals(bots[1].status), "reject stale rights");
          bots[0].act(Sessions.RIGHTS, bots[0].handles[1]);
          stage(55);
        }
      }
      case 55 -> {
        if (synced()) {
          ctx.assertTrue(
              Arrays.stream(bots).allMatch(b -> b.visible.length == 117 && b.handles.length == 3),
              "shared pause");
          stale = bots[1].handles[1];
          w.removeBlock(base.up(), false);
          stage(56);
        }
      }
      case 56 -> {
        if (synced()) {
          bots[1].act(Sessions.LOCATE, stale);
          stage(57);
        }
      }
      case 57 -> {
        if (synced()) {
          ctx.assertTrue(
              "changed".equals(bots[1].status) && bots[1].handles.length == 2,
              "reject removed locate");
          verify();
          System.out.println(
              "LEDGER TCP PASS: locate, reorder, replace, pause, remove, stale handles");
          oldRev = bots[1].revision;
          bots[0].act(Sessions.TYPE, 1);
          stage(41);
        }
      }
      case 41 -> {
        if (synced()) {
          ctx.assertTrue(
              Arrays.stream(bots).allMatch(b -> b.visible.length == 90),
              "everyone sees disabled barrel");
          var other = (Arcane.State) w.getBlockEntity(base.east());
          ctx.assertTrue(
              other.flags == 1 && Scan.find(player(1), other).isEmpty(), "neighbor independent");
          var b = bots[1];
          b.send(b.token, oldRev, ++b.seq, Sessions.TAKE, 36, 0);
          bots[2].act(Sessions.TYPE, 3);
          stage(42);
        }
      }
      case 42 -> {
        if (synced()) {
          ctx.assertTrue(
              "changed".equals(bots[1].status) && "changed".equals(bots[2].status),
              "stale action and unsupported type rejected");
          verify();
          bots[0].act(Sessions.TYPE, 1);
          stage(43);
        }
      }
      case 43 -> {
        if (synced()) {
          ctx.assertTrue(
              Arrays.stream(bots).allMatch(b -> b.visible.length == 117),
              "everyone sees restored barrel");
          System.out.println("SYNCED SETTINGS PASS");
          protectedSlots = bots[0].visible.clone();
          bots[0].act(Sessions.SORT, 0);
          w.setBlockState(
              base.north(3),
              Blocks.BAMBOO_WALL_SIGN.getDefaultState().with(WallSignBlock.FACING, Direction.NORTH),
              2);
          stage(30);
        }
      }
      case 30 -> {
        if (synced()) {
          verify();
          ctx.assertTrue(
              bots[0].status.equals("changed") && bots[0].visible.length == 63, "sign during sort");
          bots[0].act(Sessions.SELECT, 1);
          stage(31);
        }
      }
      case 31 -> {
        if (synced()) {
          ctx.assertTrue(
              bots[0].visible.length == 90 && bots[1].visible.length == 63, "independent vaults");
          bots[0].act(Sessions.SORT, 0);
          bots[1].act(Sessions.SORT, 0);
          stage(32);
        }
      }
      case 32 -> {
        if (synced()) {
          ctx.assertTrue(
              bots[0].status.equals("manual") && bots[1].status.equals("inOrder"),
              "server sort isolation");
          bots[0].act(Sessions.BULK, 0);
          bots[1].act(Sessions.BULK, 0);
          stage(33);
        }
      }
      case 33 -> {
        if (synced()) {
          verify();
          ctx.assertTrue(
              bots[0].status.equals("manual") && bots[1].status.equals("none"),
              "no automatic deposits");
          var b = bots[0];
          for (int i = 36; i < 90; i++)
            ctx.assertTrue(
                ItemStack.areEqual(b.visible[i], protectedSlots[i + 27]), "protected slot " + i);
          b.send(b.token, b.revision, ++b.seq, Sessions.TAKE, 38, 1);
          stage(34);
        }
      }
      case 34 -> {
        if (synced()) {
          verify();
          ctx.assertTrue(
              bots[0].visible[9].getCount() == 17 && bots[0].visible[38].isEmpty(), "manual take");
          bots[0].act(Sessions.PUT, 9);
          stage(35);
        }
      }
      case 35 -> {
        if (synced()) {
          verify();
          ctx.assertTrue(
              bots[0].visible[9].isEmpty() && bots[0].visible[44].getCount() == 40,
              "manual deposit");
          bots[0].act(Sessions.TAKE, 36);
          w.setBlockState(base.north(3), Blocks.AIR.getDefaultState(), 2);
          stage(36);
        }
      }
      case 36 -> {
        var b = bots[0];
        if (b.closed) {
          ctx.assertTrue(
              player(0).getInventory().getStack(9).isEmpty(), "removed sign invalidates take");
          verify();
          b.closed = false;
          b.revision = 0;
          b.ack = 0;
          b.seq = 0;
          b.status = "";
          b.open(base);
          stage(37);
        }
      }
      case 37 -> {
        if (synced()) {
          ctx.assertTrue(bots[0].visible.length == 117, "unsigned again");
          System.out.println(
              "SIGNED TCP PASS: both halves isolated, sort/bulk blocked, manual take/put, stale"
                  + " requests");
          oldRev = bots[0].revision;
          bots[3].open(base.north(2).east());
          stage(20);
        }
      }
      case 20 -> {
        var b = bots[3];
        if (b.physicalRevision >= 0 && b.closed) {
          b.link.send(
              new ClickSlotC2SPacket(
                  b.screen,
                  b.physicalRevision,
                  0,
                  0,
                  net.minecraft.screen.slot.SlotActionType.QUICK_MOVE,
                  ItemStack.EMPTY,
                  new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>()));
          stage(21);
        }
      }
      case 21 -> {
        if (player(3).getInventory().getStack(8).getCount() == 15) {
          verify();
          var a = bots[0];
          a.send(a.token, oldRev, ++a.seq, Sessions.TAKE, 36, 0);
          var b = bots[3];
          b.link.send(new CloseHandledScreenC2SPacket(b.screen));
          b.closed = false;
          b.revision = 0;
          b.ack = 0;
          b.seq = 0;
          b.status = "";
          b.open(base);
          stage(22);
        }
      }
      case 22 -> {
        if (synced()) {
          ctx.assertTrue(
              "changed".equals(bots[0].status), "stale reference after physical withdrawal");
          verify();
          for (var b : bots) {
            b.beforeRace = b.batches;
            b.act(Sessions.TAKE, 36);
          }
          stage(3);
        }
      }
      case 3 -> {
        if (Arrays.stream(bots).allMatch(b -> b.ack == b.seq)) {
          ctx.assertTrue(
              Arrays.stream(bots).filter(b -> b.status.equals("ok")).count() == 1, "one winner");
          verify();
          ctx.assertTrue(
              Arrays.stream(bots).filter(b -> b.status.equals("changed")).count() == 3,
              "stale takes");
          for (var b : bots) {
            b.act(Sessions.PUT, 10);
            b.send(b.token, b.revision, b.seq, Sessions.PUT, 10, 0);
          }
          stage(4);
        }
      }
      case 4 -> {
        if (synced()) {
          verify();
          ctx.assertTrue(
              Arrays.stream(bots).filter(b -> b.status.equals("ok")).count() == 1,
              "single deposit");
          for (var b : bots)
            ctx.assertTrue(
                b.batches - b.beforeRace == (b.effects ? 2 : 0),
                "only committed take and deposit for registered clients");
          var root = w.getServer().getSavePath(net.minecraft.util.WorldSavePath.ROOT);
          try {
            probe = java.nio.file.Files.createFile(root.resolve("arcane_repository"));
          } catch (java.io.IOException ex) {
            throw new java.io.UncheckedIOException(ex);
          }
          preSort = new Snapshot(player(0), Sessions.active.get(player(0)).desk);
          bots[0].act(Sessions.SORT, 0);
          stage(38);
        }
      }
      case 38 -> {
        if (synced()) {
          ctx.assertTrue("recordFailed".equals(bots[0].status), "reject sort without journal");
          ctx.assertTrue(
              preSort.matches(new Snapshot(player(0), Sessions.active.get(player(0)).desk)),
              "failed record leaves every slot unchanged");
          verify();
          try {
            java.nio.file.Files.move(probe, probe.resolveSibling("test-record-blocker"));
          } catch (java.io.IOException ex) {
            throw new java.io.UncheckedIOException(ex);
          }
          retryTick = ctx.getTick() + 7;
          stage(39);
        }
      }
      case 39 -> {
        if (ctx.getTick() >= retryTick) {
          for (var b : bots)
            ctx.assertTrue(
                b.batches - b.beforeRace == (b.effects ? 2 : 0), "no flight on journal failure");
          System.out.println(
              "FLIGHTS TCP PASS: committed transfers only, channel opt-in, no item NBT");
          System.out.println("JOURNAL REJECTION PASS: no physical writes");
          for (var b : bots) b.act(Sessions.SORT, 0);
          stage(5);
        }
      }
      case 5 -> {
        if (synced()) {
          verify();
          ctx.assertTrue(
              Arrays.stream(bots).filter(b -> b.status.equals("sorted")).count() == 1,
              "single merge");
          bots[1].act(5, 0); // Legacy mode requests must be inert.
          bots[2].act(5, 0);
          stage(6);
        }
      }
      case 6 -> {
        if (synced()) {
          verify();
          for (int i = 0; i < 4; i++) {
            var b = bots[i];
            int slot = 36 + (round * 13 + i * 7) % 42;
            switch ((round + i) % 5) {
              case 0 -> b.act(Sessions.BULK, 0);
              case 1 -> b.act(Sessions.SORT, 0);
              case 2 -> b.act(Sessions.PUT, 9 + round % 3);
              default -> b.act(Sessions.TAKE, slot);
            }
            b.send(b.token, b.revision, b.seq, Sessions.TAKE, 36, 0);
          }
          if (++round == 40) stage(7);
        }
      }
      case 7 -> {
        if (synced()) {
          verify();
          var b = bots[0];
          oldToken = b.token;
          oldRev = b.revision;
          departed = player(0);
          orphan = new Snapshot(departed, Sessions.active.get(departed).desk);
          b.act(Sessions.TAKE, 36);
          b.disconnect();
          stage(8);
        }
      }
      case 8 -> {
        if (manager.getPlayer(bots[0].name) == null) {
          ctx.assertTrue(!Sessions.active.containsKey(departed), "disconnect cleanup");
          ctx.assertTrue(
              !orphan.commit(departed, (Arcane.State) w.getBlockEntity(base), orphan.stock.copy()),
              "offline owner rejected");
          bots[0] = new Bot(0, port);
          stage(9);
        }
      }
      case 9 -> {
        if (player(0) != null) {
          verify();
          var p = player(0);
          p.teleport(w, base.getX() + .5, base.getY(), base.getZ() + 1.5, 0, 0);
          stage(10);
        }
      }
      case 10 -> {
        bots[0].open(base);
        stage(11);
      }
      case 11 -> {
        if (ctx.getTick() % 40 == 0 && !Sessions.active.containsKey(player(0))) bots[0].open(base);
        if (synced()) {
          verify();
          var b = bots[0];
          ctx.assertTrue(oldToken != b.token, "fresh token");
          b.send(oldToken, oldRev, 1, Sessions.TAKE, 36, 0);
          if (++reconnects == 1) {
            int source = 36;
            while (source < b.visible.length && b.visible[source].isEmpty()) source++;
            ctx.assertTrue(source < b.visible.length, "available stack after stress");
            b.act(Sessions.TAKE, source);
            stage(23);
            break;
          }
          var pos = base.north(2).east();
          var snap = new Snapshot(player(2), Sessions.active.get(player(2)).desk);
          // Queue requests in this tick, then remove a loaded half before the main-thread handlers
          // run.
          for (var client : bots) client.act(Sessions.TAKE, 36);
          w.breakBlock(pos, false);
          ctx.assertTrue(
              !snap.commit(player(2), Sessions.active.get(player(2)).desk, snap.stock.copy()),
              "invalidated before write");
          verify();
          stage(12);
        }
      }
      case 23 -> {
        if (synced()) {
          verify();
          var b = bots[0];
          ctx.assertTrue("ok".equals(b.status), "successful transfer before second disconnect");
          oldToken = b.token;
          oldRev = b.revision;
          departed = player(0);
          orphan = new Snapshot(departed, Sessions.active.get(departed).desk);
          b.disconnect();
          stage(8);
        }
      }
      case 12 -> {
        if (synced()) {
          verify();
          ctx.assertTrue(
              Arrays.stream(bots).allMatch(b -> b.status.equals("changed")), "split rejected");
          for (var b : bots) b.act(Sessions.SORT, 0);
          w.breakBlock(base.north(), false);
          stage(13);
        }
      }
      case 13 -> {
        if (synced()) {
          verify();
          ctx.assertTrue(
              Arrays.stream(bots).allMatch(b -> b.status.equals("changed")),
              "removed barrel rejected");
          for (var b : bots) b.act(Sessions.TAKE, 36);
          w.breakBlock(base, false);
          w.breakBlock(base.east(), false);
          stage(14);
        }
      }
      case 14 -> {
        if (Arrays.stream(bots).allMatch(b -> b.closed)) {
          verify();
          ctx.assertTrue(Sessions.active.isEmpty(), "stale terminal");
          System.out.println(
              "TCP FOUR CLIENTS OK checks="
                  + checks
                  + " reconnects="
                  + reconnects
                  + " rounds="
                  + round
                  + " keys="
                  + baseline.size()
                  + " items="
                  + baseline.values().stream().mapToInt(i -> i).sum());
          for (var b : bots) b.disconnect();
          ctx.complete();
          return;
        }
      }
    }
    ctx.waitAndRun(2, this::step);
  }
}
