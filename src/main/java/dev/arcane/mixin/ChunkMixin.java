package dev.arcane.mixin;

import dev.arcane.Links;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldChunk.class)
abstract class ChunkMixin {
  @Inject(method = "setBlockState", at = @At("RETURN"))
  private void arcane$invalidate(
      BlockPos pos, BlockState next, boolean moved, CallbackInfoReturnable<BlockState> result) {
    var old = result.getReturnValue();
    if (old != null
        && old.hasBlockEntity()
        && ((WorldChunk) (Object) this).getWorld() instanceof ServerWorld world)
      Links.replaced(world, pos, old, next);
  }
}
