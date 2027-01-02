package net.igobyjake.hobbycrossstitch.check;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import net.igobyjake.hobbycrossstitch.HobbyCrossStitch;
import net.igobyjake.hobbycrossstitch.PieceData;
import net.igobyjake.hobbycrossstitch.block.CrossStitchBlockEntity;
import net.igobyjake.hobbycrossstitch.block.ModBlocks;
import net.igobyjake.hobbycrossstitch.client.Draw;
import net.igobyjake.hobbycrossstitch.item.FramedCrossStitchItem;
import net.igobyjake.hobbycrossstitch.item.ModItems;
import net.igobyjake.hobbycrossstitch.pattern.DisplaySettings;
import net.igobyjake.hobbycrossstitch.pattern.FlossPalette;
import net.igobyjake.hobbycrossstitch.pattern.OxsFormat;
import net.igobyjake.hobbycrossstitch.pattern.PatternDraft;
import net.igobyjake.hobbycrossstitch.pattern.StitchPattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
//#if MC >= 1.21.9
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
//#endif
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
//#if MC >= 1.20.5
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
//#endif
//#if MC >= 1.21
import net.minecraft.world.item.crafting.CraftingInput;
//#else
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
//#endif
//#if MC >= 1.21.2
import net.minecraft.resources.ResourceKey;
//#endif
//#if MC >= 1.21.11 and MC < 26.1
import net.minecraft.world.level.gamerules.GameRules;
//#elif MC < 1.21.11
import net.minecraft.world.level.GameRules;
//#endif
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * The build's in-game test: opens a flat world in a real client, uses the mod the way a player would and writes
 * down what happened (check.log, and pictures). Only compiled with -PingameTest, never part of a jar that is given out.
 */
public final class Check {
    private static final Logger LOG = LogUtils.getLogger();
    /** Set to host:port to test on a dedicated server that is running already, rather than in a new world. */
    private static final String SERVER = System.getProperty("check.server");
    private static int phase;
    private static int stage;
    private static int waited = 20;
    private static long lastTick, started = System.currentTimeMillis();
    private static StitchPattern sent;
    private static int[] before;
    private static PatternDraft noise;

    private Check() {}

    /** Called by each loader at the end of every client tick. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        long now = System.nanoTime();
        // a slow computer runs several ticks for each frame it draws: only go on once a frame has been drawn in between
        boolean sameFrame = now - lastTick < 12_000_000L;
        lastTick = now;
        if (phase == 9 || sameFrame || waited-- > 0) return;
        waited = 3;
        try {
            if (System.currentTimeMillis() - started > 420_000) throw new IllegalStateException("took too long, at stage " + phase + "/" + stage);
            if (phase == 0) {
                if (overlay(mc) || screen() == null) return;
                log("menu reached, window " + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight());
                phase = 1;
                mc.execute(() -> {
                    if (SERVER != null) connect(mc);
                    else newWorld(mc);
                });
            } else if (phase == 1) {
                if (mc.player == null || mc.level == null) return;
                if (SERVER == null && (mc.getSingleplayerServer() == null || mc.getSingleplayerServer().getPlayerList().getPlayers().isEmpty())) return;
                Draw.open(null);
                phase = 2;
                waited = 20;
            } else if (SERVER != null ? remote(mc) : step(mc)) {
                waited = 20;
                phase = 3;
                log("done");
                phase = 9;
                new Thread(() -> {
                    try {
                        Thread.sleep(3000);   // the last picture is written in the background
                    } catch (InterruptedException ignored) {
                    }
                    Runtime.getRuntime().halt(0);
                }).start();
            }
        } catch (Throwable t) {
            LOG.error("[CHECK] failed", t);
            log("FAIL at " + phase + "/" + stage + ": " + t);
            for (StackTraceElement e : t.getStackTrace()) if (e.getClassName().startsWith("net.igobyjake")) log("    at " + e);
            for (Throwable c = t.getCause(); c != null; c = c.getCause()) log("    because " + c + (c.getStackTrace().length > 0 ? " at " + c.getStackTrace()[0] : ""));
            Runtime.getRuntime().halt(1);
        }
    }

    static void log(String s) {
        LOG.info("[CHECK] {}", s);
        try {
            Files.writeString(Path.of("check.log"), s + "\n", java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (Exception ignored) {
        }
    }

    private static void newWorld(Minecraft mc) {
        //#if MC >= 26.1
        LevelSettings settings = new LevelSettings("check", GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
        //#elif MC >= 1.21.2
        LevelSettings settings = new LevelSettings("check", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
        //#else
        LevelSettings settings = new LevelSettings("check", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
        //#endif
        mc.createWorldOpenFlows().createFreshLevel("check", settings, new WorldOptions(20261231L, false, false),
                //#if MC >= 1.20.5
                registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions()
                //#else
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions()
                //#endif
                //#if MC >= 1.20.3
                , screen()
                //#endif
        );
    }

    // ---------------------------------------------------------------- what versions do differently

    private static Screen screen() {
        //#if MC >= 26.2
        return Minecraft.getInstance().gui.screen();
        //#else
        return Minecraft.getInstance().screen;
        //#endif
    }

    private static boolean overlay(Minecraft mc) {
        //#if MC >= 26.2
        return mc.gui.overlay() != null;
        //#else
        return mc.getOverlay() != null;
        //#endif
    }

    private static void shot(Minecraft mc, String name) {
        //#if MC >= 26.2
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, done -> {});
        //#elif MC >= 1.21.6
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), 1, done -> {});
        //#else
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), done -> {});
        //#endif
    }

    private static DisplaySettings display(Screen s) throws Exception {
        return (DisplaySettings) field(s, "display");
    }

    private static String trim(Screen s) throws Exception {
        DisplaySettings d = display(s);
        return d.left() + " " + d.top() + " " + d.right() + " " + d.bottom();
    }

    /** How long the longest side of the framed piece is, in blocks. */
    private static double length(Screen s) throws Exception {
        int longest = (Integer) call(s, "longest", new Class<?>[] { boolean.class, int[].class }, field(s, "round"), field(s, "crop"));
        return longest * (double) display(s).scaleFactor() / 512;
    }

