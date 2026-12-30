package ru.narumine.eyes;

/** Active eye skills, in the order V cycles through them. Cooldowns in seconds, halved from stage 5. */
public enum Ability {
    HYPNOSIS(2, 10), CONTROL(3, 25), AMATERASU(4, 16), KAMUI(4, 12), SUSANOO(5, 120),
    AMENOTEJIKARA(6, 8), RIFT(6, 30), AMENOMINAKA(7, 90), TSUKUYOMI(7, 180),
    TELEKINESIS(0, 12);   // Shin branch

    public final int stage, cooldown;

    Ability(int stage, int cooldown) {
        this.stage = stage;
        this.cooldown = cooldown;
    }

    public boolean unlocked(int eyeStage, boolean shin) {
        return this == TELEKINESIS ? shin : eyeStage >= stage;
    }

    public String key() { return "skill.narumine." + name().toLowerCase(java.util.Locale.ROOT); }
}
