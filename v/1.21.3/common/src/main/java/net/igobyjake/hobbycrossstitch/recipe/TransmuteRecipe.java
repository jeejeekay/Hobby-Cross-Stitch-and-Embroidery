package net.igobyjake.hobbycrossstitch.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;

/**
 * One item plus one or more of a material makes the result, with everything the item knew (its
 * stitches, framing and name) kept. Minecraft 26.1 and up have this built in as
 * {@code minecraft:crafting_transmute}; this does the same here. It is a kind of shapeless recipe, so
 * recipe viewers such as JEI show it without help.
 */
public class TransmuteRecipe extends ShapelessRecipe {
    private final Data data;

    /** What the recipe file says. */
    private record Data(String group, CraftingBookCategory category, Ingredient input, Ingredient material, int maxMaterial, boolean addMaterialCount, ItemStack result) {
        private ItemStack shownResult() {
            return addMaterialCount ? result.copyWithCount(result.getCount() + 1) : result;
        }

        private Data(RegistryFriendlyByteBuf buffer) {
            this(buffer.readUtf(), buffer.readEnum(CraftingBookCategory.class), Ingredient.CONTENTS_STREAM_CODEC.decode(buffer), Ingredient.CONTENTS_STREAM_CODEC.decode(buffer),
                    buffer.readVarInt(), buffer.readBoolean(), ItemStack.STREAM_CODEC.decode(buffer));
        }

        private void write(RegistryFriendlyByteBuf buffer) {
            buffer.writeUtf(group);
            buffer.writeEnum(category);
            Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, input);
            Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, material);
            buffer.writeVarInt(maxMaterial);
            buffer.writeBoolean(addMaterialCount);
            ItemStack.STREAM_CODEC.encode(buffer, result);
        }
    }

    private TransmuteRecipe(Data data) {
        super(data.group, data.category, data.shownResult(), List.of(data.input, data.material));
        this.data = data;
    }

    @Override
    public boolean matches(CraftingInput grid, Level level) {
        int slots = grid.size();
        int inputs = 0, materials = 0;
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stack = grid.getItem(slot);
            if (stack.isEmpty()) continue;
            if (data.input.test(stack)) inputs++;
            else if (data.material.test(stack)) materials++;
            else return false;
        }
        return inputs == 1 && materials >= 1 && materials <= data.maxMaterial;
    }

    @Override
    public ItemStack assemble(CraftingInput grid, HolderLookup.Provider registries) {
        int slots = grid.size();
        ItemStack from = ItemStack.EMPTY;
        int materials = 0;
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stack = grid.getItem(slot);
            if (stack.isEmpty()) continue;
            if (data.input.test(stack)) from = stack;
            else materials++;
        }
        int count = data.result.getCount() + (data.addMaterialCount ? materials : 0);
        return from.transmuteCopy(data.result.getItem(), count);
    }

    @Override
    @SuppressWarnings("unchecked") // the game's type says "a serializer of plain shapeless recipes"; it only ever gets this recipe back
    public RecipeSerializer<ShapelessRecipe> getSerializer() {
        return (RecipeSerializer<ShapelessRecipe>) (RecipeSerializer<?>) ModRecipes.TRANSMUTE.get();
    }

    public static class Serializer implements RecipeSerializer<TransmuteRecipe> {
        private static final MapCodec<TransmuteRecipe> CODEC = RecordCodecBuilder.<Data>mapCodec(i -> i.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(Data::group),
                CraftingBookCategory.CODEC.optionalFieldOf("category", CraftingBookCategory.MISC).forGetter(Data::category),
                Ingredient.CODEC.fieldOf("input").forGetter(Data::input),
                Ingredient.CODEC.fieldOf("material").forGetter(Data::material),
                Codec.INT.optionalFieldOf("max_material", 1).forGetter(Data::maxMaterial),
                Codec.BOOL.optionalFieldOf("add_material_count_to_result", false).forGetter(Data::addMaterialCount),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(Data::result)
        ).apply(i, Data::new)).xmap(TransmuteRecipe::new, recipe -> recipe.data);

        private static final StreamCodec<RegistryFriendlyByteBuf, TransmuteRecipe> STREAM_CODEC = StreamCodec.of(
                (buffer, recipe) -> recipe.data.write(buffer), buffer -> new TransmuteRecipe(new Data(buffer)));

        @Override
        public MapCodec<TransmuteRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, TransmuteRecipe> streamCodec() {
            return STREAM_CODEC;
        }

    }
}