    /** Takes one of the frame's grips and pulls it right (and a corner down too) by so many screen units. */
    private static void pull(Screen s, int grip, int by) throws Exception {
        // (the picture is still sliding to its place: let it be there)
        for (String[] way : new String[][] { { "middleX", "toMiddleX" }, { "middleY", "toMiddleY" }, { "zoom", "toZoom" } }) {
            Field f = s.getClass().getDeclaredField(way[0]);
            f.setAccessible(true);
            f.setDouble(s, (Double) field(s, way[1]));
        }
        int[] f = (int[]) call(s, "frameOnScreen", new Class<?>[0]);
        double g = num(s, "guiScale");
        double x = (grip == 4 ? f[0] : f[2]) / g, y = (grip == 4 ? f[1] : (f[1] + f[3]) / 2.0) / g;
        mouse(s, x, y, x + by, grip == 4 ? y + by : y, InputConstants.MOUSE_BUTTON_LEFT);
    }

    private static void scale(Minecraft mc, int scale) {
        mc.options.guiScale().set(scale);
        //#if MC >= 26.1
        mc.resizeGui();
        //#else
        mc.resizeDisplay();
        //#endif
    }

    private static void mouse(Screen s, double x0, double y0, double x1, double y1, int button) {
        //#if MC >= 1.21.9
        MouseButtonInfo info = new MouseButtonInfo(button, 0);
        s.mouseClicked(new MouseButtonEvent(x0, y0, info), false);
        if (x0 != x1 || y0 != y1) s.mouseDragged(new MouseButtonEvent(x1, y1, info), x1 - x0, y1 - y0);
        s.mouseReleased(new MouseButtonEvent(x1, y1, info));
        //#else
        s.mouseClicked(x0, y0, button);
        if (x0 != x1 || y0 != y1) s.mouseDragged(x1, y1, button, x1 - x0, y1 - y0);
        s.mouseReleased(x1, y1, button);
        //#endif
    }

    private static void key(Screen s, String name) {
        int code = InputConstants.getKey("key.keyboard." + name).getValue();
        //#if MC >= 26.4
        s.keyPressed(new KeyEvent(code, 0, 0, false));
        //#elif MC >= 1.21.9
        s.keyPressed(new KeyEvent(code, 0, 0));
        //#else
        s.keyPressed(code, 0, 0);
        //#endif
    }

    private static void type(Screen s, String text) {
        for (char c : text.toCharArray()) {
            //#if MC >= 26.1
            s.charTyped(new CharacterEvent(c));
            //#elif MC >= 1.21.9
            s.charTyped(new CharacterEvent(c, 0));
            //#else
            s.charTyped(c, 0);
            //#endif
        }
    }

    private static boolean visible(AbstractWidget w) {
        //#if MC >= 26.4
        return w.isVisible();
        //#else
        return w.visible;
        //#endif
    }

    private static ServerLevel level(ServerPlayer p) {
        return (ServerLevel) p.level();
    }

    private static List<ItemStack> items(ServerPlayer p) {
        //#if MC >= 1.21.5
        return p.getInventory().getNonEquipmentItems();
        //#else
        return p.getInventory().items;
        //#endif
    }

    private static boolean same(ItemStack a, ItemStack b) {
        //#if MC >= 1.20.5
        return ItemStack.isSameItemSameComponents(a, b);
        //#else
        return ItemStack.isSameItemSameTags(a, b);
        //#endif
    }

    private static void name(ItemStack stack, String name) {
        //#if MC >= 1.20.5
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        //#else
        stack.setHoverName(Component.literal(name));
        //#endif
    }

