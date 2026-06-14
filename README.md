# 💎 DzGems

[![Minecraft](https://img.shields.io/badge/Minecraft-1.8.8--1.12.2-brightgreen.svg)](https://www.spigotmc.org/)
[![Java](https://img.shields.io/badge/Java-11-orange.svg)](https://adoptium.net/)
[![License](https://img.shields.io/badge/License-All%20Rights%20Reserved-red.svg)]()

A powerful, lightweight virtual gems/currency system for Minecraft servers. DzGems provides a fully async database-backed economy with support for MySQL, MariaDB, and PostgreSQL — perfect for servers that need a secondary currency alongside Vault-based economies.

---

## ✨ Features

- **Virtual Currency System** — Create and manage a custom gems/currency for your server
- **Multi-Database Support** — MySQL, MariaDB, and PostgreSQL out of the box
- **Fully Asynchronous** — All database operations run off the main thread for zero lag
- **Connection Pooling** — Powered by HikariCP for high-performance database connections
- **Transaction History** — Full audit trail of all gem transactions with pagination
- **Leaderboard** — Paginated top gems leaderboard
- **Offline Notifications** — Players are notified of gems received while offline
- **Customizable Messages** — Every message is configurable with color codes and placeholders
- **RCON Compatible** — Integrate with web panels, vote listeners, or external systems via RCON
- **Lightweight** — Minimal resource footprint with shaded dependencies
- **1.8.8 Compatible** — Works on Spigot 1.8.8 through 1.12.2

---

## 📦 Installation

1. Download the latest `DzGems.jar` from the releases page (or build from source)
2. Place `DzGems.jar` into your server's `plugins/` folder
3. Start or restart your server
4. Edit the generated `plugins/DzGems/config.yml` to configure your database
5. Run `/gems reload` or restart the server to apply changes

---

## ⚙️ Configuration

### config.yml

| Section | Key | Description | Default |
|---------|-----|-------------|---------|
| `database` | `type` | Database type: `mysql`, `mariadb`, or `postgresql` | `mysql` |
| `database` | `host` | Database server hostname | `localhost` |
| `database` | `port` | Database server port | `3306` |
| `database` | `name` | Database name | `minecraft` |
| `database` | `username` | Database username | `root` |
| `database` | `password` | Database password | `password` |
| `database` | `table-prefix` | Prefix for all plugin tables | `dzgems_` |
| `database.pool` | `maximum-pool-size` | Max connections in the pool | `10` |
| `database.pool` | `minimum-idle` | Min idle connections maintained | `5` |
| `database.pool` | `connection-timeout` | Connection timeout in ms | `30000` |
| `database.pool` | `idle-timeout` | Idle connection timeout in ms | `600000` |
| `database.pool` | `max-lifetime` | Max connection lifetime in ms | `1800000` |
| `settings` | `notify-offline-gems` | Notify players of offline gem receipts | `true` |
| `settings` | `allow-negative-balance` | Allow balances below zero | `false` |
| `settings` | `currency-name` | Display name for the currency | `Gems` |
| `settings` | `currency-symbol` | Symbol shown with the currency | `♦` |
| `settings` | `log-transactions` | Log all transactions to database | `true` |
| `settings` | `date-format` | Date format for history display | `yyyy-MM-dd HH:mm:ss` |

### messages.yml

All plugin messages are fully customizable. Use `&` color codes and the following placeholders:

| Placeholder | Description |
|-------------|-------------|
| `{prefix}` | The configured message prefix |
| `{player}` | Target player name |
| `{amount}` | Gem amount in the transaction |
| `{balance}` | Player's current balance |
| `{total_added}` | Player's lifetime gems received |
| `{currency}` | The configured currency name |
| `{rank}` | Leaderboard rank position |
| `{page}` | Current page number |
| `{max_page}` | Total number of pages |
| `{next_page}` | Next page number |
| `{date}` | Transaction date |
| `{type}` | Transaction type (GIVE, TAKE, SET, RESET) |
| `{reason}` | Transaction reason |
| `{executor}` | Who performed the transaction |
| `{last_seen}` | Player's last seen date |
| `{command}` | Command syntax (help menu) |
| `{description}` | Command description (help menu) |

---

## 📝 Commands

All commands use the base `/gems` command (aliases: `/mygems`, `/gem`).

| Command | Description | Permission |
|---------|-------------|------------|
| `/gems` | Check your own gem balance | `dzgems.use` |
| `/gems <player>` | Check another player's gem balance | `dzgems.admin.balance.others` |
| `/gems give <player> <amount>` | Give gems to a player | `dzgems.admin.give` |
| `/gems take <player> <amount>` | Take gems from a player | `dzgems.admin.take` |
| `/gems set <player> <amount>` | Set a player's gem balance | `dzgems.admin.set` |
| `/gems reset <player>` | Reset a player's balance to 0 | `dzgems.admin.reset` |
| `/gems top [page]` | View the gems leaderboard | `dzgems.top` |
| `/gems history <player> [page]` | View a player's transaction history | `dzgems.admin.history` |
| `/gems reload` | Reload plugin configuration | `dzgems.admin.reload` |
| `/gems help` | Show the help menu | `dzgems.use` |

---

## 🔐 Permissions

| Permission | Description | Default |
|------------|-------------|---------|
| `dzgems.use` | Check own gem balance and use help | `true` |
| `dzgems.top` | View the gems leaderboard | `true` |
| `dzgems.admin.*` | All admin permissions | `op` |
| `dzgems.admin.give` | Give gems to players | `op` |
| `dzgems.admin.take` | Take gems from players | `op` |
| `dzgems.admin.set` | Set player gem balances | `op` |
| `dzgems.admin.reset` | Reset player gem balances | `op` |
| `dzgems.admin.history` | View transaction history | `op` |
| `dzgems.admin.reload` | Reload plugin configuration | `op` |
| `dzgems.admin.balance.others` | Check other players' balances | `op` |

---

## 🌐 Website Integration (RCON)

DzGems is designed to work seamlessly with external systems such as web stores, vote listeners, and admin panels via Minecraft's RCON protocol.

### How It Works

1. **Enable RCON** in your `server.properties`:
   ```properties
   enable-rcon=true
   rcon.port=25575
   rcon.password=your_secure_password
   ```

2. **Send commands** from your web application using an RCON client library:
   ```
   gems give <player> <amount>
   ```

3. **Example flow for a web store purchase:**
   ```
   User purchases 500 gems on your website
        ↓
   Website backend sends RCON command:
   "gems give PlayerName 500"
        ↓
   DzGems processes the command:
   - Adds 500 gems to PlayerName's balance
   - Logs the transaction in the database
   - If PlayerName is online: notifies them immediately
   - If PlayerName is offline: queues notification for next login
        ↓
   RCON returns success response to your website
   ```

4. **Example using Python (mcrcon):**
   ```python
   from mcrcon import MCRcon

   def give_gems(player, amount):
       with MCRcon("localhost", "your_secure_password", port=25575) as mcr:
           response = mcr.command(f"gems give {player} {amount}")
           print(response)

   # After a store purchase
   give_gems("Steve", 500)
   ```

5. **Example using PHP:**
   ```php
   <?php
   require_once 'vendor/autoload.php';

   use Thedudeguy\Rcon;

   $rcon = new Rcon("localhost", 25575, "your_secure_password");
   if ($rcon->connect()) {
       $rcon->sendCommand("gems give Steve 500");
       $rcon->disconnect();
   }
   ?>
   ```

### Direct Database Access

Alternatively, you can read gem balances directly from the database for display on your website. The plugin uses the following tables (with configured prefix):

- `dzgems_players` — Player data (UUID, name, balance, total_added, last_seen)
- `dzgems_transactions` — Transaction log (player_uuid, type, amount, reason, executor, timestamp)

> ⚠️ **Warning:** Only READ from the database directly. Always use RCON commands to MODIFY balances to ensure proper caching, notifications, and transaction logging.

---

## 🗄️ Database Setup

### MySQL

```sql
CREATE DATABASE minecraft;
CREATE USER 'dzgems'@'localhost' IDENTIFIED BY 'your_secure_password';
GRANT ALL PRIVILEGES ON minecraft.* TO 'dzgems'@'localhost';
FLUSH PRIVILEGES;
```

**config.yml:**
```yaml
database:
  type: mysql
  host: localhost
  port: 3306
  name: minecraft
  username: dzgems
  password: your_secure_password
```

### MariaDB

```sql
CREATE DATABASE minecraft;
CREATE USER 'dzgems'@'localhost' IDENTIFIED BY 'your_secure_password';
GRANT ALL PRIVILEGES ON minecraft.* TO 'dzgems'@'localhost';
FLUSH PRIVILEGES;
```

**config.yml:**
```yaml
database:
  type: mariadb
  host: localhost
  port: 3306
  name: minecraft
  username: dzgems
  password: your_secure_password
```

### PostgreSQL

```sql
CREATE DATABASE minecraft;
CREATE USER dzgems WITH PASSWORD 'your_secure_password';
GRANT ALL PRIVILEGES ON DATABASE minecraft TO dzgems;
```

**config.yml:**
```yaml
database:
  type: postgresql
  host: localhost
  port: 5432
  name: minecraft
  username: dzgems
  password: your_secure_password
```

---

## 🔨 Building from Source

### Prerequisites

- [Java Development Kit (JDK) 11](https://adoptium.net/) or later
- [Apache Maven 3.6+](https://maven.apache.org/download.cgi)
- Git

### Build Steps

1. **Clone the repository:**
   ```bash
   git clone https://github.com/your-org/DzGems.git
   cd DzGems
   ```

2. **Build with Maven:**
   ```bash
   mvn clean package
   ```

3. **Find the compiled JAR:**
   ```
   target/DzGems.jar
   ```

4. **Copy to your server:**
   ```bash
   cp target/DzGems.jar /path/to/your/server/plugins/
   ```

The shade plugin will automatically include all required dependencies (HikariCP, SLF4J, database drivers) in the final JAR with relocated packages to avoid conflicts with other plugins.

---

## 📁 Project Structure

```
DzGems/
├── pom.xml
├── README.md
└── src/
    └── main/
        ├── java/
        │   └── com/
        │       └── dzgems/
        │           ├── DzGemsPlugin.java          # Main plugin class
        │           ├── command/                     # Command handlers
        │           ├── database/                    # Database layer
        │           ├── manager/                     # Business logic managers
        │           ├── model/                       # Data models
        │           ├── listener/                    # Event listeners
        │           └── util/                        # Utility classes
        └── resources/
            ├── plugin.yml                          # Plugin descriptor
            ├── config.yml                          # Default configuration
            └── messages.yml                        # Message templates
```

---

<p align="center">
  Made with ❤️ for the Minecraft community
</p>
