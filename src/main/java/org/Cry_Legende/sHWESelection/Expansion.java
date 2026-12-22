package org.Cry_Legende.sHWESelection;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

/** %shweselection_zone% et %shweselection_presse_papiers% : yes ou no, pour un bouton de menu. */
final class Expansion extends PlaceholderExpansion {

    private final SHWESelection plugin;

    Expansion(SHWESelection plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "shweselection";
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
