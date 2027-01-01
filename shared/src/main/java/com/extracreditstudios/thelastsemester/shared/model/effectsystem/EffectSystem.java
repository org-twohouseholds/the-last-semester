package com.extracreditstudios.thelastsemester.shared.model.effectsystem;
import com.extracreditstudios.thelastsemester.shared.model.CharacterInstance;

public class EffectSystem {

    //Effects have to be loaded in like the abilities via the JSON
    private final EffectRegistry registry;

    public EffectSystem(){
        this.registry = new EffectRegistry();
    }

    /** Optional per-resolution observer. This shared system never retains match state. */
    @FunctionalInterface
    public interface HpChange {
        void record(CharacterInstance source, Effect effect, int delta);
    }

    public void applyEffects(CharacterInstance source, CharacterInstance target, EffectTiming timing) {
        applyEffects(source, target, timing, null);
    }

    public void applyEffects(CharacterInstance source, CharacterInstance target, EffectTiming timing,
                             HpChange observer) {
        if(source.getActiveEffects() == null || source.isDefeated() || target.isDefeated()){
            return;
        }

        for(ActiveEffect e: source.getActiveEffects()){
            Effect effect = registry.getEffect(e.getEffectName());
            if (effect.timing() == timing) {
                CharacterInstance affected = effect.type() == EffectType.DMG ? target : source;
                int before = affected.getCurrentHP();
                effect.apply(source, target);
                int delta = affected.getCurrentHP() - before;
                if (observer != null && delta != 0) {
                    observer.record(source, effect, delta);
                }
            }
        }

        if(timing == EffectTiming.AFTER_TURN){
            source.tickActiveEffects();
        }
    }

    public EffectRegistry getRegistry() {
        return registry;
    }


}
