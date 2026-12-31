package net.igobyjake.hobbycrossstitch;

import net.igobyjake.hobbycrossstitch.block.ModBlocks;
import net.igobyjake.hobbycrossstitch.item.ModItems;
import net.igobyjake.hobbycrossstitch.network.ModNetwork;
import net.igobyjake.hobbycrossstitch.recipe.ModRecipes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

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
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HobbyCrossStitchClient.init(modBus));
    }
}
