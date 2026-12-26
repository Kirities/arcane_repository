package dev.arcane;

import java.util.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.*;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.*;

/** Client-only models, independent of screens, entities and inventory lifetimes. */
final class Flights {
  record Flight(FlightPath path, ItemStack stack, int start, int duration, int lane) {
    double progress(float partial) {
      return (clock - start + (double) partial) / duration;
    }
  }

  private static ClientWorld world;
  private static int clock;
  private static final Deque<Flight> active = new ArrayDeque<>();

  static void init() {
    ClientPlayNetworking.registerGlobalReceiver(
        Transfers.CHANNEL,
        (mc, handler, buf, sender) -> {
          if (!Rules.fx) return;
          var dimension = buf.readIdentifier();
          var desk = buf.readBlockPos();
          Vec3d player =
              buf.readBoolean()
                  ? new Vec3d(buf.readDouble(), buf.readDouble(), buf.readDouble())
                  : null;
          int n = buf.readVarInt();
          if (n <= 0 || n > Transfers.LIMIT) return;
          var moves = new ArrayList<Transfers.Move>();
          for (int i = 0; i < n; i++) {
            var item = Item.byRawId(buf.readVarInt());
            var a = buf.readBlockPos();
            var b = buf.readBlockPos();
            if (item != null
                && item != Items.AIR
                && desk.isWithinDistance(a, 128)
                && desk.isWithinDistance(b, 128)) moves.add(new Transfers.Move(item, a, b));
          }
          mc.execute(
              () -> {
                if (mc.getNetworkHandler() == handler
                    && mc.world != null
                    && mc.world.getRegistryKey().getValue().equals(dimension)
                    && (player == null || player.squaredDistanceTo(Vec3d.ofCenter(desk)) < 256))
                  launch(mc.world, desk, player, moves);
              });
        });
    ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> reset(null));
    ClientTickEvents.END_CLIENT_TICK.register(Flights::tick);
    WorldRenderEvents.AFTER_ENTITIES.register(Flights::render);
  }

  private static void reset(ClientWorld current) {
    if (world != current) {
      world = current;
      active.clear();
      clock = 0;
    }
  }

  static Flight latest() {
    return active.peekLast();
  }

  private static void launch(
      ClientWorld current, BlockPos desk, Vec3d player, List<Transfers.Move> moves) {
    reset(current);
    var obstacles = new HashMap<BlockPos, Boolean>();
    int lane = 0;
    for (var move : moves) {
      Vec3d from = player == null ? Vec3d.ofCenter(move.from()).add(0, .34, 0) : player;
      Vec3d to = Vec3d.ofCenter(move.to()).add(0, move.to().equals(desk) ? .48 : .34, 0);
      var path =
          FlightPath.plan(
              from,
              to,
              lane,
              pos ->
                  obstacles.computeIfAbsent(
                      pos,
                      p ->
                          !current.isChunkLoaded(p)
                              || !current
                                  .getBlockState(p)
                                  .getCollisionShape(current, p)
                                  .isEmpty()));
      int duration = 16 + (int) Math.min(23, from.distanceTo(to) * 1.65) + lane % 4;
      if (active.size() >= Transfers.LIMIT * 2) active.removeFirst();
      active.addLast(
          new Flight(path, new ItemStack(move.item()), clock + lane % 7, duration, lane++));
    }
  }

  private static void tick(MinecraftClient mc) {
    reset(mc.world);
    if (active.isEmpty() || mc.isPaused()) return;
    clock++;
    active.removeIf(f -> f.progress(0) >= 1);
    // Spawn in tick time, not frame time. Thin the trail during large sort bursts.
    int stride = 1 + active.size() / 24;
    for (var f : active) {
      double t = f.progress(0);
      if (t <= 0 || t >= .96 || (clock + f.lane) % stride != 0) continue;
      Vec3d p = f.path.point(t);
      double twist = (clock + f.lane) * 2.4;
      world.addParticle(
          ParticleTypes.ELECTRIC_SPARK,
          p.x,
          p.y,
          p.z,
          .018 * Math.cos(twist),
          .008,
          .018 * Math.sin(twist));
    }
  }

  private static void render(WorldRenderContext ctx) {
    if (active.isEmpty() || world != ctx.world() || ctx.consumers() == null) return;
    var matrices = ctx.matrixStack();
    var camera = ctx.camera();
    var renderer = MinecraftClient.getInstance().getItemRenderer();
    for (var f : active) {
      double t = f.progress(ctx.tickDelta());
      if (t <= 0 || t >= 1) continue;
      Vec3d p = f.path.point(t).subtract(camera.getPos());
      float scale =
          (float) (.39 * Math.min(1, Math.min(t, 1 - t) * 6) * Math.min(1, p.length() * 1.5));
      matrices.push();
      matrices.translate(p.x, p.y, p.z);
      matrices.multiply(camera.getRotation());
      matrices.multiply(
          RotationAxis.POSITIVE_Y.rotationDegrees(
              (float) (180 + 28 * Math.sin(t * 6.28 + f.lane))));
      matrices.multiply(
          RotationAxis.POSITIVE_Z.rotationDegrees((float) (24 * Math.cos(t * 3.14 + f.lane))));
      matrices.scale(scale, scale, scale);
      renderer.renderItem(
          f.stack,
          ModelTransformationMode.FIXED,
          LightmapTextureManager.MAX_LIGHT_COORDINATE,
          OverlayTexture.DEFAULT_UV,
          matrices,
          ctx.consumers(),
          world,
          f.lane);
      matrices.pop();
    }
  }
}
