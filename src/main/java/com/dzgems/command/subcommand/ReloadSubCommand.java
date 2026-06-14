package com.dzgems.command.subcommand;

import com.dzgems.command.SubCommand;
import com.dzgems.config.ConfigManager;
import com.dzgems.config.MessageManager;
import com.dzgems.util.ColorUtils;

import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collections;
import java.util.List;

/**
 * Subcommand: /gems reload
 * Reloads the plugin's configuration and message files.
 */
public class ReloadSubCommand implements SubCommand {

    private final JavaPlugin plugin;
    private final ConfigManager configManager;
    private final MessageManager messageManager;

    public ReloadSubCommand(JavaPlugin plugin, ConfigManager configManager,
                            MessageManager messageManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.messageManager = messageManager;
    }

    @Override
    public String getName() {
        return "reload";
    }

    @Override
    public String getPermission() {
        return "dzgems.admin.reload";
    }

    @Override
    public String getUsage() {
        return "/gems reload";
    }

    @Override
    public String getDescription() {
        return "Reload plugin configuration and messages";
    }

    @Override
    public void execute(CommandSender sender, String[] args) {
        try {
            configManager.reload();
            messageManager.reload();

            sender.sendMessage(ColorUtils.colorize(
                    messageManager.getMessage("reload-success")));

            plugin.getLogger().info("Configuration and messages reloaded by " + sender.getName());
        } catch (Exception e) {
            sender.sendMessage(ColorUtils.colorize(
                    messageManager.getMessage("error-generic")));
            plugin.getLogger().severe("Failed to reload configuration: " + e.getMessage());
        }
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        return Collections.emptyList();
    }
}
