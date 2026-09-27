package com.dzgems.api.event;

import com.dzgems.model.Transaction.TransactionType;
import org.bukkit.Bukkit;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

/**
 * Event fired before a gem transaction is processed.
 * Other plugins can listen to this event and cancel it if needed.
 */
public class GemsPreTransactionEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID uuid;
    private final String username;
    private final long currentBalance;
    private final long amount;
    private final TransactionType type;
    private final String reason;
    private final String executor;
    private boolean cancelled = false;

    public GemsPreTransactionEvent(UUID uuid, String username, long currentBalance,
                                  long amount, TransactionType type, String reason, String executor) {
        super(!Bukkit.isPrimaryThread());
        this.uuid = uuid;
        this.username = username;
        this.currentBalance = currentBalance;
        this.amount = amount;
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

    public long getCurrentBalance() {
        return currentBalance;
    }

    public long getAmount() {
        return amount;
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
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
