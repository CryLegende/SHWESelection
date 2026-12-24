package org.Cry_Legende.sHWESelection;

import org.Cry_Legende.socle.Couleurs;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Textes de messages.yml. Le fichier du jar sert de valeurs par défaut : une clé absente du fichier du serveur garde le
 * texte du jar, une valeur vide posée exprès reste muette.
 */
final class Textes {

    private final YamlConfiguration fichier;

    Textes(YamlConfiguration fichier) {
        this.fichier = fichier;
    }

    /** Envoie chat.« cle » ; un message vide n'est pas envoyé. */
    void envoyer(CommandSender a, String cle, String... remplacements) {
        String texte = texte("chat." + cle, remplacements);
        if (!texte.isEmpty()) {
            a.sendMessage(Couleurs.composant(texte));
        }
    }

    String texte(String cle, String... remplacements) {
        String texte = fichier.getString(cle);
        if (texte == null) {
            return "";
        }
        for (int i = 0; i + 1 < remplacements.length; i += 2) {
            texte = texte.replace("{" + remplacements[i] + "}", remplacements[i + 1]);
        }
        return texte;
    }
}
