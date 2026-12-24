package org.Cry_Legende.sHWESelection;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Montre à chaque joueur le contour de sa zone WorldEdit : des display de bloc fabriqués par le serveur mais jamais posés
 * dans le monde, envoyés à lui seul. Un joueur est regardé à intervalle fixe (config.yml, affichage.verification) ; ce qu'il
 * voit ne change que si sa zone ou les réglages changent : sinon rien n'est envoyé, le jeu garde les affichages. Tout l'état
 * vit sur le fil principal, les évènements et les commandes ne font que déposer une tâche.
 */
final class Suivi implements Listener {

    /** Le jeu refuse un lot de plus de 4096 paquets et coupe la connexion : au-delà de ce nombre, plusieurs lots se suivent. */
    private static final int PAQUETS_PAR_LOT = 4000;

    /** Ce qu'un joueur voit en ce moment, et les réglages avec lesquels c'est dessiné. */
    private static final class Vue {
        Forme forme = Forme.VIDE;
        int[] ids = new int[0];
        UUID monde;
        Reglages reglages;
        Object connexion;
    }

    private final SHWESelection plugin;
    private final Pont pont;
    private final Map<UUID, Vue> vues = new HashMap<>();
    private final java.util.concurrent.ConcurrentLinkedQueue<Runnable> file = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private int erreurs;

    Suivi(SHWESelection plugin, Pont pont) {
        this.plugin = plugin;
        this.pont = pont;
    }

    /** Depuis n'importe quel fil : à faire au prochain passage, sur le fil principal. */
    void plusTard(Runnable r) {
        file.add(r);
    }

    void passage() {
        Runnable r;
        while ((r = file.poll()) != null) {
            r.run();
        }
        Reglages reg = plugin.reglages();
        for (Player p : Bukkit.getOnlinePlayers()) {
            try {
                passer(p, reg);
            } catch (Throwable e) {
                // un joueur en erreur n'arrête pas les autres : compté, les dix premières avec leur détail
                if (erreurs++ < 10) {
                    plugin.getLogger().log(Level.WARNING, "Contour de " + p.getName() + " non mis à jour", e);
                }
            }
        }
    }

    private void passer(Player p, Reglages reg) {
        Vue v = vues.get(p.getUniqueId());
        Forme voulue = voulue(p, reg);
        if (voulue == null) {
            if (v != null && !v.forme.vide()) {
                retirer(p, v, true);
            }
            return;
        }
        if (v == null) {
            if (voulue.vide()) {
                return;
            }
            v = new Vue();
            vues.put(p.getUniqueId(), v);
        }
        // un reload remplace l'objet Reglages : ce qui est montré est redessiné avec les nouveaux blocs, la nouvelle épaisseur…
        if (voulue.equals(v.forme) && p.getWorld().getUID().equals(v.monde) && v.reglages == reg) {
            return;
        }
        montrer(p, v, voulue, reg);
    }

    /** Ce que ce joueur doit voir ; null : rien (pas le droit, coupé, mauvais monde, pas la baguette en main). */
    private Forme voulue(Player p, Reglages reg) {
        if (!p.hasPermission(SHWESelection.PERMISSION) || reg.mondesIgnores().contains(p.getWorld().getName())) {
            return null;
        }
        boolean selection = plugin.zoneVisible(p.getUniqueId());
        boolean presse = reg.presseActif() && plugin.presseVisible(p.getUniqueId());
        if (!selection && !presse) {
            return null;
        }
        if (selection && reg.baguetteObligatoire() && !tientLaBaguette(p)) {
            selection = false;
            if (!presse) {
                return null;
            }
        }
        List<Forme.Barre> barres = new ArrayList<>();
        List<Forme.Cube> cubes = new ArrayList<>();
        if (selection) {
            Forme f = Selection.selection(p, reg.tailleMax());
            if (f == null) {
                plugin.zoneTropGrande(p, true);
                f = Forme.VIDE;
            } else {
                plugin.zoneTropGrande(p, false);
            }
            barres.addAll(f.barres());
            cubes.addAll(f.cubes());
        }
        if (presse) {
            barres.addAll(Selection.presse(p).barres());
        }
        return new Forme(List.copyOf(Forme.couper(barres, reg.longueurBarre(), reg.barresMax())), List.copyOf(cubes));
    }

    private static boolean tientLaBaguette(Player p) {
        String baguette = Selection.baguette();
        return !baguette.isEmpty() && p.getInventory().getItemInMainHand().getType().getKey().toString().equals(baguette);
    }

