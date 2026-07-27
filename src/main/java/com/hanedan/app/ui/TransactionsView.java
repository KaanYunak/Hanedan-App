package com.hanedan.app.ui;

import com.hanedan.app.AppContext;
import com.hanedan.app.domain.*;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class TransactionsView extends VBox {
    private record TransactionRow(PortfolioTransaction transaction, FamilyMember member, Asset asset) {
        BigDecimal amount() { return transaction.quantity().multiply(transaction.unitPriceTry()); }
    }

    private final AppContext context;
    private final TableView<TransactionRow> table = new TableView<>();
    private final Map<UUID, FamilyMember> members;
    private final Map<UUID, Asset> assets;

    public TransactionsView(AppContext context) {
        this.context = context;
        members = context.repository().findMembers().stream().collect(Collectors.toMap(FamilyMember::id, Function.identity()));
        assets = context.repository().findAssets().stream().collect(Collectors.toMap(Asset::id, Function.identity()));
        setSpacing(24);

        VBox heading = UiComponents.pageHeader("İşlem Defteri", "Kasa hareketleri",
                "Her ekleme ve çıkarma geçmişi koruyacak biçimde kaydedilir; piyasa getirisi katkıyla karışmaz.");
        Button add = UiComponents.primaryButton("＋  Kasaya Ekle");
        add.setOnAction(event -> editTransaction(null, TransactionType.ADD));
        Button remove = new Button("−  Kasadan Çıkar");
        remove.getStyleClass().add("danger-button");
        remove.setOnAction(event -> editTransaction(null, TransactionType.REMOVE));
        Button edit = UiComponents.secondaryButton("Düzenle");
        edit.setOnAction(event -> selected().ifPresent(row -> editTransaction(row.transaction(), row.transaction().type())));
        Button delete = new Button("Hatalı Kaydı Sil");
        delete.getStyleClass().add("ghost-button");
        delete.setOnAction(event -> selected().ifPresent(this::deleteTransaction));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(10, heading, spacer, edit, delete, remove, add);
        header.setAlignment(Pos.BOTTOM_LEFT);

        configureTable();
        VBox card = UiComponents.sectionCard("Tüm Hareketler", "En yeni işlem en üstte gösterilir", table);
        VBox.setVgrow(card, Priority.ALWAYS);
        getChildren().addAll(header, buildSummaryStrip(), card);
    }

    private HBox buildSummaryStrip() {
        PortfolioOverview overview = context.portfolioService().overview();
        Label info = new Label("İşlem fiyatı katkının değişmez maliyetidir. Vadeli TL'de ana para net katkı, stopaj sonrası vade faizi kazançtır.");
        info.getStyleClass().add("info-strip-text");
        info.setWrapText(true);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label value = new Label("Net katkı  " + Formatters.money(overview.netContribution()));
        value.getStyleClass().add("info-strip-value");
        HBox strip = new HBox(14, new Label("i"), info, spacer, value);
        strip.setAlignment(Pos.CENTER_LEFT);
        strip.getStyleClass().add("info-strip");
        strip.setPadding(new Insets(14, 18, 14, 18));
        return strip;
    }

    private void configureTable() {
        table.getStyleClass().add("data-table");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPrefHeight(560);
        table.setPlaceholder(UiComponents.emptyState("İlk kasa hareketini ekleyerek başla."));
        List<TransactionRow> rows = context.repository().findTransactions().stream()
                .map(tx -> new TransactionRow(tx, members.get(tx.memberId()), assets.get(tx.assetId())))
                .toList();
        table.setItems(FXCollections.observableArrayList(rows));

        TableColumn<TransactionRow, String> date = new TableColumn<>("TARİH");
        date.setCellValueFactory(cell -> new ReadOnlyStringWrapper(Formatters.date(cell.getValue().transaction().transactionDate())));
        TableColumn<TransactionRow, String> member = new TableColumn<>("AİLE ÜYESİ");
        member.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().member() == null ? "—" : cell.getValue().member().name()));
        TableColumn<TransactionRow, TransactionType> type = new TableColumn<>("İŞLEM");
        type.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().transaction().type()));
        type.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(TransactionType item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.label());
                getStyleClass().removeAll("positive-text", "negative-text");
                if (!empty && item != null) getStyleClass().add(item == TransactionType.ADD ? "positive-text" : "negative-text");
            }
        });
        TableColumn<TransactionRow, String> asset = new TableColumn<>("VARLIK");
        asset.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().asset() == null ? "—" :
                cell.getValue().asset().symbol() + " · " + cell.getValue().asset().name()));
        TableColumn<TransactionRow, String> quantity = new TableColumn<>("MİKTAR / ANA PARA");
        quantity.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().asset() != null && cell.getValue().asset().type() == AssetType.TERM_DEPOSIT
                        ? Formatters.money(cell.getValue().transaction().quantity())
                        : Formatters.decimal(cell.getValue().transaction().quantity())));
        TableColumn<TransactionRow, String> price = new TableColumn<>("İŞLEM FİYATI");
        price.setCellValueFactory(cell -> new ReadOnlyStringWrapper(Formatters.money(cell.getValue().transaction().unitPriceTry())));
        TableColumn<TransactionRow, String> amount = new TableColumn<>("KATKI ETKİSİ");
        amount.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                (cell.getValue().transaction().type() == TransactionType.ADD ? "+" : "−") + Formatters.money(cell.getValue().amount())));
        TableColumn<TransactionRow, String> note = new TableColumn<>("NOT");
        note.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().transaction().note()));
        table.getColumns().addAll(date, member, type, asset, quantity, price, amount, note);
        table.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) selected().ifPresent(row -> editTransaction(row.transaction(), row.transaction().type()));
        });
    }

    private Optional<TransactionRow> selected() {
        TransactionRow row = table.getSelectionModel().getSelectedItem();
        if (row == null) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION, "Önce tablodan bir kasa hareketi seç.", ButtonType.OK);
            alert.setHeaderText("İşlem seçilmedi");
            DialogStyler.apply(alert, this, "Tamam");
            alert.showAndWait();
            return Optional.empty();
        }
        return Optional.of(row);
    }

    private void editTransaction(PortfolioTransaction existing, TransactionType defaultType) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? defaultType.label() : "Kasa hareketini düzenle");
        dialog.setHeaderText(existing == null ? "Yeni bir kasa hareketi kaydet" : "Kayıt tarihi: " + Formatters.date(existing.transactionDate()));

        List<FamilyMember> selectableMembers = context.repository().findMembers().stream()
                .filter(member -> member.active() || (existing != null && member.id().equals(existing.memberId()))).toList();
        List<Asset> selectableAssets = context.repository().findAssets().stream()
                .filter(asset -> asset.active() || (existing != null && asset.id().equals(existing.assetId()))).toList();
        ComboBox<FamilyMember> member = new ComboBox<>(FXCollections.observableArrayList(selectableMembers));
        ComboBox<Asset> asset = new ComboBox<>(FXCollections.observableArrayList(selectableAssets));
        ComboBox<TransactionType> type = new ComboBox<>(FXCollections.observableArrayList(TransactionType.values()));
        TextField quantity = new TextField(existing == null ? "" : existing.quantity().toPlainString());
        TextField price = new TextField(existing == null ? "" : existing.unitPriceTry().toPlainString());
        DatePicker date = new DatePicker(existing == null ? LocalDate.now() : existing.transactionDate());
        TextArea note = new TextArea(existing == null ? "" : existing.note());
        note.setPrefRowCount(2);
        note.setWrapText(true);
        if (existing != null) {
            member.setValue(members.get(existing.memberId()));
            asset.setValue(assets.get(existing.assetId()));
        } else {
            if (!selectableMembers.isEmpty()) member.setValue(selectableMembers.get(0));
            if (!selectableAssets.isEmpty()) {
                asset.setValue(selectableAssets.get(0));
                price.setText(selectableAssets.get(0).currentPriceTry().toPlainString());
            }
        }
        type.setValue(existing == null ? defaultType : existing.type());
        asset.valueProperty().addListener((observable, oldAsset, newAsset) -> {
            if (newAsset != null) {
                price.setText(newAsset.type() == AssetType.TERM_DEPOSIT
                        ? BigDecimal.ONE.toPlainString() : newAsset.currentPriceTry().toPlainString());
            }
        });
        Label priceHelp = new Label("İşlemin gerçekleştiği tarihteki 1 birim TL değeri");
        priceHelp.getStyleClass().add("form-help");
        Label quantityLabel = new Label("Miktar");
        Label priceLabel = new Label("Birim fiyat");
        Runnable updateAssetMode = () -> {
            boolean termDeposit = asset.getValue() != null && asset.getValue().type() == AssetType.TERM_DEPOSIT;
            quantityLabel.setText(termDeposit ? "Ana para (TL)" : "Miktar");
            priceLabel.setText(termDeposit ? "TL birim değeri" : "Birim fiyat");
            price.setDisable(termDeposit);
            if (termDeposit) price.setText(BigDecimal.ONE.toPlainString());
            priceHelp.setText(termDeposit
                    ? "Ana para miktar alanına girilir; ₺1 birim değeri sabittir. Vade işlem tarihinde başlar."
                    : "İşlemin gerçekleştiği tarihteki 1 birim TL değeri");
        };
        asset.valueProperty().addListener((observable, oldAsset, newAsset) -> updateAssetMode.run());
        Label error = new Label();
        error.getStyleClass().add("validation-error");
        GridPane form = formGrid();
        form.addRow(0, new Label("Aile üyesi"), member);
        form.addRow(1, new Label("İşlem türü"), type);
        form.addRow(2, new Label("Varlık"), asset);
        form.addRow(3, quantityLabel, quantity);
        form.addRow(4, priceLabel, price);
        form.add(priceHelp, 1, 5);
        form.addRow(6, new Label("Tarih"), date);
        form.addRow(7, new Label("Not"), note);
        form.add(error, 1, 8);
        updateAssetMode.run();
        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        DialogStyler.apply(dialog, this, "Kaydet");

        while (true) {
            Optional<ButtonType> answer = dialog.showAndWait();
            if (answer.isEmpty() || answer.get() != ButtonType.OK) return;
            try {
                if (member.getValue() == null || asset.getValue() == null) throw new IllegalArgumentException("Üye ve varlık seçimi zorunludur.");
                BigDecimal parsedQuantity = parsePositive(quantity.getText(), "Miktar");
                BigDecimal parsedPrice = asset.getValue().type() == AssetType.TERM_DEPOSIT
                        ? BigDecimal.ONE : parseNonNegative(price.getText(), "Birim fiyat");
                if (type.getValue() == TransactionType.REMOVE) {
                    BigDecimal available = context.portfolioService().availableQuantity(member.getValue().id(),
                            asset.getValue().id(), existing == null ? null : existing.id());
                    if (parsedQuantity.compareTo(available) > 0) {
                        throw new IllegalArgumentException("Çıkarılabilir miktar " + Formatters.decimal(available) + " ile sınırlıdır.");
                    }
                }
                PortfolioTransaction transaction = new PortfolioTransaction(existing == null ? UUID.randomUUID() : existing.id(),
                        member.getValue().id(), asset.getValue().id(), type.getValue(), parsedQuantity, parsedPrice,
                        date.getValue(), note.getText(), existing == null ? Instant.now() : existing.createdAt());
                context.repository().saveTransaction(transaction);
                context.dataChanged();
                return;
            } catch (RuntimeException exception) {
                error.setText(exception.getMessage() == null ? "Alanları kontrol et." : exception.getMessage());
            }
        }
    }

    private void deleteTransaction(TransactionRow row) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Hatalı kaydı sil");
        confirm.setHeaderText("Bu kasa hareketi kalıcı olarak silinsin mi?");
        confirm.setContentText("Gerçek bir para çıkışı için kayıt silmek yerine ‘Kasadan Çıkar’ işlemi kullanılmalıdır.");
        DialogStyler.apply(confirm, this, "Kaydı Sil");
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            context.repository().deleteTransaction(row.transaction().id());
            context.dataChanged();
        }
    }

    private BigDecimal parsePositive(String text, String field) {
        BigDecimal value = parse(text, field);
        if (value.signum() <= 0) throw new IllegalArgumentException(field + " sıfırdan büyük olmalıdır.");
        return value;
    }

    private BigDecimal parseNonNegative(String text, String field) {
        BigDecimal value = parse(text, field);
        if (value.signum() < 0) throw new IllegalArgumentException(field + " negatif olamaz.");
        return value;
    }

    private BigDecimal parse(String text, String field) {
        try {
            return new BigDecimal(text.strip().replace(',', '.'));
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException(field + " için geçerli bir sayı gir.");
        }
    }

    private GridPane formGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(12);
        grid.setPadding(new Insets(8));
        ColumnConstraints labels = new ColumnConstraints(125);
        ColumnConstraints fields = new ColumnConstraints(340);
        fields.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labels, fields);
        return grid;
    }
}
