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
import java.util.Optional;
import java.util.UUID;

public final class AssetsView extends VBox {
    private final AppContext context;
    private final TableView<AssetPosition> table = new TableView<>();

    public AssetsView(AppContext context) {
        this.context = context;
        setSpacing(24);
        VBox heading = UiComponents.pageHeader("Portföy", "Varlık kataloğu",
                "Hisse, fon, döviz, nakit, vadeli TL ve değerli metallerin değerleme ayarlarını yönet.");
        Button add = UiComponents.primaryButton("＋  Yeni Varlık");
        add.setOnAction(event -> editAsset(null));
        Button edit = UiComponents.secondaryButton("Düzenle");
        edit.setOnAction(event -> selected().ifPresent(this::editAsset));
        Button price = UiComponents.secondaryButton("₺  Fiyat / Faiz");
        price.setOnAction(event -> selected().ifPresent(this::manualPrice));
        Button sell = UiComponents.secondaryButton("⇄  Sat → TRY");
        sell.setOnAction(event -> selected().ifPresent(asset ->
                LedgerActionDialogs.showSale(context, this, asset)));
        Button archive = new Button("Arşivle");
        archive.getStyleClass().add("ghost-button");
        archive.setOnAction(event -> selected().ifPresent(this::archiveAsset));
        FlowPane actions = new FlowPane(8, 8, sell, edit, price, archive, add);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.setMaxWidth(Double.MAX_VALUE);
        VBox header = new VBox(14, heading, actions);
        configureTable();
        VBox card = UiComponents.sectionCard("Kasa Varlıkları", "Güncel fiyat, kaynak ve kasadaki toplam pozisyon", table);
        VBox.setVgrow(card, Priority.ALWAYS);
        getChildren().addAll(header, card);
    }

