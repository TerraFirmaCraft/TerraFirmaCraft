/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */

package net.dries007.tfc.config;

public enum ConvertPlacedItemBehavior
{
    ONLY_USE,
    ONLY_PLACE_KEY,
    BOTH;

    public static boolean useRMB()
    {
        return TFCConfig.SERVER.convertPlacedItemsToStorageBlock.get().equals(ConvertPlacedItemBehavior.BOTH) || TFCConfig.SERVER.convertPlacedItemsToStorageBlock.get().equals(ConvertPlacedItemBehavior.ONLY_USE);
    }

    public static boolean useV()
    {
        return TFCConfig.SERVER.convertPlacedItemsToStorageBlock.get().equals(ConvertPlacedItemBehavior.BOTH) || TFCConfig.SERVER.convertPlacedItemsToStorageBlock.get().equals(ConvertPlacedItemBehavior.ONLY_PLACE_KEY);
    }
}
