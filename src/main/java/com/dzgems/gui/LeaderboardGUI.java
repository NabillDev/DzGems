package com.dzgems.gui;

import com.dzgems.DzGemsPlugin;
import com.dzgems.model.PlayerData;
import com.dzgems.util.ColorUtils;
import com.dzgems.util.NumberFormatter;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Interactive 54-slot Chest GUI for the Top 10 Gems Leaderboard.
 * Modern Native implementation for Minecraft 1.21+.
 */
public class LeaderboardGUI {

    public static final int INVENTORY_SIZE = 54;
    public static final int[] TOP_SLOTS = { 13, 21, 23, 29, 30, 31, 32, 33, 39, 41 };

    public static final int SLOT_PLAYER_STATS = 45;
    public static final int SLOT_INFO = 48;
    public static final int SLOT_CLOSE = 49;
    public static final int SLOT_REFRESH = 53;

    /**
     * Opens the leaderboard GUI for a player asynchronously.
     *
     * @param player the player to open the GUI for
     * @param plugin the plugin instance
     */
    public static void open(Player player, DzGemsPlugin plugin) {
        open(player, plugin, false);
    }

    /**
     * Opens or refreshes the leaderboard GUI for a player.
     *
     * @param player       the player
     * @param plugin       the plugin instance
     * @param forceRefresh whether to force-refresh the top 10 cache from the database
     */
    public static void open(Player player, DzGemsPlugin plugin, boolean forceRefresh) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            if (forceRefresh) {
                plugin.getGemsManager().refreshTopPlayersCache();
            }

            List<PlayerData> topPlayers = plugin.getGemsManager().getCachedTopPlayers();
            if (topPlayers.isEmpty()) {
                try {
                    topPlayers = plugin.getGemsManager().getTopPlayers(1, 10).get();
                } catch (Exception ignored) {
                    topPlayers = Collections.emptyList();
                }
            }

            PlayerData playerData = plugin.getPlayerDataCache().get(player.getUniqueId());
            if (playerData == null) {
                try {
                    playerData = plugin.getGemsManager().getPlayerData(player.getUniqueId()).get();
                } catch (Exception ignored) {}
            }

            int playerRank = -1;
            try {
                playerRank = plugin.getGemsManager().getPlayerRank(player.getUniqueId()).get();
            } catch (Exception ignored) {}

