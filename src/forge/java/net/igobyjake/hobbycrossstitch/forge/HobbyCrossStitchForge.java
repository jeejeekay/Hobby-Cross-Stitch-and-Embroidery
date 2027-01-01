package net.igobyjake.hobbycrossstitch.forge;

import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.Reg;
import net.igobyjake.hobbycrossstitch.item.ModItems;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.MissingMappingsEvent;
import net.minecraftforge.registries.RegisterEvent;

/** Where Forge starts the mod. */
@Mod(HobbyCrossStitch.MOD_ID)
public class HobbyCrossStitchForge {
    public HobbyCrossStitchForge() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        HobbyCrossStitch.init();
        ForgePlatform.registerMessages();
        modBus.addListener(HobbyCrossStitchForge::register);
        MinecraftForge.EVENT_BUS.addListener(HobbyCrossStitchForge::oldItems);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ForgeClient.init(modBus));
    }

    @SuppressWarnings({"unchecked", "rawtypes"}) // each entry knows its own registry
    private static void register(RegisterEvent event) {
        for (Reg entry : Reg.ALL) {
            if (entry.registry().equals(event.getRegistryKey())) event.register(entry.registry(), entry.id(), entry::make);
        }
    }

    /** Worlds from before finished pieces came framed: loose pieces become framed ones, spare frames go without a warning. */
    private static void oldItems(MissingMappingsEvent event) {
        for (var mapping : event.getMappings(ForgeRegistries.Keys.ITEMS, HobbyCrossStitch.MOD_ID)) {
            if (mapping.getKey().getPath().equals("cross_stitch")) mapping.remap(ModItems.FRAMED_CROSS_STITCH.get());
            if (mapping.getKey().getPath().equals("frame")) mapping.ignore();
        }
    }
}
