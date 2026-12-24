package org.Cry_Legende.sHWESelection;

import org.Cry_Legende.socle.PontServeur;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.List;

/** Des entités montrées aux joueurs sans qu'elles existent dans le monde : leurs paquets, fabriqués par le serveur (voir {@link PontServeur}). */
final class Pont {

    private final PontServeur serveur;

    private Pont(PontServeur serveur) {
        this.serveur = serveur;
    }

    /** @throws ReflectiveOperationException quand ce serveur n'expose pas ce qu'il faut */
    static Pont creer() throws ReflectiveOperationException {
        return new Pont(PontServeur.creer());
    }

    /** Les deux paquets d'une entité fabriquée mais jamais posée dans le monde : son apparition, puis son état. */
    void apparition(Entity entite, List<Object> dans) {
        Object handle = serveur.handle(entite);
        Location ici = entite.getLocation();
        dans.add(serveur.apparition(serveur.type(handle), entite.getEntityId(), entite.getUniqueId(), ici.getX(), ici.getY(), ici.getZ(), 0f, 0f, 0, 0.0d));
        Object donnees = serveur.donnees(entite.getEntityId(), serveur.valeurs(handle));
        if (donnees != null) {
            dans.add(donnees);
        }
    }

    Object retrait(int[] ids) {
        return serveur.retrait(ids);
    }

    /** Plusieurs paquets que le client applique dans la même image. */
    Object lot(List<Object> paquets) {
        return serveur.lot(paquets);
    }

    /** La connexion d'un joueur, à garder le temps de sa session ; null s'il n'en a pas encore. */
    Object connexion(Player joueur) {
        return serveur.connexion(joueur);
    }

    void envoyer(Object connexion, Object paquet) {
        serveur.envoyer(connexion, paquet);
    }
}
