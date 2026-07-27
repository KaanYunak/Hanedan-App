package com.hanedan.app.ui;

import com.hanedan.app.AppContext;
import com.hanedan.app.domain.FamilyMember;
import com.hanedan.app.domain.MemberAllocation;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class MembersView extends VBox {
    private final AppContext context;

    public MembersView(AppContext context) {
        this.context = context;
        setSpacing(24);
        VBox heading = UiComponents.pageHeader("Aile", "Aile üyeleri",
                "Her üyenin kimliğini, rengini ve ortak kasadaki etkisini yönet.");
        Button add = UiComponents.primaryButton("＋  Yeni Üye");
        add.setOnAction(event -> editMember(null));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(20, heading, spacer, add);
        header.setAlignment(Pos.BOTTOM_LEFT);
        getChildren().addAll(header, buildContributionCharts(), buildMemberGrid());
    }

    private Node buildContributionCharts() {
        List<MemberAllocation> allocations = context.portfolioService().overview().memberAllocations();
        YearMonth currentMonth = YearMonth.now();
        String monthName = currentMonth.getMonth().getDisplayName(TextStyle.FULL, Formatters.TR)
                + " " + currentMonth.getYear();

        Node monthly = contributionChart("Aylık Katkı Sıralaması", monthName + " · net kasa hareketleri",
                allocations, MemberAllocation::currentMonthContribution);
        Node total = contributionChart("Toplam Katkı Sıralaması", "Tüm zamanlar · ekleme eksi çıkarma",
                allocations, MemberAllocation::netContribution);

        GridPane charts = new GridPane();
        charts.setHgap(18);
        ColumnConstraints left = new ColumnConstraints();
        left.setPercentWidth(50);
        left.setHgrow(Priority.ALWAYS);
        ColumnConstraints right = new ColumnConstraints();
        right.setPercentWidth(50);
        right.setHgrow(Priority.ALWAYS);
        charts.getColumnConstraints().addAll(left, right);
        charts.add(monthly, 0, 0);
        charts.add(total, 1, 0);
        GridPane.setHgrow(monthly, Priority.ALWAYS);
        GridPane.setHgrow(total, Priority.ALWAYS);
        GridPane.setFillHeight(monthly, true);
        GridPane.setFillHeight(total, true);
        return charts;
    }

    private Node contributionChart(String title, String subtitle, List<MemberAllocation> source,
                                   Function<MemberAllocation, BigDecimal> metric) {
        List<MemberAllocation> sorted = source.stream()
                .sorted(Comparator.comparing(metric).reversed()
                        .thenComparing(item -> item.member().name(), String.CASE_INSENSITIVE_ORDER))
                .toList();
        BigDecimal maximum = sorted.stream()
                .map(metric)
                .map(BigDecimal::abs)
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);

        VBox rows = new VBox(12);
        for (int index = 0; index < sorted.size(); index++) {
            MemberAllocation allocation = sorted.get(index);
            rows.getChildren().add(contributionBarRow(index + 1, allocation, metric.apply(allocation), maximum));
        }
        if (rows.getChildren().isEmpty()) {
            rows.getChildren().add(UiComponents.emptyState("Katkı sıralaması için önce bir aile üyesi ekle."));
        }

        VBox card = UiComponents.sectionCard(title, subtitle, rows);
        card.getStyleClass().add("contribution-chart-card");
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    private Node contributionBarRow(int rank, MemberAllocation allocation, BigDecimal amount, BigDecimal maximum) {
        Label rankLabel = new Label(String.format(Formatters.TR, "%02d", rank));
        rankLabel.getStyleClass().add("contribution-rank");
        Circle colorDot = new Circle(5, Color.web(allocation.member().colorHex()));
        Label memberName = new Label(allocation.member().name());
        memberName.getStyleClass().add("contribution-member-name");
        Label amountLabel = new Label(Formatters.money(amount));
        amountLabel.getStyleClass().addAll("contribution-amount",
                amount.signum() < 0 ? "negative-text" : "positive-text");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox heading = new HBox(9, rankLabel, colorDot, memberName, spacer, amountLabel);
        heading.setAlignment(Pos.CENTER_LEFT);

        StackPane track = new StackPane();
        track.getStyleClass().add("contribution-bar-track");
        track.setMaxWidth(Double.MAX_VALUE);
        Region fill = new Region();
        fill.getStyleClass().add("contribution-bar-fill");
        fill.setStyle("-fx-background-color: " + allocation.member().colorHex() + ";");
        double ratio = maximum.signum() == 0
                ? 0
                : amount.abs().divide(maximum, 6, RoundingMode.HALF_UP).doubleValue();
        fill.minWidthProperty().bind(track.widthProperty().multiply(ratio));
        fill.prefWidthProperty().bind(track.widthProperty().multiply(ratio));
        fill.maxWidthProperty().bind(track.widthProperty().multiply(ratio));
        StackPane.setAlignment(fill, amount.signum() < 0 ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        track.getChildren().add(fill);

        Label direction = new Label(amount.signum() < 0 ? "Net çıkış" : amount.signum() > 0 ? "Net katkı" : "Hareket yok");
        direction.getStyleClass().add("contribution-direction");
        VBox row = new VBox(7, heading, track, direction);
        row.getStyleClass().add("contribution-row");
        return row;
    }

    private Node buildMemberGrid() {
        Map<UUID, MemberAllocation> allocations = context.portfolioService().overview().memberAllocations().stream()
                .collect(Collectors.toMap(item -> item.member().id(), Function.identity()));
        FlowPane grid = new FlowPane(16, 16);
        grid.setPrefWrapLength(1000);
        for (FamilyMember member : context.repository().findMembers()) {
            MemberAllocation allocation = allocations.get(member.id());
            BigDecimal value = allocation == null ? BigDecimal.ZERO : allocation.currentValue();
            BigDecimal contribution = allocation == null ? BigDecimal.ZERO : allocation.netContribution();
            grid.getChildren().add(memberCard(member, value, contribution));
        }
        if (grid.getChildren().isEmpty()) grid.getChildren().add(UiComponents.emptyState("İlk aile üyesini ekleyerek başla."));
        VBox card = UiComponents.sectionCard("Hanedan Üyeleri", "Üye renkleri dağılım grafiklerinde aynen kullanılır", grid);
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    private Node memberCard(FamilyMember member, BigDecimal value, BigDecimal contribution) {
        Circle avatar = new Circle(25, Color.web(member.colorHex()));
        Label initial = new Label(member.name().substring(0, 1).toUpperCase(Formatters.TR));
        initial.getStyleClass().add("avatar-initial");
        StackPane avatarStack = new StackPane(avatar, initial);
        Label name = new Label(member.name());
        name.getStyleClass().add("member-name");
        Label status = new Label(member.active() ? "AKTİF" : "ARŞİVLENDİ");
        status.getStyleClass().add(member.active() ? "active-chip" : "inactive-chip");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox top = new HBox(12, avatarStack, new VBox(5, name, status), spacer);
        top.setAlignment(Pos.CENTER_LEFT);

        Label valueLabel = new Label(Formatters.money(value));
        valueLabel.getStyleClass().add("member-value");
        Label valueCaption = new Label("Güncel pay değeri");
        valueCaption.getStyleClass().add("row-detail");
        Label contributionLabel = new Label(Formatters.money(contribution));
        contributionLabel.getStyleClass().add("row-value");
        Label contributionCaption = new Label("Net katkı");
        contributionCaption.getStyleClass().add("row-detail");
        HBox numbers = new HBox(24, new VBox(3, valueLabel, valueCaption), new VBox(3, contributionLabel, contributionCaption));

        Button edit = UiComponents.secondaryButton("Düzenle");
        edit.setOnAction(event -> editMember(member));
        Button archive = new Button(member.active() ? "Arşivle" : "Arşivde");
        archive.getStyleClass().add("ghost-button");
        archive.setDisable(!member.active());
        archive.setOnAction(event -> archiveMember(member));
        HBox actions = new HBox(9, edit, archive);
        VBox card = new VBox(20, top, numbers, actions);
        card.getStyleClass().add("member-card");
        card.setPadding(new Insets(20));
        card.setPrefWidth(330);
        return card;
    }

    private void editMember(FamilyMember existing) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? "Yeni aile üyesi" : "Aile üyesini düzenle");
        dialog.setHeaderText(existing == null ? "Hanedana yeni bir renk ekle" : existing.name());
        TextField name = new TextField(existing == null ? "" : existing.name());
        name.setPromptText("Ad soyad");
        ColorPicker color = new ColorPicker(existing == null ? Color.web("#5B8DEF") : Color.web(existing.colorHex()));
        CheckBox active = new CheckBox("Aktif üye");
        active.setSelected(existing == null || existing.active());
        Label error = new Label();
        error.getStyleClass().add("validation-error");
        GridPane form = formGrid();
        form.addRow(0, new Label("Ad"), name);
        form.addRow(1, new Label("Üye rengi"), color);
        form.add(active, 1, 2);
        form.add(error, 1, 3);
        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        DialogStyler.apply(dialog, this, "Kaydet");

        while (true) {
            Optional<ButtonType> answer = dialog.showAndWait();
            if (answer.isEmpty() || answer.get() != ButtonType.OK) return;
            if (name.getText().isBlank()) {
                error.setText("Üye adı zorunludur.");
                continue;
            }
            String hex = toHex(color.getValue());
            FamilyMember member = new FamilyMember(existing == null ? UUID.randomUUID() : existing.id(),
                    name.getText().strip(), hex, active.isSelected(), existing == null ? Instant.now() : existing.createdAt());
            context.repository().saveMember(member);
            context.dataChanged();
            return;
        }
    }

    private void archiveMember(FamilyMember member) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Üyeyi arşivle");
        confirm.setHeaderText(member.name() + " arşivlensin mi?");
        confirm.setContentText("Geçmiş kasa hareketleri ve analiz sonuçları korunur.");
        DialogStyler.apply(confirm, this, "Arşivle");
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            context.repository().archiveOrDeleteMember(member.id());
            context.dataChanged();
        }
    }

    private GridPane formGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(14);
        grid.setPadding(new Insets(8));
        ColumnConstraints labels = new ColumnConstraints(100);
        ColumnConstraints fields = new ColumnConstraints(280);
        fields.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labels, fields);
        return grid;
    }

    private String toHex(Color color) {
        return String.format("#%02X%02X%02X", Math.round(color.getRed() * 255),
                Math.round(color.getGreen() * 255), Math.round(color.getBlue() * 255));
    }
}
