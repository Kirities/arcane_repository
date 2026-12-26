package dev.arcane;

import java.util.UUID;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.item.*;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.*;
import net.minecraft.world.gen.*;
import net.minecraft.world.level.LevelInfo;
import org.lwjgl.glfw.GLFW;

/**
 * Runs the real terminal in a new integrated world. No mock screen, transport or acknowledgements.
 */
public final class UiTest implements ClientModInitializer {
  final String testWorld = "arcane-test-" + UUID.randomUUID();
  int ticks, stage, start;
  int lastSortTick = Integer.MAX_VALUE;
  volatile BlockPos desk;
  volatile boolean checked;
  volatile String problem;

  public void onInitializeClient() {
    ClientTickEvents.END_CLIENT_TICK.register(this::tick);
  }

  void next(int n) {
    stage = n;
    start = ticks;
    System.out.println("LIVE UI stage " + stage);
  }

  void require(boolean condition, String name) {
    if (!condition) throw new AssertionError(name);
  }

  // The bookmark overhangs the front by 0.25 model units. Inspect the actual baked
  // vertices to catch swapped north/south models or a missing blockstate variant.
  void verifyModels(MinecraftClient mc) {
    for (var state : Arcane.DESK.getStateManager().getStates()) {
      var facing = state.get(net.minecraft.state.property.Properties.HORIZONTAL_FACING);
      var model = mc.getBlockRenderManager().getModel(state);
      boolean ribbon = false;
      for (var quad :
          model.getQuads(state, null, net.minecraft.util.math.random.Random.create(1L))) {
        int[] data = quad.getVertexData();
        for (int i = 0; i < data.length; i += data.length / 4) {
          double x = Float.intBitsToFloat(data[i]) - 0.5;
          double z = Float.intBitsToFloat(data[i + 2]) - 0.5;
          if (x * facing.getOffsetX() + z * facing.getOffsetZ() > 0.51) ribbon = true;
        }
      }
      require(ribbon, "missing bookmark on " + facing);
    }
    System.out.println("DESK MODELS PASS");
  }

