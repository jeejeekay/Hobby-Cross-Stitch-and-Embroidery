//#if MC < 26.1
package net.igobyjake.hobbycrossstitch.recipe;

import net.igobyjake.hobbycrossstitch.Reg;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;

public final class ModRecipes {
    public static final Reg<RecipeSerializer<TransmuteRecipe>> TRANSMUTE = Reg.add(Registries.RECIPE_SERIALIZER, "transmute", TransmuteRecipe.Serializer::new);

    private ModRecipes() {}

    public static void init() {}
}
//#endif