    private void configureTable() {
        table.getStyleClass().add("data-table");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPrefHeight(580);
        table.setPlaceholder(UiComponents.emptyState("İlk varlığı ekleyerek portföyü oluşturmaya başla."));

        TableColumn<AssetPosition, String> symbol = new TableColumn<>("SEMBOL");
        symbol.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().asset().symbol()));
        TableColumn<AssetPosition, String> name = new TableColumn<>("VARLIK");
        name.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().asset().name()));
        TableColumn<AssetPosition, String> type = new TableColumn<>("TÜR");
        type.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().asset().type().label()));
        TableColumn<AssetPosition, String> quantity = new TableColumn<>("MİKTAR");
        quantity.setCellValueFactory(cell -> new ReadOnlyStringWrapper(Formatters.quantity(cell.getValue().quantity())));
        TableColumn<AssetPosition, String> currentPrice = new TableColumn<>("FİYAT / FAİZ");
        currentPrice.setCellValueFactory(cell -> {
            Asset asset = cell.getValue().asset();
            if (asset.type() == AssetType.TERM_DEPOSIT) {
                TermDepositTerms terms = asset.termDepositTerms();
                return new ReadOnlyStringWrapper("Yıllık %" + Formatters.decimal(terms.annualInterestRate())
                        + " · " + terms.period());
            }
            return new ReadOnlyStringWrapper(Formatters.money(asset.currentPriceTry()));
        });
        TableColumn<AssetPosition, BigDecimal> value = new TableColumn<>("KASA DEĞERİ");
        value.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(cell.getValue().currentValue()));
        value.setCellFactory(column -> moneyCell());
        TableColumn<AssetPosition, String> source = new TableColumn<>("FİYAT KAYNAĞI");
        source.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().asset().type() == AssetType.TERM_DEPOSIT
                        ? "Vade hesabı · stopaj %17,5"
                        : cell.getValue().asset().quoteProvider().label()));
        TableColumn<AssetPosition, String> updated = new TableColumn<>("SON KONTROL");
        updated.setCellValueFactory(cell -> new ReadOnlyStringWrapper(Formatters.instant(cell.getValue().asset().lastUpdated())));
        table.getColumns().addAll(symbol, name, type, quantity, currentPrice, value, source, updated);
        table.setItems(FXCollections.observableArrayList(context.portfolioService().overview().positions()));
        table.setRowFactory(ignored -> new TableRow<>() {
            @Override protected void updateItem(AssetPosition item, boolean empty) {
                super.updateItem(item, empty);
                setOpacity(!empty && item != null && !item.asset().active() ? 0.48 : 1);
            }
        });
        table.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) selected().ifPresent(this::editAsset);
        });
    }

    private TableCell<AssetPosition, BigDecimal> moneyCell() {
        return new TableCell<>() {
            @Override protected void updateItem(BigDecimal item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : Formatters.money(item));
            }
        };
    }

    private Optional<Asset> selected() {
        AssetPosition row = table.getSelectionModel().getSelectedItem();
        if (row == null) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION, "Önce tablodan bir varlık seç.", ButtonType.OK);
            alert.setHeaderText("Varlık seçilmedi");
            DialogStyler.apply(alert, this, "Tamam");
            alert.showAndWait();
            return Optional.empty();
        }
        return Optional.of(row.asset());
    }

    private void editAsset(Asset existing) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? "Yeni varlık" : "Varlığı düzenle");
        dialog.setHeaderText(existing == null ? "Kasaya yeni bir varlık tanımla" : existing.symbol() + " · " + existing.name());
        TextField symbol = new TextField(existing == null ? "" : existing.symbol());
        TextField name = new TextField(existing == null ? "" : existing.name());
        ComboBox<AssetType> type = new ComboBox<>(FXCollections.observableArrayList(AssetType.values()));
        type.setValue(existing == null ? AssetType.STOCK : existing.type());
        TextField currency = new TextField(existing == null ? "TRY" : existing.currency());
        ComboBox<QuoteProviderType> provider = new ComboBox<>(FXCollections.observableArrayList(QuoteProviderType.values()));
        provider.setValue(existing == null ? QuoteProviderType.MANUAL : existing.quoteProvider());
        TextField quoteSymbol = new TextField(existing == null ? "" : existing.quoteSymbol());
        TextField price = new TextField(existing == null ? "" : existing.currentPriceTry().toPlainString());
        ComboBox<TermPeriod> termPeriod = new ComboBox<>(FXCollections.observableArrayList(TermPeriod.values()));
        termPeriod.setValue(existing != null && existing.termDepositTerms() != null
                ? existing.termDepositTerms().period() : TermPeriod.DAILY);
        TextField annualInterest = new TextField(existing != null && existing.termDepositTerms() != null
                ? existing.termDepositTerms().annualInterestRate().toPlainString() : "0");
        TextField withholding = new TextField(TermDepositTerms.DEFAULT_WITHHOLDING_RATE.toPlainString());
        withholding.setEditable(false);
        CheckBox active = new CheckBox("Aktif varlık");
        active.setSelected(existing == null || existing.active());
        Label help = new Label("BIST: SEMBOL.IS · TEFAS: FON_KODU · Altın: ONS_SEMBOLÜ|GRAM24 / GRAM22 / OUNCE / QUARTER24 · Döviz: ISO kodu · Vadeli TL: yıllık yüzde oranı");
        help.getStyleClass().add("form-help");
        help.setWrapText(true);
        Label termHelp = new Label("Net faiz = ana para × yıllık faiz × tamamlanan vade günü / 365 × %82,5");
        termHelp.getStyleClass().add("form-help");
        termHelp.setWrapText(true);
        Label termPeriodLabel = new Label("Vade türü");
        Label annualInterestLabel = new Label("Yıllık faiz (%)");
        Label withholdingLabel = new Label("Stopaj (%)");
        type.valueProperty().addListener((observable, oldType, newType) -> {
            if (existing == null) {
                if (newType == AssetType.FUND) provider.setValue(QuoteProviderType.TEFAS);
                if (newType == AssetType.PRECIOUS_METAL) provider.setValue(QuoteProviderType.METAL_OUNCE_USD);
                if (newType == AssetType.CASH && !symbol.getText().equalsIgnoreCase("TRY")) provider.setValue(QuoteProviderType.FX);
            }
            applyTermDepositMode(newType == AssetType.TERM_DEPOSIT, currency, provider, quoteSymbol, price,
                    termPeriodLabel, termPeriod, annualInterestLabel, annualInterest,
                    withholdingLabel, withholding, termHelp);
        });
        Label error = new Label();
        error.getStyleClass().add("validation-error");
        GridPane form = formGrid();
        form.addRow(0, new Label("Sembol"), symbol);
        form.addRow(1, new Label("Varlık adı"), name);
        form.addRow(2, new Label("Varlık türü"), type);
        form.addRow(3, new Label("Para birimi"), currency);
        form.addRow(4, new Label("Fiyat kaynağı"), provider);
        form.addRow(5, new Label("Kaynak sembolü"), quoteSymbol);
        form.addRow(6, new Label("TL fiyatı"), price);
        form.addRow(7, termPeriodLabel, termPeriod);
        form.addRow(8, annualInterestLabel, annualInterest);
        form.addRow(9, withholdingLabel, withholding);
        form.add(termHelp, 1, 10);
        form.add(active, 1, 11);
        form.add(help, 1, 12);
        form.add(error, 1, 13);
        applyTermDepositMode(type.getValue() == AssetType.TERM_DEPOSIT, currency, provider, quoteSymbol, price,
                termPeriodLabel, termPeriod, annualInterestLabel, annualInterest,
                withholdingLabel, withholding, termHelp);
        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        DialogStyler.apply(dialog, this, "Kaydet");

        while (true) {
            Optional<ButtonType> answer = dialog.showAndWait();
            if (answer.isEmpty() || answer.get() != ButtonType.OK) return;
            try {
                if (symbol.getText().isBlank() || name.getText().isBlank()) throw new IllegalArgumentException("Sembol ve varlık adı zorunludur.");
                boolean termDeposit = type.getValue() == AssetType.TERM_DEPOSIT;
                BigDecimal parsedPrice = termDeposit ? BigDecimal.ONE
                        : new BigDecimal(price.getText().strip().replace(',', '.'));
                if (parsedPrice.signum() < 0) throw new IllegalArgumentException("Fiyat negatif olamaz.");
                TermDepositTerms terms = null;
                if (termDeposit) {
                    BigDecimal annualRate = new BigDecimal(annualInterest.getText().strip().replace(',', '.'));
                    terms = new TermDepositTerms(termPeriod.getValue(), annualRate,
                            TermDepositTerms.DEFAULT_WITHHOLDING_RATE);
                }
                String sourceSymbol = termDeposit || quoteSymbol.getText().isBlank()
                        ? symbol.getText().strip() : quoteSymbol.getText().strip();
                Asset asset = new Asset(existing == null ? UUID.randomUUID() : existing.id(),
                        symbol.getText().strip().toUpperCase(Formatters.TR), name.getText().strip(), type.getValue(),
                        termDeposit ? "TRY" : currency.getText().strip().toUpperCase(Formatters.TR),
                        termDeposit ? QuoteProviderType.MANUAL : provider.getValue(), sourceSymbol,
                        parsedPrice, existing == null ? parsedPrice : existing.currentPriceTry(),
                        existing == null ? null : existing.lastUpdated(), active.isSelected(), terms);
                context.repository().saveAsset(asset);
                context.dataChanged();
                return;
            } catch (RuntimeException exception) {
                error.setText(exception.getMessage() == null ? "Alanları kontrol et." : exception.getMessage());
            }
        }
    }

    private void manualPrice(Asset asset) {
        if (asset.type() == AssetType.TERM_DEPOSIT) {
            editAsset(asset);
            return;
        }
        TextInputDialog dialog = new TextInputDialog(asset.currentPriceTry().toPlainString());
        dialog.setTitle("Manuel fiyat");
        dialog.setHeaderText(asset.symbol() + " için güncel TL fiyatı");
        dialog.setContentText("1 birim değeri:");
        DialogStyler.apply(dialog, this, "Güncelle");
        dialog.showAndWait().ifPresent(value -> {
            try {
                BigDecimal price = new BigDecimal(value.strip().replace(',', '.'));
                if (price.signum() < 0) throw new NumberFormatException();
                context.repository().updateAssetPrice(asset.id(), price, Instant.now());
                context.dataChanged();
            } catch (NumberFormatException exception) {
                Alert error = new Alert(Alert.AlertType.ERROR, "Geçerli ve pozitif bir sayı gir.", ButtonType.OK);
                error.setHeaderText("Fiyat kaydedilemedi");
                DialogStyler.apply(error, this, "Tamam");
                error.showAndWait();
            }
        });
    }

    private void applyTermDepositMode(boolean termDeposit, TextField currency,
                                      ComboBox<QuoteProviderType> provider, TextField quoteSymbol, TextField price,
                                      Label termPeriodLabel, ComboBox<TermPeriod> termPeriod,
                                      Label annualInterestLabel, TextField annualInterest,
                                      Label withholdingLabel, TextField withholding, Label termHelp) {
        for (javafx.scene.Node node : new javafx.scene.Node[]{termPeriodLabel, termPeriod, annualInterestLabel,
                annualInterest, withholdingLabel, withholding, termHelp}) {
            node.setVisible(termDeposit);
            node.setManaged(termDeposit);
        }
        currency.setDisable(termDeposit);
        provider.setDisable(termDeposit);
        quoteSymbol.setDisable(termDeposit);
        price.setDisable(termDeposit);
        if (termDeposit) {
            currency.setText("TRY");
            provider.setValue(QuoteProviderType.MANUAL);
            quoteSymbol.setText("VADE_HESABI");
            price.setText("1");
        }
    }

    private void archiveAsset(Asset asset) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Varlığı arşivle");
        confirm.setHeaderText(asset.symbol() + " arşivlensin mi?");
        confirm.setContentText("Geçmiş hareketler korunur; yeni işlem ekranında artık seçilemez.");
        DialogStyler.apply(confirm, this, "Arşivle");
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            context.repository().archiveOrDeleteAsset(asset.id());
            context.dataChanged();
        }
    }

    private GridPane formGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(12);
        grid.setPadding(new Insets(8));
        ColumnConstraints labels = new ColumnConstraints(120);
        ColumnConstraints fields = new ColumnConstraints(310);
        fields.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labels, fields);
        return grid;
    }
}
