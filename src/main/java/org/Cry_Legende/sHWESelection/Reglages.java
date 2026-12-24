package org.Cry_Legende.sHWESelection;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** config.yml lu une fois : un reload remplace l'objet entier. */
record Reglages(boolean selectionParDefaut, boolean presseParDefaut, Set<String> mondesIgnores, boolean baguetteObligatoire,
                long tailleMax, boolean presseActif, int verification, float portee, int luminosite, boolean lueur,
                float epaisseur, double longueurBarre, int barresMax, Map<Forme.Genre, BlockData> blocs) {

    private static final Map<Forme.Genre, String> CLES = Map.of(Forme.Genre.SELECTION, "selection", Forme.Genre.PRESSE_PAPIERS,
            "presse-papiers", Forme.Genre.POINT_UN, "point-1", Forme.Genre.POINT_DEUX, "point-2");

    /**
     * @param config   le fichier du serveur, le jar en valeurs par défaut
     * @param alerte   reçoit les avertissements (un bloc inconnu après une mise à jour du jeu prend la valeur du jar)
     */
    static Reglages lire(YamlConfiguration config, YamlConfiguration jar, Consumer<String> alerte) {
        Set<String> mondes = new HashSet<>(config.getStringList("joueurs.mondes-ignores"));
        Map<Forme.Genre, BlockData> blocs = new EnumMap<>(Forme.Genre.class);
        for (Map.Entry<Forme.Genre, String> e : CLES.entrySet()) {
            String chemin = "affichage.blocs." + e.getValue();
            Material m = Material.matchMaterial(config.getString(chemin, ""));
            if (m == null || !m.isBlock()) {
                alerte.accept(chemin + " : « " + config.getString(chemin) + " » n'est pas un bloc du jeu, la valeur du jar est prise.");
                m = Material.matchMaterial(jar.getString(chemin, "RED_CONCRETE"));
            }
            blocs.put(e.getKey(), m.createBlockData());
        }
        return new Reglages(config.getBoolean("joueurs.selection-par-defaut"), config.getBoolean("joueurs.presse-papiers-par-defaut"),
                Set.copyOf(mondes), config.getBoolean("selection.baguette-obligatoire"),
                Math.max(0L, config.getLong("selection.taille-maximum")), config.getBoolean("presse-papiers.actif"),
                borne(config, "affichage.verification", 1, 200), (float) (borne(config, "affichage.portee", 8, 4096) / 64.0),
                borne(config, "affichage.luminosite", 0, 15), config.getBoolean("affichage.lueur"),
                (float) Math.max(0.005, Math.min(1.0, config.getDouble("affichage.epaisseur"))),
                Math.max(8.0, config.getDouble("affichage.longueur-barre")), borne(config, "affichage.barres-maximum", 12, 5000),
                Map.copyOf(blocs));
    }

    private static int borne(YamlConfiguration c, String chemin, int min, int max) {
        int v = c.getInt(chemin);
        if (v < min || v > max) {
            throw new IllegalArgumentException("config.yml, « " + chemin + " » : " + v + " n'est pas entre " + min + " et " + max);
        }
        return v;
    }
}
