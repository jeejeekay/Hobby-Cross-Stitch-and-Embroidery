package net.igobyjake.hcsphoto;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import net.igobyjake.hobbycrossstitch.PieceData;
import net.igobyjake.hobbycrossstitch.block.CrossStitchBlockEntity;
import net.igobyjake.hobbycrossstitch.block.ModBlocks;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** CI only: uses the mod the way a player would, in a real client and world, and writes down what happened. */
final class Check {
    private static int stage;
    private static int waited;
    private static PatternDraft noise;
    private static StitchPattern sent;

    private static void ok(String what, boolean good) {
        PhotoMod.log((good ? "PASS " : "FAIL ") + what);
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
        Method m = (of instanceof Class<?> c ? c : of.getClass()).getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(of instanceof Class<?> ? null : of, args);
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

    private static void shot(Minecraft mc, String name) throws Exception {
        Files.createDirectories(Path.of("screenshots"));
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(Path.of("screenshots", name + ".png"));
        }
    }

    private static boolean press(Screen s, String label, int nth) {
        for (var child : s.children()) {
            if (child instanceof AbstractWidget w && w.visible && w.getMessage().getString().equals(label) && nth-- == 0) {
                double x = w.getX() + w.getWidth() / 2.0, y = w.getY() + w.getHeight() / 2.0;
                s.mouseClicked(x, y, 0);
                s.mouseReleased(x, y, 0);
                return true;
            }
        }
        ok("find button '" + label + "' among " + s.children().stream().filter(c -> c instanceof AbstractWidget).map(c -> ((AbstractWidget) c).getMessage().getString()).toList(), false);
        return false;
    }

    private static void drag(Screen s, int c0, int r0, int c1, int r1, int button) throws Exception {
        double cell = num(s, "cellPx"), ox = num(s, "originPxX"), oy = num(s, "originPxY"), g = num(s, "guiScale");
        double x0 = (ox + (c0 + 0.5) * cell) / g, y0 = (oy + (r0 + 0.5) * cell) / g, x1 = (ox + (c1 + 0.5) * cell) / g, y1 = (oy + (r1 + 0.5) * cell) / g;
        s.mouseClicked(x0, y0, button);
        if (c0 != c1 || r0 != r1) s.mouseDragged(x1, y1, button, x1 - x0, y1 - y0);
        s.mouseReleased(x1, y1, button);
    }

    private static void type(Screen s, String text) {
        for (char c : text.toCharArray()) s.charTyped(c, 0);
    }

    private static PatternDraft draft(Screen s) throws Exception {
        return (PatternDraft) field(s, "draft");
    }

