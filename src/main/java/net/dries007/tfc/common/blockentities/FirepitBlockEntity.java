/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */

package net.dries007.tfc.common.blockentities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import net.dries007.tfc.common.capabilities.PartialItemHandler;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.common.component.heat.IHeat;
import net.dries007.tfc.common.container.FirepitContainer;
import net.dries007.tfc.common.recipes.HeatingRecipe;
import net.dries007.tfc.config.TFCConfig;
import net.dries007.tfc.util.Helpers;

public class FirepitBlockEntity extends AbstractFirepitBlockEntity<ItemStackHandler>
{
    public static final int SLOT_ITEM_INPUT = 4; // item to be cooked
    public static final int SLOT_OUTPUT_1 = 5; // generic output slot

    @Nullable protected HeatingRecipe cachedRecipe;

    public FirepitBlockEntity(BlockPos pos, BlockState state)
    {
        super(TFCBlockEntities.FIREPIT.get(), pos, state, defaultInventory(6));

        if (TFCConfig.SERVER.firePitEnableAutomation.get())
        {
            sidedInventory
                .on(new PartialItemHandler(inventory).insert(SLOT_FUEL_INPUT).extract(SLOT_OUTPUT_1), Direction.Plane.HORIZONTAL)
                .on(new PartialItemHandler(inventory).insert(SLOT_ITEM_INPUT), Direction.UP);
        }
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int windowID, Inventory playerInv, Player player)
    {
        return FirepitContainer.create(this, playerInv, windowID);
    }

    @Override
    public Component getDisplayName()
    {
        return customName == null ? this.getBlockState().getBlock().getName() : customName;
    }

    @Override
    protected void handleCooking()
    {
        assert level != null;
        if (temperature > 0)
        {
            final ItemStack inputStack = inventory.getStackInSlot(SLOT_ITEM_INPUT);
            final @Nullable IHeat cap = HeatCapability.get(inputStack);
            if (cap != null)
            {
                final float itemTemp = cap.getTemperature();
                HeatCapability.addTemp(cap, temperature);

                if (cachedRecipe != null && cachedRecipe.isValidTemperature(itemTemp))
                {
                    final HeatingRecipe recipe = cachedRecipe;

                    // Clear input
                    this.inventory.setStackInSlot(SLOT_ITEM_INPUT, ItemStack.EMPTY);

                    final ItemStack assembled = recipe.assembleItem(inputStack);

                    // Item output is dropped
                    Helpers.spawnItem(level, this.getBlockPos().relative(this.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING)), assembled);

                    // Fluid output is retained in the output slot
                    Helpers.mergeOutputFluidIntoSlot(inventory, recipe.assembleFluid(inputStack), cap.getTemperature(), SLOT_OUTPUT_1);
                }
            }
        }
    }

    @Override
    protected void coolInstantly()
    {
        HeatCapability.setTemperature(inventory.getStackInSlot(SLOT_ITEM_INPUT), 0);
    }

    @Override
    protected void updateCachedRecipe()
    {
        cachedRecipe = HeatingRecipe.getRecipe(inventory.getStackInSlot(FirepitBlockEntity.SLOT_ITEM_INPUT));
    }
}
