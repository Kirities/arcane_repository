package dev.arcane;

import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.*;
import net.minecraft.block.entity.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.*;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.Properties;
import net.minecraft.util.*;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

public class Arcane implements ModInitializer {
  static final Identifier ID = new Identifier("arcane_repository", "desk");
  static final Desk DESK = new Desk();
  static BlockEntityType<State> type;
  static Rules rules;
  static final Item QUILL =
      new Item(new Item.Settings().maxCount(1)) {
        @Override
        public boolean hasGlint(ItemStack stack) {
          return true;
        }

        @Override
        public void appendTooltip(
            ItemStack stack,
            World world,
            List<net.minecraft.text.Text> tooltip,
            net.minecraft.client.item.TooltipContext context) {
          for (String key : List.of("start", "area", "legend"))
            tooltip.add(
                net.minecraft.text.Text.translatable("ar." + key).formatted(Formatting.AQUA));
        }
      };

  public void onInitialize() {
    rules = Rules.load(false, Rules.class);
    Registry.register(Registries.BLOCK, ID, DESK);
    Registry.register(Registries.ITEM, ID, new BlockItem(DESK, new Item.Settings()));
    ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL)
        .register(entries -> entries.addAfter(Items.LECTERN, DESK));
    type =
        Registry.register(
            Registries.BLOCK_ENTITY_TYPE,
            ID,
            FabricBlockEntityTypeBuilder.create(State::new, DESK).build());
    Registry.register(Registries.ITEM, new Identifier("arcane_repository", "binding_quill"), QUILL);
    ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> entries.add(QUILL));
    Sessions.init();
    Quill.init();
    UseBlockCallback.EVENT.register(
        (p, w, h, hit) -> {
          if (p.getStackInHand(h).isOf(QUILL)) {
            if (!w.isClient)
              Quill.use((net.minecraft.server.network.ServerPlayerEntity) p, hit.getBlockPos());
            return ActionResult.success(w.isClient);
          }
          if (p.isSneaking() && w.getBlockState(hit.getBlockPos()).isOf(DESK))
            return DESK.onUse(w.getBlockState(hit.getBlockPos()), w, hit.getBlockPos(), p, h, hit);
          return ActionResult.PASS;
        });
  }

  static class Desk extends Block implements BlockEntityProvider {
    Desk() {
      super(Settings.copy(Blocks.DARK_OAK_PLANKS).nonOpaque().strength(2.5f).luminance(s -> 5));
      // The model's ribbon is at +Z. Keep pre-facing saves visually unchanged.
      setDefaultState(getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.SOUTH));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
      builder.add(Properties.HORIZONTAL_FACING);
    }

    @Override
    public BlockState getPlacementState(ItemPlacementContext context) {
      return getDefaultState()
          .with(Properties.HORIZONTAL_FACING, context.getHorizontalPlayerFacing().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, BlockRotation rotation) {
      return state.with(
          Properties.HORIZONTAL_FACING, rotation.rotate(state.get(Properties.HORIZONTAL_FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, BlockMirror mirror) {
      return rotate(state, mirror.getRotation(state.get(Properties.HORIZONTAL_FACING)));
    }

    public BlockEntity createBlockEntity(BlockPos p, BlockState s) {
      return new State(p, s);
    }

    public ActionResult onUse(
        BlockState s, World w, BlockPos pos, PlayerEntity p, Hand h, BlockHitResult hit) {
      if (p.isSneaking() && p.getStackInHand(h).isOf(Items.STICK)) {
        if (p.isSpectator() || !p.getAbilities().allowModifyWorld || !w.canPlayerModifyAt(p, pos))
          return ActionResult.FAIL;
        if (!w.isClient)
          w.setBlockState(pos, rotate(s, BlockRotation.CLOCKWISE_90), Block.NOTIFY_ALL);
        return ActionResult.success(w.isClient);
      }
      if (!w.isClient && w.getBlockEntity(pos) instanceof State desk)
        Sessions.open((net.minecraft.server.network.ServerPlayerEntity) p, desk, p.isSneaking());
      return ActionResult.success(w.isClient);
    }

    public void randomDisplayTick(BlockState s, World w, BlockPos p, Random r) {
      if (Rules.fx && r.nextInt(6) == 0)
        w.addParticle(
            ParticleTypes.END_ROD,
            p.getX() + .25 + r.nextDouble() * .5,
            p.getY() + 1.04,
            p.getZ() + .5,
            0,
            .012,
            0);
    }
  }

  static class State extends BlockEntity {
    int flags = 1;
    boolean legacy;
    final Set<Long> skipped = new TreeSet<>();

    boolean auto() {
      return !legacy && (flags & 8) != 0;
    }

    boolean smart = true; // Preserve the legacy save field for downgrades only.
    final Set<Long> excluded = new TreeSet<>();

    State(BlockPos p, BlockState s) {
      super(type, p, s);
    }

    protected void writeNbt(NbtCompound n) {
      super.writeNbt(n);
      n.putInt("Types", flags);
      n.putBoolean("Legacy", legacy);
      n.putLongArray("Skipped", skipped.stream().mapToLong(Long::longValue).toArray());
      n.putBoolean("Smart", smart);
      n.putLongArray("Excluded", excluded.stream().mapToLong(Long::longValue).toArray());
    }

    public void readNbt(NbtCompound n) {
      super.readNbt(n);
      legacy = !n.contains("Types") || n.getBoolean("Legacy");
      flags = legacy ? 1 : n.getInt("Types") & 15;
      skipped.clear();
      for (long key : n.getLongArray("Skipped")) skipped.add(key);
      smart = n.getBoolean("Smart");
      excluded.clear();
      for (long l : n.getLongArray("Excluded")) excluded.add(l);
    }
  }
}
