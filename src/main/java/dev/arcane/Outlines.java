package dev.arcane;

import java.util.*;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.util.math.*;

final class Outlines {
  private static final int[] COLORS = {0xffffff, 0x48ff95, 0xff982d, 0xff4040, 0x53eaff};
  private static Map<BlockPos, Integer> marks = Map.of();
  private static long expires, focusUntil;
  private static Client.Box focus;

  static boolean hasMarks() {
    return !marks.isEmpty() && System.currentTimeMillis() < expires;
  }

  static void locate(Client.Box box) {
    focus = box;
    focusUntil = System.currentTimeMillis() + 10000;
  }

  static void init() {
    ClientPlayNetworking.registerGlobalReceiver(
        Quill.CHANNEL,
        (mc, h, b, s) -> {
          var next = new HashMap<BlockPos, Integer>();
          int n = b.readVarInt();
          if (n > 1540) return;
          for (int i = 0; i < n; i++) next.put(b.readBlockPos(), (int) b.readUnsignedByte());
          mc.execute(
              () -> {
                if (mc.getNetworkHandler() == h) {
                  marks = next;
                  expires = System.currentTimeMillis() + 1800;
                }
              });
        });
    ClientPlayConnectionEvents.DISCONNECT.register(
        (h, mc) -> {
          focus = null;
          marks = Map.of();
        });
    WorldRenderEvents.AFTER_ENTITIES.register(
        ctx -> {
          var mc = MinecraftClient.getInstance();
          long now = System.currentTimeMillis();
          boolean held = mc.player != null && mc.player.isHolding(Arcane.QUILL) && now < expires;
          boolean locating = focus != null && now < focusUntil;
          if (!held && !locating) return;
          var matrices = ctx.matrixStack();
          var camera = ctx.camera().getPos();
          matrices.push();
          matrices.translate(-camera.x, -camera.y, -camera.z);
          var lines = ctx.consumers().getBuffer(RenderLayer.getLines());
          if (held)
            marks.forEach(
                (pos, id) -> {
                  if (id >= COLORS.length) return;
                  int c = COLORS[id];
                  WorldRenderer.drawBox(
                      matrices,
                      lines,
                      new Box(pos).expand(.008),
                      (c >> 16) / 255f,
                      ((c >> 8) & 255) / 255f,
                      (c & 255) / 255f,
                      1);
                });
          if (locating)
            WorldRenderer.drawBox(
                matrices,
                lines,
                new Box(focus.pos()).union(new Box(focus.last())).expand(.02),
                .3f,
                1,
                1,
                1);
          matrices.pop();
        });
  }
}
