/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */

package net.dries007.tfc.common.blocks.devices;

import java.util.List;
import it.unimi.dsi.fastutil.objects.Object2IntArrayMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SupportType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import net.dries007.tfc.common.blockentities.BarrelBlockEntity;
import net.dries007.tfc.common.blockentities.TFCBlockEntities;
import net.dries007.tfc.common.blocks.ExtendedProperties;
import net.dries007.tfc.common.blocks.TFCBlockStateProperties;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.component.TFCComponents;
import net.dries007.tfc.common.component.block.BarrelComponent;
import net.dries007.tfc.common.component.item.ItemComponent;
import net.dries007.tfc.common.fluids.FluidHelpers;
import net.dries007.tfc.config.TFCConfig;
import net.dries007.tfc.util.Helpers;
import net.dries007.tfc.util.tooltip.Tooltips;

public class BarrelBlock extends SealableDeviceBlock
{
    public static void toggleSeal(Level level, BlockPos pos, BlockState state)
    {
        level.getBlockEntity(pos, TFCBlockEntities.BARREL.get()).ifPresent(barrel -> {
            final boolean previousSealed = state.getValue(SEALED);
            level.setBlockAndUpdate(pos, state.setValue(SEALED, !previousSealed));

            if (previousSealed)
            {
                barrel.onUnseal();
            }
            else
            {
                barrel.onSeal();
            }
        });
    }

    public static final VoxelShape SHAPE_Z = box(2, 0, 0, 14, 12, 16);
    public static final VoxelShape SHAPE_X = box(0, 0, 2, 16, 12, 14);
    public static final VoxelShape RACK_SHAPE = Shapes.or(
        box(0, 0, 0, 2, 16, 2),
        box(14, 0, 14, 16, 16, 16),
        box(14, 0, 0, 16, 16, 2),
        box(0, 0, 14, 2, 16, 16),
        box(0, 14, 0, 16, 16, 16)
    );
    public static final VoxelShape SHAPE_Z_RACK = Shapes.or(SHAPE_Z, RACK_SHAPE);
    public static final VoxelShape SHAPE_X_RACK = Shapes.or(SHAPE_X, RACK_SHAPE);

    // not down
    public static final EnumProperty<Direction> FACING = TFCBlockStateProperties.FACING_NOT_DOWN;
    public static final BooleanProperty RACK = TFCBlockStateProperties.RACK;

