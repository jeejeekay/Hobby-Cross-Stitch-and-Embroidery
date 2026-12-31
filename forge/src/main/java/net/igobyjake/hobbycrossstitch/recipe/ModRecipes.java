package net.igobyjake.hobbycrossstitch.recipe;

import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, HobbyCrossStitch.MOD_ID);

    public static final RegistryObject<RecipeSerializer<TransmuteRecipe>> TRANSMUTE = SERIALIZERS.register("transmute", TransmuteRecipe.Serializer::new);

    private ModRecipes() {}
}
