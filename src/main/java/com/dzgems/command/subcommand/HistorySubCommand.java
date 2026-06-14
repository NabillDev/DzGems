package com.dzgems.command.subcommand;

import com.dzgems.command.SubCommand;
import com.dzgems.config.ConfigManager;
import com.dzgems.config.MessageManager;
import com.dzgems.manager.GemsManager;
import com.dzgems.model.PlayerData;
import com.dzgems.model.Transaction;
import com.dzgems.util.ColorUtils;
import com.dzgems.util.NumberFormatter;
import com.dzgems.util.UUIDFetcher;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Subcommand: /gems history &lt;player&gt; [page]
 * Displays a paginated transaction history for the specified player.
 */
public class HistorySubCommand implements SubCommand {

    private static final int ENTRIES_PER_PAGE = 10;

    private final JavaPlugin plugin;
    private final GemsManager gemsManager;
    private final ConfigManager configManager;
    private final MessageManager messageManager;

    public HistorySubCommand(JavaPlugin plugin, GemsManager gemsManager,
                             ConfigManager configManager, MessageManager messageManager) {
        this.plugin = plugin;
        this.gemsManager = gemsManager;
        this.configManager = configManager;
        this.messageManager = messageManager;
    }

    @Override
    public String getName() {
        return "history";
    }

    @Override
    public String getPermission() {
        return "dzgems.admin.history";
    }

    @Override
    public String getUsage() {
        return "/gems history <player> [page]";
    }

    @Override
    public String getDescription() {
        return "View a player's transaction history";
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 1) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("usage", getUsage());
            sender.sendMessage(ColorUtils.colorize(
                    messageManager.getMessage("invalid-usage", placeholders)));
            return;
        }

        String targetInput = args[0];

        // Parse page number
        int page = 1;
        if (args.length >= 2) {
            try {
                page = Integer.parseInt(args[1]);
                if (page < 1) page = 1;
            } catch (NumberFormatException e) {
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("input", args[1]);
                sender.sendMessage(ColorUtils.colorize(
                        messageManager.getMessage("invalid-amount", placeholders)));
                return;
            }
        }

        final int finalPage = page;

        // Resolve target player, then fetch history
        resolvePlayer(sender, targetInput, playerData -> {
            int offset = (finalPage - 1) * ENTRIES_PER_PAGE;

            gemsManager.getTransactionHistory(playerData.getUuid(), finalPage, ENTRIES_PER_PAGE)
                    .thenAccept(transactions -> {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            if (transactions == null || transactions.isEmpty()) {
                                Map<String, String> placeholders = new HashMap<>();
                                placeholders.put("player", playerData.getUsername());
                                sender.sendMessage(ColorUtils.colorize(
                                        messageManager.getMessage("history-empty", placeholders)));
                                return;
                            }

                            String dateFormat = configManager.getDateFormat();
                            SimpleDateFormat sdf = new SimpleDateFormat(dateFormat);

                            // Header
                            Map<String, String> headerPlaceholders = new HashMap<>();
                            headerPlaceholders.put("player", playerData.getUsername());
                            headerPlaceholders.put("page", String.valueOf(finalPage));
                            sender.sendMessage(ColorUtils.colorize(
                                    messageManager.getMessage("history-header", headerPlaceholders)));

                            // Entries
                            for (Transaction tx : transactions) {
                                Map<String, String> entryPlaceholders = new HashMap<>();
                                entryPlaceholders.put("date", sdf.format(new Date(tx.getTimestamp())));
                                entryPlaceholders.put("type", tx.getType().name());
                                entryPlaceholders.put("amount", NumberFormatter.format(tx.getAmount()));
                                entryPlaceholders.put("reason", tx.getReason() != null ? tx.getReason() : "N/A");
                                entryPlaceholders.put("executor", tx.getExecutedBy() != null ? tx.getExecutedBy() : "System");
                                entryPlaceholders.put("currency", configManager.getCurrencyName());
                                sender.sendMessage(ColorUtils.colorize(
                                        messageManager.getMessage("history-entry", entryPlaceholders)));
                            }

                            // Footer
                            Map<String, String> footerPlaceholders = new HashMap<>();
                            footerPlaceholders.put("page", String.valueOf(finalPage));
                            footerPlaceholders.put("player", playerData.getUsername());
                            // Show next page hint if we got a full page of results
                            footerPlaceholders.put("next_page", String.valueOf(finalPage + 1));
                            sender.sendMessage(ColorUtils.colorize(
                                    messageManager.getMessage("history-footer", footerPlaceholders)));
                        });
                    }).exceptionally(ex -> {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            sender.sendMessage(ColorUtils.colorize(
                                    messageManager.getMessage("error-generic")));
                        });
                        plugin.getLogger().severe("Failed to fetch transaction history: " + ex.getMessage());
                        return null;
                    });
        });
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 1) {
            String partial = args[0].toLowerCase();
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase().startsWith(partial))
                    .collect(Collectors.toList());
        }
        if (args.length == 2) {
            return Arrays.asList("1", "2", "3");
        }
        return Collections.emptyList();
    }

    /**
     * Resolves a player by name or UUID, then invokes the callback on the main thread.
     */
    private void resolvePlayer(CommandSender sender, String input, java.util.function.Consumer<PlayerData> callback) {
        if (UUIDFetcher.isValidUUID(input)) {
            UUID uuid = UUIDFetcher.parseUUID(input);
            gemsManager.getPlayerData(uuid).thenAccept(data -> {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (data == null) {
                        Map<String, String> placeholders = new HashMap<>();
                        placeholders.put("player", input);
                        sender.sendMessage(ColorUtils.colorize(
                                messageManager.getMessage("player-not-found", placeholders)));
                    } else {
                        callback.accept(data);
                    }
                });
            }).exceptionally(ex -> {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    sender.sendMessage(ColorUtils.colorize(
                            messageManager.getMessage("error-generic")));
                });
                plugin.getLogger().severe("Failed to resolve player by UUID: " + ex.getMessage());
                return null;
            });
        } else {
            Player onlinePlayer = Bukkit.getPlayerExact(input);
            if (onlinePlayer != null) {
                gemsManager.getPlayerData(onlinePlayer.getUniqueId()).thenAccept(data -> {
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (data == null) {
                            PlayerData stub = new PlayerData(
                                    onlinePlayer.getUniqueId(),
                                    onlinePlayer.getName(),
                                    0, 0,
                                    System.currentTimeMillis(),
                                    System.currentTimeMillis()
                            );
                            callback.accept(stub);
                        } else {
                            callback.accept(data);
                        }
                    });
                }).exceptionally(ex -> {
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        sender.sendMessage(ColorUtils.colorize(
                                messageManager.getMessage("error-generic")));
                    });
                    plugin.getLogger().severe("Failed to resolve online player: " + ex.getMessage());
                    return null;
                });
            } else {
                gemsManager.getPlayerDataByName(input).thenAccept(data -> {
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (data == null) {
                            Map<String, String> placeholders = new HashMap<>();
                            placeholders.put("player", input);
                            sender.sendMessage(ColorUtils.colorize(
                                    messageManager.getMessage("player-not-found", placeholders)));
                        } else {
                            callback.accept(data);
                        }
                    });
                }).exceptionally(ex -> {
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        sender.sendMessage(ColorUtils.colorize(
                                messageManager.getMessage("error-generic")));
                    });
                    plugin.getLogger().severe("Failed to resolve player by name: " + ex.getMessage());
                    return null;
                });
            }
        }
    }
}