    public BarrelBlock(ExtendedProperties properties)
    {
        super(properties);
        registerDefaultState(getStateDefinition().any()
            .setValue(SEALED, false)
            .setValue(FACING, Direction.UP)
            .setValue(RACK, false)
            .setValue(POWERED, false));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        final BarrelBlockEntity barrel = level.getBlockEntity(pos, TFCBlockEntities.BARREL.get()).orElse(null);
        if (barrel != null)
        {
            if (stack.isEmpty() && player.isShiftKeyDown())
            {
                if (state.getValue(RACK) && level.getBlockState(pos.above()).isAir() && hitResult.getLocation().y - pos.getY() > 0.875f)
                {
                    ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(TFCBlocks.BARREL_RACK.get().asItem()));
                    level.setBlockAndUpdate(pos, state.setValue(RACK, false));
                }
                else
                {
                    toggleSeal(level, pos, state);
                }
                level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0f, 0.85f);
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
            else if (Helpers.isItem(stack, TFCBlocks.BARREL_RACK.get().asItem()) && state.getValue(FACING) != Direction.UP && !state.getValue(RACK))
            {
                if (!player.isCreative())
                {
                    stack.shrink(1);
                }
                level.setBlockAndUpdate(pos, state.setValue(RACK, true).setValue(FACING, player.getDirection().getOpposite()));
                Helpers.playPlaceSound(player, level, pos, state);
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
            else if (FluidHelpers.transferBetweenBlockEntityAndItem(stack, barrel, player, hand))
            {
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
            else if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer)
            {
                serverPlayer.openMenu(barrel, barrel.getBlockPos());
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player)
    {
        if (state.getValue(SEALED) && level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel && Helpers.isItem(player.getMainHandItem(), Tags.Items.RODS_WOODEN))
        {
            final IFluidHandler tank = barrel.getInventory();
            final float fill = (float) tank.getFluidInTank(0).getAmount() / tank.getTankCapacity(0);
            final int note = Mth.ceil(fill * 24); // note blocks are 0 -> 24
            level.playSeededSound(null, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, SoundEvents.NOTE_BLOCK_BASEDRUM, SoundSource.RECORDS, 3.0F, NoteBlock.getPitchFromNote(note), level.random.nextLong());
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        final BarrelComponent barrel = stack.getOrDefault(TFCComponents.BARREL, BarrelComponent.EMPTY);
        if (!barrel.isEmpty())
        {
            // Header line
            tooltip.add(Tooltips.contents());

            // Excess typically (almost always) will either be empty, or contain identical stacks (beyond the stack size of the original stack)
            // In order to neatly handle this, we bundle everything up first. Object2ArrayMap is useful because we (1) preserve iteration
            // order, and (2) works for the expected 0, 1, maybe 2 types of item. This will display, i.e. "154 x Mortar"
            //
            // Use `ItemComponent` as a key here to get proper equality behavior
            final Object2IntMap<ItemComponent> contents = new Object2IntArrayMap<>();
            for (ItemStack content : barrel.itemContent())
            {
                if (!content.isEmpty())
                {
                    contents.mergeInt(new ItemComponent(content.copyWithCount(1)), content.getCount(), Integer::sum);
                }
            }
            for (var entry : contents.object2IntEntrySet())
            {
                tooltip.add(Tooltips.countOfItem(entry.getKey().stack(), entry.getIntValue()));
            }
            if (!barrel.fluidContent().isEmpty())
            {
                tooltip.add(Tooltips.fluidUnitsOf(barrel.fluidContent()));
            }
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction facing, BlockState facingState, LevelAccessor level, BlockPos pos, BlockPos facingPos)
    {
        if (state.getValue(FACING).getAxis().isHorizontal() && facing == Direction.DOWN && !level.getBlockState(facingPos).isFaceSturdy(level, facingPos, Direction.UP, SupportType.CENTER))
        {
            return Blocks.AIR.defaultBlockState();
        }
        return state;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        BlockState state = super.getStateForPlacement(context);
        if (state != null)
        {
            Direction dir = context.getClickedFace();
            if (dir == Direction.DOWN)
            {
                dir = Direction.UP;
            }
            state = state.setValue(FACING, dir);

            final Level level = context.getLevel();
            final BlockPos pos = context.getClickedPos();

            // case of replacing a barrel rack block
            if (Helpers.isBlock(level.getBlockState(pos), TFCBlocks.BARREL_RACK.get()))
            {
                return state.setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(RACK, true);
            }

            // Require a supporting block below to be placing on.
            if (!level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP, SupportType.CENTER))
            {
                return null;
            }
        }
        return state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot)
    {
        final Direction direction = rot.rotate(state.getValue(FACING));
        return state.setValue(FACING, direction == Direction.DOWN ? Direction.UP: direction);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror)
    {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        final boolean rack = state.getValue(RACK);
        return switch (state.getValue(FACING).getAxis())
            {
                case X -> rack ? SHAPE_X_RACK : SHAPE_X;
                case Z -> rack ? SHAPE_Z_RACK : SHAPE_Z;
                case Y -> super.getShape(state, level, pos, context);
            };
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving)
    {
        if (!(Helpers.isBlock(state, newState.getBlock())) && state.getValue(RACK) && !(newState.getBlock() instanceof BarrelRackBlock) && !isMoving)
        {
            Helpers.spawnItem(level, pos, new ItemStack(TFCBlocks.BARREL_RACK.get()));
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        super.createBlockStateDefinition(builder.add(FACING, RACK));
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state)
    {
        return TFCConfig.SERVER.barrelEnableAutomation.get();
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos)
    {
        if (level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel)
        {
            final FluidStack tank = barrel.getInventory().getFluidInTank(0);
            if (!tank.isEmpty())
            {
                return Mth.clamp(tank.getAmount() * 15 / TFCConfig.SERVER.barrelCapacity.get(), 1, 15);
            }
        }
        return 0;
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid)
    {
        if (state.getValue(RACK))
        {
            // Replace with a barrel rack, and drop + destroy the barrel
            playerWillDestroy(level, pos, state, player);
            return level.setBlock(pos, TFCBlocks.BARREL_RACK.get().defaultBlockState(), level.isClientSide ? Block.UPDATE_ALL_IMMEDIATE : Block.UPDATE_ALL);
        }
        else
        {
            return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block blockIn, BlockPos fromPos, boolean isMoving)
    {
        if (TFCConfig.SERVER.barrelEnableRedstoneSeal.get() && level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel)
        {
            handleNeighborChanged(state, level, pos, barrel::onSeal, barrel::onUnseal);
        }
    }

    @Override
    public boolean isStackSealed(ItemStack stack)
    {
        return stack.has(TFCComponents.BARREL);
    }
}
