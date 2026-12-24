package org.Cry_Legende.sHWESelection;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Ce qu'il faut dessiner pour une zone : des barres (les arêtes du contour) et des cubes (les blocs de départ et
 * d'arrivée de la sélection). Rien ici ne touche au serveur : deux formes égales se dessinent pareil, c'est ce qui permet
 * de ne rien renvoyer au joueur tant que sa zone ne change pas.
 */
record Forme(List<Barre> barres, List<Cube> cubes) {

    /** Ce que représente un élément : choisit son bloc dans config.yml. */
    enum Genre { SELECTION, PRESSE_PAPIERS, POINT_UN, POINT_DEUX }

    /** Une barre entre deux points, en coordonnées du monde. */
    record Barre(Genre genre, double x1, double y1, double z1, double x2, double y2, double z2) {

        double longueur() {
            return Math.sqrt((x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1) + (z2 - z1) * (z2 - z1));
        }

        /**
         * La pose d'un bloc qui représente la barre, pour une entité placée au milieu de la barre : le bloc (de 0 à 1)
         * est étiré à (longueur, e, e), tourné dans le sens de la barre, et reculé de la moitié de sa taille.
         */
        Pose pose(float e) {
            float l = (float) longueur();
            Vector3f direction = new Vector3f((float) (x2 - x1), (float) (y2 - y1), (float) (z2 - z1));
            Quaternionf rotation = new Quaternionf();
            if (direction.lengthSquared() > 0) {
                rotation.rotationTo(new Vector3f(1, 0, 0), direction.normalize());
            }
            return new Pose(new Vector3f(-l / 2, -e / 2, -e / 2).rotate(rotation), rotation, new Vector3f(l, e, e));
        }
    }

    /** Translation, rotation et échelle d'un display. */
    record Pose(Vector3f translation, Quaternionf rotation, Vector3f echelle) {
    }

    /** Un bloc entier, par son coin le plus bas. */
    record Cube(Genre genre, int x, int y, int z) {
    }

    static final Forme VIDE = new Forme(List.of(), List.of());

    boolean vide() {
        return barres.isEmpty() && cubes.isEmpty();
    }

    /** Les douze arêtes de la boîte qui entoure les blocs min..max (bornes comprises). */
    static List<Barre> boite(Genre genre, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        double x1 = minX, y1 = minY, z1 = minZ, x2 = maxX + 1.0, y2 = maxY + 1.0, z2 = maxZ + 1.0;
        List<Barre> b = new ArrayList<>(12);
        for (double y : new double[] {y1, y2}) {
            for (double z : new double[] {z1, z2}) {
                b.add(new Barre(genre, x1, y, z, x2, y, z));
            }
        }
        for (double x : new double[] {x1, x2}) {
            for (double z : new double[] {z1, z2}) {
                b.add(new Barre(genre, x, y1, z, x, y2, z));
            }
            for (double y : new double[] {y1, y2}) {
                b.add(new Barre(genre, x, y, z1, x, y, z2));
            }
        }
        return b;
    }

    /**
     * Le prisme d'une zone en polygone : le contour du dessous et du dessus, et une arête à chaque sommet. Les sommets
     * sont les blocs choisis, pris en leur centre.
     */
    static List<Barre> prisme(Genre genre, List<int[]> sommets, int minY, int maxY) {
        List<Barre> b = new ArrayList<>();
        double bas = minY, haut = maxY + 1.0;
        int n = sommets.size();
        for (int i = 0; i < n; i++) {
            int[] a = sommets.get(i), c = sommets.get((i + 1) % n);
            if (n > 1 && (n > 2 || i == 0)) {
                b.add(new Barre(genre, a[0] + 0.5, bas, a[1] + 0.5, c[0] + 0.5, bas, c[1] + 0.5));
                b.add(new Barre(genre, a[0] + 0.5, haut, a[1] + 0.5, c[0] + 0.5, haut, c[1] + 0.5));
            }
            b.add(new Barre(genre, a[0] + 0.5, bas, a[1] + 0.5, a[0] + 0.5, haut, a[1] + 0.5));
        }
        return b;
    }

