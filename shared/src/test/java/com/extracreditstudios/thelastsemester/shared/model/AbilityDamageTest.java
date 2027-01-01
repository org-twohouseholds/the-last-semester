package com.extracreditstudios.thelastsemester.shared.model;

import static org.junit.jupiter.api.Assertions.*;

import com.extracreditstudios.thelastsemester.shared.data.GameContent;
import java.util.List;
import org.junit.jupiter.api.Test;

class AbilityDamageTest {
    @Test
    void rejectsNegativeBaseDamageButAllowsSupportAbilities() {
        assertThrows(IllegalArgumentException.class,
            () -> new Ability("Invalid", -1, 0, 1, List.of(), "", 0));
        assertEquals(0, new Ability("Rest", 0, 0, 1, List.of(), "", 0).baseDamage());
        assertTrue(GameContent.basicAttack().baseDamage() > 0);
    }
}
