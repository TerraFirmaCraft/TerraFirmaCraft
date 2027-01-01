/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */

package net.dries007.tfc.network;

import java.util.Optional;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.blockentities.PlacedItemBlockEntity;
import net.dries007.tfc.common.blockentities.TFCBlockEntities;
import net.dries007.tfc.common.blocks.TFCBlockStateProperties;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.devices.LogPileBlock;
import net.dries007.tfc.common.blocks.devices.PlacedItemBlock;
import net.dries007.tfc.config.ConvertPlacedItemBehavior;
import net.dries007.tfc.config.TFCConfig;
import net.dries007.tfc.util.Helpers;

public enum PlaceBlockSpecialPacket implements CustomPacketPayload
{
    PACKET;

    public static final CustomPacketPayload.Type<PlaceBlockSpecialPacket> TYPE = PacketHandler.type("place_block");
    public static final StreamCodec<ByteBuf, PlaceBlockSpecialPacket> CODEC = StreamCodec.unit(PACKET);

    @Override
    public Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }

    void handle(@Nullable ServerPlayer player)
    {
        if (player != null && TFCConfig.SERVER.enablePlacingItems.get() && player.mayBuild())
        {
            final Level level = player.level();
            final HitResult rayTrace = player.pick(5.0F, 1.0F, false);
            if (rayTrace instanceof final BlockHitResult blockResult)
            {
                // We must be targeting the top face of a block, otherwise we deny placement
                final BlockPos pos = blockResult.getBlockPos();
                final BlockPos above = pos.above();
                InteractionHand hand = player.getMainHandItem().isEmpty() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                final ItemStack stack = player.getItemInHand(hand);
                final BlockState state = level.getBlockState(pos);

                // for extraction (if both stacks are empty then we do extraction)
                if (stack.isEmpty())
                {
                    hand = InteractionHand.MAIN_HAND;
                }

                if (ConvertPlacedItemBehavior.useV() && tryInteractWithStorageBlock(level, player, state, pos, stack))
                {
                    player.swing(hand, true);
                    return;
                }

                // First, check if we are targeting a placed item, or the bottom of a shelf (which can contain placed items). We ensure we only
                // catch the bottom shelf check here by ensuring our hit Y is below half of the block
                @Nullable PlacedItemBlockEntity placedItem = level.getBlockEntity(pos, TFCBlockEntities.PLACED_ITEM.get())
                    .or(() -> blockResult.getLocation().y() - blockResult.getBlockPos().getY() < 0.5f
                        ? level.getBlockEntity(pos, TFCBlockEntities.SHELF.get())
                        : Optional.empty())
                    .orElse(null);
                if (placedItem != null)
                {
                    // If successful, then interact with the existing placed item
                    placedItem.onRightClick(player, stack, blockResult);
                    player.swing(hand, true);
                }

                // Otherwise, if we're not interacting with an existing placed item, we must be placing a new stack
                // The block we clicked on must be a solid surface (which includes shelves), and the block above must be empty.
                else if (!stack.isEmpty() && level.isEmptyBlock(above))
                {
                    // first try to place the storage block
                    if (ConvertPlacedItemBehavior.useV() &&
                        state.isFaceSturdy(level, pos, Direction.UP) &&
                        tryPlaceStorageBlock(level, player, pos, above, stack))
                    {
                        player.swing(hand, true);
                        return;
                    }


                    // Try and place a block on top of the surface that we clicked.
                    final BlockState toPlace = PlacedItemBlock.updateStateValues(level, pos, TFCBlocks.PLACED_ITEM.get().defaultBlockState());
                    if (PlacedItemBlock.isSlotSupported(toPlace, blockResult))
                    {
                        level.setBlockAndUpdate(above, toPlace);
                        level.getBlockEntity(above, TFCBlockEntities.PLACED_ITEM.get()).ifPresent(e -> e.insertItem(player, stack, blockResult));
                        player.swing(hand, true);
                    }
                }
            }
        }
    }

    static boolean tryInteractWithStorageBlock(Level level, ServerPlayer player, BlockState state, BlockPos pos, ItemStack stack)
    {
        if (state.is(TFCBlocks.LOG_PILE.get()))
        {
            // insert
            if (stack.is(TFCTags.Items.FIREPIT_LOGS))
            {
                level.getBlockEntity(pos, TFCBlockEntities.LOG_PILE.get()).ifPresent(logPileBE -> {
                        if (LogPileBlock.insertAndPushUp(stack, state, level, pos, logPileBE, false))
                        {
                            Helpers.playPlaceSound(null, level, pos, state);
                            logPileBE.setAndUpdateSlots(-1);
                        }
                    }
                );
                return true;
            }
            else if (stack.isEmpty())
            {
                LogPileBlock.extractFromTop(level, pos, player, false);
                return true;
            }
        }
        else if (state.is(TFCBlocks.DOUBLE_INGOT_PILE.get()) || state.is(TFCBlocks.INGOT_PILE.get()))
        {
            final boolean isDouble = state.is(TFCBlocks.DOUBLE_INGOT_PILE.get());
            final int count = isDouble ? state.getValue(TFCBlockStateProperties.COUNT_1_36) : state.getValue(TFCBlockStateProperties.COUNT_1_64);

            final ItemStack insertStack = stack.copyWithCount(1);

            if (stack.is(Tags.Items.INGOTS) || stack.is(TFCTags.Items.DOUBLE_INGOTS))
            {
                if ((stack.is(Tags.Items.INGOTS) && isDouble) || (stack.is(TFCTags.Items.DOUBLE_INGOTS) && !isDouble))
                {
                    return false;
                }
                // skip if full for now
                if (!(state.getValue((isDouble ? TFCBlockStateProperties.COUNT_1_36 : TFCBlockStateProperties.COUNT_1_64)) == (isDouble ? 36 : 64)))
                {
                    level.setBlock(pos, state.setValue((isDouble ? TFCBlockStateProperties.COUNT_1_36 : TFCBlockStateProperties.COUNT_1_64), count + 1), Block.UPDATE_CLIENTS);
                    level.getBlockEntity(pos, TFCBlockEntities.INGOT_PILE.get()).ifPresent(pile -> pile.addIngot(insertStack));

                    // todo: ingot piles don't have a method for insert + push up like logpiles do, so uh... use rmb for that for now until I fix the damn things

                    Helpers.playPlaceSound(null, level, pos, state);
                    if (!player.isCreative())
                    {
                        stack.shrink(1);
                    }

                    return true;
                }
            }
            else if (stack.isEmpty())
            {
                level.getBlockEntity(pos, TFCBlockEntities.INGOT_PILE.get()).ifPresent(pile -> {
                    final ItemStack ingotStack = pile.removeIngot();
                    if (!player.isCreative())
                    {
                        ItemHandlerHelper.giveItemToPlayer(player, ingotStack);
                    }

                    if (state.getValue((isDouble ? TFCBlockStateProperties.COUNT_1_36 : TFCBlockStateProperties.COUNT_1_64)) == 1)
                    {
                        level.removeBlock(pos, false);
                    }
                    else
                    {
                        level.setBlock(pos, state.setValue((isDouble ? TFCBlockStateProperties.COUNT_1_36 : TFCBlockStateProperties.COUNT_1_64), count - 1), Block.UPDATE_CLIENTS);
                    }
                });

                return true;
            }
        }
        return false;
    }

    static boolean tryPlaceStorageBlock(Level level, ServerPlayer player, BlockPos pos, BlockPos above, ItemStack stack)
    {
        final Direction direction = player.getDirection();
        if (stack.is(TFCTags.Items.FIREPIT_LOGS))
        {
            final BlockState state = TFCBlocks.LOG_PILE.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, direction.getAxis());
            level.setBlockAndUpdate(above, state);
            level.getBlockEntity(above, TFCBlockEntities.LOG_PILE.get()).ifPresent(logPileBE -> {
                    if (Helpers.insertOne(logPileBE, stack))
                    {
                        Helpers.playPlaceSound(null, level, pos, state);
                        if (!player.isCreative())
                        {
                            stack.shrink(1);
                        }
                        logPileBE.setAndUpdateSlots(-1);
                    }
                }
            );
            return true;
        }
        else if (stack.is(Tags.Items.INGOTS))
        {
            final ItemStack insertStack = stack.copyWithCount(1);
            final BlockState state = TFCBlocks.INGOT_PILE.get().defaultBlockState();
            level.setBlockAndUpdate(above, state);
            level.getBlockEntity(above, TFCBlockEntities.INGOT_PILE.get()).ifPresent(pile -> pile.addIngot(insertStack));

            Helpers.playPlaceSound(null, level, pos, state);
            if (!player.isCreative())
            {
                stack.shrink(1);
            }

            return true;
        }
        else if (stack.is(TFCTags.Items.DOUBLE_INGOTS))
        {
            final ItemStack insertStack = stack.copyWithCount(1);
            final BlockState state = TFCBlocks.DOUBLE_INGOT_PILE.get().defaultBlockState();
            level.setBlockAndUpdate(above, state);
            level.getBlockEntity(above, TFCBlockEntities.INGOT_PILE.get()).ifPresent(pile -> pile.addIngot(insertStack));

            Helpers.playPlaceSound(null, level, pos, state);
            if (!player.isCreative())
            {
                stack.shrink(1);
            }
            return true;
        }

        return false;
    }
}
