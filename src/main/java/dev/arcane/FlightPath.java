package dev.arcane;

import java.util.function.Predicate;
import net.minecraft.util.math.*;

/** A quadratic arc with zero velocity at both ends. Plan once, never per frame. */
record FlightPath(Vec3d from, Vec3d to, Vec3d bend) {
  Vec3d point(double progress) {
    double t = MathHelper.clamp(progress, 0, 1);
    t = t * t * (3 - 2 * t);
    return sample(t);
  }

  private Vec3d sample(double t) {
    return from.lerp(to, t).add(bend.multiply(4 * t * (1 - t)));
  }

  static FlightPath plan(Vec3d from, Vec3d to, int lane, Predicate<BlockPos> blocked) {
    Vec3d diff = to.subtract(from);
    double length = diff.length();
    Vec3d side =
        diff.horizontalLength() < .01
            ? new Vec3d(1, 0, 0)
            : new Vec3d(-diff.z, 0, diff.x).normalize();
    double height = Math.min(3, .52 + .16 * length) + (lane % 3) * .12;
    double sweep = (.16 + (lane % 5) * .105) * (lane % 2 == 0 ? 1 : -1);
    var direct = new FlightPath(from, to, side.multiply(sweep).add(0, height, 0));
    if (direct.clear(blocked)) return direct;
    // Prefer shallow paths under a ceiling, then fan around columns or over a wall.
    for (double[] turn :
        new double[][] {
          {0, .18},
          {1.25, .38},
          {-1.25, .38},
          {0, height + 1.6},
          {2.6, .65},
          {-2.6, .65},
          {0, -1.25}
        }) {
      var path = new FlightPath(from, to, side.multiply(turn[0]).add(0, turn[1], 0));
      if (path.clear(blocked)) return path;
    }
    return direct;
  }

  private boolean clear(Predicate<BlockPos> blocked) {
    BlockPos a = BlockPos.ofFloored(from), b = BlockPos.ofFloored(to), previous = a;
    int steps = Math.min(256, (int) Math.ceil(3 * (from.distanceTo(to) + bend.length() * 2)));
    for (int i = 1; i < steps; i++) {
      var pos = BlockPos.ofFloored(sample((double) i / steps));
      if (pos.equals(previous)) continue;
      if (!pos.equals(a) && !pos.equals(b) && blocked.test(pos)) return false;
      previous = pos;
    }
    return true;
  }
}
