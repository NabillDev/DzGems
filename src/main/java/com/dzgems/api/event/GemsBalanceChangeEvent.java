package com.dzgems.api.event;

import com.dzgems.model.Transaction.TransactionType;
import org.bukkit.Bukkit;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

/**
 * Event fired after a player's gem balance has been updated.
 */
public class GemsBalanceChangeEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID uuid;
    private final String username;
    private final long oldBalance;
    private final long newBalance;
    private final long changeAmount;
    private final TransactionType type;
    private final String reason;
    private final String executor;

    public GemsBalanceChangeEvent(UUID uuid, String username, long oldBalance, long newBalance,
                                  long changeAmount, TransactionType type, String reason, String executor) {
        super(!Bukkit.isPrimaryThread());
        this.uuid = uuid;
        this.username = username;
        this.oldBalance = oldBalance;
        this.newBalance = newBalance;
        this.changeAmount = changeAmount;
        this.type = type;
        this.reason = reason;
        this.executor = executor;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getUsername() {
        return username;
    }

    public long getOldBalance() {
        return oldBalance;
    }

    public long getNewBalance() {
        return newBalance;
    }

    public long getChangeAmount() {
        return changeAmount;
    }

    public TransactionType getType() {
        return type;
    }

    public String getReason() {
        return reason;
    }

    public String getExecutor() {
        return executor;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
