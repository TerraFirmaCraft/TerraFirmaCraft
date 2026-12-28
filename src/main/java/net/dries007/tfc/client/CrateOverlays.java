/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */

package net.dries007.tfc.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.ItemStackHandler;

import net.dries007.tfc.common.blockentities.CrateBlockEntity;
import net.dries007.tfc.config.TFCConfig;
import net.dries007.tfc.util.Helpers;
import net.dries007.tfc.util.tooltip.Tooltips;

import static net.dries007.tfc.client.IngameOverlays.*;

public class CrateOverlays
{
    public static boolean render(Minecraft minecraft, GuiGraphics graphics)
    {
        final Level level = minecraft.level;
        final BlockPos targetedPos = ClientHelpers.getTargetedPos();
        if (level != null && targetedPos != null && level.getBlockEntity(targetedPos) instanceof CrateBlockEntity crate)
        {
            final ItemStackHandler inv = crate.getInventory();

            ItemStack contained = ItemStack.EMPTY;
            int total = 0;
            for (ItemStack stack : Helpers.iterate(inv))
            {
                if (!stack.isEmpty())
                {
                    if (contained.isEmpty())
                    {
                        contained = stack;
                    }
                    total += stack.getCount();
                }
            }

            final float fraction = (float) total / (CrateBlockEntity.SLOTS * contained.getMaxStackSize());

            final int x = graphics.guiWidth() / 2;
            final int y = graphics.guiHeight() / 2;

            // fraction
            graphics.blit(OVERLAY_TEXTURE, x + 9, y - 8, 0, 188, 66, 18);
            graphics.blit(OVERLAY_TEXTURE, x + 9, y - 8, 0, 188 + 18, (int) (66 * fraction), 18);

            // container
            graphics.blit(OVERLAY_TEXTURE, x - 42, y - 14, 0, 188 + 36, 32, 32);

            graphics.renderFakeItem(contained, x - 34, y - 6);
            graphics.pose().pushPose();
            if (total > 1)
            {
                final String countString = String.valueOf(total);
                final int shift = (countString.length() - 2) * minecraft.font.width("0");
                graphics.pose().translate(0, 0, 200);
                graphics.drawString(minecraft.font, countString, x - 17 - minecraft.font.width(countString) + shift, y + 3, 16777215, true);
            }
            graphics.pose().popPose();

            // add the text back
            if (TFCConfig.CLIENT.crateOverlayText.get())
            {
                final Component line;
                if (contained.isEmpty())
                {
                    line = Component.translatable("tfc.tooltip.crate.empty");
                }
                else
                {

                    line = Tooltips.countOfItem(contained, total).append(" (" + (fraction * 100) + "%)");
                }

                drawCenteredText(minecraft, graphics, line, x, y + 20);
            }

            return true;
        }
        return false;
    }

    private static void drawCenteredText(Minecraft minecraft, GuiGraphics graphics, Component text, int x, int y)
    {
        final int textWidth = minecraft.font.width(text) / 2;
        graphics.drawString(minecraft.font, text, x - textWidth, y, 0xFFFFFF, true);
    }
}
