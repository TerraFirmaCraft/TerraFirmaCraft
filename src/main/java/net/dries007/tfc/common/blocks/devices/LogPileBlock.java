/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */

package net.dries007.tfc.common.blocks.devices;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.blockentities.FirepitStarterBlockEntity;
import net.dries007.tfc.common.blockentities.LogPileBlockEntity;
import net.dries007.tfc.common.blockentities.TFCBlockEntities;
import net.dries007.tfc.common.blocks.EntityBlockExtension;
import net.dries007.tfc.common.blocks.ExtendedProperties;
import net.dries007.tfc.common.blocks.FirepitStarterBlock;
import net.dries007.tfc.common.blocks.IForgeBlockExtension;
import net.dries007.tfc.common.blocks.TFCBlockStateProperties;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.util.Helpers;
import net.dries007.tfc.util.calendar.Calendars;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

public class LogPileBlock extends DeviceBlock implements IForgeBlockExtension, EntityBlockExtension
{
    public static final EnumProperty<Direction.Axis> AXIS = HORIZONTAL_AXIS;

    public static final IntegerProperty COUNT = TFCBlockStateProperties.COUNT_1_16;
    private static final VoxelShape SHAPE_1 = box(1, 0, 1, 15, 4, 15);
    private static final VoxelShape[][] SHAPES_BY_DIR_BY_COUNT = Util.make(new VoxelShape[2][16], shapes -> {
        double[][] box2ByCount = new double[16][6];
        double[][] box1ByCount = new double[16][6];
        int layer;
        int row;
        for (int i = 0; i < 16; i++)
        {
            layer = i / 4;
            row = i % 4 + 1;
            box2ByCount[i] = new double[] {0, 4 * layer, 0, 16, 4 * layer + 4, 4 * row};
            box1ByCount[i] = new double[] {0, 0, 0, 16, 4 * (layer), 16};
        }

        for (int dir = 0; dir < 2; dir++)
        {
            Direction direction = Direction.SOUTH;
            if (dir == 1)
            {
                direction = Direction.EAST;
            }

            for (int count = 0; count < 16; count++)
            {
                VoxelShape box1 = Helpers.rotateShape(direction, box1ByCount[count][0], box1ByCount[count][1], box1ByCount[count][2], box1ByCount[count][3], box1ByCount[count][4], box1ByCount[count][5]);
                VoxelShape box2 = Helpers.rotateShape(direction, box2ByCount[count][0], box2ByCount[count][1], box2ByCount[count][2], box2ByCount[count][3], box2ByCount[count][4], box2ByCount[count][5]);
                shapes[dir][count] = Shapes.or(box1, box2);
            }
        }
    });

    private static final VoxelShape[][] BASED_SHAPES_BY_DIR_BY_COUNT = Util.make(new VoxelShape[2][3], shapes -> {
        final VoxelShape baseBox = Block.box(0.25, 0, 0.25, 15.75, 1, 15.75);
        for (int i = 0; i < 3; i++)
        {
            for (int dir = 0; dir < 2; dir++)
            {
                shapes[dir][i] = Shapes.or(baseBox, SHAPES_BY_DIR_BY_COUNT[dir][i]);
            }
        }
    });

