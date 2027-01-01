package net.igobyjake.hobbycrossstitch;

import net.igobyjake.hobbycrossstitch.block.ModBlocks;
import net.igobyjake.hobbycrossstitch.item.ModItems;
//#if MC < 26.1
import net.igobyjake.hobbycrossstitch.recipe.ModRecipes;
//#endif
import net.minecraft.resources.Identifier;

/** The mod itself, the same on every loader. Each loader's own entry point calls {@link #init} and then puts {@link Reg#ALL} in the game's registries. */
public final class HobbyCrossStitch {
    public static final String MOD_ID = "hobbycrossstitch";

    private HobbyCrossStitch() {}

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    /** Lists everything the mod adds, in the order it can be made: blocks before their items. */
    public static void init() {
        ModBlocks.init();
        ModItems.init();
        //#if MC >= 1.20.5
        ModComponents.init();
        //#endif
        //#if MC < 26.1
        ModRecipes.init();
        //#endif
    }
}
