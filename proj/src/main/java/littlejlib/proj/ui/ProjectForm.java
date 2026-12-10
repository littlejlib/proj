package littlejlib.proj.ui;

import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import littlejlib.proj.prp.*;

import java.nio.file.Path;

/** The fields of {@link ProjectDialog}. Enter saves, Esc cancels, F4 picks an icon file. */
final class ProjectForm {

    final Path project;
    final ProjJson current;
    final TextField name = new TextField(), alias3 = new TextField(), alias4 = new TextField(),
            longName = new TextField(), icon = new TextField(),
            iconGithub = new TextField(), iconGdrive = new TextField(), iconUrl = new TextField();
    final ImageView preview = new ImageView();
    final Label ticket = new Label(), clash = new Label(), problem = new Label();
    final String example;
    final boolean fresh;   // no proj.json yet: all four names are required and nothing is on disk until OK

    ProjectForm(Path project) {
        this(project, false);
    }

    ProjectForm(Path project, boolean fresh) {
        this.project = project;
        this.fresh = fresh;
        this.current = fresh ? ProjNames.suggest(project) : ProjFile.ensure(project);
        this.example = exampleIndex(project);
        name.setText(current.name());
        alias3.setText(current.alias3() == null ? "" : current.alias3());
        alias4.setText(current.alias4() == null ? "" : current.alias4());
        longName.setText(current.longName() == null ? "" : current.longName());
        var spec = current.icon() == null ? new IconSpec() : current.icon();
        icon.setText(nz(spec.relpath()));
        iconGithub.setText(nz(spec.githubslug()));
        iconGdrive.setText(nz(spec.gdriveid()));
        iconUrl.setText(nz(spec.url()));
    }

    static String nz(String s) {
        return s == null ? "" : s;
    }

    /** A real PRP of this project, so the preview shows a number the user recognises. */
    static String exampleIndex(Path project) {
        try {
            return PrpCreator.list(PrpCreator.prpDirOf(project)).stream().map(PrpEntry::getIndex)
                    .max(String::compareTo).orElse("38");
        } catch (Exception e) {
            return "38";
        }
    }

