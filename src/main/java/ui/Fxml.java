package ui;

import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

import java.io.IOException;
import java.net.URL;

public final class Fxml<C> {

    private final Parent root;
    private final C controller;

    private Fxml(Parent root, C controller) {
        this.root = root;
        this.controller = controller;
    }

    public static <C> Fxml<C> load(String name) {
        String resourcePath = "/ui/" + name + ".fxml";
        URL resource = Fxml.class.getResource(resourcePath);
        if (resource == null) {
            throw new IllegalStateException("Missing UI screen resource: " + resourcePath);
        }
        FXMLLoader loader = new FXMLLoader(resource);
        try {
            Parent root = loader.load();
            C controller = loader.getController();
            return new Fxml<C>(root, controller);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Cannot load screen " + name + ".fxml: " + UiKit.friendlyError(e), e);
        } catch (RuntimeException e) {
            throw new IllegalStateException(
                    "Cannot load screen " + name + ".fxml: " + UiKit.friendlyError(e), e);
        }
    }

    public Parent getRoot() {
        return root;
    }

    public C getController() {
        return controller;
    }
}
