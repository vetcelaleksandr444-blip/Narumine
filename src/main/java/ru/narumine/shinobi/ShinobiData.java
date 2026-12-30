package ru.narumine.shinobi;

import net.minecraft.nbt.CompoundTag;
import ru.narumine.eyes.Ability;

/** Per-player shinobi state. Timers are absolute overworld game times. */
public class ShinobiData {
    public static final int MAX_GEMS = 8;

    public boolean headband;
    public int gems;
    public long cloakEnd, cloakReady;
    public long sageEnd, sageReady;
    public long cloneReady, rasenganReady;

    // Doujutsu
    public int eyeStage;            // 0 none, 1..7
    public int villagerKills;
    public boolean eyesOn, shin;
    public int skill;               // Ability ordinal
    public int uses;                // Mangekyo uses before blindness
    public long blindUntil;
    public long susanooEnd;
    public boolean susanooArmored;
    public final long[] eyeReady = new long[Ability.values().length];

    public boolean susanooWasOn;    // not saved

    // Not saved: used to notice that a mode has just run out.
    boolean cloakWasOn, sageWasOn;

    /** One tail from the start, +1 per gem, at most 9. */
    public int tails() { return 1 + gems; }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("headband", headband);
        t.putInt("gems", gems);
        t.putLong("cloakEnd", cloakEnd);
        t.putLong("cloakReady", cloakReady);
        t.putLong("sageEnd", sageEnd);
        t.putLong("sageReady", sageReady);
        t.putLong("cloneReady", cloneReady);
        t.putLong("rasenganReady", rasenganReady);
        t.putInt("eyeStage", eyeStage);
        t.putInt("villagerKills", villagerKills);
        t.putBoolean("eyesOn", eyesOn);
        t.putBoolean("shin", shin);
        t.putInt("skill", skill);
        t.putInt("uses", uses);
        t.putLong("blindUntil", blindUntil);
        t.putLong("susanooEnd", susanooEnd);
        t.putBoolean("susanooArmored", susanooArmored);
        t.putLongArray("eyeReady", eyeReady);
        return t;
    }

    public void load(CompoundTag t) {
        headband = t.getBoolean("headband");
        gems = Math.min(MAX_GEMS, t.getInt("gems"));
        cloakEnd = t.getLong("cloakEnd");
        cloakReady = t.getLong("cloakReady");
        sageEnd = t.getLong("sageEnd");
        sageReady = t.getLong("sageReady");
        cloneReady = t.getLong("cloneReady");
        rasenganReady = t.getLong("rasenganReady");
        eyeStage = Math.max(0, Math.min(7, t.getInt("eyeStage")));
        villagerKills = t.getInt("villagerKills");
        eyesOn = t.getBoolean("eyesOn");
        shin = t.getBoolean("shin");
        skill = t.getInt("skill");
        uses = t.getInt("uses");
        blindUntil = t.getLong("blindUntil");
        susanooEnd = t.getLong("susanooEnd");
        susanooArmored = t.getBoolean("susanooArmored");
        long[] ready = t.getLongArray("eyeReady");
        for (int i = 0; i < eyeReady.length; i++) eyeReady[i] = i < ready.length ? ready[i] : 0;
    }
}
