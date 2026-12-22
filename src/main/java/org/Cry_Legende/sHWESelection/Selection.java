package org.Cry_Legende.sHWESelection;

import com.sk89q.worldedit.EmptyClipboardException;
import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.extent.clipboard.Clipboard;
import com.sk89q.worldedit.math.BlockVector2;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.math.Vector3;
import com.sk89q.worldedit.math.transform.Transform;
import com.sk89q.worldedit.regions.CuboidRegion;
import com.sk89q.worldedit.regions.Polygonal2DRegion;
import com.sk89q.worldedit.regions.Region;
import com.sk89q.worldedit.regions.selector.CuboidRegionSelector;
import com.sk89q.worldedit.regions.RegionSelector;
import com.sk89q.worldedit.session.ClipboardHolder;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Seule classe qui lit WorldEdit : la sélection et le presse-papiers d'un joueur, rendus en {@link Forme}. Sans
 * WorldEdit ni FastAsyncWorldEdit sur le serveur elle n'est jamais chargée.
 */
final class Selection {

    private Selection() {
    }

    /** L'objet « baguette » de WorldEdit, sous la forme « minecraft:golden_axe » (minuscules). */
    static String baguette() {
        String b = WorldEdit.getInstance().getConfiguration().wandItem;
        if (b == null || b.isBlank()) {
            return "";
        }
        b = b.strip().toLowerCase(java.util.Locale.ROOT);
        return b.indexOf(':') < 0 ? "minecraft:" + b : b;
    }

    private static LocalSession session(Player joueur) {
        return WorldEdit.getInstance().getSessionManager().getIfPresent(BukkitAdapter.adapt(joueur));
    }

    /**
     * Le contour de la sélection du joueur dans le monde où il est ; {@link Forme#VIDE} s'il n'en a pas ou qu'elle n'est
     * pas finie. Une zone de plus de « tailleMax » blocs (0 : aucune limite) donne null.
     */
    static Forme selection(Player joueur, long tailleMax) {
        LocalSession s = session(joueur);
        if (s == null) {
            return Forme.VIDE;
        }
        RegionSelector sel = s.getRegionSelector(BukkitAdapter.adapt(joueur.getWorld()));
        if (sel == null) {
            return Forme.VIDE;
        }
        List<Forme.Cube> cubes = new ArrayList<>(2);
        if (sel instanceof CuboidRegionSelector c) {
            try {
                BlockVector3 un = c.getPrimaryPosition();
                cubes.add(new Forme.Cube(Forme.Genre.POINT_UN, un.x(), un.y(), un.z()));
            } catch (IncompleteRegionException ignore) {
                // pas encore de premier point
            }
        }
        if (!sel.isDefined()) {
            return new Forme(List.of(), List.copyOf(cubes));
        }
        Region r;
        try {
            r = sel.getRegion();
        } catch (IncompleteRegionException e) {
            return new Forme(List.of(), List.copyOf(cubes));
        }
        if (tailleMax > 0 && r.getVolume() > tailleMax) {
            return null;
        }
        if (r instanceof CuboidRegion c) {
            BlockVector3 deux = c.getPos2();
            cubes.add(new Forme.Cube(Forme.Genre.POINT_DEUX, deux.x(), deux.y(), deux.z()));
        }
        return new Forme(contour(Forme.Genre.SELECTION, r), List.copyOf(cubes));
    }

    /**
     * Le contour du presse-papiers du joueur tel qu'il se collerait là où il est (tourné et retourné comme il l'a
     * demandé) ; {@link Forme#VIDE} s'il n'a rien copié.
     */
    static Forme presse(Player joueur) {
        LocalSession s = session(joueur);
        if (s == null) {
            return Forme.VIDE;
        }
        ClipboardHolder holder;
        try {
            holder = s.getClipboard();
        } catch (EmptyClipboardException e) {
            return Forme.VIDE;
        }
        Clipboard presse = holder.getClipboard();
        Region r = presse.getRegion();
        BlockVector3 min = r.getMinimumPoint(), max = r.getMaximumPoint(), origine = presse.getOrigin();
        Transform t = holder.getTransform();
        int bx = joueur.getLocation().getBlockX(), by = joueur.getLocation().getBlockY(), bz = joueur.getLocation().getBlockZ();
        double[] bas = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE}, haut = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int i = 0; i < 8; i++) {
            // les coins de la boîte, du bloc min au bout du bloc max, autour du point de collage
            Vector3 coin = Vector3.at((i & 1) == 0 ? min.x() : max.x() + 1.0, (i & 2) == 0 ? min.y() : max.y() + 1.0,
                    (i & 4) == 0 ? min.z() : max.z() + 1.0).subtract(origine.x(), origine.y(), origine.z());
            Vector3 v = t.apply(coin);
            double[] p = {v.x() + bx, v.y() + by, v.z() + bz};
            for (int k = 0; k < 3; k++) {
                bas[k] = Math.min(bas[k], p[k]);
                haut[k] = Math.max(haut[k], p[k]);
            }
        }
        // la boîte est déjà faite de coordonnées de coins : on la trace entre bas et haut
        List<Forme.Barre> b = new ArrayList<>(12);
        for (Forme.Barre x : Forme.boite(Forme.Genre.PRESSE_PAPIERS, 0, 0, 0, 0, 0, 0)) {
            b.add(new Forme.Barre(Forme.Genre.PRESSE_PAPIERS, mettre(x.x1(), bas[0], haut[0]), mettre(x.y1(), bas[1], haut[1]), mettre(x.z1(), bas[2], haut[2]),
                    mettre(x.x2(), bas[0], haut[0]), mettre(x.y2(), bas[1], haut[1]), mettre(x.z2(), bas[2], haut[2])));
        }
        return new Forme(List.copyOf(b), List.of());
    }

    /** 0 devient le bas de la boîte, 1 son haut. */
    private static double mettre(double zeroOuUn, double bas, double haut) {
        return zeroOuUn == 0.0 ? bas : haut;
    }

    /** Les arêtes d'une zone : exactes pour un cuboïde et un polygone, la boîte qui l'entoure pour les autres formes. */
    private static List<Forme.Barre> contour(Forme.Genre genre, Region r) {
        if (r instanceof Polygonal2DRegion p) {
            List<int[]> sommets = new ArrayList<>();
            for (BlockVector2 v : p.getPoints()) {
                sommets.add(new int[] {v.x(), v.z()});
            }
            return Forme.prisme(genre, sommets, p.getMinimumY(), p.getMaximumY());
        }
        BlockVector3 min = r.getMinimumPoint(), max = r.getMaximumPoint();
        return Forme.boite(genre, min.x(), min.y(), min.z(), max.x(), max.y(), max.z());
    }
}
