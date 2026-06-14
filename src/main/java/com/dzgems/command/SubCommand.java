package com.dzgems.command;

import org.bukkit.command.CommandSender;

import java.util.List;

/**
 * Interface for all /gems subcommands.
 * Each subcommand provides its own name, permission, usage, description,
 * execution logic, and tab completion.
 */
public interface SubCommand {

    /**
     * Gets the name of this subcommand (e.g. "give", "take").
     *
     * @return the subcommand name in lowercase
     */
    String getName();

    /**
     * Gets the permission node required to use this subcommand.
     *
     * @return the permission string, or null if no permission is required
     */
    String getPermission();

    /**
     * Gets the usage string for this subcommand.
     *
     * @return the usage string (e.g. "/gems give <player> <amount> [reason]")
     */
    String getUsage();

    /**
     * Gets a brief description of what this subcommand does.
     *
     * @return the description string
     */
    String getDescription();

    /**
     * Executes this subcommand.
     *
     * @param sender the command sender
     * @param args   the arguments passed to this subcommand (excluding the subcommand name itself)
     */
    void execute(CommandSender sender, String[] args);

    /**
     * Provides tab completion suggestions for this subcommand.
     *
     * @param sender the command sender
     * @param args   the arguments currently being typed (excluding the subcommand name itself)
     * @return a list of tab completion suggestions
     */
    List<String> tabComplete(CommandSender sender, String[] args);
}
