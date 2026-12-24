package org.Cry_Legende.sHWESelection;

import org.Cry_Legende.socle.FichierConfig;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Montre à chaque joueur, par des display envoyés à lui seul, le contour de la zone qu'il choisit avec WorldEdit. */
public final class SHWESelection extends JavaPlugin implements TabExecutor {

    static final String PERMISSION = "shweselection.zone";
    private static final List<String> SOUS_COMMANDES = List.of("reload", "info");

    private volatile Reglages reglages;
    private volatile Textes textes;
    private Suivi suivi;
    private Object expansion;
    /** Les joueurs dont le choix est l'inverse du réglage par défaut (contour de la sélection, contour du presse-papiers) : gardés dans joueurs.yml. */
    private final Set<UUID> zoneInversee = ConcurrentHashMap.newKeySet();
    private final Set<UUID> presseInversee = ConcurrentHashMap.newKeySet();
    /** Joueurs déjà prévenus que leur zone est trop grande. */
    private final Set<UUID> avertis = ConcurrentHashMap.newKeySet();
    private final Object fichierJoueurs = new Object();

    @Override
    public void onEnable() {
        declarerPermissions();
        PluginManager pm = getServer().getPluginManager();
        if (!pm.isPluginEnabled("FastAsyncWorldEdit") && !pm.isPluginEnabled("WorldEdit")) {
            getLogger().severe("Ni WorldEdit ni FastAsyncWorldEdit sur ce serveur : rien à montrer, SHWESelection s'arrête.");
            pm.disablePlugin(this);
            return;
        }
        try {
            reglages = lireReglages();
            textes = new Textes(lire("messages.yml"));
        } catch (RuntimeException e) {
            getLogger().severe("Configuration invalide, SHWESelection s'arrête : " + e.getMessage());
            pm.disablePlugin(this);
            return;
        }
        lireJoueurs();
        for (String nom : List.of("zone", "shweselection")) {
            PluginCommand c = getCommand(nom);
            c.setExecutor(this);
            c.setTabCompleter(this);
        }
        Pont pont;
        try {
            pont = Pont.creer();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            getLogger().severe("Aucun affichage : cette version du serveur ne se laisse pas lire (" + e + "). Le reste du serveur n'est pas touché.");
            return;
        }
        suivi = new Suivi(this, pont);
        pm.registerEvents(suivi, this);
        Bukkit.getScheduler().runTaskTimer(this, suivi::passage, 20L, reglages.verification());
        if (pm.isPluginEnabled("PlaceholderAPI")) {
            expansion = new Expansion(this);
            ((Expansion) expansion).register();
        }
        getLogger().info("Contour de la zone WorldEdit prêt" + (reglages.baguetteObligatoire() ? " (baguette en main)" : "")
                + (reglages.presseActif() ? ", presse-papiers compris." : "."));
    }

    @Override
    public void onDisable() {
        if (expansion != null) {
            ((Expansion) expansion).unregister();
        }
        if (suivi != null) {
            suivi.fermerTout();
        }
    }

    /** Un chargement à chaud ne déclare pas les permissions de plugin.yml : celles à « true » seraient refusées. */
    private void declarerPermissions() {
        PluginManager pm = getServer().getPluginManager();
        for (org.bukkit.permissions.Permission p : getPluginMeta().getPermissions()) {
            if (pm.getPermission(p.getName()) == null) {
                pm.addPermission(p);
            }
        }
    }

    // ------------------------------------------------------------------ réglages des joueurs

    Reglages reglages() {
        return reglages;
    }

    Textes textes() {
        return textes;
    }

    boolean zoneVisible(UUID id) {
        return reglages.selectionParDefaut() != zoneInversee.contains(id);
    }

    boolean presseVisible(UUID id) {
        return reglages.presseParDefaut() != presseInversee.contains(id);
    }

    /** « tropGrande » vrai : prévient une fois ; faux : le joueur pourra être prévenu à la prochaine fois. */
    void zoneTropGrande(Player p, boolean tropGrande) {
        if (!tropGrande) {
            avertis.remove(p.getUniqueId());
        } else if (avertis.add(p.getUniqueId())) {
            textes.envoyer(p, "zone-trop-grande", "blocs", Long.toString(reglages.tailleMax()));
        }
    }

