package org.bytechen.rottenruins.overworld.crafting;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.RecipeSerializer;
import org.bytechen.rottenruins.HallMod;
import org.bytechen.rottenruins.config.data.SplendidingConfig;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** 势能合成配方的 JSON 与网络格式。 */
public final class PotentialCraftingRecipeSerializer
        implements RecipeSerializer<PotentialCraftingRecipe> {

    /**
     * 解码时塞给 {@link PotentialCraftingRecipe} 的占位 id。
     *
     * <p>1.21 起 {@code Recipe#getId()} 已从接口移除：配方的真实 id 由 {@code RecipeManager} 在加载时绑定，
     * 对象自身不再需要它。本项目的 {@code PotentialCraftingRecipe} 仍保留一个 id 字段，仅用于
     * {@code toString()} 与错误信息，因此这里给固定占位值，不参与任何匹配判定
     * （{@code matches(...)} 只比对材料与产物）。</p>
     */
    private static final ResourceLocation ENCODED_ID =
            ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "potential_crafting");

    @Override
    public @NotNull MapCodec<PotentialCraftingRecipe> codec() {
        return CODEC;
    }

    @Override
    public @NotNull StreamCodec<RegistryFriendlyByteBuf, PotentialCraftingRecipe> streamCodec() {
        return STREAM_CODEC;
    }

    private static final MapCodec<PotentialCraftingRecipe> CODEC = new MapCodec<>() {
        @Override
        public <T> DataResult<PotentialCraftingRecipe> decode(DynamicOps<T> ops, MapLike<T> input) {
            JsonElement json = ops.convertTo(JsonOps.INSTANCE, ops.createMap(input.entries()));
            try {
                return DataResult.success(fromJson(json.getAsJsonObject()));
            } catch (JsonParseException | IllegalArgumentException | IllegalStateException error) {
                return DataResult.error(error::getMessage);
            }
        }

        @Override
        public <T> RecordBuilder<T> encode(PotentialCraftingRecipe recipe, DynamicOps<T> ops, RecordBuilder<T> prefix) {
            JsonArray ingredients = new JsonArray();
            recipe.ingredients().forEach(ingredient -> ingredients.add(ingredient.toJson()));
            ItemStack stack = recipe.getResultItem(RegistryAccess.EMPTY);
            JsonObject output = new JsonObject();
            output.addProperty("item", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            output.addProperty("count", stack.getCount());
            CustomData data = stack.get(DataComponents.CUSTOM_DATA);
            if (data != null) {
                output.addProperty("nbt", data.copyTag().toString());
            }
            return prefix.add("ingredients", JsonOps.INSTANCE.convertTo(ops, ingredients))
                    .add("output", JsonOps.INSTANCE.convertTo(ops, output))
                    .add("outputtime", ops.createInt(recipe.timeTicks()));
        }

        @Override
        public <T> Stream<T> keys(DynamicOps<T> ops) {
            return Stream.of("ingredients", "output", "outputtime").map(ops::createString);
        }
    };

    /** 按材料、产物、时间的顺序同步配方。 */
    private static final StreamCodec<RegistryFriendlyByteBuf, PotentialCraftingRecipe> STREAM_CODEC =
            StreamCodec.of(PotentialCraftingRecipeSerializer::toNetwork,
                    PotentialCraftingRecipeSerializer::fromNetwork);

    /** 原 {@code fromJson(ResourceLocation, JsonObject)}；1.21 的 id 由 RecipeManager 绑定，故去掉该形参。 */
    @NotNull
    private static PotentialCraftingRecipe fromJson(@NotNull JsonObject json) {
        ResourceLocation id = ENCODED_ID;
        JsonArray array = GsonHelper.getAsJsonArray(json, "ingredients");
        if (array.isEmpty()) {
            throw new JsonParseException("配方必须至少有一条材料：" + id);
        }
        if (array.size() > PotentialCraftingRecipe.MAX_INGREDIENTS) {
            throw new JsonParseException("材料条数超过 "
                    + PotentialCraftingRecipe.MAX_INGREDIENTS + "：" + id);
        }
        List<CraftIngredient> ingredients = new ArrayList<>(array.size());
        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                throw new JsonParseException("材料要求必须是对象：" + element);
            }
            ingredients.add(CraftIngredient.fromJson(element.getAsJsonObject()));
        }

        ItemStack output = readOutput(json, id);
        int time = json.has("outputtime") ? GsonHelper.getAsInt(json, "outputtime", 0) : 0;
        if (time <= 0) {
            time = defaultTimeTicks();
        }
        return new PotentialCraftingRecipe(id, ingredients, output, time);
    }

    @Nullable
    private static PotentialCraftingRecipe fromNetwork(@NotNull RegistryFriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 1 || count > PotentialCraftingRecipe.MAX_INGREDIENTS) {
            throw new io.netty.handler.codec.DecoderException("Invalid potential recipe ingredient count: " + count);
        }
        List<CraftIngredient> ingredients = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            ingredients.add(readIngredient(buffer));
        }
        ItemStack output = ItemStack.STREAM_CODEC.decode(buffer);
        return new PotentialCraftingRecipe(ENCODED_ID, ingredients, output, buffer.readVarInt());
    }

    private static void toNetwork(@NotNull RegistryFriendlyByteBuf buffer,
                                  @NotNull PotentialCraftingRecipe recipe) {
        List<CraftIngredient> ingredients = recipe.ingredients();
        buffer.writeVarInt(ingredients.size());
        for (CraftIngredient ingredient : ingredients) {
            writeIngredient(buffer, ingredient);
        }
        ItemStack.STREAM_CODEC.encode(buffer, recipe.getResultItem(buffer.registryAccess()));
        buffer.writeVarInt(recipe.timeTicks());
    }

    // ── 产物 ──

    @NotNull
    private static ItemStack readOutput(@NotNull JsonObject json, @NotNull ResourceLocation recipeId) {
        JsonElement element = json.get("output");
        if (element == null) {
            throw new JsonParseException("配方缺少 output：" + recipeId);
        }
        if (element.isJsonPrimitive()) {
            return new ItemStack(requireItem(element.getAsString(), recipeId));
        }
        if (!element.isJsonObject()) {
            throw new JsonParseException("output 必须是字符串或对象：" + element);
        }
        JsonObject out = element.getAsJsonObject();
        Item item = requireItem(GsonHelper.getAsString(out, "item"), recipeId);
        ItemStack stack = new ItemStack(item, Math.max(1, GsonHelper.getAsInt(out, "count", 1)));
        if (out.has("nbt")) {
            try {
                // 1.21.1：ItemStack#setTag 已删 → 写 CUSTOM_DATA 组件（与原 NBT 根标签一一对应）。
                CustomData.set(DataComponents.CUSTOM_DATA, stack,
                        net.minecraft.nbt.TagParser.parseTag(out.get("nbt").getAsString()));
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                throw new JsonParseException("产物 NBT 解析失败（配方 " + recipeId + "）", e);
            }
        }
        return stack;
    }

    @NotNull
    private static Item requireItem(@NotNull String rawId, @NotNull ResourceLocation recipeId) {
        ResourceLocation id = ResourceLocation.tryParse(rawId);
        // 1.21.1：Registry#getValue 已删，等价的 get(...) 找不到时返回 null。
        Item item = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        if (item == null) {
            throw new JsonParseException("未知物品 " + rawId + "（配方 " + recipeId + "）");
        }
        return item;
    }

    // ── 材料 ──

    private static void writeIngredient(@NotNull RegistryFriendlyByteBuf buffer,
                                        @NotNull CraftIngredient ingredient) {
        if (ingredient.item() != null) {
            buffer.writeBoolean(true);
            buffer.writeResourceLocation(BuiltInRegistries.ITEM.getKey(ingredient.item()));
        } else {
            buffer.writeBoolean(false);
            buffer.writeResourceLocation(ingredient.tag().location());
        }
        CompoundTag nbt = ingredient.nbt();
        boolean hasTag = nbt != null && !nbt.isEmpty();
        buffer.writeBoolean(hasTag);
        if (hasTag) {
            buffer.writeNbt(nbt);
        }
    }

    @NotNull
    private static CraftIngredient readIngredient(@NotNull RegistryFriendlyByteBuf buffer) {
        boolean byItem = buffer.readBoolean();
        ResourceLocation key = buffer.readResourceLocation();
        CompoundTag nbt = buffer.readBoolean() ? buffer.readNbt() : null;
        if (!byItem) {
            return new CraftIngredient(null, TagKey.create(Registries.ITEM, key), nbt);
        }
        Item item = BuiltInRegistries.ITEM.getOptional(key).orElse(null);
        if (item == null) {
            throw new IllegalStateException("同步到的配方引用了不存在的物品：" + key);
        }
        return new CraftIngredient(item, null, nbt);
    }

    /** 默认时长：读配置，读不到退回 200 tick。 */
    public static int defaultTimeTicks() {
        try {
            SplendidingConfig config = org.bytechen.rottenruins.config.ConfigHelper.configHolder.get();
            if (config != null) {
                return Math.max(1, config.potentialCraftingBaseTimeTicks);
            }
        } catch (Throwable ignored) {
            // 配置未加载（数据包早期）→ 用默认值
        }
        return 200;
    }
}
