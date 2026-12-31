package net.igobyjake.hobbycrossstitch;

import net.igobyjake.hobbycrossstitch.block.ModBlocks;
import net.igobyjake.hobbycrossstitch.item.ModItems;
import net.igobyjake.hobbycrossstitch.network.ModNetwork;
import net.igobyjake.hobbycrossstitch.recipe.ModRecipes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.MissingMappingsEvent;

@Mod(HobbyCrossStitch.MOD_ID)
public class HobbyCrossStitch {
    public static final String MOD_ID = "hobbycrossstitch";

    public HobbyCrossStitch() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModBlocks.BLOCKS.register(modBus);
        ModBlocks.BLOCK_ENTITIES.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModItems.TABS.register(modBus);
        ModRecipes.SERIALIZERS.register(modBus);
        ModNetwork.register();
        MinecraftForge.EVENT_BUS.addListener(HobbyCrossStitch::oldItems);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HobbyCrossStitchClient.init(modBus));
    }

    /** Worlds from before finished pieces came framed: loose pieces become framed ones, spare frames go without a warning. */
    private static void oldItems(MissingMappingsEvent event) {
        for (var mapping : event.getMappings(ForgeRegistries.Keys.ITEMS, MOD_ID)) {
            if (mapping.getKey().getPath().equals("cross_stitch")) mapping.remap(ModItems.FRAMED_CROSS_STITCH.get());
            if (mapping.getKey().getPath().equals("frame")) mapping.ignore();
        }
    }
}
