package org.Cry_Legende.sHSelection;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

/** %shselection_zone% et %shselection_presse_papiers% : yes ou no, pour un bouton de menu. */
final class Expansion extends PlaceholderExpansion {

    private final SHSelection plugin;

    Expansion(SHSelection plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "shselection";
    }

    @Override
    public @NotNull String getAuthor() {
        return "Cry_Legende";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer joueur, @NotNull String params) {
        if (joueur == null) {
            return "";
        }
        return switch (params.toLowerCase(java.util.Locale.ROOT)) {
            case "zone" -> plugin.zoneVisible(joueur.getUniqueId()) ? "yes" : "no";
            case "presse_papiers" -> plugin.presseVisible(joueur.getUniqueId()) ? "yes" : "no";
            default -> null;
        };
    }
}
