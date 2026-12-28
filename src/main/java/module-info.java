module ru.itis.memory {
    requires javafx.controls;
    requires javafx.fxml;
    requires org.kordamp.bootstrapfx.core;

    opens ru.itis.memory to javafx.fxml;
    exports ru.itis.memory;
}