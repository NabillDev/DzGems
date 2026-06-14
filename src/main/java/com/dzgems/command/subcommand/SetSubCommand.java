package com.dzgems.command.subcommand;

import com.dzgems.command.SubCommand;
import com.dzgems.config.ConfigManager;
import com.dzgems.config.MessageManager;
import com.dzgems.manager.GemsManager;
import com.dzgems.model.PlayerData;
import com.dzgems.util.ColorUtils;
import com.dzgems.util.NumberFormatter;
import com.dzgems.util.UUIDFetcher;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Subcommand: /gems set &lt;player&gt; &lt;amount&gt; [reason]
 * Sets a player's gem balance to the specified amount.
 */
public class SetSubCommand implements SubCommand {

    private final JavaPlugin plugin;
    private final GemsManager gemsManager;
    private final ConfigManager configManager;
    private final MessageManager messageManager;

    public SetSubCommand(JavaPlugin plugin, GemsManager gemsManager,
                         ConfigManager configManager, MessageManager messageManager) {
        this.plugin = plugin;
        this.gemsManager = gemsManager;
        this.configManager = configManager;
        this.messageManager = messageManager;
    }

    @Override
    public String getName() {
        return "set";
    }

    @Override
    public String getPermission() {
        return "dzgems.admin.set";
    }

    @Override
    public String getUsage() {
        return "/gems set <player> <amount> [reason]";
    }

    @Override
    public String getDescription() {
        return "Set a player's gem balance";
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        if (args.length < 2) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("usage", getUsage());
            sender.sendMessage(ColorUtils.colorize(
                    messageManager.getMessage("invalid-usage", placeholders)));
            return;
        }

        String targetInput = args[0];

        // Parse and validate amount
        long amount;
        try {
            amount = Long.parseLong(args[1]);
        } catch (NumberFormatException e) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("input", args[1]);
            sender.sendMessage(ColorUtils.colorize(
                    messageManager.getMessage("invalid-amount", placeholders)));
            return;
        }

        if (amount < 0) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("input", args[1]);
            sender.sendMessage(ColorUtils.colorize(
                    messageManager.getMessage("invalid-amount", placeholders)));
            return;
        }

        // Build reason from remaining args
        String reason = args.length > 2
                ? String.join(" ", Arrays.copyOfRange(args, 2, args.length))
                : "Admin set";

        String executorName = sender instanceof Player ? sender.getName() : "Console";

        // Resolve target player
        resolvePlayer(sender, targetInput, playerData -> {
            gemsManager.setGems(playerData.getUuid(), playerData.getUsername(), amount, reason, executorName)
                    .thenAccept(success -> {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            if (success) {
                                // Message to sender
                                Map<String, String> placeholders = new HashMap<>();
                                placeholders.put("player", playerData.getUsername());
                                placeholders.put("amount", NumberFormatter.format(amount));
                                placeholders.put("currency", configManager.getCurrencyName());
                                placeholders.put("reason", reason);
                                sender.sendMessage(ColorUtils.colorize(
                                        messageManager.getMessage("gems-set-sender", placeholders)));

                                // Message to target if online
                                Player target = Bukkit.getPlayer(playerData.getUuid());
                                if (target != null && target.isOnline()) {
                                    Map<String, String> targetPlaceholders = new HashMap<>();
                                    targetPlaceholders.put("amount", NumberFormatter.format(amount));
                                    targetPlaceholders.put("currency", configManager.getCurrencyName());
                                    targetPlaceholders.put("sender", executorName);
                                    targetPlaceholders.put("reason", reason);
                                    target.sendMessage(ColorUtils.colorize(
                                            messageManager.getMessage("gems-set-target", targetPlaceholders)));
                                }
                            } else {
                                sender.sendMessage(ColorUtils.colorize(
                                        messageManager.getMessage("error-generic")));
                            }
                        });
                    }).exceptionally(ex -> {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            sender.sendMessage(ColorUtils.colorize(
                                    messageManager.getMessage("error-generic")));
                        });
                        plugin.getLogger().severe("Failed to set gems: " + ex.getMessage());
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
            return Arrays.asList("0", "100", "1000", "10000");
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
