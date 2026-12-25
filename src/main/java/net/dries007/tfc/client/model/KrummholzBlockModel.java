/*
 * Licensed under the EUPL, Version 1.2.
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 */

package net.dries007.tfc.client.model;

import java.util.Calendar;
import java.util.List;
import java.util.function.Function;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import org.jetbrains.annotations.Nullable;

import net.dries007.tfc.client.ClientHelpers;
import net.dries007.tfc.client.RenderHelpers;
import net.dries007.tfc.config.TFCConfig;
import net.dries007.tfc.util.calendar.Calendars;

public class KrummholzBlockModel implements IDynamicBakedModel, IUnbakedGeometry<KrummholzBlockModel>
{
    private final BlockModel krummholz;
    private final BlockModel xmas_tree;

    @Nullable private BakedModel krummholzBakedModel;
    @Nullable private BakedModel xmasTreeBakedModel;

    public KrummholzBlockModel(BlockModel krummholz, BlockModel xmas_tree)
    {
        this.krummholz = krummholz;
        this.xmas_tree = xmas_tree;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data)
    {
        return data.derive().with(BakedModelData.PROPERTY, new BakedModelData(getModelFromBlockState(state, pos), pos)).build();
    }

    /**
     * Uses similar logic to {@link LeavesBlockModel}
     */
    private BakedModel getModelFromBlockState(@Nullable BlockState state, @Nullable BlockPos pos)
    {
        // Fast graphics should disable this behavior entirely, so does a config of -2. Fast graphics make it look bad :)
        if (!ClientHelpers.useFancyGraphics() || TFCConfig.CLIENT.inGameDateForXmas.get() == -2)
        {
            assert krummholzBakedModel != null;
            return krummholzBakedModel;
        }

        java.util.Calendar irlCalendar = Calendar.getInstance();

        final boolean inGameXmas = TFCConfig.CLIENT.inGameDateForXmas.get() >= 0 && (Calendars.CLIENT.getAbsoluteCalendarMonthOfYear().ordinal() == 11 && Calendars.CLIENT.getCalendarDayOfMonth() == TFCConfig.CLIENT.inGameDateForXmas.get());
        final boolean realLifeXmas = irlCalendar.get(2) + 1 == 12 && irlCalendar.get(5) >= 24 && irlCalendar.get(5) <= 26;

        if (inGameXmas || realLifeXmas) {
            assert xmasTreeBakedModel != null;
            return xmasTreeBakedModel;
        }

        assert krummholzBakedModel != null;
        return krummholzBakedModel;
    }

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> atlas, ModelState modelState, ItemOverrides overrides)
    {
        KrummholzBlockModel modelInstance = new KrummholzBlockModel(krummholz, xmas_tree);

        modelInstance.krummholzBakedModel = krummholz.bake(baker, atlas, modelState);
        modelInstance.xmasTreeBakedModel = xmas_tree.bake(baker, atlas, modelState);

        return modelInstance;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction direction, RandomSource random, ModelData modelData, @Nullable RenderType renderType)
    {
        final BakedModelData bakedData = modelData.get(BakedModelData.PROPERTY);
        final BlockPos pos;
        if (bakedData != null)
        {
            pos = bakedData.pos;
        }
        else
        {
            pos = null;
        }

        return getModelFromBlockState(state, pos).getQuads(state, direction, random, modelData, renderType);
    }

    @Override
    public void resolveParents(Function<ResourceLocation, UnbakedModel> modelGetter, IGeometryBakingContext context)
    {
        krummholz.resolveParents(modelGetter);
        xmas_tree.resolveParents(modelGetter);
    }

    @Override
    public boolean useAmbientOcclusion()
    {
        return true;
    }

    @Override
    public boolean isGui3d()
    {
        return false;
    }

    @Override
    public boolean usesBlockLight()
    {
        return true;
    }

    @Override
    public boolean isCustomRenderer()
    {
        return false;
    }

    @Override
    @SuppressWarnings("deprecation")
    public TextureAtlasSprite getParticleIcon()
    {
        return krummholzBakedModel != null ? krummholzBakedModel.getParticleIcon() : RenderHelpers.missingTexture();
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data)
    {
        final BakedModelData bakedData = data.get(BakedModelData.PROPERTY);
        return bakedData != null ? bakedData.toRender.getParticleIcon(data) : RenderHelpers.missingTexture();
    }

    @Override
    public ItemOverrides getOverrides()
    {
        return ItemOverrides.EMPTY;
    }

    record BakedModelData(BakedModel toRender, BlockPos pos)
    {
        public static final ModelProperty<BakedModelData> PROPERTY = new ModelProperty<>();
    }

    public static class Loader implements IGeometryLoader<KrummholzBlockModel>
    {
        public static final Loader INSTANCE = new Loader();

        private Loader() {}

        @Override
        public KrummholzBlockModel read(JsonObject json, JsonDeserializationContext context) throws JsonParseException
        {
            return new KrummholzBlockModel(
                context.deserialize(json.get("krummholz"), BlockModel.class),
                context.deserialize(json.get("xmas_tree"), BlockModel.class)
            );
        }
    }
}