package net.igobyjake.hobbycrossstitch;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * One thing the mod adds to the game (a block, an item, ...). It is made when the loader registers it, which
 * happens at a different moment on each loader, so the rest of the mod asks for it with {@link #get}.
 */
public final class Reg<T> implements Supplier<T> {
    /** Everything there is to register, in order. */
    public static final List<Reg<?>> ALL = new ArrayList<>();

    private final ResourceKey<? extends Registry<?>> registry;
    private final ResourceLocation id;
    private final Supplier<? extends T> maker;
    private T value;

    private Reg(ResourceKey<? extends Registry<?>> registry, ResourceLocation id, Supplier<? extends T> maker) {
        this.registry = registry;
        this.id = id;
        this.maker = maker;
    }

    public static <R, T extends R> Reg<T> add(ResourceKey<? extends Registry<R>> registry, String name, Supplier<? extends T> maker) {
        Reg<T> entry = new Reg<>(registry, HobbyCrossStitch.id(name), maker);
        ALL.add(entry);
        return entry;
    }

    public ResourceKey<? extends Registry<?>> registry() {
        return registry;
    }

    public ResourceLocation id() {
        return id;
    }

    /** For the loader: makes the thing, to be registered right away. */
    public T make() {
        if (value != null) throw new IllegalStateException(id + " is made already");
        value = maker.get();
        return value;
    }

    @Override
    public T get() {
        if (value == null) throw new IllegalStateException(id + " is not registered yet");
        return value;
    }
}
