module com.mycompany.tiendaropa {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;
    requires java.desktop;
    requires com.github.librepdf.openpdf;
    opens com.mycompany.tiendaropa to javafx.fxml, javafx.base;
    exports com.mycompany.tiendaropa;
}
