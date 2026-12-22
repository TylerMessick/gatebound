package com.messickmedia.gatebound;

/** What kind of hunter the evaluation stone says you are. Fixed for life, like rank. */
public enum HunterClass {
    FIGHTER("Fighter", 0xE8A04A, "longsword", 4, 100, new Skill("Cleave", 20, 80), new Skill("Battle Rush", 25, 140)),
    TANK("Tank", 0x7FA6D8, "warhammer", 12, 90, new Skill("Bulwark", 30, 260), new Skill("Ground Slam", 25, 140)),
    ASSASSIN("Assassin", 0xB05CFF, "gate_dagger", 0, 100, new Skill("Fang Strike", 12, 40), new Skill("Vanish", 35, 260)),
    RANGER("Ranger", 0x7BD66A, "hunter_bow", 0, 110, new Skill("Piercing Shot", 20, 70), new Skill("Arrow Rain", 40, 200)),
    MAGE("Mage", 0x5C9BFF, "arcane_staff", 0, 150, new Skill("Arcane Volley", 25, 70), new Skill("Rimefield", 45, 200)),
    HEALER("Healer", 0x66E6A0, "mending_staff", 2, 150, new Skill("Mend", 35, 120), new Skill("Sanctuary", 60, 400)),
    PYROMANCER("Pyromancer", 0xFF7A2A, "ember_staff", 0, 140, new Skill("Fireball", 30, 80), new Skill("Flame Pillar", 45, 180)),
    NECROMANCER("Necromancer", 0x9A5CFF, "grave_staff", 0, 150, new Skill("Raise Dead", 45, 160), new Skill("Soul Drain", 30, 120)),
    SUMMONER("Summoner", 0x40DCDC, "beast_staff", 0, 150, new Skill("Call Spirit", 50, 200), new Skill("Pack Frenzy", 35, 240));

    /** cooldown in ticks */
    public record Skill(String name, int mana, int cooldown) {}

    public final String title;
    public final int color;
    public final String weapon;
    public final int health;
    public final int mana;
    public final Skill[] skills;

    HunterClass(String title, int color, String weapon, int health, int mana, Skill a, Skill b) {
        this.title = title;
        this.color = color;
        this.weapon = weapon;
        this.health = health;
        this.mana = mana;
        this.skills = new Skill[]{a, b};
    }

    /** Close-range fighters, whose basic attack is the weapon itself. */
    public boolean melee() {
        return ordinal() <= ASSASSIN.ordinal();
    }
}
