package com.hanedan.app.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public final class Database {
    private final Path databaseFile;

    public Database(Path dataDirectory) {
        this.databaseFile = dataDirectory.resolve("hanedan.db");
    }

    public void initialize() {
        try {
            Files.createDirectories(databaseFile.getParent());
            Class.forName("org.sqlite.JDBC");
        } catch (IOException | ClassNotFoundException exception) {
            throw new IllegalStateException("Hanedan veri alanı hazırlanamadı.", exception);
        }

        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS family_members (
                        id TEXT PRIMARY KEY,
                        name TEXT NOT NULL,
                        color_hex TEXT NOT NULL,
                        active INTEGER NOT NULL DEFAULT 1,
                        created_at TEXT NOT NULL
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS assets (
                        id TEXT PRIMARY KEY,
                        symbol TEXT NOT NULL,
                        name TEXT NOT NULL,
                        asset_type TEXT NOT NULL,
                        currency TEXT NOT NULL,
                        quote_provider TEXT NOT NULL,
                        quote_symbol TEXT NOT NULL,
                        current_price_try TEXT NOT NULL,
                        previous_price_try TEXT NOT NULL,
                        last_updated TEXT,
                        active INTEGER NOT NULL DEFAULT 1,
                        maturity_days INTEGER,
                        annual_interest_rate TEXT,
                        withholding_rate TEXT
                    )
                    """);
            ensureColumn(connection, "assets", "maturity_days", "INTEGER");
            ensureColumn(connection, "assets", "annual_interest_rate", "TEXT");
            ensureColumn(connection, "assets", "withholding_rate", "TEXT");
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS ledger_transactions (
                        id TEXT PRIMARY KEY,
                        member_id TEXT NOT NULL,
                        asset_id TEXT NOT NULL,
                        transaction_type TEXT NOT NULL,
                        quantity TEXT NOT NULL,
                        unit_price_try TEXT NOT NULL,
                        transaction_date TEXT NOT NULL,
                        note TEXT NOT NULL DEFAULT '',
                        created_at TEXT NOT NULL,
                        source_transaction_id TEXT,
                        FOREIGN KEY (member_id) REFERENCES family_members(id),
                        FOREIGN KEY (asset_id) REFERENCES assets(id),
                        FOREIGN KEY (source_transaction_id) REFERENCES ledger_transactions(id)
                    )
                    """);
            ensureColumn(connection, "ledger_transactions", "source_transaction_id", "TEXT");
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS portfolio_snapshots (
                        snapshot_date TEXT PRIMARY KEY,
                        total_value TEXT NOT NULL,
                        net_contribution TEXT NOT NULL
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS asset_snapshots (
                        snapshot_date TEXT NOT NULL,
                        asset_type TEXT NOT NULL,
                        total_value TEXT NOT NULL,
                        PRIMARY KEY (snapshot_date, asset_type)
                    )
                    """);
            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_transaction_date ON ledger_transactions(transaction_date)");
            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_transaction_member ON ledger_transactions(member_id)");
            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_transaction_asset ON ledger_transactions(asset_id)");
            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_transaction_source ON ledger_transactions(source_transaction_id)");
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS app_migrations (
                        id TEXT PRIMARY KEY,
                        applied_at TEXT NOT NULL
                    )
                    """);
        } catch (SQLException exception) {
            throw new IllegalStateException("Hanedan veritabanı hazırlanamadı.", exception);
        }
    }

    private void ensureColumn(Connection connection, String table, String column, String definition) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet columns = statement.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (columns.next()) {
                if (column.equalsIgnoreCase(columns.getString("name"))) return;
            }
        }
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        }
    }


    public Connection connect() throws SQLException {
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.toAbsolutePath());
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
            statement.execute("PRAGMA journal_mode = WAL");
        }
        return connection;
    }

    public Path databaseFile() {
        return databaseFile;
    }
}