    /** Le plan d'un anneau : à plat, ou debout le long d'un axe. */
    enum Plan { XZ, XY, ZY }

    /** Un cylindre debout : un anneau en bas, un en haut, et quatre arêtes verticales. Centre et rayons en blocs du monde. */
    static List<Barre> cylindre(Genre genre, double cx, double cz, double rayonX, double rayonZ, int minY, int maxY) {
        double bas = minY, haut = maxY + 1.0;
        List<Barre> b = new ArrayList<>(anneau(genre, Plan.XZ, cx, bas, cz, rayonX, rayonZ));
        b.addAll(anneau(genre, Plan.XZ, cx, haut, cz, rayonX, rayonZ));
        for (int s : new int[] {-1, 1}) {
            b.add(new Barre(genre, cx + s * rayonX, bas, cz, cx + s * rayonX, haut, cz));
            b.add(new Barre(genre, cx, bas, cz + s * rayonZ, cx, haut, cz + s * rayonZ));
        }
        return b;
    }

    /** Une sphère ou un ellipsoïde : ses trois grands cercles. */
    static List<Barre> ellipsoide(Genre genre, double cx, double cy, double cz, double rayonX, double rayonY, double rayonZ) {
        List<Barre> b = new ArrayList<>(anneau(genre, Plan.XZ, cx, cy, cz, rayonX, rayonZ));
        b.addAll(anneau(genre, Plan.XY, cx, cy, cz, rayonX, rayonY));
        b.addAll(anneau(genre, Plan.ZY, cx, cy, cz, rayonZ, rayonY));
        return b;
    }

    /** Un anneau fermé, d'autant plus de côtés qu'il est grand (16 à 64). */
    static List<Barre> anneau(Genre genre, Plan plan, double cx, double cy, double cz, double rayonA, double rayonB) {
        int n = (int) Math.max(16, Math.min(64, Math.ceil(Math.PI * Math.max(rayonA, rayonB))));
        List<Barre> b = new ArrayList<>(n);
        double[] avant = null, premier = null;
        for (int i = 0; i <= n; i++) {
            double angle = 2 * Math.PI * i / n, a = rayonA * Math.cos(angle), o = rayonB * Math.sin(angle);
            double[] p = switch (plan) {
                case XZ -> new double[] {cx + a, cy, cz + o};
                case XY -> new double[] {cx + a, cy + o, cz};
                case ZY -> new double[] {cx, cy + o, cz + a};
            };
            if (avant == null) {
                premier = p;
            } else {
                double[] q = i == n ? premier : p;
                b.add(new Barre(genre, avant[0], avant[1], avant[2], q[0], q[1], q[2]));
            }
            avant = p;
        }
        return b;
    }

    /**
     * Une barre trop longue est coupée en morceaux : un morceau n'est montré que si son milieu est dans la portée du
     * joueur, et une arête de mille blocs doit rester visible de n'importe où. Le découpage s'arrête à « nombreMax » morceaux :
     * une arête de plusieurs millions de blocs ne coûte pas plus que ce qui sera montré.
     */
    static List<Barre> couper(List<Barre> barres, double longueurMax, int nombreMax) {
        List<Barre> out = new ArrayList<>(Math.min(barres.size(), nombreMax));
        for (Barre b : barres) {
            double l = b.longueur();
            int n = Math.max(1, (int) Math.ceil(l / longueurMax));
            for (int i = 0; i < n; i++) {
                if (out.size() >= nombreMax) {
                    return out;
                }
                double t1 = (double) i / n, t2 = (double) (i + 1) / n;
                out.add(new Barre(b.genre(), b.x1() + (b.x2() - b.x1()) * t1, b.y1() + (b.y2() - b.y1()) * t1, b.z1() + (b.z2() - b.z1()) * t1,
                        b.x1() + (b.x2() - b.x1()) * t2, b.y1() + (b.y2() - b.y1()) * t2, b.z1() + (b.z2() - b.z1()) * t2));
            }
        }
        return out;
    }
}