    private static boolean hasRecipe(ServerLevel level, String name) {
        //#if MC >= 1.21.2
        return level.recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, HobbyCrossStitch.id(name))).isPresent();
        //#else
        return level.getRecipeManager().byKey(HobbyCrossStitch.id(name)).isPresent();
        //#endif
    }

    private static ItemStack craft(ServerLevel level, ItemStack... items) {
        NonNullList<ItemStack> list = NonNullList.withSize(9, ItemStack.EMPTY);
        for (int i = 0; i < items.length; i++) list.set(i * 2 % 9, items[i]);
        //#if MC >= 1.21
        var grid = CraftingInput.of(3, 3, list);
        //#else
        var menu = new AbstractContainerMenu(null, -1) {
            @Override public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player p, int i) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(net.minecraft.world.entity.player.Player p) { return true; }
        };
        var grid = new TransientCraftingContainer(menu, 3, 3, list);
        //#endif
        //#if MC >= 26.1
        return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, grid, level).map(r -> r.value().assemble(grid)).orElse(ItemStack.EMPTY);
        //#elif MC >= 1.21.2
        return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, grid, level).map(r -> r.value().assemble(grid, level.registryAccess())).orElse(ItemStack.EMPTY);
        //#elif MC >= 1.20.2
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level).map(r -> r.value().assemble(grid, level.registryAccess())).orElse(ItemStack.EMPTY);
        //#else
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level).map(r -> r.assemble(grid, level.registryAccess())).orElse(ItemStack.EMPTY);
        //#endif
    }

    private static BlockEntity reload(ServerLevel level, BlockEntity be) {
        //#if MC >= 1.20.5
        return BlockEntity.loadStatic(be.getBlockPos(), be.getBlockState(), be.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        //#else
        return BlockEntity.loadStatic(be.getBlockPos(), be.getBlockState(), be.saveWithFullMetadata());
        //#endif
    }

    private static List<ItemStack> drops(ServerLevel level, BlockPos pos, BlockEntity be) {
        //#if MC >= 26.4
        return net.minecraft.world.level.block.Block.getDrops(level.getBlockState(pos), level, pos, be, null, ItemStack.EMPTY);
        //#else
        return net.minecraft.world.level.block.Block.getDrops(level.getBlockState(pos), level, pos, be);
        //#endif
    }

    private static ItemStack pick(ServerLevel level, BlockPos pos) {
        //#if MC >= 1.21.4
        return level.getBlockState(pos).getCloneItemStack(level, pos, false);
        //#else
        return level.getBlockState(pos).getBlock().getCloneItemStack(level, pos, level.getBlockState(pos));
        //#endif
    }

    private static void becomes(CrossStitchBlockEntity be, ItemStack stack) {
        //#if MC >= 1.20.5
        be.applyComponentsFromItemStack(stack);
        //#else
        be.load(new CompoundTag());
        be.setFromItem(stack);
        //#endif
    }

    /** Things as a 1.20.4 (or older) world holds them: a hung piece, and a piece in the inventory. */
    private static void oldWorld(ServerPlayer p) {
        //#if MC >= 1.20.5
        CompoundTag data = new CompoundTag();
        data.putByteArray("data", sent.bytes());
        CompoundTag framing = new CompoundTag();
        framing.putInt("scale", 2);
        framing.putInt("margin", 3);
        framing.putInt("dx", 1);
        framing.putInt("dy", 0);
        CompoundTag old = new CompoundTag();
        old.put("pattern", data);
        old.put("display", framing);
        old.putByte("round", (byte) 1);

        ServerLevel level = level(p);
        CompoundTag block = old.copy();
        block.putString("id", "hobbycrossstitch:cross_stitch");
        var be = (CrossStitchBlockEntity) BlockEntity.loadStatic(new BlockPos(0, -58, -2), ModBlocks.FRAMED_CROSS_STITCH.get().defaultBlockState(), block, level.registryAccess());
        ok("a piece hung in an older world is read", be != null && sent.equals(be.getPattern()) && be.isRound() && be.getDisplay().equals(new DisplaySettings(2, 2, 3, 4, 3)));

        CompoundTag custom = new CompoundTag();
        custom.put("hobbycrossstitch", old);
        ItemStack stack = new ItemStack(ModItems.FRAMED_CROSS_STITCH.get());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(custom));
        p.getInventory().clearContent();
        p.getInventory().add(stack);
        //#endif
    }

    private static void oldWorldAfter(ServerPlayer p) {
        //#if MC >= 1.20.5
        ItemStack now = items(p).stream().filter(i -> i.is(ModItems.FRAMED_CROSS_STITCH.get())).findFirst().orElse(ItemStack.EMPTY);
        ItemStack want = FramedCrossStitchItem.create(sent);
        PieceData.setRound(want, true);
        PieceData.setDisplay(want, new DisplaySettings(2, 2, 3, 4, 3));
        ok("a piece carried over from an older world becomes one of today's: " + now, ItemStack.matches(now, want));
        //#endif
    }

    // ---------------------------------------------------------------- tools

    private static void ok(String what, boolean good) {
        log((good ? "PASS " : "FAIL ") + what);
    }

    private static Object field(Object of, String name) throws Exception {
        Field f = of.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(of);
    }

    private static int num(Object of, String name) throws Exception {
        return ((Number) field(of, name)).intValue();
    }

    private static Object call(Object of, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = of.getClass().getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(of, args);
    }

    private static <T> T server(Minecraft mc, Callable<T> job) throws Exception {
        return mc.getSingleplayerServer().submit(() -> {
            try {
                return job.call();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }).get();
    }

    private static ServerPlayer player(Minecraft mc) {
        return mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
    }

    private static boolean press(Screen s, String label, int nth) {
        List<String> seen = new ArrayList<>();
        for (var child : s.children()) {
            if (!(child instanceof AbstractWidget w)) continue;
            seen.add(w.getMessage().getString());
            if (visible(w) && w.getMessage().getString().equals(label) && nth-- == 0) {
                double x = w.getX() + w.getWidth() / 2.0, y = w.getY() + w.getHeight() / 2.0;
                mouse(s, x, y, x, y, InputConstants.MOUSE_BUTTON_LEFT);
                return true;
            }
        }
        ok("find button '" + label + "' among " + seen, false);
        return false;
    }

    /** Presses, drags and lets go over the hoop, from one of its cells to another. {@code button}: 0 left, 1 right. */
    private static void drag(Screen s, int c0, int r0, int c1, int r1, int button) throws Exception {
        double cell = num(s, "cellPx"), ox = num(s, "originPxX"), oy = num(s, "originPxY"), g = num(s, "guiScale");
        mouse(s, (ox + (c0 + 0.5) * cell) / g, (oy + (r0 + 0.5) * cell) / g, (ox + (c1 + 0.5) * cell) / g, (oy + (r1 + 0.5) * cell) / g,
                button == 0 ? InputConstants.MOUSE_BUTTON_LEFT : InputConstants.MOUSE_BUTTON_RIGHT);
    }

    private static PatternDraft draft(Screen s) throws Exception {
        return (PatternDraft) field(s, "draft");
    }

    private static void connect(Minecraft mc) {
        //#if MC >= 1.20.2
        var data = new net.minecraft.client.multiplayer.ServerData("check", SERVER, net.minecraft.client.multiplayer.ServerData.Type.OTHER);
        //#else
        var data = new net.minecraft.client.multiplayer.ServerData("check", SERVER, false);
        //#endif
        net.minecraft.client.gui.screens.ConnectScreen.startConnecting(screen(), mc, net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(SERVER), data, false
                //#if MC >= 1.20.5
                , null
                //#endif
        );
    }

    private static void hold(Minecraft mc, int slot) {
        //#if MC >= 1.21.5
        mc.player.getInventory().setSelectedSlot(slot);
        //#else
        mc.player.getInventory().selected = slot;
        //#endif
    }

    private static int slotOfPiece(Minecraft mc) {
        for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).is(ModItems.FRAMED_CROSS_STITCH.get())) return i;
        return -1;
    }

    /** On a dedicated server, where everything really is packed up and sent: what comes back must be what was sent. */
    private static boolean remote(Minecraft mc) throws Exception {
        Screen s = screen();
        switch (stage) {
            case 0 -> {
                for (String command : List.of("gamemode survival", "clear", "fill -4 -60 -3 4 -56 -3 minecraft:birch_planks", "tp @s 0.5 -60 0.5 180 0", "give @s hobbycrossstitch:hoop", "give @s minecraft:paper 3")) mc.player.connection.sendCommand(command);
                stage = 1;
                waited = 40;
            }
            case 1 -> {
                ok("server: joined and given a hoop: " + mc.player.getInventory().getItem(0), mc.player.getInventory().getItem(0).is(ModItems.HOOP.get()));
                hold(mc, 0);
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                stage = 2;
                waited = 20;
            }
            case 2 -> {
                ok("server: the stitching screen opens", s != null && s.getClass().getSimpleName().equals("HoopScreen"));
                PatternDraft all = new PatternDraft();
                all.title = "Worst case";
                Random random = new Random(2);
                for (int y = 0; y < 256; y++) for (int x = 0; x < 256; x++) all.stitch(x, y, FlossPalette.all().get(random.nextInt(255)));
                Path file = Path.of("config/hobbycrossstitch/patterns/worst.oxs");
                Files.createDirectories(file.getParent());
                OxsFormat.write(all, file);
                call(s, "loadPattern", new Class<?>[] { Path.class }, file);
                sent = StitchPattern.fromDraft(draft(s));
                press(s, "Take Off Hoop", 0);
                stage = 3;
                waited = 60;
            }
            case 3 -> {
                int slot = slotOfPiece(mc);
                ok("server: the biggest cloth there can be (" + sent.packedSize() + " bytes) came back as a finished piece", slot >= 0 && sent.equals(PieceData.pattern(mc.player.getInventory().getItem(slot))));
                ok("server: the hoop is empty again", !PieceData.hasPattern(mc.player.getInventory().getItem(0)));
                hold(mc, slot);
                waited = 10;
                stage = 4;
            }
            case 4 -> {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                press(screen(), "-", 0);
                press(screen(), "-", 0);
                press(screen(), "Size", 0);
                key(screen(), "right");
                press(screen(), "Done", 0);
                waited = 30;
                stage = 5;
            }
            case 5 -> {
                DisplaySettings display = PieceData.display(mc.player.getMainHandItem());
                ok("server: the framing came back: " + display, display.scale() == 1 && display.left() == -2 && display.bottom() == -2);
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(new Vec3(0.5, -57.5, -2), Direction.SOUTH, new BlockPos(0, -58, -3), false));
                waited = 60;
                stage = 6;
            }
            case 6 -> {
                ok("server: it hangs, with its stitches", mc.level.getBlockEntity(new BlockPos(0, -58, -2)) instanceof CrossStitchBlockEntity be && sent.equals(be.getPattern()) && be.getDisplay().scale() == 1 && mc.player.getMainHandItem().isEmpty());
                mc.player.connection.sendCommand("tp @s 2000 -60 0");   // far away and back, so that the server has to send it again
                waited = 60;
                stage = 7;
            }
            case 7 -> {
                mc.player.connection.sendCommand("tp @s 0.5 -60 1.5 180 -10");
                waited = 80;
                stage = 8;
            }
            case 8 -> {
                ok("server: still so after going away and coming back", mc.level.getBlockEntity(new BlockPos(0, -58, -2)) instanceof CrossStitchBlockEntity be && sent.equals(be.getPattern()) && be.getDisplay().scale() == 1);
                shot(mc, "server_hung");
                return true;
            }
            default -> { }
        }
        return false;
    }

    /** One step; true when all is done. */
    private static boolean step(Minecraft mc) throws Exception {
        Screen s = screen();
        switch (stage) {
            case 0 -> {
                server(mc, () -> {
                    ServerPlayer p = player(mc);
                    ServerLevel level = level(p);
                    p.setGameMode(GameType.SURVIVAL);
                    p.connection.teleport(0.5, -60, 0.5, 180, 0);
                    for (int x = -4; x <= 4; x++) for (int y = 0; y < 5; y++) level.setBlockAndUpdate(new BlockPos(x, -60 + y, -3), Blocks.BIRCH_PLANKS.defaultBlockState());
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HOOP.get()));
                    return null;
                });
                stage = 1;
            }
            case 1 -> {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                ok("a hoop without paper does not open", screen() == null);
                server(mc, () -> player(mc).getInventory().add(new ItemStack(Items.PAPER, 3)));
                stage = 2;
            }
            case 2 -> {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                stage = 3;
            }
            case 3 -> {
                ok("using the hoop opens the stitching screen", s != null && s.getClass().getSimpleName().equals("HoopScreen"));
                ok("one paper was used", server(mc, () -> player(mc).getInventory().countItem(Items.PAPER)) == 2);
                press(s, "All Threads", 0);
                press(s, "Color code", 0);
                type(s, "666");
                key(s, "enter");
                ok("typing 666 and Enter picks that red: " + field(s, "color"), field(s, "color").toString().contains("666"));
                drag(s, 10, 10, 40, 10, 0);
                drag(s, 10, 12, 40, 30, 0);
                ok("dragging stitches a line without gaps: " + draft(s).stitchCount(), draft(s).stitchCount() == 31 + 31);
                drag(s, 20, 10, 20, 10, 1);
                ok("right click unpicks one", draft(s).stitchCount() == 61);
                s.setFocused(null);
                press(s, "Undo", 0);
                ok("undo brings it back", draft(s).stitchCount() == 62);
                press(s, "Unpick", 0);
                drag(s, 10, 12, 10, 12, 0);
                ok("the unpick tool takes one out", draft(s).stitchCount() == 61);
                press(s, "Undo", 0);
                press(s, "Pick", 0);
                call(s, "setColor", new Class<?>[] { net.igobyjake.hobbycrossstitch.pattern.Floss.class }, FlossPalette.BLACK);
                drag(s, 12, 10, 12, 10, 0);
                ok("the pick tool takes the color, and goes back to stitching: " + field(s, "color") + " " + field(s, "tool"), field(s, "color").toString().contains("666") && field(s, "tool").toString().equals("STITCH") && draft(s).stitchCount() == 62);
                int x = num(s, "viewX");
                press(s, ">", 0);
                ok("the arrow moves the hoop to the next grid line: " + x + " to " + num(s, "viewX"), num(s, "viewX") > x && num(s, "viewX") % 10 == 0);
                press(s, "Color code", 0);
                type(s, "4010");
                key(s, "enter");
                for (int r = 34; r < 38; r++) drag(s, 10, r, 50, r, 0);
                ok("variegated thread changes shade: " + draft(s).palette.size() + " colours", draft(s).palette.size() > 5);
                press(s, "Color code", 0);
                type(s, "E168");
                key(s, "enter");
                for (int r = 42; r < 46; r++) drag(s, 10, r, 50, r, 0);
                ok("metallic thread", draft(s).hasMetallic());
                s.setFocused(null);
                stage = 4;
                waited = 8;
            }
            case 4 -> {
                shot(mc, "check_1_hoop");
                press(s, "Piece", 0);
                before = new int[] { num(s, "viewX"), num(s, "viewY") };
                for (int i = 0; i < 40; i++) {
                    key(s, "up");
                    key(s, "left");
                }
                ok("scrolled to the numbers above and beside the cloth: " + num(s, "viewX") + " " + num(s, "viewY"), num(s, "viewX") == -num(s, "sideHeader") && num(s, "viewY") == -10);
                stage = 41;
                waited = 12;
            }
            case 41 -> {
                shot(mc, "check_1_numbers");
                call(s, "moveViewTo", new Class<?>[] { int.class, int.class }, before[0], before[1]);
                int cells = num(s, "view");
                press(s, "-", 0);
                ok("zooming out shows more cells: " + cells + " to " + num(s, "view"), num(s, "view") > cells);
                int out = num(s, "view"), corner = num(s, "viewX");
                double x = num(s, "originPxX") / (double) num(s, "guiScale") + 1, y = num(s, "originPxY") / (double) num(s, "guiScale") + 1;
                call(s, "zoomAt", new Class<?>[] { double.class, double.class, int.class }, x, y, 1);
                ok("Ctrl + wheel zooms in where the mouse is: " + out + " to " + num(s, "view") + " cells, corner " + corner + " to " + num(s, "viewX"), num(s, "view") == cells && Math.abs(num(s, "viewX") - corner) <= 5);
                call(s, "zoomAt", new Class<?>[] { double.class, double.class, int.class }, x, y, -1);
                ok("and out again", num(s, "view") == out);
                press(s, "Round", 0);
                ok("the hoop turns round", (Boolean) field(s, "round"));
                for (int i = 0; i < 40; i++) key(s, "up");
                for (int i = 0; i < 40; i++) key(s, "left");
                ok("scrolled up to the numbers: " + num(s, "viewY"), num(s, "viewY") == -10);
                stage = 5;
                waited = 8;
            }
            case 5 -> {
                shot(mc, "check_2_round_numbers");
                for (int i = 0; i < 9; i++) key(s, "right");
                press(s, "Line", 0);
                ok("line mode", field(s, "tool").toString().equals("LINE"));
                int lines = draft(s).lines.size();
                drag(s, 20, 20, 30, 25, 0);
                ok("a line is sewn", draft(s).lines.size() == lines + 1);
                press(s, "Stitch", 0);
                // the worst cloth there can be: every one of 65536 cells a random colour
                noise = new PatternDraft();
                noise.title = "Worst case";
                var all = FlossPalette.all();
                Random random = new Random(1);
                for (int y = 0; y < 256; y++) for (int cx = 0; cx < 256; cx++) noise.stitch(cx, y, all.get(random.nextInt(255)));
                Path file = Path.of("config/hobbycrossstitch/patterns/worst.oxs");
                Files.createDirectories(file.getParent());
                OxsFormat.write(noise, file);
                call(s, "loadPattern", new Class<?>[] { Path.class }, file);
                sent = StitchPattern.fromDraft(draft(s));
                log("the worst cloth packs to " + sent.packedSize() + " bytes");
                ok("saving and loading .oxs keeps every stitch", sent.stitchCount() == 65536 && sent.colorCount() == StitchPattern.fromDraft(noise).colorCount());
                press(s, "Load...", 0);
                stage = 6;
                waited = 6;
            }
            case 6 -> {
                ok("the file list opens: " + s.getClass().getSimpleName(), s.getClass().getSimpleName().equals("FilePickerScreen"));
                Files.writeString(Path.of("config/hobbycrossstitch/patterns/New One.oxs"), "<chart></chart>");
                stage = 7;
                waited = 27;
            }
            case 7 -> {
                boolean shown = s.children().stream().anyMatch(c -> c instanceof AbstractWidget w && w.getMessage().getString().equals("New One.oxs"));
                ok("a file added while the list is open shows up", shown);
                shot(mc, "check_3_files");
                Files.delete(Path.of("config/hobbycrossstitch/patterns/New One.oxs"));
                s.onClose();
                waited = 8;
                stage = 8;
            }
            case 8 -> {
                ok("the big cloth reached the hoop on the server", sent.equals(server(mc, () -> PieceData.pattern(player(mc).getMainHandItem()))));
                press(s, "Start Over...", 0);
                stage = 9;
            }
            case 9 -> {
                ok("reset asks first: " + s.getClass().getSimpleName(), s instanceof net.minecraft.client.gui.screens.ConfirmScreen);
                press(s, "Yes", 0);
                stage = 10;
            }
            case 10 -> {
                ok("reset clears the cloth", draft(s).isBlank());
                press(s, "Undo", 0);
                ok("undo brings the whole cloth back", draft(s).stitchCount() == 65536);
                call(s, "loadPattern", new Class<?>[] { Path.class }, testPiece());
                sent = StitchPattern.fromDraft(draft(s));
                shot(mc, "check_4_basket_before");
                waited = 8;
                stage = 11;
            }
            case 11 -> {
                shot(mc, "check_4_basket");
                Path pdf = Path.of("config/hobbycrossstitch/reference/test.pdf");
                Files.createDirectories(pdf.getParent());
                Files.write(pdf, pdf());
                press(s, "Pattern", 0);
                Object reference = field(s, "reference");
                call(reference, "open", new Class<?>[] { Path.class }, pdf);
                stage = 12;
                waited = 42;
            }
            case 12 -> {
                Object reference = field(s, "reference");
                ok("a PDF opens in the pattern viewer, " + field(reference, "imageWidth") + "x" + field(reference, "imageHeight") + ", error " + field(reference, "error"), field(reference, "texture") != null);
                shot(mc, "check_5_pdf");
                scale(mc, 3);
                stage = 121;
                waited = 8;
            }
            case 121 -> {
                // the smallest window the game really gets: 426 x 240
                shot(mc, "check_5_small_pattern");
                press(s, "All Threads", 0);
                stage = 122;
                waited = 8;
            }
            case 122 -> {
                shot(mc, "check_5_small_threads");
                press(s, "Color code", 0);
                type(s, "blue");
                stage = 123;
                waited = 8;
            }
            case 123 -> {
                shot(mc, "check_5_small_search");
                press(s, "Piece", 0);
                stage = 124;
                waited = 8;
            }
            case 124 -> {
                shot(mc, "check_5_small_piece");
                scale(mc, 2);
                stage = 125;
                waited = 8;
            }
            case 125 -> {
                shot(mc, "check_5_piece");
                press(s, "Take Off Hoop", 0);
                waited = 8;
                stage = 130;
            }
            case 130 -> {
                ok("taking off closes the screen first", screen() == null);
                server(mc, () -> {
                    ServerPlayer p = player(mc);
                    ItemStack piece = items(p).stream().filter(i -> i.is(ModItems.FRAMED_CROSS_STITCH.get())).findFirst().orElse(ItemStack.EMPTY);
                    ItemStack two = piece.copyWithCount(2);
                    PieceData.setDisplay(two, new DisplaySettings(2, 2, 3, 4, 3));
                    piece.setCount(0);
                    // a hoop that has cloth already keeps it, whatever is in the other hand
                    ItemStack busy = new ItemStack(ModItems.HOOP.get());
                    PieceData.setPattern(busy, StitchPattern.EMPTY);
                    p.setItemInHand(InteractionHand.MAIN_HAND, busy);
                    p.setItemInHand(InteractionHand.OFF_HAND, two);
                    busy.use(p.level(), p, InteractionHand.MAIN_HAND);
                    ok("a hoop with cloth on it leaves the finished piece alone", p.getOffhandItem().getCount() == 2 && PieceData.pattern(busy).isBlank());
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HOOP.get()));
                    return null;
                });
                stage = 131;
                waited = 8;
            }
            case 131 -> {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                stage = 132;
                waited = 6;
            }
            case 132 -> {
                ok("an empty hoop with a finished piece in the other hand opens with its stitches", s != null && s.getClass().getSimpleName().equals("HoopScreen") && sent.equals(StitchPattern.fromDraft(draft(s))));
                ok("and its round shape", (Boolean) field(s, "round"));
                shot(mc, "check_5b_back_on_hoop");
                server(mc, () -> {
                    ServerPlayer p = player(mc);
                    ok("one piece and no paper was used", p.getOffhandItem().getCount() == 1 && p.getInventory().countItem(Items.PAPER) == 2);
                    ok("the hoop on the server holds it, without the old framing", sent.equals(PieceData.pattern(p.getMainHandItem())) && PieceData.isRound(p.getMainHandItem()) && PieceData.display(p.getMainHandItem()).scale() == 0);
                    p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                    return null;
                });
                int before = draft(s).stitchCount();
                int bare = -1;
                for (int c = 0; c < 256 && bare < 0; c++) if (draft(s).stitchCount() == before) {
                    drag(s, num(s, "view") / 2, 5 + c, num(s, "view") / 2, 5 + c, 1);
                    bare = draft(s).stitchCount() < before ? c : -1;
                    if (c > 40) break;
                }
                ok("it can be worked on: unpicking takes " + before + " to " + draft(s).stitchCount(), draft(s).stitchCount() < before);
                s.setFocused(null);
                while (draft(s).stitchCount() < before) if (!press(s, "Undo", 0)) break;
                press(s, "Take Off Hoop", 0);
                waited = 8;
                stage = 133;
            }
            case 133 -> {
                // the other way round, and in creative: use the piece, with the empty hoop in the other hand
                server(mc, () -> {
                    ServerPlayer p = player(mc);
                    ItemStack piece = items(p).stream().filter(i -> i.is(ModItems.FRAMED_CROSS_STITCH.get())).findFirst().orElse(ItemStack.EMPTY);
                    ItemStack one = piece.copy();
                    piece.setCount(0);
                    p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.HOOP.get()));
                    p.setItemInHand(InteractionHand.MAIN_HAND, one);
                    p.setGameMode(GameType.CREATIVE);
                    return null;
                });
                stage = 134;
                waited = 8;
            }
            case 134 -> {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                stage = 135;
                waited = 6;
            }
            case 135 -> {
                ok("using the piece with an empty hoop in the other hand opens the hoop with its stitches", s != null && s.getClass().getSimpleName().equals("HoopScreen") && sent.equals(StitchPattern.fromDraft(draft(s))));
                server(mc, () -> {
                    ServerPlayer p = player(mc);
                    ok("the piece moved to the hoop, in creative too: " + p.getMainHandItem() + " / " + p.getOffhandItem(), p.getMainHandItem().isEmpty() && sent.equals(PieceData.pattern(p.getOffhandItem())));
                    p.setGameMode(GameType.SURVIVAL);
                    return null;
                });
                press(s, "Take Off Hoop", 0);
                waited = 8;
                stage = 136;
            }
            case 136 -> {
                server(mc, () -> {
                    ServerPlayer p = player(mc);
                    ItemStack main = p.getMainHandItem();
                    p.setItemInHand(InteractionHand.MAIN_HAND, p.getOffhandItem());
                    p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                    if (!main.isEmpty()) p.getInventory().add(main);
                    return null;
                });
                stage = 13;
                waited = 8;
            }
            case 13 -> {
                ok("taking off closes the screen", screen() == null);
                server(mc, () -> {
                    ServerPlayer p = player(mc);
                    ServerLevel level = level(p);
                    ok("the hoop is empty again and still round", !PieceData.hasPattern(p.getMainHandItem()) && PieceData.isRound(p.getMainHandItem()));
                    ItemStack piece = items(p).stream().filter(i -> i.is(ModItems.FRAMED_CROSS_STITCH.get())).findFirst().orElse(ItemStack.EMPTY);
                    ok("the finished piece holds the stitches and the round shape", sent.equals(PieceData.pattern(piece)) && PieceData.isRound(piece));
                    ok("it is named after its pattern: " + piece.getHoverName().getString(), piece.getHoverName().getString().equals("Test Piece"));
                    ItemStack paper = new ItemStack(Items.PAPER), stick = new ItemStack(Items.STICK);
                    ItemStack copies = craft(level, piece, paper, paper, paper);
                    ok("piece + 3 paper = 4 equal pieces: " + copies, copies.getCount() == 4 && same(copies, piece));
                    ok("two pieces do not craft", craft(level, piece, piece).isEmpty());
                    ok("8 sticks = hoop", hasRecipe(level, "hoop"));
                    ItemStack framed = piece.copy();
                    long items = BuiltInRegistries.ITEM.keySet().stream().filter(k -> k.getNamespace().equals("hobbycrossstitch")).count();
                    ok("only the hoop and the finished piece are left: " + items + " items", items == 2);
                    name(framed, "Named on an anvil");
                    p.getInventory().clearContent();
                    p.setItemInHand(InteractionHand.MAIN_HAND, framed);
                    return null;
                });
                stage = 14;
                waited = 8;
            }
            case 14 -> {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                ok("using it in the air opens the framing screen", screen() != null && screen().getClass().getSimpleName().equals("PieceScreen"));
                stage = 140;
                waited = 6;
            }
            case 140 -> {
                shot(mc, "check_6_a_round");
                double wide = length(s);
                pull(s, 1, 30);
                ok("a round frame grows around its middle: " + wide + " to " + length(s) + ", " + trim(s), display(s).left() > 1 && display(s).left() == display(s).right() && display(s).left() == display(s).top());
                press(s, "Square", 0);
                press(s, "Fit the stitching", 0);
                pull(s, 1, 24);
                ok("pulling one side moves that side only: " + trim(s), display(s).right() > 1 && display(s).left() == 1 && display(s).top() == 1 && display(s).bottom() == 1);
                pull(s, 4, 20);
                ok("a corner moves two, over the stitching too: " + trim(s), display(s).left() < 0 && display(s).top() < 0 && display(s).bottom() == 1);
                stage = 141;
                waited = 12;
            }
            case 141 -> {
                shot(mc, "check_6_b_trimmed");
                press(s, "Fit the stitching", 0);
                press(s, "Size", 0);
                press(s, "1", 0);
                ok("one block is one block: " + display(s) + " " + length(s), Math.abs(length(s) - 1) < 0.006);
                press(s, "3/4", 0);
                ok("three quarters too: " + display(s) + " " + length(s), Math.abs(length(s) - 0.75) < 0.006);
                stage = 142;
                waited = 12;
            }
            case 142 -> {
                shot(mc, "check_6_c_size");
                scale(mc, 3);
                stage = 143;
                waited = 12;
            }
            case 143 -> {
                shot(mc, "check_6_d_small");
                press(s, "Frame", 0);
                press(s, "Round", 0);
                stage = 144;
                waited = 12;
            }
            case 144 -> {
                shot(mc, "check_6_e_small_frame");
                scale(mc, 2);
                press(screen(), "Fit the stitching", 0);
                press(screen(), "Size", 0);
                press(screen(), "1", 0);
                ok("a round one as well: " + display(screen()) + " " + length(screen()), Math.abs(length(screen()) - 1) < 0.006);
                press(screen(), "Frame", 0);
                press(screen(), "Fit the stitching", 0);
                key(screen(), "right");
                press(screen(), "Size", 0);
                for (int i = 0; i < 7; i++) key(screen(), "left");
                for (int i = 0; i < 4; i++) key(screen(), "right");
                stage = 15;
                waited = 12;
            }
            case 15 -> {
                shot(mc, "check_6_framing");
                press(s, "Done", 0);
                stage = 16;
                waited = 8;
            }
            case 16 -> {
                DisplaySettings display = server(mc, () -> PieceData.display(player(mc).getMainHandItem()));
                ok("the framing reached the server: " + display, display.scale() == 2 && display.left() == 0 && display.right() == 2);
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(new Vec3(0.5, -57.5, -2), Direction.SOUTH, new BlockPos(0, -58, -3), false));
                stage = 17;
                waited = 12;
            }
            case 17 -> {
                shot(mc, "check_7_hung");
                BlockPos pos = new BlockPos(0, -58, -2);
                ok("the client sees the hung piece with its stitches", mc.level.getBlockEntity(pos) instanceof CrossStitchBlockEntity be && sent.equals(be.getPattern()) && be.isRound() && be.getDisplay().scale() == 2);
                server(mc, () -> {
                    ServerPlayer p = player(mc);
                    ServerLevel level = level(p);
                    ok("the item was used up", p.getMainHandItem().isEmpty());
                    var be = (CrossStitchBlockEntity) level.getBlockEntity(pos);
                    ItemStack was = be.toItem();
                    var again = (CrossStitchBlockEntity) reload(level, be);
                    ok("it is the same after saving and loading", again != null && ItemStack.matches(again.toItem(), was));
                    ItemStack picked = pick(level, pos);
                    ok("pick block gives the same piece", ItemStack.matches(picked, was));
                    List<ItemStack> drops = drops(level, pos, be);
                    ok("breaking drops the same piece, anvil name included: " + drops, drops.size() == 1 && ItemStack.matches(drops.get(0), was) && was.getHoverName().getString().equals("Named on an anvil"));
                    // a plain one must drop without any leftovers, so that it stacks
                    ItemStack plain = new ItemStack(ModItems.FRAMED_CROSS_STITCH.get());
                    PieceData.setPattern(plain, sent);
                    becomes(be, plain);
                    ItemStack drop = drops(level, pos, be).get(0);
                    ok("a plain piece drops exactly as it was, so it stacks: " + drop, ItemStack.matches(drop, plain));
                    level.removeBlock(pos.north(), false);
                    ok("it falls when the wall behind goes", level.getBlockState(pos).isAir());
                    // standing, turned to face the player
                    p.setItemInHand(InteractionHand.MAIN_HAND, plain.copyWithCount(2));
                    return null;
                });
                stage = 18;
                waited = 8;
            }
            case 18 -> {
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(new Vec3(1.5, -60, -0.5), Direction.UP, new BlockPos(1, -61, -1), false));
                stage = 19;
                waited = 12;
            }
            case 19 -> {
                ok("on the floor it stands, facing the player: " + mc.level.getBlockState(new BlockPos(1, -60, -1)), mc.level.getBlockState(new BlockPos(1, -60, -1)).toString().contains("standing=true") && mc.level.getBlockState(new BlockPos(1, -60, -1)).toString().contains("rotation=0"));
                server(mc, () -> {
                    player(mc).connection.teleport(0.9, -60, 0.9, 195, 42);
                    player(mc).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    return null;
                });
                stage = 190;
                waited = 12;
            }
            case 190 -> {
                shot(mc, "check_8_standing");
                server(mc, () -> {
                    oldWorld(player(mc));
                    return null;
                });
                stage = 20;
                waited = 10;
            }
            case 20 -> {
                server(mc, () -> {
                    oldWorldAfter(player(mc));
                    return null;
                });
                return true;
            }
            default -> { }
        }
        return false;
    }

    /** Plain stripes, drawn here so that no pattern files are needed. */
    private static Path testPiece() throws Exception {
        PatternDraft draft = new PatternDraft();
        draft.title = "Test Piece";
        var all = FlossPalette.all();
        for (int y = 80; y < 176; y++) for (int x = 90; x < 166; x++) draft.stitch(x, y, all.get((x / 8 + y / 8) % 9 * 20));
        Path file = Path.of("config/hobbycrossstitch/patterns/test piece.oxs");
        Files.createDirectories(file.getParent());
        OxsFormat.write(draft, file);
        return file;
    }

    /** A tiny one-page PDF with a red box on it. */
    private static byte[] pdf() {
        String content = "1 0 0 rg 50 50 100 60 re f 0 0 1 RG 4 w 20 20 160 160 re S";
        StringBuilder out = new StringBuilder("%PDF-1.4\n");
        String[] objects = { "<< /Type /Catalog /Pages 2 0 R >>", "<< /Type /Pages /Kids [3 0 R] /Count 1 >>", "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 200] /Contents 4 0 R /Resources << >> >>",
                "<< /Length " + content.length() + " >>\nstream\n" + content + "\nendstream" };
        int[] at = new int[objects.length];
        for (int i = 0; i < objects.length; i++) {
            at[i] = out.length();
            out.append(i + 1).append(" 0 obj\n").append(objects[i]).append("\nendobj\n");
        }
        int xref = out.length();
        out.append("xref\n0 5\n0000000000 65535 f \n");
        for (int a : at) out.append(String.format("%010d 00000 n \n", a));
        out.append("trailer << /Size 5 /Root 1 0 R >>\nstartxref\n").append(xref).append("\n%%EOF\n");
        return out.toString().getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
    }
}
