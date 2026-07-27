package com.hanedan.app.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;

public final class UiComponents {
    private UiComponents() { }

    public static VBox pageHeader(String eyebrow, String title, String description) {
        Label eyebrowLabel = new Label(eyebrow.toUpperCase(Formatters.TR));
        eyebrowLabel.getStyleClass().add("eyebrow");
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("page-title");
        Label descriptionLabel = new Label(description);
        descriptionLabel.getStyleClass().add("page-description");
        descriptionLabel.setWrapText(true);
        return new VBox(5, eyebrowLabel, titleLabel, descriptionLabel);
    }

    public static VBox metricCard(String icon, String label, BigDecimal value, String detail, String tone) {
        Label iconLabel = new Label(icon);
        iconLabel.getStyleClass().addAll("metric-icon", "tone-" + tone);
        Label labelNode = new Label(label);
        labelNode.getStyleClass().add("metric-label");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox top = new HBox(10, labelNode, spacer, iconLabel);
        top.setAlignment(Pos.CENTER_LEFT);

        Label valueNode = new Label(Formatters.compactMoney(value));
        valueNode.getStyleClass().add("metric-value");
        Label detailNode = new Label(detail);
        detailNode.getStyleClass().addAll("metric-detail", "text-" + tone);
        VBox card = new VBox(13, top, valueNode, detailNode);
        card.getStyleClass().addAll("surface-card", "metric-card");
        card.setPadding(new Insets(20));
        HBox.setHgrow(card, Priority.ALWAYS);
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    public static VBox sectionCard(String title, String subtitle, Node content) {
        Label titleNode = new Label(title);
        titleNode.getStyleClass().add("section-title");
        Label subtitleNode = new Label(subtitle);
        subtitleNode.getStyleClass().add("section-subtitle");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(12, new VBox(3, titleNode, subtitleNode), spacer);
        header.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(18, header, content);
        card.getStyleClass().add("surface-card");
        card.setPadding(new Insets(22));
        return card;
    }

    public static Button primaryButton(String text) {
        Button button = new Button(text);
        button.getStyleClass().add("primary-button");
        return button;
    }

    public static Button secondaryButton(String text) {
        Button button = new Button(text);
        button.getStyleClass().add("secondary-button");
        return button;
    }

    public static Label emptyState(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("empty-state");
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setAlignment(Pos.CENTER);
        label.setPadding(new Insets(45));
        return label;
    }
}
