package id.koth;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SnowballItem;

import java.util.function.Function;

/** Semua item dan suara custom. */
public final class ModStuff {
    public static final Item TONGKAT = item("tongkat_es", Item::new, 1);
    public static final Item PEMILIH = item("pemilih", Item::new, 1);
    public static final Item BOLA = item("bola_salju", SnowballItem::new, 16);
    public static final SoundEvent S_HITUNG = sound("hitung"), S_MULAI = sound("mulai"), S_REBUT = sound("rebut"),
            S_MENANG = sound("menang"), S_BADAI = sound("badai");

    private static Identifier id(String name) {
        return Identifier.fromNamespaceAndPath("rajagunungs", name);
    }

    private static Item item(String name, Function<Item.Properties, Item> factory, int stack) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
        Item made = factory.apply(new Item.Properties().setId(key).stacksTo(stack));
        return Registry.register(BuiltInRegistries.ITEM, key, made);
    }

    private static SoundEvent sound(String name) {
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id(name), SoundEvent.createVariableRangeEvent(id(name)));
    }

    public static void init() {}
}
