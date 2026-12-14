package com.extracreditstudios.thelastsemester.battleScreen;

//Attack and its basic information
// TODO: used by PerkAnimation. Remove it when the animations are driven by server

public class Attack {
    public final String name;
    public final int damage;
    public final int energyCost;

    public Attack(String name, int damage, int energyCost) {
        this.name = name;
        this.damage = damage;
        this.energyCost = energyCost;
    }
}