    private static ItemStack craft(ServerLevel level, ItemStack... items) {
        NonNullList<ItemStack> list = NonNullList.withSize(9, ItemStack.EMPTY);
        for (int i = 0; i < items.length; i++) list.set(i * 2 % 9, items[i]);
        var menu = new AbstractContainerMenu(null, -1) {
            @Override public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player p, int i) { return ItemStack.EMPTY; }
            @Override public boolean stillValid(net.minecraft.world.entity.player.Player p) { return true; }
        };
        var grid = new TransientCraftingContainer(menu, 3, 3, list);
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level).map(r -> r.assemble(grid, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    /** One step; true when all is done. */
    static boolean step(Minecraft mc) throws Exception {
        if (waited > 0) {
            waited--;
            return false;
        }
        waited = 2;
        Screen s = mc.screen;
        switch (stage) {
            case 0 -> {
                mc.options.hideGui = false;
                server(mc, () -> {
                    ServerPlayer p = player(mc);
                    ServerLevel level = p.serverLevel();
                    p.setGameMode(GameType.SURVIVAL);
                    p.teleportTo(level, 0.5, -60, 0.5, 180, 0);
                    for (int x = -4; x <= 4; x++) for (int y = 0; y < 5; y++) level.setBlockAndUpdate(new BlockPos(x, -60 + y, -3), Blocks.BIRCH_PLANKS.defaultBlockState());
                    p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HOOP.get()));
                    return null;
                });
                stage = 1;
            }
            case 1 -> {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                ok("a hoop without paper does not open", mc.screen == null);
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
                press(s, "Color code", 0);
                type(s, "666");
                s.keyPressed(257, 0, 0);
                ok("typing 666 and Enter picks that red: " + field(s, "color"), field(s, "color").toString().contains("666"));
                drag(s, 10, 10, 40, 10, 0);
                drag(s, 10, 12, 40, 30, 0);
                ok("dragging stitches a line without gaps: " + draft(s).stitchCount(), draft(s).stitchCount() == 31 + 31);
                drag(s, 20, 10, 20, 10, 1);
                ok("right click unpicks one", draft(s).stitchCount() == 61);
                s.setFocused(null);
                press(s, "Undo", 0);
                ok("undo brings it back", draft(s).stitchCount() == 62);
                int x = num(s, "viewX");
                press(s, ">", 0);
                ok("the arrow moves the hoop to the next grid line: " + x + " to " + num(s, "viewX"), num(s, "viewX") > x && num(s, "viewX") % 10 == 0);
                press(s, "Color code", 0);
                type(s, "4010");
                s.keyPressed(257, 0, 0);
                for (int r = 34; r < 38; r++) drag(s, 10, r, 50, r, 0);
                ok("variegated thread changes shade: " + draft(s).palette.size() + " colours", draft(s).palette.size() > 5);
                press(s, "Color code", 0);
                type(s, "E168");
                s.keyPressed(257, 0, 0);
                for (int r = 42; r < 46; r++) drag(s, 10, r, 50, r, 0);
                ok("metallic thread", draft(s).hasMetallic());
                s.setFocused(null);
                stage = 4;
                waited = 6;
            }
            case 4 -> {
                shot(mc, "check_1_hoop");
                int cells = num(s, "view");
                press(s, "-", 0);
                ok("zooming out shows more cells: " + cells + " to " + num(s, "view"), num(s, "view") > cells);
                press(s, "Square", 0);
                ok("the hoop turns round", (Boolean) field(s, "round"));
                for (int i = 0; i < 40; i++) s.keyPressed(265, 0, 0);
                ok("scrolled up to the numbers: " + num(s, "viewY"), num(s, "viewY") == -10);
                stage = 5;
                waited = 6;
            }
            case 5 -> {
                shot(mc, "check_2_round_numbers");
                press(s, "Stitch", 0);
                ok("line mode", (Boolean) field(s, "lineMode"));
                press(s, "Lines", 0);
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
                PhotoMod.log("the worst cloth packs to " + sent.packedSize() + " bytes");
                ok("saving and loading .oxs keeps every stitch", sent.stitchCount() == 65536 && sent.colorCount() == StitchPattern.fromDraft(noise).colorCount());
                press(s, "Load", 0);
                stage = 6;
                waited = 4;
            }
            case 6 -> {
                ok("the file list opens: " + s.getClass().getSimpleName(), s.getClass().getSimpleName().equals("FilePickerScreen"));
                Files.writeString(Path.of("config/hobbycrossstitch/patterns/New One.oxs"), "<chart></chart>");
                stage = 7;
                waited = 25;
            }
            case 7 -> {
                boolean shown = s.children().stream().anyMatch(c -> c instanceof AbstractWidget w && w.getMessage().getString().equals("New One.oxs"));
                ok("a file added while the list is open shows up", shown);
                shot(mc, "check_3_files");
                Files.delete(Path.of("config/hobbycrossstitch/patterns/New One.oxs"));
                s.onClose();
                waited = 6;
                stage = 8;
            }
            case 8 -> {
                ok("the big cloth reached the hoop on the server", sent.equals(server(mc, () -> PieceData.pattern(player(mc).getMainHandItem()))));
                press(s, "Reset", 0);
                stage = 9;
            }
            case 9 -> {
                ok("reset asks first: " + s.getClass().getSimpleName(), s.getClass().getSimpleName().equals("ConfirmScreen"));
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
                waited = 6;
                stage = 11;
            }
            case 11 -> {
                shot(mc, "check_4_basket");
                Path pdf = Path.of("config/hobbycrossstitch/reference/test.pdf");
                Files.createDirectories(pdf.getParent());
                Files.write(pdf, pdf());
                Object reference = field(s, "reference");
                call(reference, "open", new Class<?>[] { Path.class }, pdf);
                stage = 12;
                waited = 40;
            }
            case 12 -> {
                Object reference = field(s, "reference");
                ok("a PDF opens in the pattern viewer, " + field(reference, "imageWidth") + "x" + field(reference, "imageHeight") + ", error " + field(reference, "error"), (Boolean) field(reference, "hasTexture"));
                shot(mc, "check_5_pdf");
                press(s, "Take Off Hoop", 0);
                waited = 6;
                stage = 130;
            }
            case 130 -> {
                ok("taking off closes the screen first", mc.screen == null);
                server(mc, () -> {
                    ServerPlayer p = player(mc);
                    ItemStack piece = p.getInventory().items.stream().filter(i -> i.is(ModItems.FRAMED_CROSS_STITCH.get())).findFirst().orElse(ItemStack.EMPTY);
                    ItemStack two = piece.copyWithCount(2);
                    PieceData.setDisplay(two, new DisplaySettings(2, 3, 1, 0));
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
                waited = 6;
            }
            case 131 -> {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                stage = 132;
                waited = 4;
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
                waited = 6;
                stage = 133;
            }
            case 133 -> {
                // the other way round, and in creative: use the piece, with the empty hoop in the other hand
                server(mc, () -> {
                    ServerPlayer p = player(mc);
                    ItemStack piece = p.getInventory().items.stream().filter(i -> i.is(ModItems.FRAMED_CROSS_STITCH.get())).findFirst().orElse(ItemStack.EMPTY);
                    ItemStack one = piece.copy();
                    piece.setCount(0);
                    p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.HOOP.get()));
                    p.setItemInHand(InteractionHand.MAIN_HAND, one);
                    p.setGameMode(GameType.CREATIVE);
                    return null;
                });
                stage = 134;
                waited = 6;
            }
            case 134 -> {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                stage = 135;
                waited = 4;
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
                waited = 6;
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
                waited = 6;
            }
            case 13 -> {
                ok("taking off closes the screen", mc.screen == null);
                server(mc, () -> {
                    ServerPlayer p = player(mc);
                    ServerLevel level = p.serverLevel();
                    ok("the hoop is empty again and still round", !PieceData.hasPattern(p.getMainHandItem()) && PieceData.isRound(p.getMainHandItem()));
                    ItemStack piece = p.getInventory().items.stream().filter(i -> i.is(ModItems.FRAMED_CROSS_STITCH.get())).findFirst().orElse(ItemStack.EMPTY);
                    ok("the finished piece holds the stitches and the round shape", sent.equals(PieceData.pattern(piece)) && PieceData.isRound(piece));
                    ok("it is named after its pattern: " + piece.getHoverName().getString(), piece.getHoverName().getString().equals("Test Piece"));
                    ItemStack paper = new ItemStack(Items.PAPER), stick = new ItemStack(Items.STICK);
                    ItemStack copies = craft(level, piece, paper, paper, paper);
                    ok("piece + 3 paper = 4 equal pieces: " + copies, copies.getCount() == 4 && ItemStack.isSameItemSameTags(copies, piece));
                    ok("two pieces do not craft", craft(level, piece, piece).isEmpty());
                    ok("8 sticks = hoop", level.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation("hobbycrossstitch:hoop")).isPresent());
                    ItemStack framed = piece.copy();
                    long items = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKeys().stream().filter(k -> k.getNamespace().equals("hobbycrossstitch")).count();
                    ok("only the hoop and the finished piece are left: " + items + " items", items == 2);
                    framed.setHoverName(net.minecraft.network.chat.Component.literal("Named on an anvil"));
                    p.getInventory().clearContent();
                    p.setItemInHand(InteractionHand.MAIN_HAND, framed);
                    return null;
                });
                stage = 14;
                waited = 6;
            }
            case 14 -> {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                ok("using it in the air opens the framing screen", mc.screen != null && mc.screen.getClass().getSimpleName().equals("PieceScreen"));
                press(mc.screen, "+", 0);
                press(mc.screen, "+", 0);
                press(mc.screen, ">", 0);
                stage = 15;
                waited = 4;
            }
            case 15 -> {
                shot(mc, "check_6_framing");
                press(s, "Done", 0);
                stage = 16;
                waited = 6;
            }
            case 16 -> {
                DisplaySettings display = server(mc, () -> PieceData.display(player(mc).getMainHandItem()));
                ok("the framing reached the server: " + display, display.scale() == 2 && display.dx() == 1);
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(new Vec3(0.5, -57.5, -2), Direction.SOUTH, new BlockPos(0, -58, -3), false));
                stage = 17;
                waited = 10;
            }
            case 17 -> {
                shot(mc, "check_7_hung");
                BlockPos pos = new BlockPos(0, -58, -2);
                ok("the client sees the hung piece with its stitches", mc.level.getBlockEntity(pos) instanceof CrossStitchBlockEntity be && sent.equals(be.getPattern()) && be.isRound() && be.getDisplay().scale() == 2);
                server(mc, () -> {
                    ServerPlayer p = player(mc);
                    ServerLevel level = p.serverLevel();
                    ok("the item was used up", p.getMainHandItem().isEmpty());
                    var be = (CrossStitchBlockEntity) level.getBlockEntity(pos);
                    ItemStack was = be.toItem();
                    var again = (CrossStitchBlockEntity) BlockEntity.loadStatic(pos, level.getBlockState(pos), be.saveWithFullMetadata());
                    ok("it is the same after saving and loading", again != null && ItemStack.matches(again.toItem(), was));
                    ItemStack picked = level.getBlockState(pos).getBlock().getCloneItemStack(level, pos, level.getBlockState(pos));
                    ok("pick block gives the same piece", ItemStack.matches(picked, was));
                    List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(pos), level, pos, be);
                    ok("breaking drops the same piece, anvil name included: " + drops, drops.size() == 1 && ItemStack.matches(drops.get(0), was) && was.getHoverName().getString().equals("Named on an anvil"));
                    // a plain one must drop without any leftovers, so that it stacks
                    ItemStack plain = new ItemStack(ModItems.FRAMED_CROSS_STITCH.get());
                    PieceData.setPattern(plain, sent);
                    be.load(new net.minecraft.nbt.CompoundTag());
                    be.setFromItem(plain);
                    ItemStack drop = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(pos), level, pos, be).get(0);
                    ok("a plain piece drops exactly as it was, so it stacks: " + drop.getTag().getAllKeys(), ItemStack.matches(drop, plain));
                    level.removeBlock(pos.north(), false);
                    ok("it falls when the wall behind goes", level.getBlockState(pos).isAir());
                    // standing, turned to face the player
                    p.setItemInHand(InteractionHand.MAIN_HAND, plain.copyWithCount(2));
                    return null;
                });
                stage = 18;
                waited = 6;
            }
            case 18 -> {
                mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(new Vec3(1.5, -60, -0.5), Direction.UP, new BlockPos(1, -61, -1), false));
                stage = 19;
                waited = 10;
            }
            case 19 -> {
                shot(mc, "check_8_standing");
                ok("on the floor it stands, facing the player: " + mc.level.getBlockState(new BlockPos(1, -60, -1)), mc.level.getBlockState(new BlockPos(1, -60, -1)).toString().contains("standing=true") && mc.level.getBlockState(new BlockPos(1, -60, -1)).toString().contains("rotation=0"));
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
