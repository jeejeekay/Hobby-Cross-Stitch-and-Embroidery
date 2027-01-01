package net.igobyjake.hobbycrossstitch.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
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

        private Data(FriendlyByteBuf buffer) {
            this(buffer.readUtf(), buffer.readEnum(CraftingBookCategory.class), Ingredient.fromNetwork(buffer), Ingredient.fromNetwork(buffer),
                    buffer.readVarInt(), buffer.readBoolean(), buffer.readItem());
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeUtf(group);
            buffer.writeEnum(category);
            input.toNetwork(buffer);
            material.toNetwork(buffer);
            buffer.writeVarInt(maxMaterial);
            buffer.writeBoolean(addMaterialCount);
            buffer.writeItem(result);
        }
    }

    private TransmuteRecipe(Data data) {
        super(data.group, data.category, data.shownResult(), NonNullList.of(Ingredient.EMPTY, data.input, data.material));
        this.data = data;
    }

    @Override
    public boolean matches(CraftingContainer grid, Level level) {
        int slots = grid.getContainerSize();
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
    public ItemStack assemble(CraftingContainer grid, RegistryAccess registries) {
        int slots = grid.getContainerSize();
        ItemStack from = ItemStack.EMPTY;
        int materials = 0;
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stack = grid.getItem(slot);
            if (stack.isEmpty()) continue;
            if (data.input.test(stack)) from = stack;
            else materials++;
        }
        int count = data.result.getCount() + (data.addMaterialCount ? materials : 0);
        ItemStack made = data.result.copyWithCount(count);
        if (from.hasTag()) made.setTag(from.getTag().copy());
        return made;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.TRANSMUTE.get();
    }

    public static class Serializer implements RecipeSerializer<TransmuteRecipe> {
        private static final MapCodec<TransmuteRecipe> CODEC = RecordCodecBuilder.<Data>mapCodec(i -> i.group(
                net.minecraft.util.ExtraCodecs.strictOptionalField(Codec.STRING, "group", "").forGetter(Data::group),
                net.minecraft.util.ExtraCodecs.strictOptionalField(CraftingBookCategory.CODEC, "category", CraftingBookCategory.MISC).forGetter(Data::category),
                Ingredient.CODEC_NONEMPTY.fieldOf("input").forGetter(Data::input),
                Ingredient.CODEC_NONEMPTY.fieldOf("material").forGetter(Data::material),
                Codec.INT.optionalFieldOf("max_material", 1).forGetter(Data::maxMaterial),
                Codec.BOOL.optionalFieldOf("add_material_count_to_result", false).forGetter(Data::addMaterialCount),
                ItemStack.ITEM_WITH_COUNT_CODEC.fieldOf("result").forGetter(Data::result)
        ).apply(i, Data::new)).xmap(TransmuteRecipe::new, recipe -> recipe.data);

        @Override
        public Codec<TransmuteRecipe> codec() {
            return CODEC.codec();
        }

        @Override
        public TransmuteRecipe fromNetwork(FriendlyByteBuf buffer) {
            return new TransmuteRecipe(new Data(buffer));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, TransmuteRecipe recipe) {
            recipe.data.write(buffer);
        }
    }
}
