package com.hanedan.app.ui;

import com.hanedan.app.AppContext;
import com.hanedan.app.domain.Asset;
import com.hanedan.app.domain.AssetType;
import com.hanedan.app.domain.FamilyMember;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

final class LedgerActionDialogs {
    private LedgerActionDialogs() { }

    static void showSale(AppContext context, Node owner, Asset preferredAsset) {
        if (preferredAsset != null
                && (isTryCash(preferredAsset) || preferredAsset.type() == AssetType.TERM_DEPOSIT)) {
            showInfo(owner, "Bu varlık satışa uygun değil",
                    "TRY bakiyesi para çekme akışından, vadeli TL ise ayrı Vadeli Hesaplar ekranından yönetilir.");
            return;
        }
        List<FamilyMember> members = context.repository().findMembers().stream()
                .filter(FamilyMember::active).toList();
        List<Asset> assets = context.repository().findAssets().stream()
                .filter(Asset::active)
                .filter(asset -> asset.type() != AssetType.TERM_DEPOSIT)
                .filter(asset -> !isTryCash(asset))
                .toList();
        if (members.isEmpty() || assets.isEmpty()) {
            showInfo(owner, "Satış için kayıt eksik",
                    "Önce aktif bir aile üyesi ve satılabilir bir hisse, fon, döviz veya değerli metal ekle.");
            return;
        }

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Varlık sat");
        dialog.setHeaderText("Satış bedelini aynı üyenin TRY nakit bakiyesine aktar");
        ComboBox<FamilyMember> member = new ComboBox<>(FXCollections.observableArrayList(members));
        ComboBox<Asset> asset = new ComboBox<>(FXCollections.observableArrayList(assets));
        TextField quantity = new TextField();
        TextField price = new TextField();
        DatePicker date = new DatePicker(LocalDate.now());
        TextArea note = new TextArea();
        note.setPrefRowCount(2);
        note.setWrapText(true);
        note.setPromptText("Örn. Market alışverişi, fatura ödemesi veya Ahmet'e teslim");
        member.setValue(members.get(0));
        Asset initialAsset = preferredAsset != null && assets.stream().anyMatch(item -> item.id().equals(preferredAsset.id()))
                ? preferredAsset : assets.get(0);
        asset.setValue(initialAsset);
        price.setText(initialAsset.currentPriceTry().toPlainString());

        Label available = new Label();
        available.getStyleClass().add("form-help");
        Runnable updateAvailable = () -> {
            if (member.getValue() == null || asset.getValue() == null) {
                available.setText("Satılabilir miktar: —");
                return;
            }
            BigDecimal amount = context.portfolioService().availableQuantity(member.getValue().id(),
                    asset.getValue().id(), null);
            available.setText("Bu üyeye ait satılabilir miktar: " + Formatters.quantity(amount));
        };
        member.valueProperty().addListener((observable, oldValue, newValue) -> updateAvailable.run());
        asset.valueProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue != null) price.setText(newValue.currentPriceTry().toPlainString());
            updateAvailable.run();
        });
        updateAvailable.run();

        Label help = new Label("Satış katkıyı değiştirmez; varlık azalır, satış tutarı TRY nakitte artar.");
        help.getStyleClass().add("form-help");
        help.setWrapText(true);
        Label error = new Label();
        error.getStyleClass().add("validation-error");
        GridPane form = formGrid();
        form.addRow(0, new Label("Aile üyesi"), member);
        form.addRow(1, new Label("Satılacak varlık"), asset);
        form.addRow(2, new Label("Miktar"), quantity);
        form.add(available, 1, 3);
        form.addRow(4, new Label("Satış birim fiyatı"), price);
        form.addRow(5, new Label("Satış tarihi"), date);
        form.addRow(6, new Label("Not"), note);
        form.add(help, 1, 7);
        form.add(error, 1, 8);
        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        DialogStyler.apply(dialog, owner, "Sat ve TRY'ye Aktar");

        while (true) {
            Optional<ButtonType> answer = dialog.showAndWait();
            if (answer.isEmpty() || answer.get() != ButtonType.OK) return;
            try {
                if (member.getValue() == null || asset.getValue() == null || date.getValue() == null) {
                    throw new IllegalArgumentException("Üye, varlık ve tarih seçimi zorunludur.");
                }
                context.portfolioService().sellAsset(member.getValue().id(), asset.getValue().id(),
                        parsePositive(quantity.getText(), "Satış miktarı"),
                        parsePositive(price.getText(), "Satış fiyatı"), date.getValue(), note.getText());
                context.dataChanged();
                return;
            } catch (RuntimeException exception) {
                error.setText(message(exception));
            }
        }
    }

    static void showCashWithdrawal(AppContext context, Node owner) {
        List<FamilyMember> members = context.repository().findMembers().stream()
                .filter(FamilyMember::active).toList();
        if (members.isEmpty()) {
            showInfo(owner, "Para çekmek için üye gerekli", "Önce aktif bir aile üyesi ekle.");
            return;
        }
        Asset cash = context.portfolioService().ensureTryCashAsset();
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Para çek");
        dialog.setHeaderText("Çekimin tamamını parayı alan kişinin net katkısına yaz");
        ComboBox<FamilyMember> member = new ComboBox<>(FXCollections.observableArrayList(members));
        ComboBox<FamilyMember> coveringMember = new ComboBox<>();
        coveringMember.setPromptText("Kendi TRY bakiyesi yetiyorsa gerekmez");
        member.setValue(members.get(0));
        TextField amount = new TextField();
        DatePicker date = new DatePicker(LocalDate.now());
        TextArea note = new TextArea();
        note.setPrefRowCount(2);
        note.setWrapText(true);
        Label available = new Label();
        available.getStyleClass().add("form-help");
        Runnable updateCoveringMembers = () -> {
            FamilyMember selectedMember = member.getValue();
            FamilyMember previous = coveringMember.getValue();
            List<FamilyMember> candidates = members.stream()
                    .filter(item -> selectedMember == null || !item.id().equals(selectedMember.id()))
                    .toList();
            coveringMember.setItems(FXCollections.observableArrayList(candidates));
            if (previous != null && candidates.stream().anyMatch(item -> item.id().equals(previous.id()))) {
                coveringMember.setValue(previous);
            } else {
                coveringMember.setValue(null);
            }
        };
        Runnable updateAvailable = () -> {
            if (member.getValue() == null) {
                available.setText("Ortak TRY kasası: —");
                return;
            }
            BigDecimal commonBalance = context.portfolioService().totalAvailableQuantity(cash.id());
            BigDecimal personalBalance = context.portfolioService().availableQuantity(
                    member.getValue().id(), cash.id(), null);
            BigDecimal requested = BigDecimal.ZERO;
            try {
                requested = new BigDecimal(amount.getText().strip().replace(',', '.')).max(BigDecimal.ZERO);
            } catch (RuntimeException ignored) { }
            BigDecimal shortfall = requested.subtract(personalBalance.max(BigDecimal.ZERO)).max(BigDecimal.ZERO);
            String sourceDetail = coveringMember.getValue() == null ? ""
                    : "   ·   Karşılayan kişinin TRY'si: " + Formatters.money(
                            context.portfolioService().availableQuantity(
                                    coveringMember.getValue().id(), cash.id(), null));
            available.setText("Ortak TRY kasası: " + Formatters.money(commonBalance)
                    + "   ·   Çeken kişinin TRY'si: " + Formatters.money(personalBalance)
                    + "   ·   Karşılanacak eksik: " + Formatters.money(shortfall) + sourceDetail);
        };
        member.valueProperty().addListener((observable, oldValue, newValue) -> {
            updateCoveringMembers.run();
            updateAvailable.run();
        });
        coveringMember.valueProperty().addListener((observable, oldValue, newValue) -> updateAvailable.run());
        amount.textProperty().addListener((observable, oldValue, newValue) -> updateAvailable.run());
        updateCoveringMembers.run();
        updateAvailable.run();
        Label help = new Label("Çekimin tamamı parayı alan kişinin net katkısını azaltır. Kendi TRY'si yetmezse eksik tutar seçilen kişinin nakdinden karşılanır; karşılayan kişinin net katkısı değişmez.");
        help.getStyleClass().add("form-help");
        help.setWrapText(true);
        Label error = new Label();
        error.getStyleClass().add("validation-error");
        GridPane form = formGrid();
        form.addRow(0, new Label("Parayı alan kişi"), member);
        form.addRow(1, new Label("TRY tutarı"), amount);
        form.add(available, 1, 2);
        form.addRow(3, new Label("Eksik tutarı karşılayan"), coveringMember);
        form.addRow(4, new Label("Çekim tarihi"), date);
        form.addRow(5, new Label("Çekim açıklaması *"), note);
        form.add(help, 1, 6);
        form.add(error, 1, 7);
        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        DialogStyler.apply(dialog, owner, "Parayı Çek");

        while (true) {
            Optional<ButtonType> answer = dialog.showAndWait();
            if (answer.isEmpty() || answer.get() != ButtonType.OK) return;
            try {
                if (member.getValue() == null || date.getValue() == null) {
                    throw new IllegalArgumentException("Kişi ve tarih seçimi zorunludur.");
                }
                context.portfolioService().withdrawCash(member.getValue().id(),
                        coveringMember.getValue() == null ? null : coveringMember.getValue().id(),
                        parsePositive(amount.getText(), "Çekilecek tutar"), date.getValue(), note.getText());
                context.dataChanged();
                return;
            } catch (RuntimeException exception) {
                error.setText(message(exception));
            }
        }
    }

    private static BigDecimal parsePositive(String text, String field) {
        try {
            BigDecimal value = new BigDecimal(text.strip().replace(',', '.'));
            if (value.signum() <= 0) throw new IllegalArgumentException(field + " sıfırdan büyük olmalıdır.");
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(field + " için geçerli bir sayı gir.");
        }
    }

    private static GridPane formGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(12);
        grid.setPadding(new Insets(8));
        ColumnConstraints labels = new ColumnConstraints(145);
        ColumnConstraints fields = new ColumnConstraints(360);
        fields.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labels, fields);
        return grid;
    }

    private static void showInfo(Node owner, String header, String detail) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, detail, ButtonType.OK);
        alert.setHeaderText(header);
        DialogStyler.apply(alert, owner, "Tamam");
        alert.showAndWait();
    }

    private static String message(RuntimeException exception) {
        return exception.getMessage() == null ? "Alanları kontrol et." : exception.getMessage();
    }

    private static boolean isTryCash(Asset asset) {
        return asset.type() == AssetType.CASH
                && asset.symbol().equalsIgnoreCase("TRY")
                && asset.currency().equalsIgnoreCase("TRY");
    }
}
