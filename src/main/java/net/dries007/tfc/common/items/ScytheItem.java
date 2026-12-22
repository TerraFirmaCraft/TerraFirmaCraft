/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */

package net.dries007.tfc.common.items;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.blocks.TFCBlockStateProperties;
import net.dries007.tfc.common.blocks.crop.DoubleCropBlock;
import net.dries007.tfc.common.blocks.plant.ITallPlant;
import net.dries007.tfc.common.blocks.plant.TFCTallGrassBlock;

public class ScytheItem extends ToolItem implements CreativeMiningTool
{
    public ScytheItem(Tier tier, Properties properties)
    {
        super(tier, TFCTags.Blocks.MINEABLE_WITH_SCYTHE, properties);
    }

    @Override
    public void mineBlockInCreative(ItemStack stack, Level level, BlockState state, BlockPos pos, Player player)
    {
        doScytheMining(stack, level, state, pos, player);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos origin, LivingEntity entity)
    {
        doScytheMining(stack, level, state, origin, entity);
        return super.mineBlock(stack, level, state, origin, entity);
    }

    private void doScytheMining(ItemStack stack, Level level, BlockState state, BlockPos origin, LivingEntity entity)
    {
        if (entity instanceof ServerPlayer player)
        {
            final BlockPos skipPos = isLowerHalfOfPlant(state) ? origin.above() : null;
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-1, -1, -1), origin.offset(1, 1, 1)))
            {
                final BlockState stateAt = level.getBlockState(pos);
                if (!pos.equals(origin) && !pos.equals(skipPos) && isCorrectToolForDrops(stack, stateAt))
                {
                    if (stateAt.getBlock() instanceof TFCTallGrassBlock plant && stateAt.getValue(TFCBlockStateProperties.TALL_PLANT_PART) == ITallPlant.Part.UPPER)
                    {
                        plant.harvestLowerHalf(level, pos, player);
                    }
                    else if (!player.isCreative())
                    {
                        Block.dropResources(stateAt, level, pos, stateAt.hasBlockEntity() ? level.getBlockEntity(pos) : null, player, player.getMainHandItem());
                    }

                    level.destroyBlock(pos, false, player); // we have to drop resources manually as breaking from the level means the tool is ignored
                }
            }
        }
    }

    private static boolean isLowerHalfOfPlant(BlockState state)
    {
        return (state.hasProperty(TFCBlockStateProperties.TALL_PLANT_PART) && state.getValue(TFCBlockStateProperties.TALL_PLANT_PART) == ITallPlant.Part.LOWER)
            || (state.hasProperty(TFCBlockStateProperties.DOUBLE_CROP_PART) && state.getValue(TFCBlockStateProperties.DOUBLE_CROP_PART) == DoubleCropBlock.Part.BOTTOM);
    }
}