    /** Bascule le contour de la sélection (ou du presse-papiers) d'un joueur et le garde pour ses prochaines connexions. */
    private void basculer(Player p, boolean presse) {
        UUID id = p.getUniqueId();
        boolean etat;
        if (presse) {
            // l'ensemble garde l'écart avec le réglage par défaut : présent = l'inverse du défaut
            etat = !presseVisible(id);
            if (!presseInversee.add(id)) {
                presseInversee.remove(id);
            }
        } else {
            etat = !zoneVisible(id);
            if (!zoneInversee.add(id)) {
                zoneInversee.remove(id);
            }
        }
        ecrireJoueurs();
        textes.envoyer(p, presse ? (etat ? "copie-affichee" : "copie-cachee") : (etat ? "zone-affichee" : "zone-cachee"));
        suivi.revoir(p);
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (cmd.getName().equals("zone")) {
            if (!(s instanceof Player p)) {
                textes.envoyer(s, "joueur-seulement");
            } else if (!p.hasPermission(PERMISSION)) {
                textes.envoyer(s, "refus");
            } else if (suivi == null) {
                textes.envoyer(s, "indisponible");
            } else if (args.length > 0 && args[0].equalsIgnoreCase(textes.texte("mot-presse-papiers")) && reglages.presseActif()) {
                basculer(p, true);
            } else {
                basculer(p, false);
            }
            return true;
        }
        String sous = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (!SOUS_COMMANDES.contains(sous) || !s.hasPermission("shweselection.admin." + sous)) {
            textes.envoyer(s, "usage", "sous-commandes", String.join("|", permises(s)));
            return true;
        }
        if (sous.equals("reload")) {
            recharger(s);
        } else if (suivi == null) {
            textes.envoyer(s, "indisponible");
        } else {
            suivi.plusTard(() -> {
                int[] e = suivi.etat();
                textes.envoyer(s, "info", "joueurs", Integer.toString(e[0]), "affichages", Integer.toString(e[1]));
                if (e[2] > 0) {
                    textes.envoyer(s, "info-erreurs", "erreurs", Integer.toString(e[2]));
                }
            });
        }
        return true;
    }

    private static List<String> permises(CommandSender s) {
        List<String> out = new ArrayList<>();
        for (String c : SOUS_COMMANDES) {
            if (s.hasPermission("shweselection.admin." + c)) {
                out.add(c);
            }
        }
        return out;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length != 1) {
            return out;
        }
        String debut = args[0].toLowerCase(Locale.ROOT);
        List<String> choix = cmd.getName().equals("zone")
                ? (reglages.presseActif() && s.hasPermission(PERMISSION) ? List.of(textes.texte("mot-presse-papiers")) : List.of())
                : permises(s);
        for (String c : choix) {
            if (c.startsWith(debut)) {
                out.add(c);
            }
        }
        return out;
    }

    /** Recharge config.yml et messages.yml ; un fichier invalide ne change rien et le message dit ce qui cloche. */
    private void recharger(CommandSender s) {
        try {
            Reglages r = lireReglages();
            Textes t = new Textes(lire("messages.yml"));
            reglages = r;
            textes = t;
        } catch (RuntimeException e) {
            textes.envoyer(s, "reload-erreur", "erreur", String.valueOf(e.getMessage()));
            return;
        }
        textes.envoyer(s, "reload-ok");
        textes.envoyer(s, "reload-redemarrage");
    }

    // ------------------------------------------------------------------ fichiers

    private Reglages lireReglages() {
        return Reglages.lire(lire("config.yml"), defauts("config.yml"), getLogger()::warning);
    }

    private YamlConfiguration lire(String nom) {
        try {
            return FichierConfig.charger(this, nom);
        } catch (Exception e) {
            String message = String.valueOf(e.getMessage());
            throw new IllegalArgumentException(nom + " illisible, " + (message.startsWith(nom + " : ") ? message.substring(nom.length() + 3) : message));
        }
    }

    private YamlConfiguration defauts(String nom) {
        InputStream flux = getResource(nom);
        return flux == null ? new YamlConfiguration() : YamlConfiguration.loadConfiguration(new InputStreamReader(flux, StandardCharsets.UTF_8));
    }

    /** joueurs.yml : les joueurs dont le choix n'est pas celui de config.yml. */
    private void lireJoueurs() {
        File f = new File(getDataFolder(), "joueurs.yml");
        if (!f.isFile()) {
            return;
        }
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        for (String id : y.getStringList("selection-inversee")) {
            try {
                zoneInversee.add(UUID.fromString(id));
            } catch (IllegalArgumentException ignore) {
                getLogger().warning("joueurs.yml : « " + id + " » n'est pas un identifiant de joueur.");
            }
        }
        for (String id : y.getStringList("presse-papiers-inverse")) {
            try {
                presseInversee.add(UUID.fromString(id));
            } catch (IllegalArgumentException ignore) {
                getLogger().warning("joueurs.yml : « " + id + " » n'est pas un identifiant de joueur.");
            }
        }
    }

    private void ecrireJoueurs() {
        synchronized (fichierJoueurs) {
            YamlConfiguration y = new YamlConfiguration();
            y.options().setHeader(List.of("Les joueurs dont le contour n'est pas celui de config.yml (joueurs.selection-par-defaut et",
                    "joueurs.presse-papiers-par-defaut). Ne pas modifier serveur allumé : le plugin le réécrit à chaque choix."));
            y.set("selection-inversee", zoneInversee.stream().map(UUID::toString).sorted().toList());
            y.set("presse-papiers-inverse", presseInversee.stream().map(UUID::toString).sorted().toList());
            try {
                getDataFolder().mkdirs();
                File f = new File(getDataFolder(), "joueurs.yml");
                File tmp = new File(getDataFolder(), "joueurs.yml.part");
                y.save(tmp);
                java.nio.file.Files.move(tmp.toPath(), f.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                getLogger().warning("joueurs.yml non écrit : " + e.getMessage());
            }
        }
    }
}
