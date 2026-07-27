package com.hanedan.app.ui;

import com.hanedan.app.AppContext;
import com.hanedan.app.domain.AssetSnapshot;
import com.hanedan.app.domain.AssetType;
import com.hanedan.app.domain.PortfolioSnapshot;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class HistoryView extends VBox {
    private final AppContext context;
    private final LineChart<String, Number> assetChart;
    private final DateTimeFormatter monthFormat = DateTimeFormatter.ofPattern("MMM yy", Formatters.TR);

    public HistoryView(AppContext context) {
        this.context = context;
        setSpacing(24);
        getChildren().add(UiComponents.pageHeader("Analiz", "Geçmiş ve büyüme",
                "Kasanın toplam seyrini ve her varlık sınıfının zaman içindeki değişimini karşılaştır."));

        Node totalChart = buildTotalGrowth();
        assetChart = createLineChart();
        Node assetCard = buildAssetGrowth();
        GridPane charts = new GridPane();
        charts.setHgap(18);
        ColumnConstraints left = new ColumnConstraints(); left.setPercentWidth(58);
        ColumnConstraints right = new ColumnConstraints(); right.setPercentWidth(42);
        charts.getColumnConstraints().addAll(left, right);
        charts.add(totalChart, 0, 0);
        charts.add(assetCard, 1, 0);
        getChildren().addAll(charts, buildHistoryTable());
    }

    private Node buildTotalGrowth() {
        LineChart<String, Number> chart = createLineChart();
        XYChart.Series<String, Number> total = new XYChart.Series<>();
        total.setName("Kasa Değeri");
        XYChart.Series<String, Number> net = new XYChart.Series<>();
        net.setName("Net Katkı");
        for (PortfolioSnapshot snapshot : context.portfolioService().history()) {
            String label = monthFormat.format(snapshot.date());
            total.getData().add(new XYChart.Data<>(label, snapshot.totalValue()));
            net.getData().add(new XYChart.Data<>(label, snapshot.netContribution()));
        }
        chart.getData().addAll(total, net);
        VBox card = UiComponents.sectionCard("Toplam Kasa Eğrisi", "Katkı ve güncel değerin zaman içindeki ayrışması", chart);
        card.setMinHeight(430);
        return card;
    }

    private Node buildAssetGrowth() {
        ComboBox<AssetType> filter = new ComboBox<>(FXCollections.observableArrayList(AssetType.values()));
        filter.setValue(AssetType.STOCK);
        filter.valueProperty().addListener((observable, oldValue, newValue) -> fillAssetChart(newValue));
        fillAssetChart(filter.getValue());

        Label title = new Label("Varlık Bazında Büyüme");
        title.getStyleClass().add("section-title");
        Label subtitle = new Label("Tek bir varlık sınıfını aylara göre izle");
        subtitle.getStyleClass().add("section-subtitle");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(12, new VBox(3, title, subtitle), spacer, filter);
        header.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(16, header, assetChart);
        card.getStyleClass().add("surface-card");
        card.setPadding(new Insets(22));
        card.setMinHeight(430);
        return card;
    }

    private void fillAssetChart(AssetType type) {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName(type.label());
        for (AssetSnapshot snapshot : context.portfolioService().assetHistory(type)) {
            series.getData().add(new XYChart.Data<>(monthFormat.format(snapshot.date()), snapshot.totalValue()));
        }
        assetChart.getData().setAll(series);
    }

    private Node buildHistoryTable() {
        TableView<PortfolioSnapshot> table = new TableView<>();
        table.getStyleClass().add("data-table");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPrefHeight(340);
        List<PortfolioSnapshot> snapshots = context.portfolioService().history();
        List<PortfolioSnapshot> newestFirst = new ArrayList<>(snapshots);
        Collections.reverse(newestFirst);
        table.setItems(FXCollections.observableArrayList(newestFirst));
        TableColumn<PortfolioSnapshot, String> date = new TableColumn<>("DÖNEM");
        date.setCellValueFactory(cell -> new ReadOnlyStringWrapper(Formatters.date(cell.getValue().date())));
        TableColumn<PortfolioSnapshot, String> total = new TableColumn<>("KASA DEĞERİ");
        total.setCellValueFactory(cell -> new ReadOnlyStringWrapper(Formatters.money(cell.getValue().totalValue())));
        TableColumn<PortfolioSnapshot, String> contribution = new TableColumn<>("NET KATKI");
        contribution.setCellValueFactory(cell -> new ReadOnlyStringWrapper(Formatters.money(cell.getValue().netContribution())));
        TableColumn<PortfolioSnapshot, String> gain = new TableColumn<>("PİYASA ETKİSİ");
        gain.setCellValueFactory(cell -> new ReadOnlyStringWrapper(Formatters.money(
                cell.getValue().totalValue().subtract(cell.getValue().netContribution()))));
        TableColumn<PortfolioSnapshot, String> change = new TableColumn<>("ÖNCEKİ DÖNEME GÖRE");
        change.setCellValueFactory(cell -> {
            int index = snapshots.indexOf(cell.getValue());
            if (index <= 0) return new ReadOnlyStringWrapper("Başlangıç");
            BigDecimal previous = snapshots.get(index - 1).totalValue();
            BigDecimal delta = cell.getValue().totalValue().subtract(previous);
            return new ReadOnlyStringWrapper((delta.signum() >= 0 ? "+" : "") + Formatters.money(delta));
        });
        table.getColumns().addAll(date, total, contribution, gain, change);
        return UiComponents.sectionCard("Aylık Kasa Tablosu", "Kaydedilmiş tüm dönem görüntüleri", table);
    }

    private LineChart<String, Number> createLineChart() {
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        yAxis.setForceZeroInRange(false);
        yAxis.setTickLabelFormatter(new StringConverter<>() {
            @Override public String toString(Number value) {
                return Formatters.compactMoney(BigDecimal.valueOf(value.doubleValue())).replace(" ₺", "");
            }
            @Override public Number fromString(String string) { return 0; }
        });
        LineChart<String, Number> chart = new LineChart<>(xAxis, yAxis);
        chart.setAnimated(false);
        chart.setCreateSymbols(true);
        chart.setLegendVisible(true);
        chart.setPrefHeight(340);
        chart.getStyleClass().add("growth-chart");
        return chart;
    }
}
