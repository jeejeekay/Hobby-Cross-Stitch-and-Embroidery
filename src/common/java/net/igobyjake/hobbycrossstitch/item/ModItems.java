package net.igobyjake.hobbycrossstitch.item;

import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.Reg;
import net.igobyjake.hobbycrossstitch.block.ModBlocks;
import net.igobyjake.hobbycrossstitch.platform.Platform;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
//#if MC >= 1.21.2
import net.minecraft.resources.ResourceKey;
//#endif
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class ModItems {
    /** The hoop: square to start with, round or square as chosen on its screen. */
    public static final Reg<HoopItem> HOOP = Reg.add(Registries.ITEM, "hoop", () -> new HoopItem(properties("hoop").stacksTo(1)));

    /** The finished piece, in its frame from the start (until 2026-12-31 it was a loose piece that had to be crafted with a frame). */
    public static final Reg<FramedCrossStitchItem> FRAMED_CROSS_STITCH = Reg.add(Registries.ITEM, "framed_cross_stitch",
            () -> new FramedCrossStitchItem(ModBlocks.FRAMED_CROSS_STITCH.get(), properties("framed_cross_stitch")
                    //#if MC >= 1.21.2
                    .useBlockDescriptionPrefix()
                    //#endif
            ));

    public static final Reg<CreativeModeTab> TAB = Reg.add(Registries.CREATIVE_MODE_TAB, "main", () -> Platform.INSTANCE.creativeTab()
            .title(Component.translatable("itemGroup.hobbycrossstitch"))
            .icon(() -> new ItemStack(HOOP.get()))
            .displayItems((parameters, output) -> output.accept(HOOP.get()))
            .build());

    private ModItems() {}

    private static Item.Properties properties(String name) {
        return new Item.Properties()
                //#if MC >= 1.21.2
                .setId(ResourceKey.create(Registries.ITEM, HobbyCrossStitch.id(name)))
                //#endif
                ;
    }

    public static void init() {}
}
