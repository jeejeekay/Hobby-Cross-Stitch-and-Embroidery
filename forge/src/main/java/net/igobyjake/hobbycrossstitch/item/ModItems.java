package net.igobyjake.hobbycrossstitch.item;

import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.block.ModBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, HobbyCrossStitch.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, HobbyCrossStitch.MOD_ID);

    /** The hoop: square to start with, round or square as chosen on its screen. */
    public static final RegistryObject<HoopItem> HOOP = ITEMS.register("hoop", () -> new HoopItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<CrossStitchItem> CROSS_STITCH = ITEMS.register("cross_stitch", () -> new CrossStitchItem(new Item.Properties()));
    /** A frame: square or round is chosen on the framing screen, not by the frame. */
    public static final RegistryObject<Item> FRAME = ITEMS.register("frame", () -> new Item(new Item.Properties()));

    public static final RegistryObject<FramedCrossStitchItem> FRAMED_CROSS_STITCH = ITEMS.register("framed_cross_stitch",
            () -> new FramedCrossStitchItem(ModBlocks.FRAMED_CROSS_STITCH.get(), new Item.Properties()));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.hobbycrossstitch"))
            .icon(() -> new ItemStack(HOOP.get()))
            .displayItems((parameters, output) -> {
                output.accept(HOOP.get());
                output.accept(FRAME.get());
            })
            .build());

    private ModItems() {}
}
