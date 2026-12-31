package net.igobyjake.hobbycrossstitch.recipe;

import com.google.gson.JsonObject;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;

/**
 * One item plus one or more of a material makes the result, with everything the item knew (its
 * stitches, framing and name) kept. Newer Minecraft versions have this built in as
 * {@code minecraft:crafting_transmute}; this does the same here. It is a kind of shapeless recipe, so
 * recipe viewers such as JEI show it without help.
 */
public class TransmuteRecipe extends ShapelessRecipe {
    private final Ingredient input;
    private final Ingredient material;
    private final int maxMaterial;
    private final boolean addMaterialCount;
    private final ItemStack result;

    public TransmuteRecipe(ResourceLocation id, String group, CraftingBookCategory category, Ingredient input, Ingredient material, int maxMaterial, boolean addMaterialCount, ItemStack result) {
        super(id, group, category, addMaterialCount ? result.copyWithCount(result.getCount() + 1) : result, NonNullList.of(Ingredient.EMPTY, input, material));
        this.input = input;
        this.material = material;
        this.maxMaterial = maxMaterial;
        this.addMaterialCount = addMaterialCount;
        this.result = result;
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        int inputs = 0, materials = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty()) continue;
            if (input.test(stack)) inputs++;
            else if (material.test(stack)) materials++;
            else return false;
        }
        return inputs == 1 && materials >= 1 && materials <= maxMaterial;
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registries) {
        ItemStack from = ItemStack.EMPTY;
        int materials = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty()) continue;
            if (input.test(stack)) from = stack;
            else materials++;
        }
        ItemStack made = result.copyWithCount(result.getCount() + (addMaterialCount ? materials : 0));
        if (from.hasTag()) made.setTag(from.getTag().copy());
        return made;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.TRANSMUTE.get();
    }

    public static class Serializer implements RecipeSerializer<TransmuteRecipe> {
        @Override
        public TransmuteRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new TransmuteRecipe(id, GsonHelper.getAsString(json, "group", ""),
                    CraftingBookCategory.CODEC.byName(GsonHelper.getAsString(json, "category", null), CraftingBookCategory.MISC),
                    Ingredient.fromJson(json.get("input")), Ingredient.fromJson(json.get("material")),
                    GsonHelper.getAsInt(json, "max_material", 1), GsonHelper.getAsBoolean(json, "add_material_count_to_result", false),
                    net.minecraft.world.item.crafting.ShapedRecipe.itemStackFromJson(GsonHelper.getAsJsonObject(json, "result")));
        }

        @Override
        public TransmuteRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            return new TransmuteRecipe(id, buffer.readUtf(), buffer.readEnum(CraftingBookCategory.class), Ingredient.fromNetwork(buffer), Ingredient.fromNetwork(buffer),
                    buffer.readVarInt(), buffer.readBoolean(), buffer.readItem());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, TransmuteRecipe recipe) {
            buffer.writeUtf(recipe.getGroup());
            buffer.writeEnum(recipe.category());
            recipe.input.toNetwork(buffer);
            recipe.material.toNetwork(buffer);
            buffer.writeVarInt(recipe.maxMaterial);
            buffer.writeBoolean(recipe.addMaterialCount);
            buffer.writeItem(recipe.result);
        }
    }
}
