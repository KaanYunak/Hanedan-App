package com.hanedan.app.ui;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;

import java.util.Objects;

public final class DialogStyler {
    private DialogStyler() { }

    public static void apply(Dialog<?> dialog, Node owner) {
        apply(dialog, owner, null);
    }

    public static void apply(Dialog<?> dialog, Node owner, String confirmationText) {
        if (owner.getScene() != null && owner.getScene().getWindow() != null) {
            dialog.initOwner(owner.getScene().getWindow());
        }
        String stylesheet = Objects.requireNonNull(DialogStyler.class.getResource("/css/hanedan.css")).toExternalForm();
        if (!dialog.getDialogPane().getStylesheets().contains(stylesheet)) {
            dialog.getDialogPane().getStylesheets().add(stylesheet);
        }
        for (ButtonType type : dialog.getDialogPane().getButtonTypes()) {
            Button button = (Button) dialog.getDialogPane().lookupButton(type);
            if (type.getButtonData() == ButtonBar.ButtonData.CANCEL_CLOSE) button.setText("Vazgeç");
            if (confirmationText != null && type.getButtonData() == ButtonBar.ButtonData.OK_DONE) {
                button.setText(confirmationText);
                button.getStyleClass().add("primary-button");
            }
        }
    }
}
