//#if MC < 26.1
package net.igobyjake.hobbycrossstitch.recipe;

//#if MC < 1.20.2
import com.google.gson.JsonObject;
import net.minecraft.util.GsonHelper;
//#else
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
//#endif
//#if MC < 1.21.2
import net.minecraft.core.NonNullList;
//#else
import java.util.List;
//#endif
//#if MC >= 1.20.5
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
//#else
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
//#endif
//#if MC >= 1.21
import net.minecraft.world.item.crafting.CraftingInput;
//#else
import net.minecraft.world.inventory.CraftingContainer;
//#endif
import net.minecraft.resources.Identifier;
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

        //#if MC >= 1.20.5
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
        //#else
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
        //#endif
    }

    //#if MC < 1.20.2
    private TransmuteRecipe(Identifier id, Data data) {
        super(id, data.group, data.category, data.shownResult(), NonNullList.of(Ingredient.EMPTY, data.input, data.material));
        this.data = data;
    }
    //#else
    private TransmuteRecipe(Data data) {
        //#if MC >= 1.21.2
        super(data.group, data.category, data.shownResult(), List.of(data.input, data.material));
        //#else
        super(data.group, data.category, data.shownResult(), NonNullList.of(Ingredient.EMPTY, data.input, data.material));
        //#endif
        this.data = data;
    }
    //#endif

    @Override
    //#if MC >= 1.21
    public boolean matches(CraftingInput grid, Level level) {
        int slots = grid.size();
    //#else
    public boolean matches(CraftingContainer grid, Level level) {
        int slots = grid.getContainerSize();
    //#endif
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
    //#if MC >= 1.21
    public ItemStack assemble(CraftingInput grid, HolderLookup.Provider registries) {
        int slots = grid.size();
    //#elif MC >= 1.20.5
    public ItemStack assemble(CraftingContainer grid, HolderLookup.Provider registries) {
        int slots = grid.getContainerSize();
    //#else
    public ItemStack assemble(CraftingContainer grid, RegistryAccess registries) {
        int slots = grid.getContainerSize();
    //#endif
        ItemStack from = ItemStack.EMPTY;
        int materials = 0;
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stack = grid.getItem(slot);
            if (stack.isEmpty()) continue;
            if (data.input.test(stack)) from = stack;
            else materials++;
        }
        int count = data.result.getCount() + (data.addMaterialCount ? materials : 0);
        //#if MC >= 1.20.5
        return from.transmuteCopy(data.result.getItem(), count);
        //#else
        ItemStack made = data.result.copyWithCount(count);
        if (from.hasTag()) made.setTag(from.getTag().copy());
        return made;
        //#endif
    }

    //#if MC >= 1.21.2
    @Override
    @SuppressWarnings("unchecked") // the game's type says "a serializer of plain shapeless recipes"; it only ever gets this recipe back
    public RecipeSerializer<ShapelessRecipe> getSerializer() {
        return (RecipeSerializer<ShapelessRecipe>) (RecipeSerializer<?>) ModRecipes.TRANSMUTE.get();
    }
    //#else
    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.TRANSMUTE.get();
    }
    //#endif

    public static class Serializer implements RecipeSerializer<TransmuteRecipe> {
        //#if MC < 1.20.2
        @Override
        public TransmuteRecipe fromJson(Identifier id, JsonObject json) {
            return new TransmuteRecipe(id, new Data(GsonHelper.getAsString(json, "group", ""),
                    CraftingBookCategory.CODEC.byName(GsonHelper.getAsString(json, "category", null), CraftingBookCategory.MISC),
                    Ingredient.fromJson(json.get("input")), Ingredient.fromJson(json.get("material")),
                    GsonHelper.getAsInt(json, "max_material", 1), GsonHelper.getAsBoolean(json, "add_material_count_to_result", false),
                    net.minecraft.world.item.crafting.ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result"))));
        }

        @Override
        public TransmuteRecipe fromNetwork(Identifier id, FriendlyByteBuf buffer) {
            return new TransmuteRecipe(id, new Data(buffer));
        }
        //#else
        private static final MapCodec<TransmuteRecipe> CODEC = RecordCodecBuilder.<Data>mapCodec(i -> i.group(
                //#if MC >= 1.20.5
                Codec.STRING.optionalFieldOf("group", "").forGetter(Data::group),
                CraftingBookCategory.CODEC.optionalFieldOf("category", CraftingBookCategory.MISC).forGetter(Data::category),
                //#else
                net.minecraft.util.ExtraCodecs.strictOptionalField(Codec.STRING, "group", "").forGetter(Data::group),
                net.minecraft.util.ExtraCodecs.strictOptionalField(CraftingBookCategory.CODEC, "category", CraftingBookCategory.MISC).forGetter(Data::category),
                //#endif
                //#if MC >= 1.21.2
                Ingredient.CODEC.fieldOf("input").forGetter(Data::input),
                Ingredient.CODEC.fieldOf("material").forGetter(Data::material),
                //#else
                Ingredient.CODEC_NONEMPTY.fieldOf("input").forGetter(Data::input),
                Ingredient.CODEC_NONEMPTY.fieldOf("material").forGetter(Data::material),
                //#endif
                Codec.INT.optionalFieldOf("max_material", 1).forGetter(Data::maxMaterial),
                Codec.BOOL.optionalFieldOf("add_material_count_to_result", false).forGetter(Data::addMaterialCount),
                //#if MC >= 1.20.5
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(Data::result)
                //#else
                ItemStack.ITEM_WITH_COUNT_CODEC.fieldOf("result").forGetter(Data::result)
                //#endif
        ).apply(i, Data::new)).xmap(TransmuteRecipe::new, recipe -> recipe.data);

        //#if MC >= 1.20.5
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
        //#else
        @Override
        public Codec<TransmuteRecipe> codec() {
            return CODEC.codec();
        }

        @Override
        public TransmuteRecipe fromNetwork(FriendlyByteBuf buffer) {
            return new TransmuteRecipe(new Data(buffer));
        }
        //#endif
        //#endif

        //#if MC < 1.20.5
        @Override
        public void toNetwork(FriendlyByteBuf buffer, TransmuteRecipe recipe) {
            recipe.data.write(buffer);
        }
        //#endif
    }
}
//#endif
