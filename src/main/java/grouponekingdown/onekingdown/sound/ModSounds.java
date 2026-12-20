package grouponekingdown.onekingdown.sound;

import grouponekingdown.onekingdown.Onekingdown;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, Onekingdown.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> CITY_MUSIC = register("music.city_medieval");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVASION_MUSIC = register("music.invasion_battle");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVASION_HORN = register("event.invasion_horn");
    public static final DeferredHolder<SoundEvent, SoundEvent> INVASION_VICTORY = register("event.invasion_victory");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        Identifier id = Identifier.fromNamespaceAndPath(Onekingdown.MODID, name);
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }
}
