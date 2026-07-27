package com.hanedan.app;

import com.hanedan.app.ui.MainView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.util.Objects;

public final class HanedanApplication extends Application {
    private AppContext context;

    @Override
    public void start(Stage stage) {
        context = new AppContext();
        MainView mainView = new MainView(context);
        Scene scene = new Scene(mainView, 1480, 900);
        scene.getStylesheets().add(Objects.requireNonNull(
                getClass().getResource("/css/hanedan.css")).toExternalForm());

        stage.setTitle("Hanedan · Aile Kasası");
        stage.setMinWidth(1180);
        stage.setMinHeight(760);
        stage.getIcons().add(new Image(Objects.requireNonNull(
                getClass().getResourceAsStream("/images/hanedan-vault.png"))));
        stage.setScene(scene);
        stage.show();
        mainView.startInitialQuoteRefresh();
    }

    @Override
    public void stop() {
        if (context != null) context.close();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
