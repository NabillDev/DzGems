package com.dzgems.command;

import com.dzgems.command.subcommand.*;
import com.dzgems.config.ConfigManager;
import com.dzgems.config.MessageManager;
import com.dzgems.manager.GemsManager;
import com.dzgems.manager.PlayerDataCache;
import com.dzgems.model.PlayerData;
import com.dzgems.util.ColorUtils;
import com.dzgems.util.NumberFormatter;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Main command handler for the /gems command.
 * Routes execution to registered {@link SubCommand} implementations
 * and handles the default balance display when no arguments are provided.
 */
public class GemsCommand implements CommandExecutor, TabCompleter {

    private final JavaPlugin plugin;
    private final GemsManager gemsManager;
    private final PlayerDataCache cache;
    private final ConfigManager configManager;
    private final MessageManager messageManager;
    private final Map<String, SubCommand> subCommands;

    /**
     * Constructs the GemsCommand and registers all subcommands.
     *
     * @param plugin         the plugin instance
     * @param gemsManager    the gems manager for balance operations
     * @param cache          the player data cache
     * @param configManager  the configuration manager
     * @param messageManager the message manager
     */
    public GemsCommand(JavaPlugin plugin, GemsManager gemsManager, PlayerDataCache cache,
                       ConfigManager configManager, MessageManager messageManager) {
        this.plugin = plugin;
        this.gemsManager = gemsManager;
        this.cache = cache;
        this.configManager = configManager;
        this.messageManager = messageManager;
        this.subCommands = new LinkedHashMap<>();

        registerSubCommand(new GiveSubCommand(plugin, gemsManager, configManager, messageManager));
        registerSubCommand(new TakeSubCommand(plugin, gemsManager, configManager, messageManager));
        registerSubCommand(new SetSubCommand(plugin, gemsManager, configManager, messageManager));
        registerSubCommand(new ResetSubCommand(plugin, gemsManager, configManager, messageManager));
        registerSubCommand(new CheckSubCommand(plugin, gemsManager, configManager, messageManager));
        registerSubCommand(new HistorySubCommand(plugin, gemsManager, configManager, messageManager));
        registerSubCommand(new TopSubCommand(plugin, gemsManager, configManager, messageManager));
        registerSubCommand(new ReloadSubCommand(plugin, configManager, messageManager));
    }

    /**
     * Registers a subcommand by its name.
     *
     * @param subCommand the subcommand to register
     */
    private void registerSubCommand(SubCommand subCommand) {
        subCommands.put(subCommand.getName().toLowerCase(), subCommand);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        // No arguments: show own balance (player only)
        if (args.length == 0) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(ColorUtils.colorize(
                        messageManager.getMessage("player-only")));
                return true;
            }
            showBalance((Player) sender);
            return true;
        }

        String subName = args[0].toLowerCase();

        // Help subcommand
        if (subName.equals("help")) {
            showHelp(sender);
            return true;
        }

        // Find and execute subcommand
        SubCommand subCommand = subCommands.get(subName);
        if (subCommand == null) {
            Map<String, String> placeholders = new HashMap<>();
            placeholders.put("input", subName);
            sender.sendMessage(ColorUtils.colorize(
                    messageManager.getMessage("unknown-command", placeholders)));
            return true;
        }

        // Permission check
        String permission = subCommand.getPermission();
        if (permission != null && !sender.hasPermission(permission)) {
            sender.sendMessage(ColorUtils.colorize(
                    messageManager.getMessage("no-permission")));
            return true;
        }

        // Strip the subcommand name from args and pass the rest
        String[] subArgs = Arrays.copyOfRange(args, 1, args.length);
        subCommand.execute(sender, subArgs);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            // Complete subcommand names the sender has permission for
            String partial = args[0].toLowerCase();
            List<String> completions = new ArrayList<>();
            completions.add("help");
            for (SubCommand sub : subCommands.values()) {
                String perm = sub.getPermission();
                if (perm == null || sender.hasPermission(perm)) {
                    completions.add(sub.getName());
                }
            }
            return completions.stream()
                    .filter(name -> name.startsWith(partial))
                    .collect(Collectors.toList());
        }

        if (args.length >= 2) {
            SubCommand subCommand = subCommands.get(args[0].toLowerCase());
            if (subCommand != null) {
                String perm = subCommand.getPermission();
                if (perm == null || sender.hasPermission(perm)) {
                    String[] subArgs = Arrays.copyOfRange(args, 1, args.length);
                    List<String> result = subCommand.tabComplete(sender, subArgs);
                    return result != null ? result : Collections.emptyList();
                }
            }
        }

        return Collections.emptyList();
    }

    /**
     * Shows the sender's own gem balance.
     * First checks the cache, then falls back to an async database lookup.
     *
     * @param player the player to show balance for
     */
    private void showBalance(Player player) {
        UUID uuid = player.getUniqueId();

        // Try cache first for instant response
        if (cache.contains(uuid)) {
            PlayerData data = cache.get(uuid);
            sendBalanceMessage(player, data);
            return;
        }

        // Fall back to async database lookup
        gemsManager.getPlayerData(uuid).thenAccept(data -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (data == null) {
                    // Player has no data yet, show 0 balance
                    Map<String, String> placeholders = new HashMap<>();
                    placeholders.put("balance", NumberFormatter.format(0));
                    placeholders.put("total_added", NumberFormatter.format(0));
                    placeholders.put("currency", configManager.getCurrencyName());
                    player.sendMessage(ColorUtils.colorize(
                            messageManager.getMessage("balance-self", placeholders)));
                } else {
                    sendBalanceMessage(player, data);
                }
            });
        }).exceptionally(ex -> {
            Bukkit.getScheduler().runTask(plugin, () -> {
                player.sendMessage(ColorUtils.colorize(
                        messageManager.getMessage("error-generic")));
            });
            plugin.getLogger().severe("Failed to fetch balance for " + player.getName() + ": " + ex.getMessage());
            return null;
        });
    }

    /**
     * Sends the formatted balance message to a player.
     *
     * @param player the player to send the message to
     * @param data   the player's data
     */
    private void sendBalanceMessage(Player player, PlayerData data) {
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("balance", NumberFormatter.format(data.getGems()));
        placeholders.put("total_added", NumberFormatter.format(data.getTotalAdded()));
        placeholders.put("currency", configManager.getCurrencyName());
        player.sendMessage(ColorUtils.colorize(
                messageManager.getMessage("balance-self", placeholders)));
    }

    /**
     * Shows the help menu listing all available subcommands.
     *
     * @param sender the command sender
     */
    private void showHelp(CommandSender sender) {
        sender.sendMessage(ColorUtils.colorize(messageManager.getMessage("help-header")));

        for (SubCommand sub : subCommands.values()) {
            String perm = sub.getPermission();
            if (perm == null || sender.hasPermission(perm)) {
                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("usage", sub.getUsage());
                placeholders.put("description", sub.getDescription());
                sender.sendMessage(ColorUtils.colorize(
                        messageManager.getMessage("help-entry", placeholders)));
            }
        }

        sender.sendMessage(ColorUtils.colorize(messageManager.getMessage("help-footer")));
    }

    /**
     * Gets the map of registered subcommands.
     *
     * @return unmodifiable map of subcommand name to subcommand
     */
    public Map<String, SubCommand> getSubCommands() {
        return Collections.unmodifiableMap(subCommands);
    }
}