    public LogPileBlock(ExtendedProperties properties)
    {
        super(properties, InventoryRemoveBehavior.DROP);
        registerDefaultState(getStateDefinition().any().setValue(AXIS, Direction.Axis.X).setValue(COUNT, 1));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        BurningLogPileBlock.lightLogPile(level, pos);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getAxis()).setValue(COUNT, 1);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        super.createBlockStateDefinition(builder.add(AXIS).add(COUNT));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction facing, BlockState facingState, LevelAccessor levelAccess, BlockPos currentPos, BlockPos facingPos)
    {
        if (!levelAccess.isClientSide() && levelAccess instanceof Level level)
        {
            if ((facing == Direction.DOWN && !facingState.isFaceSturdy(levelAccess, facingPos, Direction.UP)) && !(facingState.getBlock() instanceof LogPileBlock))
            {
                return Blocks.AIR.defaultBlockState();
            }
            if (Helpers.isBlock(facingState, BlockTags.FIRE))
            {
                BurningLogPileBlock.lightLogPile(level, currentPos);
            }
        }
        return super.updateShape(state, facing, facingState, levelAccess, currentPos, facingPos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (!player.isShiftKeyDown() && level.getBlockEntity(pos) instanceof LogPileBlockEntity logPile)
        {
            if (Helpers.isItem(stack.getItem(), TFCTags.Items.LOG_PILE_LOGS))
            {
                insertAndPushUp(stack, state, level, pos, logPile, false);
            }

            // convert logpile block into firepit starter

            else if (Helpers.isItem(stack.getItem(), TFCTags.Items.STONES_LOOSE))
            {
                if (!level.isClientSide)
                {
                    if (logPile.logCount() == 1)
                    {
                        ItemStack logStack = logPile.getInventory().extractItem(0, 1, false);
                        Direction hitDir = hitResult.getDirection();
                        Direction facing = hitDir.getAxis() == Direction.Axis.Y ? player.getDirection().getOpposite() : hitDir;
                        final BlockState newState = Helpers.copyProperties(TFCBlocks.FIREPIT_STARTER.get().defaultBlockState(), state).setValue(TFCBlockStateProperties.COUNT_1_6, 1).setValue(FirepitStarterBlock.FACING, facing);
                        level.setBlock(pos, newState, 3);
                        final BlockEntity newEntity = level.getBlockEntity(pos);

                        if (newEntity instanceof FirepitStarterBlockEntity firepitStarter)
                        {
                            if (Helpers.insertOne(firepitStarter, logStack))
                            {
                                if (!player.isCreative())
                                {
                                    logStack.shrink(1);
                                }
                            }
                            if (Helpers.insertOne(firepitStarter, stack))
                            {
                                if (!player.isCreative())
                                {
                                    stack.shrink(1);
                                }
                            }
                        }
                        Helpers.playPlaceSound(null, level, pos, newState);

                    }
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide);

            }
            else if (stack.isEmpty())
            {
                extractFromTop(level, pos, player, false);
            }
            long currentTick = Calendars.get().getTicks();

            extractFromTop(level, pos, player, !logPile.isLastClickPlacement() && logPile.checkDoubleClick(currentTick));
            logPile.setLastClickTick(currentTick);
            logPile.setLastClickPlacement(false);

            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    public static void extractFromTop(Level level, BlockPos pos, Player player, boolean all)
    {
        if (level.getBlockState(pos.above()).is(TFCBlocks.LOG_PILE.get()))
        {
            extractFromTop(level, pos.above(), player, all);
        }
        else if (level.getBlockEntity(pos) instanceof LogPileBlockEntity logPile)
        {
            for (int i = 0; i < LogPileBlockEntity.SLOTS; i++)
            {
                ItemStack slotStack = logPile.getInventory().getStackInSlot(i);
                if (!slotStack.isEmpty())
                {
                    ItemHandlerHelper.giveItemToPlayer(player, slotStack.split(1));
                    logPile.setAndUpdateSlots(-1);
                    if (!all)
                    {
                        break;
                    }
                }
            }
        }
    }

    public static void insertAndPushUp(ItemStack stack, BlockState state, Level level, BlockPos pos, LogPileBlockEntity logPile, boolean all)
    {
        // Insert into the pile clicked on, and return if only adding a single log
        if (dumbInsert(stack, state, level, pos, logPile, all) && !all)
        {
            return;
        }
        final BlockPos abovePos = pos.above();
        if (level.getBlockState(abovePos).isAir() && logPile.logCount() == LogPileBlockEntity.SLOTS && !stack.isEmpty())
        {
            level.setBlockAndUpdate(abovePos, TFCBlocks.LOG_PILE.get().defaultBlockState().setValue(HORIZONTAL_AXIS, state.getValue(HORIZONTAL_AXIS)));
            if (level.getBlockEntity(abovePos) instanceof LogPileBlockEntity pileAbove)
            {
                BlockState stateAbove = level.getBlockState(abovePos);
                if (dumbInsert(stack, stateAbove, level, abovePos, pileAbove, all))
                {
                    return;
                }
                else
                {
                    level.removeBlock(abovePos, false);
                }
            }
        }
        if (level.getBlockState(abovePos).getBlock() instanceof LogPileBlock && logPile.logCount() == LogPileBlockEntity.SLOTS && level.getBlockEntity(abovePos) instanceof LogPileBlockEntity pileAbove)
        {
            BlockState stateAbove = level.getBlockState(abovePos);
            LogPileBlock.insertAndPushUp(stack, stateAbove, level, abovePos, pileAbove, all);
        }
    }

    private static boolean dumbInsert(ItemStack stack, BlockState state, Level level, BlockPos pos, LogPileBlockEntity logPile, boolean all)
    {
        if (all)
        {
            ItemStack insertStack = stack.copy();
            insertStack = Helpers.insertAllSlots(logPile.getInventory(), insertStack);
            if (insertStack.getCount() < stack.getCount()) // Some logs were inserted
            {
                Helpers.playPlaceSound(null, level, pos, SoundType.WOOD);
                stack.setCount(insertStack.getCount()); // modify original stack
                logPile.setAndUpdateSlots(-1);
                return true;
            }
        }
        else if (Helpers.insertOne(logPile, stack))
        {
            Helpers.playPlaceSound(null, level, pos, state);
            stack.shrink(1);
            logPile.setAndUpdateSlots(-1);
            return true;
        }
        return false;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player)
    {
        return level.getBlockEntity(pos, TFCBlockEntities.LOG_PILE.get())
            .map(pile -> {
                for (int i = 0; i < pile.getInventory().getSlots(); i++)
                {
                    final ItemStack stack = pile.getInventory().getStackInSlot(i);
                    if (!stack.isEmpty())
                    {
                        return stack.copy();
                    }
                }
                return ItemStack.EMPTY;
            }).orElse(ItemStack.EMPTY);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        BlockState blockstate = level.getBlockState(pos.below());
        return Block.isFaceFull(blockstate.getCollisionShape(level, pos.below()), Direction.UP) || blockstate.getBlock() instanceof LogPileBlock;
    }

    public static VoxelShape getShapeByDirByCount(Direction.Axis axis, int count, boolean based)
    {
        if (count == 1)
        {
            return SHAPE_1;
        }
        count--;
        if (axis == Direction.Axis.X)
        {
            return BASED_SHAPES_BY_DIR_BY_COUNT[dir][i];
        }
        return SHAPES_BY_DIR_BY_COUNT[dir][i];
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return getShapeByDirByCount(state.getValue(AXIS), state.getValue(COUNT), true);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return getShapeByDirByCount(state.getValue(AXIS), state.getValue(COUNT), false);
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return getShapeByDirByCount(state.getValue(AXIS), state.getValue(COUNT), false);
    }
}