    /** Remplace ce que voit le joueur par cette forme, en un seul lot. */
    private void montrer(Player p, Vue v, Forme forme, Reglages reg) {
        List<Object> paquets = new ArrayList<>();
        if (v.ids.length > 0) {
            paquets.add(pont.retrait(v.ids));
        }
        World monde = p.getWorld();
        List<Integer> ids = new ArrayList<>();
        for (Forme.Barre b : forme.barres()) {
            BlockDisplay d = barre(monde, b, reg);
            pont.apparition(d, paquets);
            ids.add(d.getEntityId());
        }
        for (Forme.Cube c : forme.cubes()) {
            BlockDisplay d = cube(monde, c, reg);
            pont.apparition(d, paquets);
            ids.add(d.getEntityId());
        }
        envoyer(p, v, paquets);
        v.ids = ids.stream().mapToInt(Integer::intValue).toArray();
        v.forme = forme;
        v.monde = monde.getUID();
        v.reglages = reg;
    }

    private void retirer(Player p, Vue v, boolean paquets) {
        if (paquets && v.ids.length > 0) {
            List<Object> l = new ArrayList<>(1);
            l.add(pont.retrait(v.ids));
            envoyer(p, v, l);
        }
        v.ids = new int[0];
        v.forme = Forme.VIDE;
        v.monde = null;
    }

    private void envoyer(Player p, Vue v, List<Object> paquets) {
        if (paquets.isEmpty()) {
            return;
        }
        if (v.connexion == null) {
            v.connexion = pont.connexion(p);
            if (v.connexion == null) {
                return;
            }
        }
        for (List<Object> lot : lots(paquets)) {
            pont.envoyer(v.connexion, pont.lot(lot));
        }
    }

    static List<List<Object>> lots(List<Object> paquets) {
        List<List<Object>> lots = new ArrayList<>(1);
        for (int i = 0; i < paquets.size(); i += PAQUETS_PAR_LOT) {
            lots.add(paquets.subList(i, Math.min(paquets.size(), i + PAQUETS_PAR_LOT)));
        }
        return lots;
    }

    /** Une barre entre deux points : un bloc étiré, tourné dans le sens de la barre, centré sur son milieu. */
    private BlockDisplay barre(World monde, Forme.Barre b, Reglages reg) {
        double mx = (b.x1() + b.x2()) / 2, my = (b.y1() + b.y2()) / 2, mz = (b.z1() + b.z2()) / 2;
        Forme.Pose pose = b.pose(reg.epaisseur());
        return affichage(monde, mx, my, mz, b.genre(), new Transformation(pose.translation(), pose.rotation(), pose.echelle(), new Quaternionf()), reg);
    }

    /** Un bloc entier mis en valeur : un peu plus grand que lui pour ne pas se confondre avec ses faces. */
    private BlockDisplay cube(World monde, Forme.Cube c, Reglages reg) {
        float marge = 0.01f;
        return affichage(monde, c.x() + 0.5, c.y() + 0.5, c.z() + 0.5, c.genre(),
                new Transformation(new Vector3f(-0.5f - marge, -0.5f - marge, -0.5f - marge), new Quaternionf(),
                        new Vector3f(1 + 2 * marge, 1 + 2 * marge, 1 + 2 * marge), new Quaternionf()), reg);
    }

    private BlockDisplay affichage(World monde, double x, double y, double z, Forme.Genre genre, Transformation t, Reglages reg) {
        BlockDisplay d = monde.createEntity(new Location(monde, x, y, z), BlockDisplay.class);
        d.setBlock(reg.blocs().get(genre));
        d.setTransformation(t);
        d.setBrightness(new Display.Brightness(reg.luminosite(), reg.luminosite()));
        d.setViewRange(reg.portee());
        d.setShadowRadius(0f);
        if (reg.lueur()) {
            d.setGlowing(true);
        }
        return d;
    }

    // ------------------------------------------------------------------ joueurs

    @EventHandler(priority = EventPriority.MONITOR)
    public void depart(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        plusTard(() -> {
            vues.remove(id);
            plugin.oublier(id);
        });
    }

    /** Le client oublie ses entités en changeant de monde : la zone est redessinée dans le nouveau. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void monde(PlayerChangedWorldEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        plusTard(() -> {
            Vue v = vues.get(id);
            if (v != null) {
                v.ids = new int[0];
                v.forme = Forme.VIDE;
                v.monde = null;
            }
        });
    }

    /** Ce que voit un joueur, pour /shweselection info. */
    int[] etat() {
        int joueurs = 0, affichages = 0;
        for (Vue v : vues.values()) {
            if (v.ids.length > 0) {
                joueurs++;
                affichages += v.ids.length;
            }
        }
        return new int[] {joueurs, affichages, erreurs};
    }

    /** À l'arrêt du plugin : plus rien ne reste figé chez les joueurs. */
    void fermerTout() {
        for (Map.Entry<UUID, Vue> e : vues.entrySet()) {
            Player p = Bukkit.getPlayer(e.getKey());
            if (p != null && p.isOnline()) {
                try {
                    retirer(p, e.getValue(), true);
                } catch (RuntimeException ignore) {
                    // joueur en cours de déconnexion
                }
            }
        }
        vues.clear();
        file.clear();
    }
}