  void capture(MinecraftClient mc, String name) {
    try (var image =
        net.minecraft.client.util.ScreenshotRecorder.takeScreenshot(mc.getFramebuffer())) {
      image.writeTo(java.nio.file.Path.of(name + ".png"));
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  boolean menu;

  void tick(MinecraftClient mc) {
    ticks++;
    if (stage == 99) return;
    if (ticks - start > 900)
      throw new AssertionError("UI timeout at stage " + stage + " screen=" + mc.currentScreen);
    if (mc.getOverlay() != null) return;
    if (stage == 0 && mc.currentScreen instanceof TitleScreen) {
      if (!menu && net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("modmenu")) {
        menu = true;
        try {
          mc.setScreen(
              (net.minecraft.client.gui.screen.Screen)
                  Class.forName("com.terraformersmc.modmenu.gui.ModsScreen")
                      .getConstructor(net.minecraft.client.gui.screen.Screen.class)
                      .newInstance(mc.currentScreen));
          for (var c : mc.currentScreen.children())
            if (c instanceof net.minecraft.client.gui.widget.TextFieldWidget f) f.setText("arcane");
          next(-1);
          return;
        } catch (Exception e) {
          throw new RuntimeException(e);
        }
      }
      for (String code : java.util.List.of("zh_cn", "zh_tw", "zh_hk", "lzh", "ja_jp", "fr_fr")) {
        var lang =
            net.minecraft.client.resource.language.TranslationStorage.load(
                mc.getResourceManager(), java.util.List.of("en_us", code), false);
        String expected =
            switch (code) {
              case "zh_cn" -> "奥术典藏";
              case "zh_tw", "zh_hk", "lzh" -> "奧術典藏";
              default -> "Arcane Repository";
            };
        require(expected.equals(lang.get("ar.title")), "locale " + code);
      }
      System.out.println("LANGUAGE PASS");
      verifyModels(mc);
      next(1);
      mc.createIntegratedServerLoader()
          .createAndStart(
              testWorld,
              new LevelInfo(
                  "Repository test",
                  GameMode.SURVIVAL,
                  false,
                  Difficulty.PEACEFUL,
                  true,
                  new GameRules(),
                  DataConfiguration.SAFE_MODE),
              new GeneratorOptions(42L, false, false),
              registries ->
                  registries
                      .get(RegistryKeys.WORLD_PRESET)
                      .get(WorldPresets.FLAT)
                      .createDimensionsRegistryHolder());
      return;
    }
    if (stage == -1 && ticks - start > 15) {
      capture(mc, "ModMenu");
      mc.setScreen(new TitleScreen());
      next(0);
      return;
    }
    if (stage == 17 && mc.currentScreen instanceof TitleScreen) {
      next(18);
      mc.createIntegratedServerLoader().start(mc.currentScreen, testWorld);
      return;
    }
    if (mc.player == null || mc.world == null || mc.getServer() == null) return;
    var server = mc.getServer();
    if (stage == 1 && mc.currentScreen == null && mc.player.isOnGround()) {
      var id = mc.player.getUuid();
      next(2);
      server.execute(
          () -> {
            var p = server.getPlayerManager().getPlayer(id);
            var w = p.getServerWorld();
            var at = p.getBlockPos().north();
            w.setBlockState(at, Arcane.DESK.getDefaultState());
            ((Arcane.State) w.getBlockEntity(at)).flags = 11;
            w.setBlockState(at.east(), Blocks.BARREL.getDefaultState());
            w.setBlockState(at.west(), Blocks.BARREL.getDefaultState());
            w.setBlockState(at.north(), Blocks.CHEST.getDefaultState());
            w.setBlockState(
                at.north(2),
                Blocks.CHERRY_WALL_SIGN
                    .getDefaultState()
                    .with(WallSignBlock.FACING, Direction.NORTH));
            ((BarrelBlockEntity) w.getBlockEntity(at.west()))
                .setStack(0, new ItemStack(Items.IRON_INGOT, 42));
            ((BarrelBlockEntity) w.getBlockEntity(at.east()))
                .setStack(0, new ItemStack(Items.IRON_INGOT, 22));
            ((ChestBlockEntity) w.getBlockEntity(at.north()))
                .setStack(0, new ItemStack(Items.DIAMOND, 7));
            var sign = (SignBlockEntity) w.getBlockEntity(at.north(2));
            sign.setText(sign.getFrontText().withMessage(0, Text.literal("Archive")), true);
            desk = at;
          });
      return;
    }
    if (stage == 2
        && desk != null
        && mc.world.getBlockState(desk).isOf(Arcane.DESK)
        && ticks - start > 8) {
      mc.player.setYaw(180);
      mc.player.setPitch(16);
      next(3);
      mc.interactionManager.interactBlock(
          mc.player,
          Hand.MAIN_HAND,
          new BlockHitResult(Vec3d.ofCenter(desk), Direction.SOUTH, desk, false));
      return;
    }
    if (stage == 30 && mc.currentScreen == null) {
      System.out.println("LEDGER LOCATE PASS");
      next(12);
      var id = mc.player.getUuid();
      server.execute(
          () -> {
            var p = server.getPlayerManager().getPlayer(id);
            var w = p.getServerWorld();
            if (((BarrelBlockEntity) w.getBlockEntity(desk.west())).getStack(0).getCount() != 64
                || !((BarrelBlockEntity) w.getBlockEntity(desk.east())).isEmpty()
                || ((ChestBlockEntity) w.getBlockEntity(desk.north())).getStack(0).getCount() != 7)
              problem = "physical inventory mismatch";
            var inventory = p.playerScreenHandler;
            inventory.getSlot(1).setStack(new ItemStack(Items.BOOK));
            inventory.getSlot(4).setStack(new ItemStack(Items.CHEST));
            inventory.onContentChanged(inventory.getSlot(1).inventory);
            if (!inventory.getSlot(0).getStack().isOf(Arcane.DESK.asItem()))
              problem = "no result in 2x2";
            inventory.onSlotClick(0, 0, net.minecraft.screen.slot.SlotActionType.QUICK_MOVE, p);
            if (p.getInventory().count(Arcane.DESK.asItem()) != 1
                || inventory.getSlot(1).hasStack()
                || inventory.getSlot(4).hasStack()) problem = "recipe ingredients or output wrong";
            else System.out.println("CRAFT LIVE PASS: consumed book and chest, received one desk");
            var state = (Arcane.State) w.getBlockEntity(desk);
            var links = Links.of(w);
            links.clear(desk, true);
            state.flags = 3;
            state.markDirty();
            var target =
                Scan.candidates(p, state).stream()
                    .filter(b -> b.pos().equals(desk.west()))
                    .findFirst()
                    .orElseThrow();
            links.bind(state, target, false);
            links.toggle(state, target, Links.DEPOSIT);
            w.setBlockState(
                desk,
                Arcane.DESK.rotate(
                    state.getCachedState(), net.minecraft.util.BlockRotation.CLOCKWISE_90));
            checked = true;
          });
      return;
    }
    if (stage == 12 && !(mc.currentScreen instanceof Terminal) && checked) {
      require(problem == null, problem);
      System.out.println(
          "LIVE UI PASS: physical merge, R, signed select, manual take and put, main return,"
              + " classification, close");
      checked = false;
      next(17);
      mc.world.disconnect();
      mc.disconnect();
      mc.setScreen(new TitleScreen());
      return;
    }
    if (stage == 18 && mc.currentScreen == null && mc.world.getBlockState(desk).isOf(Arcane.DESK)) {
      next(19);
      var id = mc.player.getUuid();
      server.execute(
          () -> {
            var player = server.getPlayerManager().getPlayer(id);
            var world = player.getServerWorld();
            var state = (Arcane.State) world.getBlockEntity(desk);
            var boxes = Scan.find(player, state);
            if (state.flags != 3
                || state.legacy
                || boxes.size() != 1
                || boxes.get(0).rights() != 13
                || !boxes.get(0).pos().equals(desk.west())
                || state
                        .getCachedState()
                        .get(net.minecraft.state.property.Properties.HORIZONTAL_FACING)
                    != Direction.WEST)
              problem = "restart did not preserve manual link and settings";
            var old = new net.minecraft.nbt.NbtCompound();
            old.putString("id", "arcane_repository:binding_quill");
            old.putByte("Count", (byte) 1);
            player.setStackInHand(Hand.MAIN_HAND, ItemStack.fromNbt(old));
            checked = true;
          });
      return;
    }
    if (stage == 19 && checked && mc.player.isHolding(Arcane.QUILL)) {
      require(problem == null, problem);
      System.out.println("SERVER RESTART PASS");
      next(20);
      mc.interactionManager.interactBlock(
          mc.player,
          Hand.MAIN_HAND,
          new BlockHitResult(Vec3d.ofCenter(desk), Direction.SOUTH, desk, false));
      return;
    }
    if (stage == 20 && ticks - start > 15 && Outlines.hasMarks()) {
      require(mc.currentScreen == null, "quill opened a menu");
      next(21);
      mc.interactionManager.interactBlock(
          mc.player,
          Hand.MAIN_HAND,
          new BlockHitResult(Vec3d.ofCenter(desk.east()), Direction.SOUTH, desk.east(), false));
      return;
    }
    if (stage == 21 && ticks - start > 10) {
      next(22);
      checked = false;
      var id = mc.player.getUuid();
      server.execute(
          () -> {
            var p = server.getPlayerManager().getPlayer(id);
            var state = (Arcane.State) p.getServerWorld().getBlockEntity(desk);
            if (Scan.find(p, state).size() != 2) problem = "quill failed to bind barrel";
            checked = true;
          });
      return;
    }
    if (stage == 22 && checked) {
      require(problem == null, problem);
      next(26);
      mc.interactionManager.interactBlock(
          mc.player,
          Hand.MAIN_HAND,
          new BlockHitResult(Vec3d.ofCenter(desk.east()), Direction.SOUTH, desk.east(), false));
      return;
    }
    if (stage == 26 && ticks - start > 12) {
      next(27);
      checked = false;
      var id = mc.player.getUuid();
      server.execute(
          () -> {
            var p = server.getPlayerManager().getPlayer(id);
            var w = p.getServerWorld();
            if (Scan.find(p, (Arcane.State) w.getBlockEntity(desk)).size() != 1)
              problem = "unbind failed";
            var wand = p.getMainHandStack().copy();
            var enchanted = wand.copy();
            enchanted.addEnchantment(net.minecraft.enchantment.Enchantments.UNBREAKING, 1);
            p.setStackInHand(Hand.OFF_HAND, enchanted);
            p.getInventory().setStack(11, wand.copy());
            p.getInventory().setStack(12, enchanted.copy());
            p.getInventory().setStack(10, new ItemStack(Items.STONE_AXE));
            p.getInventory().setStack(13, new ItemStack(Items.SPYGLASS));
            p.teleport(w, p.getX(), p.getY(), p.getZ() + 6, -180, 0);
            var item =
                new net.minecraft.entity.ItemEntity(
                    w, p.getX() + .68, p.getEyeY() - .23, p.getZ() - 1.5, wand);
            item.setNoGravity(true);
            item.setVelocity(Vec3d.ZERO);
            item.setPickupDelay(400);
            w.spawnEntity(item);
            checked = true;
          });
      return;
    }
    if (stage == 27 && checked && ticks - start > 28) {
      require(problem == null, problem);
      require(mc.player.getMainHandStack().isOf(Arcane.QUILL)
          && !mc.player.getMainHandStack().hasGlint(), "plain quill must show its own colors");
      require(mc.player.getOffHandStack().hasGlint(), "glint");
      capture(mc, "Hands");
      mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
      next(28);
      return;
    }
    if (stage == 28 && ticks - start > 14) {
      capture(mc, "Third");
      mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
      mc.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(mc.player));
      next(29);
      return;
    }
    if (stage == 29 && ticks - start > 10) {
      capture(mc, "Inventory");
      System.out.println("QUILL LIVE PASS: old stack bind and unbind, glint");
      mc.setScreen(null);
      next(40);
      var id = mc.player.getUuid();
      server.execute(
          () -> {
            var p = server.getPlayerManager().getPlayer(id);
            var w = p.getServerWorld();
            var center = desk.east(24);
            p.teleport(w, center.getX() + .5, center.getY(), center.getZ() + 6.5, 180, 2);
            w.setBlockState(
                center,
                Arcane.DESK
                    .getDefaultState()
                    .with(
                        net.minecraft.state.property.Properties.HORIZONTAL_FACING,
                        Direction.SOUTH));
            ((Arcane.State) w.getBlockEntity(center)).flags = 9;
            var chest = Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.SOUTH);
            w.setBlockState(center.west(), chest);
            w.setBlockState(center.east(), chest);
            var items =
                java.util.List.of(
                    Items.DIAMOND,
                    Items.APPLE,
                    Items.AMETHYST_SHARD,
                    Items.GOLD_INGOT,
                    Items.EMERALD,
                    Items.ENDER_PEARL,
                    Items.LAPIS_LAZULI,
                    Items.CARROT,
                    Items.GLOW_BERRIES,
                    Items.COPPER_INGOT,
                    Items.BOOK,
                    Items.REDSTONE);
            int i = 0;
            for (int dx : new int[] {-5, 5, -3, 3, -1, 1}) {
              var at = center.add(dx, 0, -2);
              w.setBlockState(at, chest);
              var box = (ChestBlockEntity) w.getBlockEntity(at);
              for (int j = 0; j < 2; j++) box.setStack(j, new ItemStack(items.get(i++), 7));
            }
            desk = center;
          });
      return;
    }
    if (stage == 40
        && ticks - start > 30
        && mc.world.getBlockState(desk.east(5).north(2)).isOf(Blocks.CHEST)) {
      next(41);
      var id = mc.player.getUuid();
      server.execute(
          () -> {
            var p = server.getPlayerManager().getPlayer(id);
            Sessions.open(p, (Arcane.State) p.getServerWorld().getBlockEntity(desk), false);
          });
      return;
    }
    if (stage == 42 && ticks - start >= 42) {
      require(Flights.latest() == null, "finished models must expire");
      System.out.println("MULTI FLIGHT PASS: six sources, twelve models, cleanup");
      next(99);
      mc.scheduleStop();
      return;
    }
    if (!(mc.currentScreen instanceof Terminal t)
        || t.loading
        || t.ack != t.seq
        || ticks - start < 4) return;
    int x = t.x, y = t.y;
    switch (stage) {
      case 41 -> {
        require(t.used == 12 && t.connected == 8, "six source fixture");
        t.keyPressed(GLFW.GLFW_KEY_R, 19, 0);
        t.keyReleased(GLFW.GLFW_KEY_R, 19, 0);
        t.keyPressed(GLFW.GLFW_KEY_SPACE, 57, 0);
        next(42);
      }
      case 42 -> {
        require(t.message.equals("sorted") && t.used == 12, "multi-box sort");
        if (ticks - start == 6)
          require(Flights.latest() != null && Flights.latest().lane() == 11, "twelve models");
        if (ticks - start == 12 || ticks - start == 16 || ticks - start == 20)
          capture(mc, "Burst" + (ticks - start));
      }
      case 3 -> {
        require(t.signed.size() == 1 && t.connected == 2 && t.used == 2, "initial contents");
        t.mouseClicked(x + 30, y + 10, 0);
        require(!t.album.open(), "single click");
        t.mouseClicked(x + 30, y + 10, 0);
        require(t.album.open(), "album");
        next(31);
      }
      case 31 -> {
        capture(mc, "Page1");
        t.keyPressed(GLFW.GLFW_KEY_R, 19, 0);
        t.keyReleased(GLFW.GLFW_KEY_R, 19, 0);
        t.mouseClicked(x + 203, y + 154, 0);
        next(32);
      }
      case 32 -> {
        capture(mc, "Page2");
        require(t.album.open() && t.seq == 0 && t.used == 2, "album sent inventory action");
        t.keyPressed(GLFW.GLFW_KEY_ESCAPE, 1, 0);
        require(!t.album.open() && mc.currentScreen == t, "album back");
        System.out.println("ALBUM PASS: two pages, no packets, return to terminal");
        t.mouseClicked(x + 203, y + 154, 0);
        t.keyPressed(GLFW.GLFW_KEY_SPACE, 57, 0);
        require(t.peeking, "show world");
        t.mouseClicked(x + 203, y + 154, 0);
        require(t.seq == 1, "hidden controls");
        next(4);
      }
      case 4 -> {
        require(
            t.ack == 1
                && t.used == 1
                && t.rows.size() == 1
                && t.rows.get(0).count == 64
                && t.message.equals("sorted")
                && t.occupied == 1
                && t.sortReceipt().contains(desk.west().toShortString()),
            "sort confirmation " + t.message);
        if (lastSortTick == Integer.MAX_VALUE) {
          var f = Flights.latest();
          require(
              f != null
                  && f.stack().isOf(Items.IRON_INGOT)
                  && BlockPos.ofFloored(f.path().from()).equals(desk.east())
                  && BlockPos.ofFloored(f.path().to()).equals(desk.west()),
              "sort route");
          lastSortTick = server.getTicks();
        }
        if (ticks - start < 12 || server.getTicks() - lastSortTick < 8) return;
        capture(mc, "SortFlight");
        t.keyReleased(GLFW.GLFW_KEY_SPACE, 57, 0);
        require(!t.peeking, "restore UI");
        t.keyPressed(GLFW.GLFW_KEY_R, 19, 0);
        t.keyReleased(GLFW.GLFW_KEY_R, 19, 0);
        next(5);
      }
      case 5 -> {
        require(t.ack == 2 && t.message.equals("inOrder"), "R response " + t.message);
        t.mouseClicked(x + 121, y + 10, 0);
        require(t.chooser, "signed chooser");
        t.mouseClicked(x + 40, y + 59, 0);
        next(6);
      }
      case 6 -> {
        require(
            t.manual() && !t.chooser && t.connected == 1 && t.rows.get(0).item.isOf(Items.DIAMOND),
            "select");
        t.keyPressed(GLFW.GLFW_KEY_R, 19, 0);
        t.keyReleased(GLFW.GLFW_KEY_R, 19, 0);
        require(t.seq == 3, "no R in signed view");
        t.mouseClicked(x + 14, y + 40, 0);
        next(7);
      }
      case 7 -> {
        require(t.rows.isEmpty() && t.slots[9].getCount() == 7, "take");
        var f = Flights.latest();
        require(
            f != null
                && f.stack().isOf(Items.DIAMOND)
                && BlockPos.ofFloored(f.path().from()).equals(desk.north())
                && BlockPos.ofFloored(f.path().to()).equals(desk),
            "take route");
        t.mouseClicked(x + 14, y + 165, 0);
        next(8);
      }
      case 8 -> {
        require(t.rows.size() == 1 && t.slots[9].isEmpty(), "put");
        var f = Flights.latest();
        require(
            f != null
                && f.stack().isOf(Items.DIAMOND)
                && f.path().from().distanceTo(mc.player.getPos().add(0, 1.13, 0)) < .1
                && BlockPos.ofFloored(f.path().to()).equals(desk),
            "deposit route");
        System.out.println("FLIGHTS PASS: sort, take, deposit and peek");
        t.mouseClicked(x + 205, y + 15, 0);
        next(9);
      }
      case 9 -> {
        require(
            !t.manual() && t.connected == 2 && t.rows.get(0).item.isOf(Items.IRON_INGOT),
            "return to main");
        t.mouseClicked(x + 200, y + 154, 0);
        next(11);
      }
      case 11 -> {
        require(t.ack == 7 && t.message.equals("inOrder"), "classification result " + t.message);
        t.mouseClicked(x + 200, y + 15, 0);
        require(t.settings, "open ledger");
        // Exercise actual screen input with extra display rows, without touching server storage.
        int real = t.boxes.size();
        while (t.boxes.size() < 16) t.boxes.add(t.boxes.get(0));
        t.mouseClicked(x + Ledger.TRACK + 3, y + 38, 0);
        t.mouseDragged(x + 130, y + 39, 0, -45, 1);
        require(t.thumbPosition() == 1 && t.offset == 0, "sub-row drag");
        t.mouseDragged(x + 130, y + 86, 0, 0, 47);
        require(t.offset == 6, "midpoint outside track");
        t.mouseReleased(x + 130, y + 180, 0);
        require(t.offset == 12, "bottom clamp");
        t.mouseClicked(x + 50, y + 40, 0);
        require(t.ledger.details() && t.offset == 0, "details");
        t.mouseClicked(x + 177, y + 134, 0);
        t.keyPressed(GLFW.GLFW_KEY_ESCAPE, 1, 0);
        require(t.ledger.details() && t.seq == 7, "cancel unlink");
        t.keyPressed(GLFW.GLFW_KEY_ESCAPE, 1, 0);
        require(!t.ledger.details() && t.offset == 12, "back restores scroll");
        t.mouseDragged(x + Ledger.TRACK + 3, y + 35, 0, 45, -145);
        require(t.offset == 12, "release ends drag");
        t.mouseClicked(x + Ledger.TRACK + 3, y + 35, 0);
        t.mouseReleased(x + Ledger.TRACK + 3, y + 35, 0);
        require(t.offset == 0, "track click");
        t.mouseScrolled(x + Ledger.TRACK + 3, y + 35, -1);
        require(t.offset == 1, "wheel");
        t.mouseScrolled(x + Ledger.TRACK + 3, y + 35, 1);
        t.boxes.subList(real, t.boxes.size()).clear();
        System.out.println("SCROLL PASS");
        t.mouseClicked(x + 235, y + 70, 0);
        next(13);
      }
      case 13 -> {
        require(t.flags == 9 && t.connected == 0 && t.boxes.size() == 1, "disable barrels");
        t.mouseClicked(x + 235, y + 45, 0);
        next(23);
      }
      case 23 -> {
        require(t.showEmptyPanel(), "empty ledger");
        t.mouseClicked(x + 235, y + 15, 0);
        next(24);
      }
      case 24 -> {
        require(!t.settings && t.showEmptyPanel() && t.hover == -1, "empty storage panel");
        t.mouseClicked(x + 200, y + 15, 0);
        t.mouseClicked(x + 235, y + 45, 0);
        next(25);
      }
      case 25 -> {
        require(!t.showEmptyPanel(), "restore ledger");
        t.mouseClicked(x + 235, y + 70, 0);
        next(14);
      }
      case 14 -> {
        require(t.flags == 11 && t.connected == 2, "restore barrels");
        t.mouseClicked(x + 85, y + 40, 0);
        require(t.ledger.details(), "open detail");
        t.mouseClicked(x + 40, y + 79, 0);
        next(15);
      }
      case 15 -> {
        require(!t.boxes.get(0).visible(), "pause view");
        t.mouseClicked(x + 40, y + 79, 0);
        next(16);
      }
      case 16 -> {
        require(t.boxes.get(0).visible(), "restore view");
        System.out.println("LEDGER UI PASS");
        t.keyPressed(GLFW.GLFW_KEY_ESCAPE, 1, 0);
        require(!t.ledger.details(), "back before locating");
        t.mouseClicked(x + 165, y + 45, 0);
        require(t.seq > t.ack, "locate request");
        next(30);
      }
    }
  }
}
