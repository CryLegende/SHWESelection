package org.Cry_Legende.sHWESelection;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormeTest {

    @Test
    void uneBoiteADouzeAretesQuiVontDuBlocMinAuBoutDuBlocMax() {
        List<Forme.Barre> b = Forme.boite(Forme.Genre.SELECTION, 0, 64, 0, 2, 66, 4);
        assertEquals(12, b.size());
        double xMax = b.stream().mapToDouble(x -> Math.max(x.x1(), x.x2())).max().orElseThrow();
        double zMax = b.stream().mapToDouble(x -> Math.max(x.z1(), x.z2())).max().orElseThrow();
        assertEquals(3.0, xMax);
        assertEquals(5.0, zMax);
        assertEquals(8, b.stream().filter(x -> x.longueur() == 3.0).count());
        assertEquals(4, b.stream().filter(x -> x.longueur() == 3.0 && x.y1() == x.y2()).count());
    }

    @Test
    void uneBarreTropLongueEstCoupeeEnMorceauxContigus() {
        List<Forme.Barre> coupees = Forme.couper(List.of(new Forme.Barre(Forme.Genre.SELECTION, 0, 0, 0, 200, 0, 0)), 64, 600);
        assertEquals(4, coupees.size());
        assertEquals(0.0, coupees.getFirst().x1());
        assertEquals(200.0, coupees.getLast().x2(), 1e-9);
        for (int i = 1; i < coupees.size(); i++) {
            assertEquals(coupees.get(i - 1).x2(), coupees.get(i).x1(), 1e-9);
        }
        assertTrue(coupees.stream().allMatch(c -> c.longueur() <= 64.0 + 1e-9));
    }

    /** Deux points très éloignés suffisent à demander des centaines de milliers de morceaux : seuls ceux qui seront montrés sont faits. */
    @Test
    void uneAreteDePlusieursMillionsDeBlocsNeCoutePasPlusQueCeQuiEstMontre() {
        List<Forme.Barre> boite = Forme.boite(Forme.Genre.SELECTION, 0, 64, 0, 24_999_999, 64, 0);
        List<Forme.Barre> coupees = Forme.couper(boite, 64, 600);
        assertEquals(600, coupees.size());
        assertEquals(12, Forme.couper(Forme.boite(Forme.Genre.SELECTION, 0, 0, 0, 9, 9, 9), 64, 600).size());
    }

    @Test
    void deuxFormesIdentiquesSontEgalesEtServentASavoirSiLaZoneAChange() {
        assertEquals(new Forme(Forme.boite(Forme.Genre.SELECTION, 0, 0, 0, 1, 1, 1), List.of()),
                new Forme(Forme.boite(Forme.Genre.SELECTION, 0, 0, 0, 1, 1, 1), List.of()));
        assertTrue(!new Forme(Forme.boite(Forme.Genre.SELECTION, 0, 0, 0, 1, 1, 1), List.of())
                .equals(new Forme(Forme.boite(Forme.Genre.SELECTION, 0, 0, 0, 1, 1, 2), List.of())));
    }

    @Test
    void unPrismeADesAretesVerticalesEtDeuxContours() {
        List<Forme.Barre> p = Forme.prisme(Forme.Genre.SELECTION, List.of(new int[] {0, 0}, new int[] {4, 0}, new int[] {4, 4}), 10, 12);
        // trois sommets : trois arêtes verticales, trois côtés en bas, trois en haut
        assertEquals(9, p.size());
    }

    /** Les huit coins du bloc étiré, tournés, doivent retomber autour de la barre : de bout en bout, et d'épaisseur e. */
    @Test
    void laPoseDUneBarreLaFaitCouvrirExactementDeUnBoutALAutre() {
        Forme.Barre[] barres = {
                new Forme.Barre(Forme.Genre.SELECTION, 0, 65, 0, 7, 65, 0),
                new Forme.Barre(Forme.Genre.SELECTION, 7, 65, 0, 7, 71, 0),
                new Forme.Barre(Forme.Genre.SELECTION, 7, 71, 7, 7, 71, 0),
                new Forme.Barre(Forme.Genre.SELECTION, 3, 3, 3, 0, 0, 0),
        };
        for (Forme.Barre b : barres) {
            Forme.Pose p = b.pose(0.1f);
            double mx = (b.x1() + b.x2()) / 2, my = (b.y1() + b.y2()) / 2, mz = (b.z1() + b.z2()) / 2;
            org.joml.Vector3f dir = new org.joml.Vector3f((float) (b.x2() - b.x1()), (float) (b.y2() - b.y1()), (float) (b.z2() - b.z1())).normalize();
            double minAxe = Double.MAX_VALUE, maxAxe = -Double.MAX_VALUE, ecartMax = 0;
            for (int i = 0; i < 8; i++) {
                org.joml.Vector3f v = new org.joml.Vector3f((i & 1), ((i >> 1) & 1), ((i >> 2) & 1)).mul(p.echelle()).rotate(p.rotation()).add(p.translation());
                // position du coin par rapport au milieu de la barre
                double along = v.dot(dir);
                minAxe = Math.min(minAxe, along);
                maxAxe = Math.max(maxAxe, along);
                org.joml.Vector3f perp = new org.joml.Vector3f(v).sub(new org.joml.Vector3f(dir).mul((float) along));
                ecartMax = Math.max(ecartMax, perp.length());
            }
            assertEquals(-b.longueur() / 2, minAxe, 1e-4);
            assertEquals(b.longueur() / 2, maxAxe, 1e-4);
            // un coin est à e/2 de l'axe dans les deux sens : racine de 2 fois e/2
            assertEquals(0.05 * Math.sqrt(2), ecartMax, 1e-4);
        }
    }

    @Test
    void unAnneauEstFermeEtTousSesPointsSontSurLEllipse() {
        for (double rayon : new double[] {1.5, 10.5, 500.5}) {
            List<Forme.Barre> a = Forme.anneau(Forme.Genre.SELECTION, Forme.Plan.XZ, 8.5, 64, -3.5, rayon, rayon / 2);
            assertTrue(a.size() >= 16 && a.size() <= 64);
            for (int i = 0; i < a.size(); i++) {
                Forme.Barre b = a.get(i), suivante = a.get((i + 1) % a.size());
                assertEquals(b.x2(), suivante.x1());
                assertEquals(b.z2(), suivante.z1());
                assertEquals(1.0, Math.pow((b.x1() - 8.5) / rayon, 2) + Math.pow((b.z1() + 3.5) / (rayon / 2), 2), 1e-9);
            }
        }
    }

    @Test
    void unCylindreADeuxAnneauxEtQuatreAretes() {
        List<Forme.Barre> c = Forme.cylindre(Forme.Genre.SELECTION, 0.5, 0.5, 5.5, 5.5, 60, 69);
        assertEquals(4, c.stream().filter(b -> b.y1() != b.y2()).count());
        assertEquals(60.0, c.stream().mapToDouble(Forme.Barre::y1).min().orElseThrow());
        assertEquals(70.0, c.stream().mapToDouble(Forme.Barre::y2).max().orElseThrow());
        assertEquals(6.0, c.stream().mapToDouble(Forme.Barre::x1).max().orElseThrow(), 1e-9);
    }
}
