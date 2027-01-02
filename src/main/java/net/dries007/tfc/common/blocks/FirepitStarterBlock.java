/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */

package net.dries007.tfc.common.blocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.blockentities.FirepitStarterBlockEntity;
import net.dries007.tfc.common.blockentities.LogPileBlockEntity;
import net.dries007.tfc.common.blocks.devices.DeviceBlock;
import net.dries007.tfc.common.blocks.devices.LogPileBlock;
import net.dries007.tfc.util.Helpers;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

public class FirepitStarterBlock extends DeviceBlock implements IForgeBlockExtension, EntityBlockExtension
{
    public static final EnumProperty<Direction.Axis> AXIS = HORIZONTAL_AXIS;
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty COUNT = TFCBlockStateProperties.COUNT_1_6;
    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 4, 15);

    public FirepitStarterBlock(ExtendedProperties properties)
    {
        super(properties, InventoryRemoveBehavior.DROP);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection()).setValue(AXIS, context.getHorizontalDirection().getAxis()).setValue(COUNT, 1);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        super.createBlockStateDefinition(builder.add(FACING).add(AXIS).add(COUNT));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        BlockState blockstate = level.getBlockState(pos.below());
        return Block.isFaceFull(blockstate.getCollisionShape(level, pos.below()), Direction.UP) || blockstate.getBlock() instanceof LogPileBlock;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        // intercept igniters
        if (Helpers.isItem(stack, Tags.Items.TOOLS_IGNITER))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.getBlockEntity(pos) instanceof FirepitStarterBlockEntity firepitStarter)
        {
            if (Helpers.isItem(stack.getItem(), TFCTags.Items.STONES_LOOSE) && state.getValue(COUNT) < 3)
            {
                if (Helpers.insertOne(firepitStarter, stack))
                {
                    Helpers.playPlaceSound(null, level, pos, SoundType.STONE);
                    if (!player.isCreative())
                    {
                        stack.shrink(1);
                    }
                    firepitStarter.setAndUpdateSlots(-1);
                }
            }
            else if (Helpers.isItem(stack.getItem(), TFCTags.Items.FIREPIT_STICKS) && state.getValue(COUNT) < 6)
            {
                if (Helpers.insertOne(firepitStarter, stack))
                {
                    Helpers.playPlaceSound(null, level, pos, state);
                    if (!player.isCreative())
                    {
                        stack.shrink(1);
                    }
                    firepitStarter.setAndUpdateSlots(-1);
                }
            }
            else if (stack.isEmpty())
            {
                // first extract stones, then sticks, then transform back into a log pile when the sticks are gone
                for (int i = FirepitStarterBlockEntity.SLOTS - 1; i > 0; i--)
                {
                    ItemStack slotStack = firepitStarter.getInventory().getStackInSlot(i);

                    if (!slotStack.isEmpty())
                    {
                        ItemHandlerHelper.giveItemToPlayer(player, slotStack.split(1));
                        firepitStarter.setAndUpdateSlots(-1);
                        break;
                    }
                }
                if (firepitStarter.count() == 0 && !level.isClientSide)
                {
                    ItemStack logStack = firepitStarter.getInventory().getStackInSlot(0).copyAndClear();
                    final BlockState newState = Helpers.copyProperties(TFCBlocks.LOG_PILE.get().defaultBlockState(), state);
                    level.setBlock(pos, newState, 3);
                    final BlockEntity newEntity = level.getBlockEntity(pos);

                    if (newEntity instanceof LogPileBlockEntity logpile)
                    {
                        Helpers.insertOne(logpile, logStack);
                        logStack.shrink(1);
                    }
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

}
