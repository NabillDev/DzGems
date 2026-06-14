package com.dzgems.command.subcommand;

import com.dzgems.command.SubCommand;
import com.dzgems.config.ConfigManager;
import com.dzgems.config.MessageManager;
import com.dzgems.manager.GemsManager;
import com.dzgems.model.PlayerData;
import com.dzgems.util.ColorUtils;
import com.dzgems.util.UUIDFetcher;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Subcommand: /gems reset &lt;player&gt;
 * Resets a player's gem balance to zero.
 */
public class ResetSubCommand implements SubCommand {

    private final JavaPlugin plugin;
    private final GemsManager gemsManager;
    private final ConfigManager configManager;
    private final MessageManager messageManager;

    public ResetSubCommand(JavaPlugin plugin, GemsManager gemsManager,
                           ConfigManager configManager, MessageManager messageManager) {
        this.plugin = plugin;
        this.gemsManager = gemsManager;
        this.configManager = configManager;
        this.messageManager = messageManager;
    }

    @Override
    public String getName() {
        return "reset";
    }

    @Override
    public String getPermission() {
        return "dzgems.admin.reset";
    }

    @Override
    public String getUsage() {
        return "/gems reset <player>";
    }

    @Override
    public String getDescription() {
        return "Reset a player's gem balance to zero";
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
        String executorName = sender instanceof Player ? sender.getName() : "Console";

        // Resolve target player
        resolvePlayer(sender, targetInput, playerData -> {
            gemsManager.resetGems(playerData.getUuid(), playerData.getUsername(), executorName)
                    .thenAccept(success -> {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            if (success) {
                                // Message to sender
                                Map<String, String> placeholders = new HashMap<>();
                                placeholders.put("player", playerData.getUsername());
                                placeholders.put("currency", configManager.getCurrencyName());
                                sender.sendMessage(ColorUtils.colorize(
                                        messageManager.getMessage("gems-reset-sender", placeholders)));

                                // Message to target if online
                                Player target = Bukkit.getPlayer(playerData.getUuid());
                                if (target != null && target.isOnline()) {
                                    Map<String, String> targetPlaceholders = new HashMap<>();
                                    targetPlaceholders.put("currency", configManager.getCurrencyName());
                                    targetPlaceholders.put("sender", executorName);
                                    target.sendMessage(ColorUtils.colorize(
                                            messageManager.getMessage("gems-reset-target", targetPlaceholders)));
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
                        plugin.getLogger().severe("Failed to reset gems: " + ex.getMessage());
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
