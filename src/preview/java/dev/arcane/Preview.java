package dev.arcane;

import java.nio.file.*;
import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.item.*;
import net.minecraft.util.math.BlockPos;

public class Preview implements ClientModInitializer {
  int ticks;

  void shot(net.minecraft.client.MinecraftClient mc, String name) {
    try (var image = ScreenshotRecorder.takeScreenshot(mc.getFramebuffer())) {
      image.writeTo(Path.of(name + "-" + mc.getLanguageManager().getLanguage() + ".png"));
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  public void onInitializeClient() {
    ClientTickEvents.END_CLIENT_TICK.register(
        mc -> {
          if (mc.getOverlay() != null || mc.currentScreen == null) return;
          ticks++;
          if (ticks == 12) {
            Terminal t =
                new Terminal(1, false) {
                  void request(int op, int i, int arg) {
                    if (op == Sessions.SELECT) {
                      selected = i;
                      resetScope();
                      if (i == 3) {
                        slots = Arrays.copyOf(slots, 90);
                        Arrays.fill(slots, 36, 90, ItemStack.EMPTY);
                        slots[36] = new ItemStack(Items.ENCHANTED_BOOK);
                        slots[37] = new ItemStack(Items.WRITABLE_BOOK);
                        slots[38] = new ItemStack(Items.AMETHYST_SHARD, 16);
                        slots[39] = new ItemStack(Items.ENDER_EYE, 4);
                        slots[40] = new ItemStack(Items.NETHER_STAR);
                        slots[41] = new ItemStack(Items.FILLED_MAP);
                      }
                      rebuild();
                    } else if (op == Sessions.SORT || op == Sessions.BULK) {
                      // This preview has no connection. Acknowledge the simulated request.
                      ack = ++seq;
                    }
                  }
                };
            mc.setScreen(t);
            t.loading = false;
            t.slots = new ItemStack[198];
            Arrays.fill(t.slots, ItemStack.EMPTY);
            for (int n = 0; n < 3; n++)
              t.boxes.add(new Client.Box(new BlockPos(21 + n, 64, 57), 54, false, null));
            t.boxes.add(new Client.Box(new BlockPos(24, 64, 57), 54, false, "遗迹藏品"));
            t.boxes.add(new Client.Box(new BlockPos(26, 64, 57), 27, false, "远征补给"));
            t.boxes.add(new Client.Box(new BlockPos(28, 64, 57), 54, false, ""));
            Item[] items = {
              Items.IRON_INGOT,
              Items.GOLD_INGOT,
              Items.DIAMOND,
              Items.EMERALD,
              Items.AMETHYST_SHARD,
              Items.REDSTONE,
              Items.LAPIS_LAZULI,
              Items.QUARTZ,
              Items.PRISMARINE_SHARD,
              Items.COPPER_INGOT,
              Items.BOOK,
              Items.PAPER,
              Items.FEATHER,
              Items.GLOWSTONE_DUST,
              Items.GLOW_BERRIES,
              Items.ENDER_PEARL,
              Items.GOLDEN_APPLE,
              Items.CARROT,
              Items.SWEET_BERRIES,
              Items.APPLE,
              Items.SHIELD,
              Items.BOW,
              Items.ARROW,
              Items.NETHERITE_SWORD,
              Items.IRON_HELMET,
              Items.LEATHER_BOOTS,
              Items.OAK_LOG,
              Items.SPRUCE_PLANKS,
              Items.STONE,
              Items.STONE_BRICKS,
              Items.COBBLESTONE,
              Items.MOSS_BLOCK,
              Items.WHEAT,
              Items.POTATO,
              Items.BREAD,
              Items.COOKED_BEEF,
              Items.COOKED_CHICKEN,
              Items.TORCH,
              Items.DARK_OAK_PLANKS,
              Items.WHITE_WOOL
            };
            for (int i = 0; i < items.length; i++) {
              t.slots[36 + i] =
                  new ItemStack(items[i], Math.min(items[i].getMaxCount(), 1 + (i * 13) % 62));
              if (i < 7) t.slots[90 + i] = new ItemStack(items[i], 64);
            }
            t.slots[36].setCount(52);
            t.slots[0] = new ItemStack(Items.DIAMOND_SWORD);
            t.slots[1] = new ItemStack(Items.DIAMOND_PICKAXE);
            t.slots[2] = new ItemStack(Items.TORCH, 32);
            t.slots[8] = new ItemStack(Items.BREAD, 16);
            t.slots[9] = new ItemStack(Arcane.DESK);
            t.slots[10] = new ItemStack(Items.MAP);
            t.slots[11] = new ItemStack(Items.COMPASS);
            t.order = 2;
            t.rebuild();
            if (t.rows.size() != 40 || t.rows.stream().noneMatch(r -> r.count == 116))
              throw new AssertionError("aggregation");
            t.mouseClicked(t.x + 16, t.y + 24, 0);
            t.keyPressed(82, 19, 0);
            t.charTyped('r', 0);
            if (t.seq != 0 || !t.query.equals("r")) throw new AssertionError("search R");
            for (String q :
                List.of(
                    Terminal.tr("title").equals("奥术典藏") ? "铁锭" : "iron ingot",
                    "iron ingot",
                    "minecraft:iron_ingot",
                    "@minecraft")) {
              t.search.setText(q);
              if (t.rows.isEmpty()) throw new AssertionError("search " + q);
            }
            t.search.setText("");
            t.keyPressed(256, 1, 0);
            t.keyPressed(82, 19, 0);
            t.keyPressed(82, 19, 0);
            t.keyReleased(82, 19, 0);
            if (t.seq != 1) throw new AssertionError("R repeat");
            System.out.println("PREVIEW SEARCH AND R PASSED");
          }
          if (ticks == 20) {
            try (var image = ScreenshotRecorder.takeScreenshot(mc.getFramebuffer())) {
              image.writeTo(Path.of("main.png"));
            } catch (Exception e) {
              throw new RuntimeException(e);
            }
            var t = (Terminal) mc.currentScreen;
            t.mouseClicked(t.x + 121, t.y + 10, 0);
            if (!t.chooser || t.signed.size() != 3) throw new AssertionError("vault list");
          }
          if (ticks == 27) {
            try (var image = ScreenshotRecorder.takeScreenshot(mc.getFramebuffer())) {
              image.writeTo(Path.of("sign-list.png"));
            } catch (Exception e) {
              throw new RuntimeException(e);
            }
            var t = (Terminal) mc.currentScreen;
            t.mouseClicked(t.x + 50, t.y + 60, 0);
            if (t.selected != 3 || t.connected != 1 || t.rows.size() != 6)
              throw new AssertionError("select signed");
            t.keyPressed(82, 19, 0);
            t.keyReleased(82, 19, 0);
            t.mouseClicked(t.x + 195, t.y + 162, 0);
            t.mouseClicked(t.x + 195, t.y + 184, 0);
            if (t.seq != 1) throw new AssertionError("R, button or stow leaked");
            System.out.println("SIGNED UI PASS");
          }
          if (ticks == 40) {
            try (var image = ScreenshotRecorder.takeScreenshot(mc.getFramebuffer())) {
              image.writeTo(Path.of("terminal.png"));
            } catch (Exception e) {
              throw new RuntimeException(e);
            }
            var t = (Terminal) mc.currentScreen;
            t.boxes.clear();
            t.selected = -1;
            t.resetScope();
            t.settings = true;
            t.flags = 11;
            t.desk = new BlockPos(-108, 65, -78);
            boolean cn = mc.getLanguageManager().getLanguage().equals("zh_cn");
            String label =
                cn
                    ? "北塔图书馆 · 远征归来的珍贵藏品与手稿"
                    : "North Library · Rare manuscripts from the last expedition";
            for (int i = 0; i < 18; i++) {
              BlockPos p = t.desk.add(3 + i / 3, i % 3 - 1, -1);
              boolean paired = i == 0 || i == 3;
              t.boxes.add(
                  new Client.Box(
                      i + 1,
                      i == 1 ? 2 : i == 2 ? 4 : 1,
                      p,
                      paired ? 54 : 27,
                      i == 2,
                      Links.ALL,
                      paired ? p.south() : p,
                      i == 0 || i == 1 ? label : null));
            }
            t.slots = new ItemStack[36 + 18 * 27];
            Arrays.fill(t.slots, ItemStack.EMPTY);
            t.slots[0] = new ItemStack(Arcane.QUILL);
            t.slots[2] = new ItemStack(Items.BOOK, 5);
            t.rebuild();
          }
          if (ticks == 48) {
            shot(mc, "Ledger");
            var t = (Terminal) mc.currentScreen;
            t.mouseClicked(t.x + 48, t.y + 40, 0);
            if (!t.ledger.details()) throw new AssertionError();
          }
          if (ticks == 56) {
            shot(mc, "Details");
            var t = (Terminal) mc.currentScreen;
            t.mouseClicked(t.x + 180, t.y + 133, 0);
          }
          if (ticks == 64) {
            shot(mc, "Confirm");
            var t = (Terminal) mc.currentScreen;
            t.boxes.remove(0);
            t.ledger.sync();
            if (t.ledger.details()) throw new AssertionError("removed selection");
            System.out.println(
                "LEDGER PREVIEW PASS "
                    + mc.getLanguageManager().getLanguage()
                    + " scale "
                    + mc.getWindow().getScaleFactor());
            mc.scheduleStop();
          }
        });
  }
}
