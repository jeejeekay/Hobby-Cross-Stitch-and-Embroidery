package net.igobyjake.hcsphoto;

import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/** CI only: opens a flat world, has the scenes built, moves the camera from shot to shot and saves each picture. */
@Mod("hcsphoto")
public class PhotoMod {
    static final Logger LOG = LogUtils.getLogger();


    private static final String WORLD = "Hobby Cross Stitch Rooms";
    private static int stage;
    private static int frames;
    private static long since;
    private static boolean checking;
    private static final int MIN_FRAMES = Integer.getInteger("photo.frames", 30);
    private static final long MIN_MILLIS = Integer.getInteger("photo.millis", 6000);

    public PhotoMod() {
        MinecraftForge.EVENT_BUS.addListener((TickEvent.RenderTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) frame();
        });
    }

    static void log(String s) {
        LOG.info("[PHOTO] {}", s);
        try {
            Files.writeString(Path.of("photo.log"), s + "\n", java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (Exception ignored) {
        }
    }

    private static void frame() {
        Minecraft mc = Minecraft.getInstance();
        frames++;
        try {
            step(mc);
        } catch (Throwable t) {
            LOG.error("[PHOTO] failed", t);
            log("FAILED " + t);
            finish(mc);
        }
    }

    private static void finish(Minecraft mc) {
        stage = 99;
        log("done");
        // no need to save the world: leave at once
        Runtime.getRuntime().halt(0);
    }

    private static void next(int to) {
        stage = to;
        frames = 0;
        since = System.currentTimeMillis();
    }

    private static void step(Minecraft mc) throws Exception {
        switch (stage) {
            case 0 -> {
                if (System.getProperty("photo.set", "").equals("check")) checking = true;
                if (mc.getOverlay() != null || mc.screen == null || frames < 30) return;
                log("menu reached, screen " + mc.screen.getClass().getName() + " window " + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight());
                GameRules rules = new GameRules();
                for (var rule : List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_WEATHER_CYCLE, GameRules.RULE_DOMOBSPAWNING, GameRules.RULE_DOBLOCKDROPS, GameRules.RULE_DOENTITYDROPS, GameRules.RULE_ANNOUNCE_ADVANCEMENTS, GameRules.RULE_DOFIRETICK)) rules.getRule(rule).set(false, null);
                rules.getRule(GameRules.RULE_RANDOMTICKING).set(0, null);
                String world = "check";
                LevelSettings settings = new LevelSettings(world, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
                next(1);
                mc.createWorldOpenFlows().createFreshLevel(world, settings, new WorldOptions(20261231L, false, false),
                        registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            }
            case 1 -> {
                if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || frames < 20) return;
                mc.setScreen(null);
                next(50);
            }
            case 60 -> {
                if (frames < 40 || System.currentTimeMillis() - since < 5000) return;
                next(61);
                // the way "Save and Quit to Title" does it
                mc.execute(() -> {
                    mc.level.disconnect();
                    mc.clearLevel(new net.minecraft.client.gui.screens.TitleScreen());
                    log("world saved");
                });
            }
            case 61 -> {
                if (mc.level == null && mc.getSingleplayerServer() == null && frames > 30) finish(mc);
            }
            case 50 -> {
                if (frames % 10 == 0 && Check.step(mc)) next(60);
            }
            default -> {}
        }
    }
}
