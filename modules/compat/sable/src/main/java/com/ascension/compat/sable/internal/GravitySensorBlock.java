package com.ascension.compat.sable.internal;

import com.mojang.serialization.MapCodec;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Gravity Sensor: a redstone plate, laid like a repeater, that knows how strongly ships are pulled down in the world it is in.
 *
 * <ul>
 *   <li>{@link Mode#READ}: gives the gravity itself, 15 on Earth and 0 in space.
 *   <li>{@link Mode#SCALE}: gives the signal that comes in behind it, made weaker as the gravity is weaker. Laid between a throttle lever and
 *       the thrusters that carry a ship, the same lever position carries it on every world, and in space they stop pushing it up.
 * </ul>
 * A click changes between the two; a click while sneaking sets the least that still comes out in the second (0 to 3), for a pilot who wants
 * to rise in space too.
 *
 * <p>The gravity is Sable's own number for the world ({@code dimension_physics} data), so a new planet needs nothing here. It is read when the
 * plate is laid, when its input changes and once after it is loaded, which is also what happens when a ship arrives in another world.
 */
public final class GravitySensorBlock extends DiodeBlock implements EntityBlock {

    public enum Mode implements StringRepresentable {
        READ, SCALE;

        @Override
        public String getSerializedName() {
            return this == READ ? "read" : "scale";
        }
    }

    public static final MapCodec<GravitySensorBlock> CODEC = simpleCodec(GravitySensorBlock::new);
    public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);
    /** How heavy the little weight on the plate hangs, for the eye only: 0 floats, 3 is Earth. */
    public static final IntegerProperty WEIGHT = IntegerProperty.create("weight", 0, 3);

    /** What Sable pulls with in a world that says nothing about it, which is Earth. */
    private static final double EARTH = 11.0;
    static final int HIGHEST_FLOOR = 3;
    private static final int DELAY_TICKS = 2;

    public GravitySensorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false)
                .setValue(MODE, Mode.READ).setValue(WEIGHT, 3));
    }

    /** Gravity here as a share of Earth's: 1 on Earth, 0 in space. */
    public static double gravity(Level level) {
        return DimensionPhysicsData.getGravity(level).length() / EARTH;
    }

    private int outputNow(Level level, BlockPos pos, BlockState state, int floor) {
        double gravity = gravity(level);
        return state.getValue(MODE) == Mode.READ ? GravitySignal.scaled(15, gravity, 0) : GravitySignal.scaled(getInputSignal(level, pos, state), gravity, floor);
    }

    void refresh(Level level, BlockPos pos, BlockState state) {
        if (!(level.getBlockEntity(pos) instanceof GravitySensorBlockEntity sensor)) {
            return;
        }
        int output = outputNow(level, pos, state, sensor.floor());
        BlockState next = state.setValue(POWERED, output > 0).setValue(WEIGHT, Math.min(3, (int) Math.ceil(gravity(level) * 3.0)));
        if (output == sensor.output() && next == state) {
            return;
        }
        sensor.setOutput(output);
        if (next != state) {
            level.setBlock(pos, next, Block.UPDATE_CLIENTS);
        }
        updateNeighborsInFront(level, pos, next);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getAbilities().mayBuild) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof GravitySensorBlockEntity sensor)) {
            return InteractionResult.SUCCESS;
        }
        BlockState next = state;
        if (player.isSecondaryUseActive() && state.getValue(MODE) == Mode.SCALE) {
            sensor.setFloor((sensor.floor() + 1) % (HIGHEST_FLOOR + 1));
            player.displayClientMessage(Component.translatable(getDescriptionId() + ".floor", sensor.floor()), true);
        } else {
            next = state.cycle(MODE);
            level.setBlock(pos, next, Block.UPDATE_CLIENTS);
            player.displayClientMessage(Component.translatable(getDescriptionId() + "." + next.getValue(MODE).getSerializedName(),
                    GravitySignal.scaled(15, gravity(level), 0)), true);
        }
        level.playSound(null, pos, SoundEvents.COMPARATOR_CLICK, SoundSource.BLOCKS, 0.3F, next.getValue(MODE) == Mode.SCALE ? 0.55F : 0.5F);
        refresh(level, pos, next);
        return InteractionResult.CONSUME;
    }

    /** A block that is moved (a ship put together, or carried to another world) skips this in {@link DiodeBlock}, and would leave its memory behind. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        super.onRemove(state, level, pos, next, moved);
        if (!next.is(this)) {
            level.removeBlockEntity(pos);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        refresh(level, pos, state);
    }

    @Override
    protected void checkTickOnNeighbor(Level level, BlockPos pos, BlockState state) {
        if (!level.getBlockTicks().willTickThisTick(pos, this)) {
            level.scheduleTick(pos, this, DELAY_TICKS);
        }
    }

    @Override
    protected boolean shouldTurnOn(Level level, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    protected int getOutputSignal(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof GravitySensorBlockEntity sensor ? sensor.output() : 0;
    }

    @Override
    protected int getDelay(BlockState state) {
        return DELAY_TICKS;
    }

    @Override
    protected MapCodec<? extends DiodeBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED, MODE, WEIGHT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GravitySensorBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != SableContent.GRAVITY_SENSOR_ENTITY.get()
                ? null : (BlockEntityTicker<T>) (BlockEntityTicker<GravitySensorBlockEntity>) GravitySensorBlockEntity::serverTick;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        for (int i = 1; i <= 3; i++) {
            lines.add(Component.translatable(getDescriptionId() + ".tooltip" + i).withStyle(ChatFormatting.GRAY));
        }
    }
}
