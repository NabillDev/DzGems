package com.dzgems.command.subcommand;

import com.dzgems.DzGemsPlugin;
import com.dzgems.command.SubCommand;
import com.dzgems.config.ConfigManager;
import com.dzgems.config.MessageManager;
import com.dzgems.gui.LeaderboardGUI;
import com.dzgems.manager.GemsManager;
import com.dzgems.model.PlayerData;
import com.dzgems.util.ColorUtils;
import com.dzgems.util.NumberFormatter;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

/**
 * Subcommand: /gems top [gui|text|page]
 * Displays an interactive GUI or paginated text leaderboard of the top gem holders.
 */
public class TopSubCommand implements SubCommand {

    private static final int ENTRIES_PER_PAGE = 10;

    private final JavaPlugin plugin;
    private final GemsManager gemsManager;
    private final ConfigManager configManager;
    private final MessageManager messageManager;

    public TopSubCommand(JavaPlugin plugin, GemsManager gemsManager,
                         ConfigManager configManager, MessageManager messageManager) {
        this.plugin = plugin;
        this.gemsManager = gemsManager;
        this.configManager = configManager;
        this.messageManager = messageManager;
    }

    @Override
    public String getName() {
        return "top";
    }

    @Override
    public String getPermission() {
        return "dzgems.top";
    }

    @Override
    public String getUsage() {
        return "/gems top [gui|text|page]";
    }

    @Override
    public String getDescription() {
        return "View the top gem holders";
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        // If sender is a player and no arguments or 'gui' is given, open the interactive GUI
        if (sender instanceof Player && (args.length == 0 || args[0].equalsIgnoreCase("gui"))) {
            if (plugin instanceof DzGemsPlugin) {
                LeaderboardGUI.open((Player) sender, (DzGemsPlugin) plugin);
                return;
            }
        }

        // Parse page number for text display
        int page = 1;
        int pageArgIndex = 0;
        if (args.length >= 1 && args[0].equalsIgnoreCase("text")) {
            pageArgIndex = 1;
        }

        if (args.length > pageArgIndex) {
            try {
                page = Integer.parseInt(args[pageArgIndex]);
                if (page < 1) page = 1;
            } catch (NumberFormatException e) {
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("input", args[pageArgIndex]);
                sender.sendMessage(ColorUtils.colorize(
                        messageManager.getMessage("invalid-amount", placeholders)));
                return;
            }
        }

        final int finalPage = page;
        int offset = (finalPage - 1) * ENTRIES_PER_PAGE;

        gemsManager.getTopPlayers(finalPage, ENTRIES_PER_PAGE).thenCombine(gemsManager.getPlayerCount(), (topPlayers, totalPlayerCount) -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (topPlayers == null || topPlayers.isEmpty()) {
                    sender.sendMessage(messageManager.format("top-empty", Collections.emptyMap()));
                    return;
                }

                // Header
                Map<String, String> headerPlaceholders = new HashMap<>();
                headerPlaceholders.put("page", String.valueOf(finalPage));
                headerPlaceholders.put("currency", configManager.getCurrencyName());
                sender.sendMessage(messageManager.format("top-header", headerPlaceholders));

                // Entries
                for (int i = 0; i < topPlayers.size(); i++) {
                    PlayerData data = topPlayers.get(i);
                    int rank = offset + i + 1;

                    Map<String, String> entryPlaceholders = new HashMap<>();
                    entryPlaceholders.put("rank", String.valueOf(rank));
                    entryPlaceholders.put("player", data.getUsername());
                    entryPlaceholders.put("balance", NumberFormatter.format(data.getGems()));
                    entryPlaceholders.put("currency", configManager.getCurrencyName());
                    sender.sendMessage(messageManager.format("top-entry", entryPlaceholders));
                }

                // Calculate maxPage
                int maxPage = (int) Math.ceil((double) totalPlayerCount / ENTRIES_PER_PAGE);
                if (maxPage < 1) maxPage = 1;

                // Footer
                Map<String, String> footerPlaceholders = new HashMap<>();
                footerPlaceholders.put("page", String.valueOf(finalPage));
                footerPlaceholders.put("max_page", String.valueOf(maxPage));
                footerPlaceholders.put("next_page", String.valueOf(finalPage + 1));
                sender.sendMessage(messageManager.format("top-footer", footerPlaceholders));
            });
            return null;
        }).exceptionally(ex -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                sender.sendMessage(messageManager.format("error-generic", Collections.emptyMap()));
            });
            plugin.getLogger().severe("Failed to fetch top players: " + ex.getMessage());
            return null;
        });
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            if (sender instanceof Player) {
                return Arrays.asList("gui", "text", "1", "2", "3");
            } else {
                return Arrays.asList("1", "2", "3");
            }
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("text")) {
            return Arrays.asList("1", "2", "3");
        }
        return Collections.emptyList();
    }
}
