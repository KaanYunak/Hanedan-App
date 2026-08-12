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
                "Katkı, para çekme, varlık satışı ve otomatik vade faizleri kişi adıyla kayıt altında tutulur.");
        Button add = UiComponents.primaryButton("＋  Kasaya Ekle");
        add.setOnAction(event -> editTransaction(null, TransactionType.ADD));
        Button sell = UiComponents.secondaryButton("⇄  Varlık Sat");
        sell.setOnAction(event -> LedgerActionDialogs.showSale(context, this, null));
        Button withdraw = new Button("−  Para Çek");
        withdraw.getStyleClass().add("danger-button");
        withdraw.setOnAction(event -> LedgerActionDialogs.showCashWithdrawal(context, this));
        Button edit = UiComponents.secondaryButton("Düzenle");
        edit.setOnAction(event -> selected().ifPresent(row -> editTransaction(row.transaction(), row.transaction().type())));
        Button delete = new Button("Hatalı Kaydı Sil");
        delete.getStyleClass().add("ghost-button");
        delete.setOnAction(event -> selected().ifPresent(this::deleteTransaction));
        FlowPane actions = new FlowPane(8, 8, edit, delete, withdraw, sell, add);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.setMaxWidth(Double.MAX_VALUE);
        VBox header = new VBox(14, heading, actions);

        configureTable();
        VBox card = UiComponents.sectionCard("Tüm Hareketler", "En yeni işlem en üstte gösterilir", table);
        VBox.setVgrow(card, Priority.ALWAYS);
        getChildren().addAll(header, buildSummaryStrip(), card);
    }

    private HBox buildSummaryStrip() {
        PortfolioOverview overview = context.portfolioService().overview();
        Label info = new Label("Yeni vade parası önce TRY nakit olarak eklenir, sonra Vadeli Hesaplar'dan aktarılır. Satış katkıyı değiştirmez; günlük vade satılmadıkça bileşik yenilenir.");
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
                getStyleClass().removeAll("positive-text", "negative-text", "text-blue");
                if (!empty && item != null) {
                    getStyleClass().add(item.affectsContribution()
                            ? (item.increasesQuantity() ? "positive-text" : "negative-text") : "text-blue");
                }
            }
        });
        TableColumn<TransactionRow, String> asset = new TableColumn<>("VARLIK");
        asset.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().asset() == null ? "—" :
                cell.getValue().asset().symbol() + " · " + cell.getValue().asset().name()));
        TableColumn<TransactionRow, String> quantity = new TableColumn<>("MİKTAR / ANA PARA");
        quantity.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().asset() != null && cell.getValue().asset().type() == AssetType.TERM_DEPOSIT
                        ? Formatters.money(cell.getValue().transaction().quantity())
                        : Formatters.quantity(cell.getValue().transaction().quantity())));
        TableColumn<TransactionRow, String> price = new TableColumn<>("İŞLEM FİYATI");
        price.setCellValueFactory(cell -> new ReadOnlyStringWrapper(Formatters.money(cell.getValue().transaction().unitPriceTry())));
        TableColumn<TransactionRow, String> termResult = new TableColumn<>("VADE SONU");
        termResult.setCellValueFactory(cell -> new ReadOnlyStringWrapper(termResultText(cell.getValue())));
        TableColumn<TransactionRow, String> amount = new TableColumn<>("KATKI ETKİSİ");
        amount.setCellValueFactory(cell -> {
            BigDecimal effect = cell.getValue().transaction().signedContribution();
            if (effect.signum() == 0) return new ReadOnlyStringWrapper("Katkı değişmez");
            return new ReadOnlyStringWrapper((effect.signum() > 0 ? "+" : "−")
                    + Formatters.money(effect.abs()));
        });
        TableColumn<TransactionRow, String> note = new TableColumn<>("AÇIKLAMA");
        note.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().transaction().note()));
        note.setMinWidth(200);
        note.setPrefWidth(260);
        table.getColumns().addAll(date, member, type, asset, quantity, price, termResult, amount, note);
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
        if (existing != null && (!existing.type().userEditable() || hasDerivedEntries(existing.id()))) {
            showLockedEntryInfo(existing);
            return;
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? defaultType.label() : "Kasa hareketini düzenle");
        dialog.setHeaderText(existing == null ? "Yeni bir kasa hareketi kaydet" : "Kayıt tarihi: " + Formatters.date(existing.transactionDate()));

        Asset defaultTryCash = existing == null && defaultType == TransactionType.ADD
                ? context.portfolioService().ensureTryCashAsset() : null;
        List<FamilyMember> selectableMembers = context.repository().findMembers().stream()
                .filter(member -> member.active() || (existing != null && member.id().equals(existing.memberId()))).toList();
        List<Asset> selectableAssets = context.repository().findAssets().stream()
                .filter(asset -> asset.active() || (existing != null && asset.id().equals(existing.assetId())))
                .filter(asset -> existing != null || asset.type() != AssetType.TERM_DEPOSIT).toList();
        ComboBox<FamilyMember> member = new ComboBox<>(FXCollections.observableArrayList(selectableMembers));
        ComboBox<Asset> asset = new ComboBox<>(FXCollections.observableArrayList(selectableAssets));
        ComboBox<TransactionType> type = new ComboBox<>(FXCollections.observableArrayList(
                Arrays.stream(TransactionType.values()).filter(TransactionType::userEditable).toList()));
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
                Asset initialAsset = defaultTryCash == null ? selectableAssets.get(0) : selectableAssets.stream()
                        .filter(item -> item.id().equals(defaultTryCash.id())).findFirst().orElse(selectableAssets.get(0));
                asset.setValue(initialAsset);
                price.setText(initialAsset.currentPriceTry().toPlainString());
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
        Label termResultPreview = new Label();
        termResultPreview.getStyleClass().add("term-result-preview");
        termResultPreview.setWrapText(true);
        Label quantityLabel = new Label("Miktar");
        Label priceLabel = new Label("Birim fiyat");
        Label noteLabel = new Label("Not");
        Runnable updateTermResult = () -> updateTermResultPreview(termResultPreview, asset.getValue(),
                type.getValue(), quantity.getText(), date.getValue());
        Runnable updateAssetMode = () -> {
            boolean termDeposit = asset.getValue() != null && asset.getValue().type() == AssetType.TERM_DEPOSIT;
            boolean tryCashWithdrawal = type.getValue() == TransactionType.REMOVE
                    && isTryCash(asset.getValue());
            quantityLabel.setText(termDeposit ? "Ana para (TL)" : "Miktar");
            priceLabel.setText(termDeposit ? "TL birim değeri" : "Birim fiyat");
            noteLabel.setText(tryCashWithdrawal ? "Çekim açıklaması *" : "Not");
            note.setPromptText(tryCashWithdrawal
                    ? "Örn. Market alışverişi, fatura ödemesi veya Ahmet'e teslim" : "");
            price.setDisable(termDeposit);
            if (termDeposit) price.setText(BigDecimal.ONE.toPlainString());
            priceHelp.setText(termDeposit
                    ? "Ana para miktar alanına girilir; ₺1 birim değeri sabittir. Vade işlem tarihinde başlar."
                    : type.getValue() == TransactionType.REMOVE
                    ? "Çıkarma kişinin katkısını azaltır; net katkı sıfırın altına inebilir."
                    : "İşlemin gerçekleştiği tarihteki 1 birim TL değeri");
            updateTermResult.run();
        };
        asset.valueProperty().addListener((observable, oldAsset, newAsset) -> updateAssetMode.run());
        type.valueProperty().addListener((observable, oldType, newType) -> updateAssetMode.run());
        quantity.textProperty().addListener((observable, oldValue, newValue) -> updateTermResult.run());
        date.valueProperty().addListener((observable, oldValue, newValue) -> updateTermResult.run());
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
        form.add(termResultPreview, 1, 7);
        form.addRow(8, noteLabel, note);
        form.add(error, 1, 9);
        updateAssetMode.run();
        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        DialogStyler.apply(dialog, this, "Kaydet");

        while (true) {
            Optional<ButtonType> answer = dialog.showAndWait();
            if (answer.isEmpty() || answer.get() != ButtonType.OK) return;
            try {
                if (member.getValue() == null || asset.getValue() == null) throw new IllegalArgumentException("Üye ve varlık seçimi zorunludur.");
                if (existing == null && type.getValue() == TransactionType.ADD
                        && asset.getValue().type() == AssetType.TERM_DEPOSIT) {
                    throw new IllegalArgumentException("Yeni para önce TRY nakit olarak eklenmeli, ardından Vadeli Hesaplar ekranından vadeye aktarılmalıdır.");
                }
                BigDecimal parsedQuantity = parsePositive(quantity.getText(), "Miktar");
                BigDecimal parsedPrice = asset.getValue().type() == AssetType.TERM_DEPOSIT
                        ? BigDecimal.ONE : parseNonNegative(price.getText(), "Birim fiyat");
                if (type.getValue() == TransactionType.REMOVE) {
                    boolean tryCashWithdrawal = isTryCash(asset.getValue());
                    BigDecimal available = tryCashWithdrawal
                            ? context.portfolioService().totalAvailableQuantity(asset.getValue().id(),
                                    existing == null ? null : existing.id())
                            : context.portfolioService().availableQuantity(member.getValue().id(),
                                    asset.getValue().id(), existing == null ? null : existing.id());
                    if (parsedQuantity.compareTo(available) > 0) {
                        throw new IllegalArgumentException((tryCashWithdrawal
                                ? "Ortak kasadaki çekilebilir TRY " : "Çıkarılabilir miktar ")
                                + Formatters.decimal(available) + " ile sınırlıdır.");
                    }
                    if (tryCashWithdrawal && note.getText().strip().isBlank()) {
                        throw new IllegalArgumentException("Çekimin nereye veya ne için yapıldığını açıklamak zorunludur.");
                    }
                }
                PortfolioTransaction transaction = new PortfolioTransaction(existing == null ? UUID.randomUUID() : existing.id(),
                        member.getValue().id(), asset.getValue().id(), type.getValue(), parsedQuantity, parsedPrice,
                        date.getValue(), note.getText().strip(), existing == null ? Instant.now() : existing.createdAt());
                context.repository().saveTransaction(transaction);
                context.dataChanged();
                return;
            } catch (RuntimeException exception) {
                error.setText(exception.getMessage() == null ? "Alanları kontrol et." : exception.getMessage());
            }
        }
    }

    private boolean isTryCash(Asset asset) {
        return asset != null && asset.type() == AssetType.CASH
                && asset.symbol().equalsIgnoreCase("TRY")
                && asset.currency().equalsIgnoreCase("TRY");
    }

    private String termResultText(TransactionRow row) {
        if (row.asset() == null || row.asset().type() != AssetType.TERM_DEPOSIT
                || (row.transaction().type() != TransactionType.ADD
                && row.transaction().type() != TransactionType.TERM_FUND_IN)) return "—";
        TermDepositTerms terms = row.asset().termDepositTerms();
        BigDecimal principal = row.transaction().quantity().multiply(row.transaction().unitPriceTry());
        LocalDate resultDate = terms.resultDate(row.transaction().transactionDate());
        return Formatters.date(resultDate) + " · " + Formatters.money(terms.netBalanceAtResult(
                principal, row.transaction().transactionDate()));
    }

    private void updateTermResultPreview(Label preview, Asset asset, TransactionType type,
                                         String quantityText, LocalDate startDate) {
        boolean visible = asset != null && asset.type() == AssetType.TERM_DEPOSIT
                && type == TransactionType.ADD && startDate != null;
        preview.setVisible(visible);
        preview.setManaged(visible);
        if (!visible) return;
        try {
            BigDecimal principal = new BigDecimal(quantityText.strip().replace(',', '.'));
            if (principal.signum() <= 0) throw new NumberFormatException();
            TermDepositTerms terms = asset.termDepositTerms();
            LocalDate resultDate = terms.resultDate(startDate);
            BigDecimal interest = terms.netInterest(principal, startDate, resultDate);
            String resultAction = terms.period() == TermPeriod.DAILY
                    ? "\nBu tarihte sonuç yeni bakiyeye eklenir ve günlük vadeye yeniden girer; TRY'ye yalnızca vadeyi satınca aktarılır."
                    : "\nNet faiz bu tarihten önce TRY kasaya eklenmez.";
            preview.setText("Vade sonucu: " + Formatters.date(resultDate)
                    + "   ·   Net faiz: " + Formatters.money(interest)
                    + "   ·   Vade sonu bakiye: " + Formatters.money(principal.add(interest))
                    + resultAction);
        } catch (RuntimeException exception) {
            preview.setText("Vade sonu bakiyesini görmek için geçerli bir ana para gir.");
        }
    }

    private void deleteTransaction(TransactionRow row) {
        if (!row.transaction().type().userEditable() || hasDerivedEntries(row.transaction().id())) {
            showLockedEntryInfo(row.transaction());
            return;
        }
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

    private boolean hasDerivedEntries(UUID transactionId) {
        return context.repository().findTransactions().stream()
                .anyMatch(transaction -> transactionId.equals(transaction.sourceTransactionId()));
    }

    private void showLockedEntryInfo(PortfolioTransaction transaction) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Bağlı işlem kaydı");
        alert.setHeaderText("Bu kayıt otomatik veya bağlı bir muhasebe hareketidir");
        alert.setContentText(transaction.type() == TransactionType.ADD
                ? "Bu vadeli kaydın TRY bakiyesine aktarılmış faiz sonucu bulunduğu için kaynak kayıt değiştirilemez."
                : transaction.type() == TransactionType.REMOVE
                ? "Bu çekime bağlı ortak nakit karşılama kayıtları bulunduğu için çekim tek başına değiştirilemez veya silinemez."
                : "Satış, ortak nakit karşılama ve vade kayıtları veri bütünlüğünü korumak için tek başına değiştirilemez veya silinemez.");
        DialogStyler.apply(alert, this, "Tamam");
        alert.showAndWait();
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
