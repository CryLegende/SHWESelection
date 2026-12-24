package org.Cry_Legende.sHWESelection;

import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.selector.CuboidRegionSelector;
import com.sk89q.worldedit.world.World;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SelectionTest {

    private static World monde(String nom) {
        return (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[] {World.class}, (p, m, a) -> switch (m.getName()) {
            case "equals" -> p == a[0];
            case "hashCode" -> nom.hashCode();
            case "toString", "getName", "getId" -> nom;
            case "getMinY" -> -64;
            case "getMaxY" -> 319;
            default -> null;
        });
    }

    @Test
    void passerDansUnAutreMondeNEffacePasLaSelection() {
        World ile = monde("ile"), spawn = monde("spawn");
        LocalSession session = new LocalSession();
        session.setRegionSelector(ile, new CuboidRegionSelector(ile, BlockVector3.at(0, 64, 0), BlockVector3.at(5, 70, 5)));

        assertNull(Selection.selecteur(session, spawn));
        assertTrue(session.isSelectionDefined(ile), "la sélection de l'île doit survivre à un passage au spawn");
        assertNotNull(Selection.selecteur(session, ile));
    }

    @Test
    void unJoueurQuiNARienChoisiNARien() {
        assertNull(Selection.selecteur(new LocalSession(), monde("ile")));
    }

    /** Le jeu coupe la connexion d'un joueur qui reçoit plus de 4096 paquets dans un seul lot. */
    @Test
    void unGrandContourPartEnPlusieursLots() {
        assertEquals(List.of(), Suivi.lots(List.of()));
        assertEquals(1, Suivi.lots(new ArrayList<>(Collections.nCopies(1205, "p"))).size());
        List<List<Object>> lots = Suivi.lots(new ArrayList<>(Collections.nCopies(10_005, "p")));
        assertEquals(10_005, lots.stream().mapToInt(List::size).sum());
        assertTrue(lots.stream().allMatch(lot -> lot.size() < 4096));
    }
}
