/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */

package net.dries007.tfc.common.blockentities;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Should only be implemented on BEs that are permanent to the block
 */
public interface ILightable
{
    /**
     * @return {@code true} if the lighting was successful.
     */
    default boolean light(BlockState state){
        return light(state, null);
    }

    /**
     * @return {@code true} if the lighting was successful.
     */
    boolean light(BlockState state, @Nullable Player player);

    /**
     * @return {@code true} if the extinguishing was successful.
     */
    default boolean extinguish(BlockState state){
        return extinguish(state, null);
    }

    /**
     * @return {@code true} if the extinguishing was successful.
     */
    boolean extinguish(BlockState state, @Nullable Player player);

    /**
     * @return {@code true} if the block is lit.
     */
    boolean lit();
}
