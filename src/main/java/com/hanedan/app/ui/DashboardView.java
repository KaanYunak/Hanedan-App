package com.hanedan.app.ui;

import com.hanedan.app.AppContext;
import com.hanedan.app.domain.*;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class DashboardView extends VBox {
    private final AppContext context;
    private final PortfolioOverview overview;
    private final PieChart pieChart = new PieChart();
    private final FlowPane pieLegend = new FlowPane(12, 9);
    private final Label pieCenterValue = new Label();
    private final Label pieCenterLabel = new Label();

    public DashboardView(AppContext context, Runnable openTransactions) {
        this.context = context;
        this.overview = context.portfolioService().overview();
        setSpacing(22);
        setMaxWidth(Double.MAX_VALUE);

        VBox heading = UiComponents.pageHeader("Kontrol Merkezi", "Kasan bugün nasıl görünüyor?",
                "Katkıları, piyasa etkisini ve aile varlıklarının dağılımını tek bakışta izle.");
        Button add = UiComponents.primaryButton("＋  Yeni Kasa İşlemi");
        add.setOnAction(event -> openTransactions.run());
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(20, heading, spacer, add);
        header.setAlignment(Pos.BOTTOM_LEFT);

        HBox metrics = buildMetrics();
        GridPane charts = buildCharts();
        GridPane lower = buildLowerSection();
        getChildren().addAll(header, metrics, charts, lower);
    }

    private HBox buildMetrics() {
        String gainDetail = Formatters.signedPercent(overview.marketGain(), overview.netContribution()) + " katkıya göre";
        String monthDetail = LocalDate.now().getMonth().getDisplayName(java.time.format.TextStyle.FULL, Formatters.TR);
        HBox metrics = new HBox(16,
                UiComponents.metricCard("⌂", "Toplam Kasa", overview.totalValue(), "Güncel piyasa değeri", "gold"),
                UiComponents.metricCard("＋", "Net Katkı", overview.netContribution(), "Ekleme − çıkarma", "blue"),
                UiComponents.metricCard("↗", "Piyasa Etkisi", overview.marketGain(), gainDetail,
                        overview.marketGain().signum() >= 0 ? "green" : "red"),
                UiComponents.metricCard("◷", "Bu Ay", overview.currentMonthContribution(), monthDetail, "purple")
        );
        metrics.setFillHeight(true);
        return metrics;
    }

    private GridPane buildCharts() {
        Node distribution = buildDistributionCard();
        Node growth = buildGrowthCard();
        GridPane grid = new GridPane();
        grid.setHgap(18);
        ColumnConstraints left = new ColumnConstraints();
        left.setPercentWidth(42);
        ColumnConstraints right = new ColumnConstraints();
        right.setPercentWidth(58);
        grid.getColumnConstraints().addAll(left, right);
        grid.add(distribution, 0, 0);
        grid.add(growth, 1, 0);
        GridPane.setHgrow(distribution, Priority.ALWAYS);
        GridPane.setHgrow(growth, Priority.ALWAYS);
        return grid;
    }

    private Node buildDistributionCard() {
        ToggleButton members = new ToggleButton("Aile Üyeleri");
        ToggleButton assets = new ToggleButton("Varlık Türleri");
        ToggleGroup group = new ToggleGroup();
        members.setToggleGroup(group);
        assets.setToggleGroup(group);
        members.setSelected(true);
        members.getStyleClass().add("segment-button");
        assets.getStyleClass().add("segment-button");
        HBox segments = new HBox(members, assets);
        segments.getStyleClass().add("segmented-control");

        Label title = new Label("Kasa Dağılımı");
        title.getStyleClass().add("section-title");
        Label subtitle = new Label("Payları iki farklı mercekten incele");
        subtitle.getStyleClass().add("section-subtitle");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(10, new VBox(3, title, subtitle), spacer, segments);
        header.setAlignment(Pos.CENTER_LEFT);

        pieChart.setLegendVisible(false);
        pieChart.setLabelsVisible(true);
        pieChart.setAnimated(true);
        pieChart.setStartAngle(90);
        pieChart.setPrefHeight(300);
        pieChart.setMinHeight(300);
        pieCenterValue.getStyleClass().add("donut-value");
        pieCenterLabel.getStyleClass().add("donut-label");
        VBox center = new VBox(2, pieCenterValue, pieCenterLabel);
        center.setAlignment(Pos.CENTER);
        center.getStyleClass().add("donut-center");
        center.setMouseTransparent(true);
        StackPane chartStack = new StackPane(pieChart, center);
        chartStack.setAlignment(Pos.CENTER);
        chartStack.widthProperty().addListener((observable, oldValue, newValue) -> schedulePieLabelsInside());
        chartStack.heightProperty().addListener((observable, oldValue, newValue) -> schedulePieLabelsInside());

        pieLegend.setAlignment(Pos.CENTER);
        pieLegend.setPrefWrapLength(420);
        members.setOnAction(event -> showMemberDistribution());
        assets.setOnAction(event -> showAssetDistribution());
        showMemberDistribution();

        VBox card = new VBox(12, header, chartStack, pieLegend);
        card.getStyleClass().add("surface-card");
        card.setPadding(new Insets(22));
        card.setMinHeight(450);
        return card;
    }

    private void showMemberDistribution() {
        List<MemberAllocation> items = overview.memberAllocations().stream()
                .filter(item -> item.currentValue().signum() > 0).toList();
        showPie(items, item -> item.member().name(), MemberAllocation::currentValue,
                item -> item.member().colorHex(), "Aile Payı");
    }

    private void showAssetDistribution() {
        List<AssetAllocation> items = overview.assetAllocations().stream()
                .filter(item -> item.currentValue().signum() > 0).toList();
        showPie(items, item -> item.type().label(), AssetAllocation::currentValue,
                item -> item.type().color(), "Varlık Dağılımı");
    }

    private <T> void showPie(List<T> items, Function<T, String> name, Function<T, BigDecimal> value,
                             Function<T, String> color, String centerLabel) {
        BigDecimal total = items.stream().map(value).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<PieChart.Data> data = items.stream()
                .map(item -> new PieChart.Data(percentLabel(value.apply(item), total), value.apply(item).doubleValue()))
                .toList();
        pieChart.setData(FXCollections.observableArrayList(data));
        pieCenterValue.setText(Formatters.compactMoney(overview.totalValue()));
        pieCenterLabel.setText(centerLabel);
        pieLegend.getChildren().clear();
        for (int index = 0; index < items.size(); index++) {
            T item = items.get(index);
            String itemColor = color.apply(item);
            Label dot = new Label("●");
            dot.setStyle("-fx-text-fill: " + itemColor + ";");
            Label label = new Label(name.apply(item) + "  " + percentLabel(value.apply(item), total)
                    + "  " + Formatters.compactMoney(value.apply(item)));
            label.getStyleClass().add("legend-label");
            pieLegend.getChildren().add(new HBox(6, dot, label));
            int dataIndex = index;
            Platform.runLater(() -> {
                Node node = data.get(dataIndex).getNode();
                if (node != null) node.setStyle("-fx-pie-color: " + itemColor + ";");
            });
        }
        schedulePieLabelsInside();
    }

    private String percentLabel(BigDecimal value, BigDecimal total) {
        if (total.signum() == 0) return "%0";
        BigDecimal percent = value.multiply(new BigDecimal("100"))
                .divide(total, 1, java.math.RoundingMode.HALF_UP);
        return "%" + Formatters.decimal(percent);
    }

    private void schedulePieLabelsInside() {
        Platform.runLater(this::positionPieLabelsInside);
    }

    private void positionPieLabelsInside() {
        if (pieChart.getScene() == null || pieChart.getWidth() <= 0 || pieChart.getHeight() <= 0) return;
        Point2D center = new Point2D(pieChart.getWidth() / 2, pieChart.getHeight() / 2);
        double targetRadius = Math.min(pieChart.getWidth(), pieChart.getHeight()) * 0.31;
        for (Node label : pieChart.lookupAll(".chart-pie-label")) {
            label.setTranslateX(0);
            label.setTranslateY(0);
            Point2D labelCenterInScene = label.localToScene(
                    label.getBoundsInLocal().getCenterX(), label.getBoundsInLocal().getCenterY());
            Point2D labelCenter = pieChart.sceneToLocal(labelCenterInScene);
            double deltaX = labelCenter.getX() - center.getX();
            double deltaY = labelCenter.getY() - center.getY();
            double distance = Math.hypot(deltaX, deltaY);
            if (distance == 0) continue;
            double scale = targetRadius / distance;
            label.setTranslateX(deltaX * scale - deltaX);
            label.setTranslateY(deltaY * scale - deltaY);
        }
    }

    private Node buildGrowthCard() {
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        yAxis.setForceZeroInRange(false);
        yAxis.setTickLabelFormatter(compactAxisFormatter());
        LineChart<String, Number> chart = new LineChart<>(xAxis, yAxis);
        chart.setLegendVisible(true);
        chart.setAnimated(false);
        chart.setCreateSymbols(true);
        chart.setMinHeight(350);
        chart.setPrefHeight(350);
        chart.getStyleClass().add("growth-chart");

        XYChart.Series<String, Number> total = new XYChart.Series<>();
        total.setName("Kasa Değeri");
        XYChart.Series<String, Number> contribution = new XYChart.Series<>();
        contribution.setName("Net Katkı");
        DateTimeFormatter month = DateTimeFormatter.ofPattern("MMM yy", Formatters.TR);
        for (PortfolioSnapshot snapshot : context.portfolioService().history()) {
            String label = month.format(snapshot.date());
            total.getData().add(new XYChart.Data<>(label, snapshot.totalValue()));
            contribution.getData().add(new XYChart.Data<>(label, snapshot.netContribution()));
        }
        chart.getData().addAll(total, contribution);

        Label title = new Label("Kasanın Büyümesi");
        title.getStyleClass().add("section-title");
        Label subtitle = new Label("Piyasa değeri ile net katkının aylık seyri");
        subtitle.getStyleClass().add("section-subtitle");
        Label period = new Label("SON 6 AY");
        period.getStyleClass().add("period-chip");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(10, new VBox(3, title, subtitle), spacer, period);
        header.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(12, header, chart);
        card.getStyleClass().add("surface-card");
        card.setPadding(new Insets(22));
        card.setMinHeight(450);
        return card;
    }

    private GridPane buildLowerSection() {
        Node holdings = buildHoldingsCard();
        Node transactions = buildRecentTransactionsCard();
        GridPane grid = new GridPane();
        grid.setHgap(18);
        ColumnConstraints left = new ColumnConstraints();
        left.setPercentWidth(55);
        ColumnConstraints right = new ColumnConstraints();
        right.setPercentWidth(45);
        grid.getColumnConstraints().addAll(left, right);
        grid.add(holdings, 0, 0);
        grid.add(transactions, 1, 0);
        return grid;
    }

    private Node buildHoldingsCard() {
        VBox rows = new VBox(15);
        BigDecimal total = overview.totalValue().signum() == 0 ? BigDecimal.ONE : overview.totalValue();
        for (AssetPosition position : overview.positions().stream().filter(item -> item.currentValue().signum() != 0).limit(5).toList()) {
            Label symbol = new Label(position.asset().symbol().substring(0, Math.min(3, position.asset().symbol().length())));
            symbol.getStyleClass().add("asset-badge");
            symbol.setStyle("-fx-background-color: " + position.asset().type().color() + "22; -fx-text-fill: " + position.asset().type().color() + ";");
            Label name = new Label(position.asset().name());
            name.getStyleClass().add("row-title");
            Label detail = new Label(Formatters.decimal(position.quantity()) + " " + position.asset().symbol());
            detail.getStyleClass().add("row-detail");
            Label value = new Label(Formatters.money(position.currentValue()));
            value.getStyleClass().add("row-value");
            double progressValue = position.currentValue().divide(total, 6, java.math.RoundingMode.HALF_UP).doubleValue();
            ProgressBar progress = new ProgressBar(Math.max(0, Math.min(1, progressValue)));
            progress.setMaxWidth(Double.MAX_VALUE);
            VBox.setVgrow(progress, Priority.NEVER);
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox line = new HBox(12, symbol, new VBox(2, name, detail), spacer, value);
            line.setAlignment(Pos.CENTER_LEFT);
            rows.getChildren().add(new VBox(7, line, progress));
        }
        if (rows.getChildren().isEmpty()) rows.getChildren().add(UiComponents.emptyState("Henüz kasada varlık yok."));
        return UiComponents.sectionCard("Öne Çıkan Varlıklar", "Güncel değere göre ilk beş", rows);
    }

    private Node buildRecentTransactionsCard() {
        Map<UUID, FamilyMember> members = context.repository().findMembers().stream()
                .collect(Collectors.toMap(FamilyMember::id, Function.identity()));
        Map<UUID, Asset> assets = context.repository().findAssets().stream()
                .collect(Collectors.toMap(Asset::id, Function.identity()));
        VBox rows = new VBox(8);
        context.repository().findTransactions().stream().limit(5).forEach(transaction -> {
            FamilyMember member = members.get(transaction.memberId());
            Asset asset = assets.get(transaction.assetId());
            Label direction = new Label(transaction.type() == TransactionType.ADD ? "＋" : "−");
            direction.getStyleClass().add(transaction.type() == TransactionType.ADD ? "transaction-add" : "transaction-remove");
            Label title = new Label((member == null ? "—" : member.name()) + " · " + (asset == null ? "—" : asset.symbol()));
            title.getStyleClass().add("row-title");
            Label date = new Label(Formatters.date(transaction.transactionDate()));
            date.getStyleClass().add("row-detail");
            Label amount = new Label((transaction.type() == TransactionType.ADD ? "+" : "−") +
                    Formatters.money(transaction.quantity().multiply(transaction.unitPriceTry())));
            amount.getStyleClass().add(transaction.type() == TransactionType.ADD ? "positive-text" : "negative-text");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox row = new HBox(11, direction, new VBox(2, title, date), spacer, amount);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("compact-row");
            rows.getChildren().add(row);
        });
        if (rows.getChildren().isEmpty()) rows.getChildren().add(UiComponents.emptyState("Henüz kasa işlemi yok."));
        return UiComponents.sectionCard("Son Hareketler", "En yeni kasa kayıtları", rows);
    }

    private StringConverter<Number> compactAxisFormatter() {
        return new StringConverter<>() {
            @Override public String toString(Number value) {
                return Formatters.compactMoney(BigDecimal.valueOf(value.doubleValue())).replace(" ₺", "");
            }
            @Override public Number fromString(String string) { return 0; }
        };
    }
}
