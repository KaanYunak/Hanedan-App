package com.hanedan.app.ui;

import com.hanedan.app.AppContext;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.*;

import java.awt.Desktop;
import java.io.IOException;

public final class SettingsView extends VBox {
    private final AppContext context;

    public SettingsView(AppContext context) {
        this.context = context;
        setSpacing(24);
        getChildren().add(UiComponents.pageHeader("Sistem", "Ayarlar ve gelecek modüller",
                "Veri konumunu, fiyat kaynaklarını ve Hanedan'ın sonraki finans araçlarını gör."));
        getChildren().addAll(buildDataCard(), buildQuoteCard(), buildRoadmap());
    }

    private Node buildDataCard() {
        Label local = new Label("YEREL VERİTABANI");
        local.getStyleClass().add("eyebrow");
        Label path = new Label(context.databaseFile().toAbsolutePath().toString());
        path.getStyleClass().add("path-label");
        path.setWrapText(true);
        Label detail = new Label("Aile ve varlık kayıtları bilgisayarından çıkmaz. İnternet yalnızca seçili fiyatları yenilemek için kullanılır.");
        detail.getStyleClass().add("section-subtitle");
        detail.setWrapText(true);
        Button open = UiComponents.secondaryButton("Klasörü Aç");
        open.setOnAction(event -> {
            try {
                Desktop.getDesktop().open(context.databaseFile().getParent().toFile());
            } catch (IOException | UnsupportedOperationException exception) {
                open.setTooltip(new Tooltip("Klasör açılamadı: " + exception.getMessage()));
            }
        });
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox row = new HBox(20, new VBox(7, local, path, detail), spacer, open);
        row.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(row);
        card.getStyleClass().add("surface-card");
        card.setPadding(new Insets(22));
        return card;
    }

    private Node buildQuoteCard() {
        VBox manual = sourceRow("M", "Manuel", "Fon, değerli metal veya otomatik kaynağı olmayan her varlık", "#D6A954");
        VBox fx = sourceRow("₺", "Frankfurter Döviz", "USD, EUR ve desteklenen dövizlerin TRY karşılığı", "#46B692");
        VBox yahoo = sourceRow("↗", "Piyasa Sembolü", "BIST için SEMBOL.IS biçimindeki Yahoo uyumlu semboller", "#5B8DEF");
        VBox certificate = sourceRow("S1", "BIST Sertifika", "Uyumlu sertifikalar için güncel halka açık piyasa sayfası", "#E06C9F");
        VBox tefas = sourceRow("F", "TEFAS Fonları", "Fon koduyla resmi TEFAS fiyat geçmişindeki en yeni değer", "#9B7EDE");
        VBox metal = sourceRow("Au", "Altın Birimleri", "Ons USD fiyatını 22/24 ayar gram, ons ve çeyrek birimlerine dönüştürür", "#D6A954");
        FlowPane sources = new FlowPane(14, 14, manual, fx, yahoo, certificate, tefas, metal);
        sources.setPrefWrapLength(1050);
        return UiComponents.sectionCard("Fiyat Kaynakları", "Otomatik servis hata verirse son bilinen fiyat korunur", sources);
    }

    private VBox sourceRow(String icon, String title, String text, String color) {
        Label iconNode = new Label(icon);
        iconNode.getStyleClass().add("source-icon");
        iconNode.setStyle("-fx-background-color: " + color + "22; -fx-text-fill: " + color + ";");
        Label titleNode = new Label(title);
        titleNode.getStyleClass().add("row-title");
        Label textNode = new Label(text);
        textNode.getStyleClass().add("row-detail");
        textNode.setWrapText(true);
        VBox box = new VBox(12, iconNode, titleNode, textNode);
        box.getStyleClass().add("source-card");
        box.setMaxWidth(Double.MAX_VALUE);
        box.setPrefWidth(245);
        box.setPadding(new Insets(18));
        return box;
    }

    private Node buildRoadmap() {
        HBox cards = new HBox(16,
                roadmapCard("▦", "Kredi Planı", "Taksit tablosu, toplam maliyet ve erken kapama etkisi"),
                roadmapCard("⌁", "Nakit Akışı", "Yaklaşan gelir, ödeme ve kasa yeterlilik görünümü"),
                roadmapCard("⇩", "Dışa Aktarma", "Kasa raporlarını dosya olarak arşivleme")
        );
        return UiComponents.sectionCard("Sıradaki Hanedan Araçları", "Mimari bu modüllerin eklenmesine hazır", cards);
    }

    private VBox roadmapCard(String icon, String title, String text) {
        Label iconNode = new Label(icon);
        iconNode.getStyleClass().add("roadmap-icon");
        Label titleNode = new Label(title);
        titleNode.getStyleClass().add("member-name");
        Label badge = new Label("YAKINDA");
        badge.getStyleClass().add("period-chip");
        Label textNode = new Label(text);
        textNode.getStyleClass().add("row-detail");
        textNode.setWrapText(true);
        VBox card = new VBox(12, new HBox(10, iconNode, new VBox(4, titleNode, badge)), textNode);
        card.getStyleClass().add("roadmap-card");
        card.setPadding(new Insets(20));
        card.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }
}
