package com.hanedan.app.persistence;

import com.hanedan.app.domain.*;

import java.math.BigDecimal;
import java.sql.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class HanedanRepository {
    private final Database database;

    public HanedanRepository(Database database) {
        this.database = database;
    }

    public List<FamilyMember> findMembers() {
        String sql = "SELECT * FROM family_members ORDER BY active DESC, name COLLATE NOCASE";
        List<FamilyMember> result = new ArrayList<>();
        try (Connection connection = database.connect();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) result.add(readMember(rows));
            return result;
        } catch (SQLException exception) {
            throw failure("Aile üyeleri okunamadı.", exception);
        }
    }

    public Optional<FamilyMember> findMember(UUID id) {
        return findMembers().stream().filter(member -> member.id().equals(id)).findFirst();
    }

    public void saveMember(FamilyMember member) {
        String sql = """
                INSERT INTO family_members(id, name, color_hex, active, created_at)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET name=excluded.name, color_hex=excluded.color_hex, active=excluded.active
                """;
        try (Connection connection = database.connect(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, member.id().toString());
            statement.setString(2, member.name());
            statement.setString(3, member.colorHex());
            statement.setBoolean(4, member.active());
            statement.setString(5, member.createdAt().toString());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw failure("Aile üyesi kaydedilemedi.", exception);
        }
    }

    public boolean archiveOrDeleteMember(UUID id) {
        return archiveOrDelete("family_members", "member_id", id);
    }

    public List<Asset> findAssets() {
        String sql = "SELECT * FROM assets ORDER BY active DESC, asset_type, symbol COLLATE NOCASE";
        List<Asset> result = new ArrayList<>();
        try (Connection connection = database.connect();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) result.add(readAsset(rows));
            return result;
        } catch (SQLException exception) {
            throw failure("Varlıklar okunamadı.", exception);
        }
    }

    public Optional<Asset> findAsset(UUID id) {
        return findAssets().stream().filter(asset -> asset.id().equals(id)).findFirst();
    }

    public void saveAsset(Asset asset) {
        String sql = """
                INSERT INTO assets(id, symbol, name, asset_type, currency, quote_provider, quote_symbol,
                                   current_price_try, previous_price_try, last_updated, active,
                                   maturity_days, annual_interest_rate, withholding_rate)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET symbol=excluded.symbol, name=excluded.name,
                    asset_type=excluded.asset_type, currency=excluded.currency,
                    quote_provider=excluded.quote_provider, quote_symbol=excluded.quote_symbol,
                    current_price_try=excluded.current_price_try, previous_price_try=excluded.previous_price_try,
                    last_updated=excluded.last_updated, active=excluded.active,
                    maturity_days=excluded.maturity_days, annual_interest_rate=excluded.annual_interest_rate,
                    withholding_rate=excluded.withholding_rate
                """;
        try (Connection connection = database.connect(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, asset.id().toString());
            statement.setString(2, asset.symbol());
            statement.setString(3, asset.name());
            statement.setString(4, asset.type().name());
            statement.setString(5, asset.currency());
            statement.setString(6, asset.quoteProvider().name());
            statement.setString(7, asset.quoteSymbol());
            statement.setString(8, asset.currentPriceTry().toPlainString());
            statement.setString(9, asset.previousPriceTry().toPlainString());
            statement.setString(10, asset.lastUpdated() == null ? null : asset.lastUpdated().toString());
            statement.setBoolean(11, asset.active());
            if (asset.termDepositTerms() == null) {
                statement.setNull(12, java.sql.Types.INTEGER);
                statement.setNull(13, java.sql.Types.VARCHAR);
                statement.setNull(14, java.sql.Types.VARCHAR);
            } else {
                statement.setInt(12, asset.termDepositTerms().period().days());
                statement.setString(13, asset.termDepositTerms().annualInterestRate().toPlainString());
                statement.setString(14, asset.termDepositTerms().withholdingRate().toPlainString());
            }
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw failure("Varlık kaydedilemedi.", exception);
        }
    }

    public void updateAssetPrice(UUID id, BigDecimal newPrice, Instant updatedAt) {
        String sql = "UPDATE assets SET previous_price_try=current_price_try, current_price_try=?, last_updated=? WHERE id=?";
        try (Connection connection = database.connect(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, newPrice.toPlainString());
            statement.setString(2, updatedAt.toString());
            statement.setString(3, id.toString());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw failure("Varlık fiyatı güncellenemedi.", exception);
        }
    }

    public boolean archiveOrDeleteAsset(UUID id) {
        return archiveOrDelete("assets", "asset_id", id);
    }

    private boolean archiveOrDelete(String table, String referenceColumn, UUID id) {
        String countSql = "SELECT COUNT(*) FROM ledger_transactions WHERE " + referenceColumn + "=?";
        try (Connection connection = database.connect()) {
            boolean referenced;
            try (PreparedStatement count = connection.prepareStatement(countSql)) {
                count.setString(1, id.toString());
                try (ResultSet row = count.executeQuery()) { referenced = row.next() && row.getInt(1) > 0; }
            }
            String sql = referenced ? "UPDATE " + table + " SET active=0 WHERE id=?" : "DELETE FROM " + table + " WHERE id=?";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, id.toString());
                statement.executeUpdate();
            }
            return referenced;
        } catch (SQLException exception) {
            throw failure("Kayıt kaldırılamadı.", exception);
        }
    }

    public List<PortfolioTransaction> findTransactions() {
        String sql = "SELECT * FROM ledger_transactions ORDER BY transaction_date DESC, created_at DESC";
        List<PortfolioTransaction> result = new ArrayList<>();
        try (Connection connection = database.connect();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) result.add(readTransaction(rows));
            return result;
        } catch (SQLException exception) {
            throw failure("Kasa işlemleri okunamadı.", exception);
        }
    }

    public void saveTransaction(PortfolioTransaction transaction) {
        saveTransactions(List.of(transaction));
    }

    public void saveTransactions(List<PortfolioTransaction> transactions) {
        if (transactions.isEmpty()) return;
        String sql = """
                INSERT INTO ledger_transactions(id, member_id, asset_id, transaction_type, quantity,
                                                unit_price_try, transaction_date, note, created_at,
                                                source_transaction_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET member_id=excluded.member_id, asset_id=excluded.asset_id,
                    transaction_type=excluded.transaction_type, quantity=excluded.quantity,
                    unit_price_try=excluded.unit_price_try, transaction_date=excluded.transaction_date,
                    note=excluded.note, source_transaction_id=excluded.source_transaction_id
                """;
        try (Connection connection = database.connect()) {
            connection.setAutoCommit(false);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                for (PortfolioTransaction transaction : transactions) {
                    bindTransaction(statement, transaction);
                    statement.addBatch();
                }
                statement.executeBatch();
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            }
        } catch (SQLException exception) {
            throw failure("Kasa işlemi kaydedilemedi.", exception);
        }
    }

    private void bindTransaction(PreparedStatement statement, PortfolioTransaction transaction) throws SQLException {
        statement.setString(1, transaction.id().toString());
        statement.setString(2, transaction.memberId().toString());
        statement.setString(3, transaction.assetId().toString());
        statement.setString(4, transaction.type().name());
        statement.setString(5, transaction.quantity().toPlainString());
        statement.setString(6, transaction.unitPriceTry().toPlainString());
        statement.setString(7, transaction.transactionDate().toString());
        statement.setString(8, transaction.note());
        statement.setString(9, transaction.createdAt().toString());
        statement.setString(10, transaction.sourceTransactionId() == null
                ? null : transaction.sourceTransactionId().toString());
    }

    public void deleteTransaction(UUID id) {
        try (Connection connection = database.connect();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM ledger_transactions WHERE id=?")) {
            statement.setString(1, id.toString());
            statement.executeUpdate();
        } catch (SQLException exception) {
            throw failure("Kasa işlemi silinemedi.", exception);
        }
    }

    public List<PortfolioSnapshot> findPortfolioSnapshots() {
        List<PortfolioSnapshot> result = new ArrayList<>();
        try (Connection connection = database.connect();
             PreparedStatement statement = connection.prepareStatement("SELECT * FROM portfolio_snapshots ORDER BY snapshot_date");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                result.add(new PortfolioSnapshot(LocalDate.parse(rows.getString("snapshot_date")),
                        decimal(rows, "total_value"), decimal(rows, "net_contribution")));
            }
            return result;
        } catch (SQLException exception) {
            throw failure("Kasa geçmişi okunamadı.", exception);
        }
    }

    public List<AssetSnapshot> findAssetSnapshots(AssetType type) {
        List<AssetSnapshot> result = new ArrayList<>();
        String sql = "SELECT * FROM asset_snapshots WHERE asset_type=? ORDER BY snapshot_date";
        try (Connection connection = database.connect(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, type.name());
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    result.add(new AssetSnapshot(LocalDate.parse(rows.getString("snapshot_date")), type,
                            decimal(rows, "total_value")));
                }
            }
            return result;
        } catch (SQLException exception) {
            throw failure("Varlık geçmişi okunamadı.", exception);
        }
    }

    public void saveSnapshot(PortfolioSnapshot snapshot, List<AssetSnapshot> assetSnapshots) {
        String totalSql = """
                INSERT INTO portfolio_snapshots(snapshot_date, total_value, net_contribution) VALUES (?, ?, ?)
                ON CONFLICT(snapshot_date) DO UPDATE SET total_value=excluded.total_value,
                    net_contribution=excluded.net_contribution
                """;
        String assetSql = """
                INSERT INTO asset_snapshots(snapshot_date, asset_type, total_value) VALUES (?, ?, ?)
                ON CONFLICT(snapshot_date, asset_type) DO UPDATE SET total_value=excluded.total_value
                """;
        try (Connection connection = database.connect()) {
            connection.setAutoCommit(false);
            try (PreparedStatement total = connection.prepareStatement(totalSql);
                 PreparedStatement asset = connection.prepareStatement(assetSql)) {
                total.setString(1, snapshot.date().toString());
                total.setString(2, snapshot.totalValue().toPlainString());
                total.setString(3, snapshot.netContribution().toPlainString());
                total.executeUpdate();
                for (AssetSnapshot item : assetSnapshots) {
                    asset.setString(1, item.date().toString());
                    asset.setString(2, item.type().name());
                    asset.setString(3, item.totalValue().toPlainString());
                    asset.addBatch();
                }
                asset.executeBatch();
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            }
        } catch (SQLException exception) {
            throw failure("Günlük kasa görüntüsü kaydedilemedi.", exception);
        }
    }

    private FamilyMember readMember(ResultSet row) throws SQLException {
        return new FamilyMember(UUID.fromString(row.getString("id")), row.getString("name"),
                row.getString("color_hex"), row.getBoolean("active"), Instant.parse(row.getString("created_at")));
    }

    private Asset readAsset(ResultSet row) throws SQLException {
        String updated = row.getString("last_updated");
        AssetType type = AssetType.valueOf(row.getString("asset_type"));
        TermDepositTerms termDepositTerms = null;
        if (type == AssetType.TERM_DEPOSIT) {
            termDepositTerms = new TermDepositTerms(TermPeriod.fromDays(row.getInt("maturity_days")),
                    new BigDecimal(row.getString("annual_interest_rate")),
                    new BigDecimal(row.getString("withholding_rate")));
        }
        return new Asset(UUID.fromString(row.getString("id")), row.getString("symbol"), row.getString("name"),
                type, row.getString("currency"),
                QuoteProviderType.valueOf(row.getString("quote_provider")), row.getString("quote_symbol"),
                decimal(row, "current_price_try"), decimal(row, "previous_price_try"),
                updated == null ? null : Instant.parse(updated), row.getBoolean("active"), termDepositTerms);
    }

    private PortfolioTransaction readTransaction(ResultSet row) throws SQLException {
        String sourceTransactionId = row.getString("source_transaction_id");
        return new PortfolioTransaction(UUID.fromString(row.getString("id")),
                UUID.fromString(row.getString("member_id")), UUID.fromString(row.getString("asset_id")),
                TransactionType.valueOf(row.getString("transaction_type")), decimal(row, "quantity"),
                decimal(row, "unit_price_try"), LocalDate.parse(row.getString("transaction_date")),
                row.getString("note"), Instant.parse(row.getString("created_at")),
                sourceTransactionId == null ? null : UUID.fromString(sourceTransactionId));
    }

    private BigDecimal decimal(ResultSet row, String column) throws SQLException {
        return new BigDecimal(row.getString(column));
    }

    private IllegalStateException failure(String message, SQLException exception) {
        return new IllegalStateException(message, exception);
    }
}
