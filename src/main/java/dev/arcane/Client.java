package dev.arcane;

import java.util.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

public class Client implements ClientModInitializer {
  static KeyBinding organize;
  static Rules.Preferences prefs;

  public void onInitializeClient() {
    Outlines.init();
    Flights.init();
    prefs = Rules.load(true, Rules.Preferences.class);
    Rules.fx = prefs.particles;
    organize =
        KeyBindingHelper.registerKeyBinding(
            new KeyBinding("ar.bind", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "ar.title"));
    ClientPlayNetworking.registerGlobalReceiver(
        Sessions.CHANNEL,
        (mc, handler, buf, sender) -> {
          var data = new PacketByteBuf(buf.copy());
          mc.execute(
              () -> {
                try {
                  if (mc.getNetworkHandler() == handler) receive(mc, data);
                } finally {
                  data.release();
                }
              });
        });
  }

  record Box(
      int handle,
      int type,
      BlockPos pos,
      int size,
      boolean excluded,
      int rights,
      BlockPos last,
      String label) {
    Box(BlockPos pos, int size, boolean excluded, String label) {
      this(pos.hashCode(), 1, pos, size, excluded, Links.ALL, size == 54 ? pos.east() : pos, label);
    }

    boolean visible() {
      return !excluded && (rights & Links.VIEW) != 0;
    }

    boolean signed() {
      return label != null;
    }
  }

  static void receive(MinecraftClient mc, PacketByteBuf b) {
    long token = b.readLong();
    int kind = b.readByte();
    Terminal t =
        mc.currentScreen instanceof Terminal current && current.token == token ? current : null;
    if (kind == 0) {
      if (t != null) t.close();
      return;
    }
    if (kind == 1) {
      int rev = b.readInt(), ack = b.readInt();
      boolean open = b.readBoolean(), settings = b.readBoolean();
      if (open && mc.player != null && mc.player.isAlive()) {
        if (mc.getServer() == null && mc.world != null) {
          try {
            net.minecraft.item.ItemGroups.updateDisplayContext(
                mc.world.getEnabledFeatures(), false, mc.world.getRegistryManager());
            Stock.captureCreativeOrder();
          } catch (RuntimeException ex) {
            Sessions.LOG.warn("Creative ordering unavailable for display", ex);
          }
        }
        t = new Terminal(token, settings);
        mc.setScreen(t);
      }
      if (t == null) return;
      t.loading = true;
      t.rev = rev;
      t.ack = ack;
      int flags = b.readUnsignedByte();
      if (t.flags != flags) t.confirmAuto = 0;
      t.flags = flags;
      t.legacy = b.readBoolean();
      if (t.legacy) t.settings = true;
      String message = b.readString();
      t.ledger.reply(message);
      if (message.equals("scope")) t.scopeChanged = true;
      else if (!message.isEmpty()) {
        t.message = message;
        t.until = System.currentTimeMillis() + (message.equals("sorted") ? 5000 : 1900);
      }
      if (b.readBoolean()) {
        t.slots = new ItemStack[b.readInt()];
        Arrays.fill(t.slots, ItemStack.EMPTY);
        t.boxes.clear();
        int n = b.readInt();
        t.selected = b.readInt();
        t.desk = b.readBlockPos();
        for (int i = 0; i < n; i++)
          t.boxes.add(
              new Box(
                  b.readInt(),
                  b.readUnsignedByte(),
                  b.readBlockPos(),
                  b.readInt(),
                  b.readBoolean(),
                  b.readUnsignedByte(),
                  b.readBlockPos(),
                  b.readBoolean() ? b.readString() : null));
      }
    } else if (t != null && kind == 2) {
      while (b.isReadable()) t.slots[b.readInt()] = b.readItemStack();
    } else if (t != null && kind == 3) {
      if (t.scopeChanged) {
        t.resetScope();
        t.scopeChanged = false;
      }
      t.rebuild();
      t.loading = false;
      t.ledger.sync();
    }
  }
}