            final List<PlayerData> finalTop = topPlayers != null ? topPlayers : Collections.emptyList();
            final PlayerData finalPlayerData = playerData;
            final int finalRank = playerRank;

            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }

                String title = plugin.getMessageManager().getMessage("gui-top-title");
                if (title == null || title.startsWith("&cMissing message")) {
                    title = "&8» &b💎 Top 10 Gems Leaderboard";
                }
                title = ColorUtils.colorize(title);

                LeaderboardHolder holder = new LeaderboardHolder();
                Inventory inv = Bukkit.createInventory(holder, INVENTORY_SIZE, title);
                holder.setInventory(inv);

                populateInventory(inv, player, plugin, finalTop, finalPlayerData, finalRank);

                player.openInventory(inv);
            });
        });
    }

    /**
     * Populates the inventory with leaderboard items, decor, and action buttons.
     */
    private static void populateInventory(Inventory inv, Player player, DzGemsPlugin plugin,
                                          List<PlayerData> topPlayers, PlayerData playerData, int playerRank) {
        String currencyName = plugin.getConfigManager().getCurrencyName();
        SimpleDateFormat sdf = new SimpleDateFormat(plugin.getConfigManager().getDateFormat());

        // 1. Fill base with gray stained glass panes
        ItemStack grayGlass = createGlassPane(Material.GRAY_STAINED_GLASS_PANE, ChatColor.RESET.toString());
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            inv.setItem(i, grayGlass);
        }

        // 2. Accents for podium
        ItemStack goldGlass = createGlassPane(Material.YELLOW_STAINED_GLASS_PANE, ColorUtils.colorize("&6&l#1 Champion"));
        inv.setItem(4, goldGlass);
        inv.setItem(12, goldGlass);
        inv.setItem(14, goldGlass);
        inv.setItem(22, goldGlass);

        ItemStack silverGlass = createGlassPane(Material.WHITE_STAINED_GLASS_PANE, ColorUtils.colorize("&f&l#2 Runner-Up"));
        inv.setItem(20, silverGlass);

        ItemStack bronzeGlass = createGlassPane(Material.ORANGE_STAINED_GLASS_PANE, ColorUtils.colorize("&6&l#3 Third Place"));
        inv.setItem(24, bronzeGlass);

        // 3. Populate Top 10 players
        for (int i = 0; i < TOP_SLOTS.length; i++) {
            int slot = TOP_SLOTS[i];
            int rank = i + 1;

            if (i < topPlayers.size()) {
                PlayerData data = topPlayers.get(i);
                inv.setItem(slot, createPlayerSkull(data, rank, currencyName, sdf));
            } else {
                inv.setItem(slot, createEmptySlot(rank));
            }
        }

        // 4. Player Statistics (Slot 45)
        inv.setItem(SLOT_PLAYER_STATS, createOwnStatsItem(player, playerData, playerRank, currencyName));

        // 5. Server Info / Legend (Slot 48)
        inv.setItem(SLOT_INFO, createInfoItem(currencyName));

        // 6. Close Button (Slot 49)
        inv.setItem(SLOT_CLOSE, createCloseButton());

        // 7. Refresh Button (Slot 53)
        inv.setItem(SLOT_REFRESH, createRefreshButton());
    }

    private static ItemStack createGlassPane(Material material, String name) {
        ItemStack pane = new ItemStack(material);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            pane.setItemMeta(meta);
        }
        return pane;
    }

    private static ItemStack createPlayerSkull(PlayerData data, int rank, String currencyName, SimpleDateFormat sdf) {
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) skull.getItemMeta();

        String username = data.getUsername() != null ? data.getUsername() : "Unknown";
        if (meta != null) {
            meta.setOwningPlayer(Bukkit.getOfflinePlayer(data.getUuid()));

            String displayName;
            if (rank == 1) {
                displayName = ColorUtils.colorize("&6&l#1 &e&l" + username + " &6👑");
            } else if (rank == 2) {
                displayName = ColorUtils.colorize("&f&l#2 &f&l" + username);
            } else if (rank == 3) {
                displayName = ColorUtils.colorize("&6&l#3 &e" + username);
            } else {
                displayName = ColorUtils.colorize("&7#" + rank + " &a" + username);
            }
            meta.setDisplayName(displayName);

            List<String> lore = new ArrayList<>();
            lore.add(ColorUtils.colorize("&8&m------------------------"));
            lore.add(ColorUtils.colorize("&7Rank: &6#" + rank));
            lore.add(ColorUtils.colorize("&7Balance: &b" + NumberFormatter.format(data.getGems()) + " &7" + currencyName));
            lore.add(ColorUtils.colorize("&7Lifetime: &a" + NumberFormatter.format(data.getTotalAdded()) + " &7" + currencyName));
            lore.add(ColorUtils.colorize("&7Last Seen: &f" + sdf.format(new Date(data.getLastSeen()))));
            lore.add(ColorUtils.colorize("&8&m------------------------"));
            if (rank == 1) {
                lore.add(ColorUtils.colorize("&e👑 Server Top Gem Holder!"));
            }
            meta.setLore(lore);
            skull.setItemMeta(meta);
        }
        return skull;
    }

    private static ItemStack createEmptySlot(int rank) {
        ItemStack item = new ItemStack(Material.SKELETON_SKULL);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ColorUtils.colorize("&7#" + rank + " &8- &7Empty"));
            List<String> lore = new ArrayList<>();
            lore.add(ColorUtils.colorize("&8No player has claimed this rank yet."));
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    private static ItemStack createOwnStatsItem(Player player, PlayerData data, int rank, String currencyName) {
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) skull.getItemMeta();
        if (meta != null) {
            meta.setOwningPlayer(player);
            meta.setDisplayName(ColorUtils.colorize("&e&lYour Statistics"));

            List<String> lore = new ArrayList<>();
            lore.add(ColorUtils.colorize("&8&m------------------------"));
            String rankStr = (rank > 0) ? "&6#" + rank : "&7Unranked";
            long balance = (data != null) ? data.getGems() : 0L;
            long totalAdded = (data != null) ? data.getTotalAdded() : 0L;

            lore.add(ColorUtils.colorize("&7Your Rank: " + rankStr));
            lore.add(ColorUtils.colorize("&7Your Balance: &b" + NumberFormatter.format(balance) + " &7" + currencyName));
            lore.add(ColorUtils.colorize("&7Lifetime Earned: &a" + NumberFormatter.format(totalAdded) + " &7" + currencyName));
            lore.add(ColorUtils.colorize("&8&m------------------------"));
            meta.setLore(lore);
            skull.setItemMeta(meta);
        }
        return skull;
    }

    private static ItemStack createInfoItem(String currencyName) {
        ItemStack book = new ItemStack(Material.BOOK);
        ItemMeta meta = book.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ColorUtils.colorize("&b&lLeaderboard Info"));
            List<String> lore = new ArrayList<>();
            lore.add(ColorUtils.colorize("&8&m------------------------"));
            lore.add(ColorUtils.colorize("&7Showing top holders of &b" + currencyName + "&7."));
            lore.add(ColorUtils.colorize("&7Rankings update dynamically."));
            lore.add(ColorUtils.colorize("&8&m------------------------"));
            meta.setLore(lore);
            book.setItemMeta(meta);
        }
        return book;
    }

    private static ItemStack createCloseButton() {
        ItemStack barrier = new ItemStack(Material.BARRIER);
        ItemMeta meta = barrier.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ColorUtils.colorize("&c&lClose Menu"));
            List<String> lore = new ArrayList<>();
            lore.add(ColorUtils.colorize("&7Click to close this window."));
            meta.setLore(lore);
            barrier.setItemMeta(meta);
        }
        return barrier;
    }

    private static ItemStack createRefreshButton() {
        ItemStack star = new ItemStack(Material.NETHER_STAR);
        ItemMeta meta = star.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ColorUtils.colorize("&a&lRefresh Rankings"));
            List<String> lore = new ArrayList<>();
            lore.add(ColorUtils.colorize("&7Click to reload rankings from database."));
            meta.setLore(lore);
            star.setItemMeta(meta);
        }
        return star;
    }
}
