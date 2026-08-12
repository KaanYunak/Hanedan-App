package com.hanedan.app.ui;

import com.hanedan.app.AppContext;
import com.hanedan.app.service.QuoteUpdateSummary;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public final class MainView extends BorderPane {
    private enum Page {
        DASHBOARD("Genel Bakış", "⌂"),
        TRANSACTIONS("Kasa İşlemleri", "⇄"),
        TERM_DEPOSITS("Vadeli Hesaplar", "◷"),
        MEMBERS("Aile Üyeleri", "●"),
        ASSETS("Varlıklar", "◆"),
        HISTORY("Geçmiş Analizi", "↗"),
        SETTINGS("Ayarlar", "⚙");

        final String label;
        final String icon;

        Page(String label, String icon) {
            this.label = label;
            this.icon = icon;
        }
    }

    private final AppContext context;
    private final StackPane pageHost = new StackPane();
    private final Map<Page, Button> navigation = new EnumMap<>(Page.class);
    private final Label quoteStatus = new Label();
    private final Button refreshButton = UiComponents.secondaryButton("↻  Fiyatları Güncelle");
    private final Button amountVisibilityButton = UiComponents.secondaryButton("");
    private Page currentPage = Page.DASHBOARD;

    public MainView(AppContext context) {
        this.context = context;
        getStyleClass().add("app-shell");
        setLeft(buildSidebar());
        setCenter(buildWorkspace());
        context.quoteStatusProperty().addListener((observable, oldValue, newValue) -> quoteStatus.setText(newValue));
        Formatters.setAmountsHidden(context.amountsHidden());
        context.amountsHiddenProperty().addListener((observable, oldValue, hidden) -> {
            Formatters.setAmountsHidden(hidden);
            updateAmountVisibilityButton();
        });
        quoteStatus.setText(context.quoteStatusProperty().get());
        context.dataVersionProperty().addListener((observable, oldValue, newValue) -> showPage(currentPage));
        showPage(Page.DASHBOARD);
    }

    private Node buildSidebar() {
        ImageView mark = new ImageView(new Image(Objects.requireNonNull(
                getClass().getResourceAsStream("/images/hanedan-vault.png"))));
        mark.setFitWidth(48);
        mark.setFitHeight(48);
        mark.setPreserveRatio(true);
        mark.getStyleClass().add("brand-mark");

        Label name = new Label("HANEDAN");
        name.getStyleClass().add("brand-name");
        Label tagline = new Label("Aile kasası");
        tagline.getStyleClass().add("brand-tagline");
        HBox brand = new HBox(13, mark, new VBox(2, name, tagline));
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.getStyleClass().add("brand-lockup");

        Label menuLabel = new Label("YÖNETİM");
        menuLabel.getStyleClass().add("sidebar-label");
        VBox nav = new VBox(7);
        for (Page page : Page.values()) {
            Button button = new Button(page.icon + "   " + page.label);
            button.getStyleClass().add("nav-button");
            button.setMaxWidth(Double.MAX_VALUE);
            button.setAlignment(Pos.CENTER_LEFT);
            button.setOnAction(event -> showPage(page));
            navigation.put(page, button);
            nav.getChildren().add(button);
        }

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        Label privacyTitle = new Label("YEREL & GÜVENLİ");
        privacyTitle.getStyleClass().add("privacy-title");
        Label privacyText = new Label("Finansal kayıtların bu bilgisayarda kalır.");
        privacyText.setWrapText(true);
        privacyText.getStyleClass().add("privacy-text");
        VBox privacy = new VBox(7, privacyTitle, privacyText);
        privacy.getStyleClass().add("privacy-card");

        VBox sidebar = new VBox(28, brand, menuLabel, nav, spacer, privacy);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(246);
        sidebar.setPadding(new Insets(24, 18, 22, 18));
        return sidebar;
    }

    private Node buildWorkspace() {
        Label liveDot = new Label("●");
        liveDot.getStyleClass().add("live-dot");
        quoteStatus.getStyleClass().add("quote-status");
        HBox status = new HBox(7, liveDot, quoteStatus);
        status.setAlignment(Pos.CENTER_LEFT);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        refreshButton.setOnAction(event -> refreshQuotes(true));
        amountVisibilityButton.setOnAction(event -> context.toggleAmountsHidden());
        updateAmountVisibilityButton();
        HBox topbar = new HBox(10, status, spacer, amountVisibilityButton, refreshButton);
        topbar.setAlignment(Pos.CENTER_LEFT);
        topbar.getStyleClass().add("topbar");
        topbar.setPadding(new Insets(18, 30, 18, 30));

        ScrollPane scrollPane = new ScrollPane(pageHost);
        scrollPane.setFitToWidth(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.getStyleClass().add("page-scroll");
        pageHost.setPadding(new Insets(26, 30, 38, 30));
        VBox.setVgrow(scrollPane, Priority.ALWAYS);
        return new VBox(topbar, scrollPane);
    }

    private void updateAmountVisibilityButton() {
        boolean hidden = context.amountsHidden();
        amountVisibilityButton.setText(hidden ? "◉  Bakiyeleri Göster" : "◌  Bakiyeleri Gizle");
        amountVisibilityButton.setTooltip(new Tooltip(hidden
                ? "Tüm parasal tutarları yeniden göster"
                : "Ekrandaki parasal tutarları maskele"));
    }

    private void showPage(Page page) {
        currentPage = page;
        navigation.forEach((item, button) -> {
            button.getStyleClass().remove("nav-button-active");
            if (item == page) button.getStyleClass().add("nav-button-active");
        });
        Node content = switch (page) {
            case DASHBOARD -> new DashboardView(context, () -> showPage(Page.TRANSACTIONS));
            case TRANSACTIONS -> new TransactionsView(context);
            case TERM_DEPOSITS -> new TermDepositsView(context);
            case MEMBERS -> new MembersView(context);
            case ASSETS -> new AssetsView(context);
            case HISTORY -> new HistoryView(context);
            case SETTINGS -> new SettingsView(context);
        };
        pageHost.getChildren().setAll(content);
    }

    public void startInitialQuoteRefresh() {
        Platform.runLater(() -> refreshQuotes(false));
    }

    private void refreshQuotes(boolean userInitiated) {
        refreshButton.setDisable(true);
        refreshButton.setText("↻  Güncelleniyor…");
        context.refreshQuotes().whenComplete((summary, error) -> Platform.runLater(() -> {
            refreshButton.setDisable(false);
            refreshButton.setText("↻  Fiyatları Güncelle");
            if (userInitiated && error == null && summary != null && !summary.errors().isEmpty()) {
                showQuoteWarnings(summary);
            } else if (userInitiated && error != null) {
                showError("Fiyat güncelleme tamamlanamadı", "Son kayıtlı fiyatlar korunuyor.");
            }
        }));
    }

    private void showQuoteWarnings(QuoteUpdateSummary summary) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Fiyat güncelleme sonucu");
        alert.setHeaderText(summary.statusText());
        alert.setContentText(String.join("\n", summary.errors()));
        DialogStyler.apply(alert, this, "Tamam");
        alert.showAndWait();
    }

    private void showError(String header, String detail) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Hanedan");
        alert.setHeaderText(header);
        alert.setContentText(detail);
        DialogStyler.apply(alert, this, "Tamam");
        alert.showAndWait();
    }
}
