package net.dries007.tfc.common.blockentities;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.blocks.TFCBlockStateProperties;
import net.dries007.tfc.util.Helpers;

import static net.dries007.tfc.common.blocks.devices.LogPileBlock.*;

public class FirepitStarterBlockEntity extends InventoryBlockEntity<ItemStackHandler>
{
    public static final int SLOTS = 4;

    public FirepitStarterBlockEntity(BlockPos pos, BlockState state)
    {
        super(TFCBlockEntities.FIREPIT_STARTER.get(), pos, state, defaultInventory(SLOTS));
    }

    @Override
    public void setAndUpdateSlots(int slot)
    {
        super.setAndUpdateSlots(slot);
        if (stickCount() == 0){
            return;
        }
        if (level != null && !level.isClientSide())
        {
            level.setBlockAndUpdate(worldPosition, this.getBlockState().setValue(TFCBlockStateProperties.COUNT_1_3, stickCount()));
        }
    }

    public int stickCount()
    {
        int count = 0;
        for (int i = 1; i < SLOTS; i++)
        {
            if (!getInventory().getStackInSlot(i).isEmpty())
            {
                count++;
            }
        }
        return count;
    }


    @Override
    public int getSlotStackLimit(int slot)
    {
        return 1;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack)
    {
        if (slot == 0)
        {
            return Helpers.isItem(stack.getItem(), TFCTags.Items.LOG_PILE_LOGS);
        }
        return Helpers.isItem(stack.getItem(), TFCTags.Items.FIREPIT_STICKS);
    }
}
