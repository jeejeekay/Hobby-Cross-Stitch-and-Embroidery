package net.igobyjake.hobbycrossstitch.item;

import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.block.ModBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HobbyCrossStitch.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, HobbyCrossStitch.MOD_ID);

    /** The hoop: square to start with, round or square as chosen on its screen. */
    public static final DeferredItem<HoopItem> HOOP = ITEMS.registerItem("hoop", HoopItem::new, properties -> properties.stacksTo(1));

    /** The finished piece, in its frame from the start (until 2026-12-31 it was a loose piece that had to be crafted with a frame). */
    public static final DeferredItem<FramedCrossStitchItem> FRAMED_CROSS_STITCH = ITEMS.registerItem("framed_cross_stitch",
            properties -> new FramedCrossStitchItem(ModBlocks.FRAMED_CROSS_STITCH.get(), properties), Item.Properties::useBlockDescriptionPrefix);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.hobbycrossstitch"))
            .icon(() -> new ItemStack(HOOP.get()))
            .displayItems((parameters, output) -> {
                output.accept(HOOP.get());
            })
            .build());

    static {
        ITEMS.addAlias(Identifier.fromNamespaceAndPath(HobbyCrossStitch.MOD_ID, "cross_stitch"), Identifier.fromNamespaceAndPath(HobbyCrossStitch.MOD_ID, "framed_cross_stitch"));
    }

    private ModItems() {}
}
