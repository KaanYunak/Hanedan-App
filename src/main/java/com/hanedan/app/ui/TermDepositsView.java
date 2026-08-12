package com.hanedan.app.ui;

import com.hanedan.app.AppContext;
import com.hanedan.app.domain.Asset;
import com.hanedan.app.domain.AssetType;
import com.hanedan.app.domain.FamilyMember;
import com.hanedan.app.domain.TermDepositAccount;
import com.hanedan.app.domain.TermPeriod;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public final class TermDepositsView extends VBox {
    private final AppContext context;
    private final List<TermDepositAccount> accounts;
    private final TableView<TermDepositAccount> table = new TableView<>();

    public TermDepositsView(AppContext context) {
        this.context = context;
        this.accounts = context.portfolioService().termDepositAccounts(LocalDate.now());
        setSpacing(24);

        VBox heading = UiComponents.pageHeader("Vadeli TL", "Vadeli Hesaplar",
                "Yeni para önce TRY kasaya eklenir; buradan katkısız iç transferle vadeye bağlanır.");
        Button close = new Button("−  Vadeyi Boz / Sat → TRY");
        close.getStyleClass().add("danger-button");
        close.setOnAction(event -> closeSelectedAccount());
        Button fund = UiComponents.primaryButton("＋  TRY'den Vadeye Aktar");
        fund.setOnAction(event -> fundFromCash());
        FlowPane actions = new FlowPane(8, 8, close, fund);
        actions.setAlignment(Pos.CENTER_RIGHT);
        VBox header = new VBox(14, heading, actions);

        configureTable();
        VBox card = UiComponents.sectionCard("Aktif Vadeli Hesaplar",
                "Günlük vade satılmadıkça net sonuç yeni bakiyeyle otomatik yenilenir", table);
        VBox.setVgrow(card, Priority.ALWAYS);
        getChildren().addAll(header, buildMetrics(), card);
    }

    private HBox buildMetrics() {
        BigDecimal principal = accounts.stream().map(TermDepositAccount::principal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal current = accounts.stream().map(TermDepositAccount::currentBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal earned = accounts.stream().map(TermDepositAccount::earnedInterest)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal expected = accounts.stream().map(TermDepositAccount::expectedResultBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        HBox metrics = new HBox(16,
                UiComponents.metricCard("◷", "Faizde Duran", current, "Güncel vadeli bakiye", "gold"),
                UiComponents.metricCard("₺", "Ana Para", principal, "Net katkı temeli", "blue"),
                UiComponents.metricCard("↗", "Birikmiş Net Faiz", earned,
                        "Günlük yenileme dahil", earned.signum() >= 0 ? "green" : "red"),
                UiComponents.metricCard("◎", "Beklenen Sonuç", expected, "Sıradaki vade sonuçları", "purple")
        );
        metrics.setFillHeight(true);
        return metrics;
    }

    private void configureTable() {
        table.getStyleClass().add("data-table");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPrefHeight(560);
        table.setPlaceholder(UiComponents.emptyState("Aktif vadeli hesap bulunmuyor."));
        table.setItems(FXCollections.observableArrayList(accounts));

        TableColumn<TermDepositAccount, String> member = new TableColumn<>("AİLE ÜYESİ");
        member.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().member().name()));
        TableColumn<TermDepositAccount, String> account = new TableColumn<>("VADELİ HESAP");
        account.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().asset().symbol() + " · " + cell.getValue().asset().name()));
        TableColumn<TermDepositAccount, String> terms = new TableColumn<>("VADE / ORAN");
        terms.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                cell.getValue().asset().termDepositTerms().period() + " · Yıllık %"
                        + Formatters.decimal(cell.getValue().asset().termDepositTerms().annualInterestRate())));
        TableColumn<TermDepositAccount, String> principal = new TableColumn<>("ANA PARA");
        principal.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                Formatters.money(cell.getValue().principal())));
        TableColumn<TermDepositAccount, String> current = new TableColumn<>("FAİZDE DURAN");
        current.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                Formatters.money(cell.getValue().currentBalance())));
        TableColumn<TermDepositAccount, String> earned = new TableColumn<>("NET FAİZ");
        earned.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                Formatters.money(cell.getValue().earnedInterest())));
        TableColumn<TermDepositAccount, String> date = new TableColumn<>("SIRADAKİ SONUÇ");
        date.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                Formatters.date(cell.getValue().nextResultDate())));
        TableColumn<TermDepositAccount, String> expected = new TableColumn<>("BEKLENEN BAKİYE");
        expected.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                Formatters.money(cell.getValue().expectedResultBalance())));
        table.getColumns().addAll(member, account, terms, principal, current, earned, date, expected);
    }

    private void closeSelectedAccount() {
        TermDepositAccount selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION,
                    "Önce tablodan satılacak vadeli hesabı seç.", ButtonType.OK);
            alert.setHeaderText("Vadeli hesap seçilmedi");
            DialogStyler.apply(alert, this, "Tamam");
            alert.showAndWait();
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Vadeyi boz / sat");
        confirm.setHeaderText(selected.member().name() + " · " + selected.asset().symbol()
                + " TRY nakde aktarılsın mı?");
        String renewal = selected.asset().termDepositTerms().period() == TermPeriod.DAILY
                ? "Günlük otomatik yenileme durur. " : "Vadeli hesap kapanır. ";
        confirm.setContentText(renewal + Formatters.money(selected.currentBalance())
                + " aynı kişinin TRY bakiyesine aktarılacak; net katkı değişmeyecek.");
        DialogStyler.apply(confirm, this, "Sat ve TRY'ye Aktar");
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        try {
            context.portfolioService().closeTermDeposit(selected.member().id(), selected.asset().id(),
                    LocalDate.now(), "Vadeli hesap kullanıcı tarafından satıldı");
            context.dataChanged();
        } catch (RuntimeException exception) {
            Alert error = new Alert(Alert.AlertType.ERROR,
                    exception.getMessage() == null ? "Vadeli hesap satılamadı." : exception.getMessage(), ButtonType.OK);
            error.setHeaderText("İşlem tamamlanamadı");
            DialogStyler.apply(error, this, "Tamam");
            error.showAndWait();
        }
    }

    private void fundFromCash() {
        List<FamilyMember> members = context.repository().findMembers().stream()
                .filter(FamilyMember::active).toList();
        List<Asset> termAssets = context.repository().findAssets().stream()
                .filter(Asset::active)
                .filter(asset -> asset.type() == AssetType.TERM_DEPOSIT).toList();
        if (members.isEmpty() || termAssets.isEmpty()) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION,
                    "Önce aktif bir aile üyesi ve Varlıklar ekranında vadeli TL hesabı oluştur.", ButtonType.OK);
            alert.setHeaderText("Aktarım için kayıt eksik");
            DialogStyler.apply(alert, this, "Tamam");
            alert.showAndWait();
            return;
        }
        Asset cash = context.portfolioService().ensureTryCashAsset();
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("TRY'den vadeye aktar");
        dialog.setHeaderText("Mevcut TRY bakiyesini yeni katkı oluşturmadan vadeye bağla");
        ComboBox<FamilyMember> member = new ComboBox<>(FXCollections.observableArrayList(members));
        ComboBox<Asset> account = new ComboBox<>(FXCollections.observableArrayList(termAssets));
        TextField amount = new TextField();
        DatePicker date = new DatePicker(LocalDate.now());
        TextArea note = new TextArea();
        note.setPrefRowCount(2);
        note.setWrapText(true);
        member.setValue(members.get(0));
        account.setValue(termAssets.get(0));

        Label available = new Label();
        available.getStyleClass().add("form-help");
        Runnable updateAvailable = () -> {
            BigDecimal memberBalance = context.portfolioService().availableQuantity(
                    member.getValue().id(), cash.id(), null);
            BigDecimal commonBalance = context.portfolioService().totalAvailableQuantity(cash.id());
            BigDecimal transferable = memberBalance.min(commonBalance).max(BigDecimal.ZERO);
            available.setText("Aktarılabilir: " + Formatters.money(transferable)
                    + "   ·   Kişinin TRY bakiyesi: " + Formatters.money(memberBalance)
                    + "   ·   Ortak TRY kasası: " + Formatters.money(commonBalance));
        };
        member.valueProperty().addListener((observable, oldValue, newValue) -> updateAvailable.run());
        updateAvailable.run();

        Label preview = new Label();
        preview.getStyleClass().add("term-result-preview");
        preview.setWrapText(true);
        Runnable updatePreview = () -> {
            try {
                BigDecimal principal = parsePositive(amount.getText(), "Aktarım tutarı");
                Asset target = account.getValue();
                LocalDate start = date.getValue();
                LocalDate resultDate = target.termDepositTerms().resultDate(start);
                preview.setText("İlk sonuç: " + Formatters.date(resultDate)
                        + "   ·   Beklenen bakiye: "
                        + Formatters.money(target.termDepositTerms().netBalanceAtResult(principal, start))
                        + "\nBu işlem net katkıyı değiştirmez; yalnızca TRY nakdi vadeli bakiyeye taşır.");
            } catch (RuntimeException exception) {
                preview.setText("Beklenen sonucu görmek için geçerli bir aktarım tutarı gir.");
            }
        };
        amount.textProperty().addListener((observable, oldValue, newValue) -> updatePreview.run());
        account.valueProperty().addListener((observable, oldValue, newValue) -> updatePreview.run());
        date.valueProperty().addListener((observable, oldValue, newValue) -> updatePreview.run());
        updatePreview.run();
        Label error = new Label();
        error.getStyleClass().add("validation-error");
        GridPane form = formGrid();
        form.addRow(0, new Label("Aile üyesi"), member);
        form.addRow(1, new Label("Vadeli hesap"), account);
        form.addRow(2, new Label("TRY aktarım tutarı"), amount);
        form.add(available, 1, 3);
        form.addRow(4, new Label("Vade başlangıcı"), date);
        form.addRow(5, new Label("Not"), note);
        form.add(preview, 1, 6);
        form.add(error, 1, 7);
        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        DialogStyler.apply(dialog, this, "TRY'den Vadeye Aktar");

        while (true) {
            Optional<ButtonType> answer = dialog.showAndWait();
            if (answer.isEmpty() || answer.get() != ButtonType.OK) return;
            try {
                if (member.getValue() == null || account.getValue() == null || date.getValue() == null) {
                    throw new IllegalArgumentException("Üye, vadeli hesap ve tarih seçimi zorunludur.");
                }
                context.portfolioService().fundTermDepositFromCash(member.getValue().id(),
                        account.getValue().id(), parsePositive(amount.getText(), "Aktarım tutarı"),
                        date.getValue(), note.getText());
                context.dataChanged();
                return;
            } catch (RuntimeException exception) {
                error.setText(exception.getMessage() == null ? "Alanları kontrol et." : exception.getMessage());
            }
        }
    }

    private BigDecimal parsePositive(String text, String field) {
        try {
            BigDecimal value = new BigDecimal(text.strip().replace(',', '.'));
            if (value.signum() <= 0) throw new IllegalArgumentException(field + " sıfırdan büyük olmalıdır.");
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(field + " için geçerli bir sayı gir.");
        }
    }

    private GridPane formGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(12);
        grid.setPadding(new Insets(8));
        ColumnConstraints labels = new ColumnConstraints(145);
        ColumnConstraints fields = new ColumnConstraints(365);
        fields.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labels, fields);
        return grid;
    }
}