    Dialog<ButtonType> dialog() {
        var dialog = new Dialog<ButtonType>();
        AppIcon.on(dialog);
        dialog.setTitle("Project");
        dialog.setHeaderText(fresh ? project + "\nName the project before its first PRP" : project.toString());
        dialog.getDialogPane().getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
        dialog.getDialogPane().setContent(content());
        dialog.getDialogPane().lookupButton(ButtonType.OK).addEventFilter(ActionEvent.ACTION, e -> {
            var errors = problems();
            problem.setText(errors.isEmpty() ? "" : errors.get(0));
            if (!errors.isEmpty()) e.consume();
        });
        Keys.noMnemonics(dialog.getDialogPane());
        dialog.setOnShown(e -> Platform.runLater(() -> {
            name.requestFocus();
            name.selectAll();
        }));
        dialog.getDialogPane().addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.F4) {
                choose();
                e.consume();
            }
        });
        return dialog;
    }

    Node content() {
        var choose = new Button("F4 Choose file");
        choose.setOnAction(e -> choose());
        preview.setFitWidth(32);
        preview.setFitHeight(32);
        name.setPrefColumnCount(18);
        alias3.setPrefColumnCount(6);
        alias4.setPrefColumnCount(6);
        longName.setPrefColumnCount(34);
        icon.setPrefColumnCount(34);
        icon.setPromptText("file relative to prp/proj.json, e.g. ../brand/logo.png");
        iconGithub.setPromptText("GitHub owner or owner/repo (its avatar)");
        iconGdrive.setPromptText("Google Drive file id of an image shared by link");
        iconUrl.setPromptText("https link straight to an image");
        for (var f : new TextField[] {iconGithub, iconGdrive, iconUrl}) f.setPrefColumnCount(34);

        var grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setPadding(new Insets(8, 0, 0, 0));
        var nameRow = new HBox(10, name, clash);
        nameRow.setAlignment(Pos.CENTER_LEFT);
        grid.addRow(0, new Label("Short name"), nameRow);
        grid.addRow(1, new Label("Alias, 3 symbols"), alias3);
        grid.addRow(2, new Label("Alias, 4 symbols"), alias4);
        grid.addRow(3, new Label("Long name"), longName);
        grid.addRow(4, new Label("Icon file"), new HBox(8, icon, choose, preview));
        grid.addRow(5, new Label("Icon GitHub"), iconGithub);
        grid.addRow(6, new Label("Icon Drive id"), iconGdrive);
        grid.addRow(7, new Label("Icon URL"), iconUrl);
        grid.addRow(8, new Label("uuid"), readOnly(current.uuid()));

        ticket.setStyle("-fx-text-fill: #666; -fx-font-size: 11;");
        clash.setStyle("-fx-text-fill: #C62828; -fx-font-size: 11;");
        problem.setStyle("-fx-text-fill: #C62828; -fx-font-size: 12;");
        var hints = new Label("Enter saves   -   Esc cancels   -   F4 picks an icon file");
        hints.setStyle("-fx-text-fill: #666; -fx-font-size: 11;");
        name.textProperty().addListener((o, a, b) -> refreshTicket());
        icon.textProperty().addListener((o, a, b) -> refreshPreview());
        refreshTicket();
        refreshPreview();

        var box = new VBox(10, grid, ticket, problem, hints);
        box.setAlignment(Pos.TOP_LEFT);
        return box;
    }

    static TextField readOnly(String text) {
        var f = new TextField(text);
        f.setEditable(false);
        f.setPrefColumnCount(34);
        return f;
    }

    void refreshTicket() {
        var key = TabName.cleanKey(name.getText());
        ticket.setText(key.isEmpty() ? "" : "PRP " + example + " reads " + key + "-" + example
                + ", and its terminal tab " + key + "-" + example + "-<task>");
        var owner = key.isEmpty() ? null : PrpSessions.keyOwner(key, project);
        clash.setText(owner == null ? "" : "also used by " + owner);
    }

    void refreshPreview() {
        var typed = icon.getText().strip();
        var shown = typed.isEmpty() || IconSpec.absolute(typed)
                ? ProjIcon.current(project, current) : ProjFile.file(project).getParent().resolve(typed).normalize();
        preview.setImage(shown != null && shown.toFile().isFile()
                ? new Image(shown.toUri().toString(), 32, 32, true, true) : null);
    }

    void choose() {
        var chooser = new FileChooser();
        chooser.setTitle("Icon for " + project.getFileName());
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.gif"));
        var file = chooser.showOpenDialog(icon.getScene().getWindow());
        if (file == null) return;
        var picked = file.toPath();
        // relpath is relative to prp/proj.json: a file outside the project cannot be named.
        var base = ProjFile.file(project).getParent();
        if (picked.startsWith(project)) icon.setText(base.relativize(picked).toString().replace('\\', '/'));
        else Toast.show("The icon file must be inside the project; use a GitHub, Drive or URL source instead");
    }

    ProjJson typed() {
        return new ProjJson().name(name.getText()).alias3(alias3.getText()).alias4(alias4.getText())
                .longName(longName.getText());
    }

    /** What stops OK: in a new project every name; in an existing one only a short name or alias that is wrong. */
    java.util.List<String> problems() {
        return ProjNames.check(typed(), k -> PrpSessions.keyOwner(k, project), fresh);
    }

    void save(Runnable afterChange) {
        if (!problems().isEmpty()) {
            Toast.show(problems().get(0));
            return;
        }
        var key = TabName.cleanKey(name.getText());
        var names = ProjNames.normalize(typed());
        var typedIcon = new IconSpec().relpath(icon.getText()).githubslug(iconGithub.getText())
                .gdriveid(iconGdrive.getText()).url(iconUrl.getText()).normalized();
        var iconChanged = !typedIcon.equals(current.icon() == null ? new IconSpec() : current.icon());
        ProjFile.update(project, p -> {
            p.name(key);
            p.alias3(names.alias3());
            p.alias4(names.alias4());
            p.longName(longName.getText().isBlank() ? null : longName.getText().strip());
            p.icon(typedIcon.empty() ? null : typedIcon);
        });
        Toast.show("PRPs of this project now read " + key + "-NN");
        if (afterChange != null) afterChange.run();
        if (iconChanged) refreshIconInBackground();
    }

    void refreshIconInBackground() {
        var t = new Thread(() -> ProjIcon.refresh(project, ProjFile.ensure(project), true), "proj-icon");
        t.setDaemon(true);
        t.start();
    }
}
