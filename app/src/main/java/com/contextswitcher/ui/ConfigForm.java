package com.contextswitcher.ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import atlantafx.base.theme.Styles;

import com.contextswitcher.config.Browser;
import com.contextswitcher.tasks.Frontmatter;
import com.contextswitcher.tasks.FrontmatterCatalog;
import com.contextswitcher.tasks.FrontmatterCatalog.Field;
import com.contextswitcher.tasks.OneNoteLink;
import com.contextswitcher.tasks.Task;
import com.contextswitcher.tasks.TaskFileParser;
import com.contextswitcher.tasks.TaskTags;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import org.jspecify.annotations.Nullable;

import tools.maran.svg.materialdesign.MDIInterface;
import tools.maran.svg.materialdesign.MDITechnology;
import tools.maran.svgnode.SvgNode;

/// The configuration form's generation and write-back, for [ConfigFormPane]:
/// the frontmatter of the open task or category file as a generated key/value
/// form, so the fields are picked and filled instead of hand-written as YAML.
///
/// The form is generated from [FrontmatterCatalog] (one control per known key,
/// grouped by section), and the file text stays the source of truth: on apply
/// only the keys the user actually changed are patched back into it
/// ([Frontmatter#set]), so comments, key order, machine-suffixed variants and
/// keys the app does not know about survive an edit.
// [impl->dsn~task-field-form~10]
final class ConfigForm {

    private final List<Field> fields;
    /// One control per catalog field, keyed by the field's key.
    private final Map<String, Region> controls;
    /// The names a desktop field suggests; replaced by its refresh button.
    private List<String> desktops;
    /// Re-reads the desktop names; completes on the FX thread.
    private final Supplier<CompletableFuture<List<String>>> refreshDesktops;
    /// Opens a desktop field's suggestions; a no-op without such a field.
    private Runnable showDesktops = () -> { };
    /// What the `browser.urls` field does; null: plain text rows, as any list.
    private final @Nullable BrowserUrlActions urlActions;
    /// Saves the form right away, for a change that takes no focus with it.
    private final Runnable save;
    /// The text fields' seeds, by key: a one-line field deletes the line
    /// breaks of a multi-line value, and an unchanged field writes the seed
    /// back instead of that glued copy ([TaskFileParser#keepLineBreaks]).
    // [impl->dsn~task-title-line-breaks~1]
    private final Map<String, String> stringSeeds = new LinkedHashMap<>();
    /// Every field's start value ([#seeds]), which decides whether a section
    /// is in use.
    private Map<String, Object> seeds = Map.of();
    /// The top-level keys of the file's frontmatter, machine variants
    /// (`folders-<host>`) included.
    private Set<String> fileKeys = Set.of();
    /// Expanded state per section title, kept across rebuilds by the pane;
    /// null renders the form flat, a header per catalog section.
    private @Nullable Map<String, Boolean> sectionsExpanded;

    /// The form for `fields`, its controls seeded from `content`'s frontmatter;
    /// `hosts` are the destinations a host field offers, `desktops` the names
    /// a desktop field suggests, and `refreshDesktops` reads those again for
    /// the field's refresh button; `urlActions` is what the browser URLs do and
    /// `save` writes the form at once.
    ConfigForm(List<Field> fields, String content, List<String> hosts, List<String> desktops,
            Supplier<CompletableFuture<List<String>>> refreshDesktops,
            @Nullable BrowserUrlActions urlActions, Runnable save) {
        this(fields, content, hosts, desktops, refreshDesktops, urlActions, save, List.of());
    }

    /// As above; `categoryFolders` are the folders a task without its own
    /// opens, shown as the empty *Local directories* field's hint.
    ConfigForm(List<Field> fields, String content, List<String> hosts, List<String> desktops,
            Supplier<CompletableFuture<List<String>>> refreshDesktops,
            @Nullable BrowserUrlActions urlActions, Runnable save, List<String> categoryFolders) {
        this.fields = List.copyOf(fields);
        this.desktops = List.copyOf(desktops);
        this.refreshDesktops = refreshDesktops;
        this.urlActions = urlActions;
        this.save = save;
        this.controls = buildControls(content, hosts);
        if (!categoryFolders.isEmpty() && controls.get("directories") instanceof ListFieldEditor folders) {
            folders.setPrompt(String.join(", ", categoryFolders) + "  (from the category)");
        }
        // [impl->dsn~local-terminal-focus~8]
        if (controls.get("terminal.directory") instanceof TextField terminalFolder) {
            List<String> own = controls.get("directories") instanceof ListFieldEditor folders ? folders.values().stream().filter(v -> !v.isBlank()).toList() : List.of();
            String first = !own.isEmpty() ? own.getFirst() + "  (first local directory)"
                    : !categoryFolders.isEmpty() ? categoryFolders.getFirst() + "  (first local directory of the category)"
                    : null;
            terminalFolder.setPromptText(first);
        }
    }

    /// One control per catalog field, seeded from the file's frontmatter and
    /// keyed by the field's key.
    private Map<String, Region> buildControls(String content, List<String> hosts) {
        Map<String, Object> seeds = seeds(fields, content);
        this.seeds = seeds;
        this.fileKeys = Frontmatter.parse(content).keySet();
        Map<String, Region> controls = new LinkedHashMap<>();
        for (Field field : fields) {
            Object seed = seeds.get(field.key());
            Region control = switch (field.type()) {
                case STRING -> {
                    if (seed instanceof String text) {
                        stringSeeds.put(field.key(), text);
                    }
                    yield new TextField((String) seed);
                }
                case DESKTOP -> {
                    TextField text = new TextField((String) seed);
                    showDesktops = Suggestions.install(text, () -> desktops);
                    yield text;
                }
                case BOOLEAN -> {
                    CheckBox box = new CheckBox();
                    box.setSelected((Boolean) seed);
                    yield box;
                }
                case ENUM -> {
                    ComboBox<String> combo =
                            new ComboBox<>(FXCollections.observableArrayList(field.choices()));
                    combo.getStyleClass().add(Styles.SMALL);
                    combo.setValue((String) seed);
                    yield combo;
                }
                // [impl->dsn~browser-url-links~1]
                case LIST -> {
                    ListFieldEditor editor = new ListFieldEditor(asStringList(seed),
                            field.key().equals("browser.urls") ? urlActions : null,
                            field.key().equals("directories"));
                    editor.setOnReordered(save);
                    if (urlActions != null) {
                        editor.setOnOpenFolder(urlActions::openFolder);
                    }
                    yield editor;
                }
                // [impl->dsn~host-table~1]
                case HOST -> {
                    ComboBox<String> combo = new ComboBox<>(FXCollections.observableArrayList(hosts));
                    combo.setEditable(true);
                    combo.getStyleClass().add(Styles.SMALL);
                    combo.setMaxWidth(Double.MAX_VALUE);
                    combo.getEditor().setText((String) seed);
                    yield combo;
                }
            };
            control.setId(field.controlId());
            controls.put(field.key(), control);
        }
        return controls;
    }

    /// Every field's start value, read out of `content`'s frontmatter: a
    /// [String] for a text field or drop-down, a [Boolean] for a checkbox, a
    /// list of lines for a list field. The pure half of [#buildControls] — and
    /// the counterpart of [#merge], which takes the same shapes back.
    static Map<String, Object> seeds(List<Field> fields, String content) {
        Map<String, Object> data = Frontmatter.parse(content);
        Map<String, Object> seeds = new LinkedHashMap<>();
        for (Field field : fields) {
            seeds.put(field.key(), switch (field.type()) {
                case STRING, HOST, DESKTOP -> stringSeed(data, field.key());
                case BOOLEAN -> booleanSeed(data, field.key());
                case ENUM -> {
                    String value = stringSeed(data, field.key());
                    yield field.choices().contains(value) ? value : field.choices().getFirst();
                }
                case LIST -> listSeed(data, field.key());
            });
        }
        return seeds;
    }

    @SuppressWarnings("unchecked")
    private static List<String> asStringList(Object seed) {
        return (List<String>) seed;
    }

    /// The form: a header per catalog section, then one row per field. A form
    /// of a single section (a task's switch actions) goes without the header:
    /// its pane's tab already names it.
    Node render() {
        if (sectionsExpanded != null) {
            return renderSections(sectionsExpanded);
        }
        VBox root = new VBox(2);
        root.setPadding(new Insets(6, 10, 6, 10));
        boolean headers = fields.stream().map(Field::group).distinct().count() > 1;
        String group = null;
        for (Field field : fields) {
            if (headers && !field.group().equals(group)) {
                group = field.group();
                root.getChildren().add(FieldForm.section(group, root.getChildren().isEmpty()));
            }
            root.getChildren().add(row(field));
        }
        return root;
    }

    /// Renders the form as one collapsible section per switch action
    /// ([FrontmatterCatalog#switchActionSection]) instead of a flat list:
    /// a section in use starts expanded, an unused one collapsed, and a
    /// section the user opened or closed stays so (`expanded`, keyed by title).
    // [impl->dsn~switch-action-sections~1]
    void collapsible(Map<String, Boolean> expanded) {
        this.sectionsExpanded = expanded;
    }

    private Node renderSections(Map<String, Boolean> expanded) {
        VBox root = new VBox(4);
        root.setPadding(new Insets(6, 10, 6, 10));
        Map<String, List<Field>> sections = new LinkedHashMap<>();
        for (Field field : fields) {
            sections.computeIfAbsent(FrontmatterCatalog.switchActionSection(field.key()),
                    title -> new ArrayList<>()).add(field);
        }
        sections.forEach((title, members) -> {
            VBox body = new VBox(2);
            for (Field field : members) {
                Node row = row(field);
                // A lone field named like its section needs no caption of its own.
                if (members.size() == 1 && field.label().equals(title) && row instanceof VBox box
                        && !box.getChildren().isEmpty() && box.getChildren().getFirst() instanceof Label) {
                    box.getChildren().removeFirst();
                }
                body.getChildren().add(row);
            }
            String state = inUse(members);
            TitledPane section = new TitledPane(state.isEmpty() ? title : title + "  ·  " + state, body);
            section.setId("section-" + title.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-"));
            section.setAnimated(false);
            section.setExpanded(expanded.getOrDefault(title, !state.isEmpty()));
            section.expandedProperty().addListener((obs, was, now) -> expanded.put(title, now));
            root.getChildren().add(section);
        });
        return root;
    }

    /// How a section is in use, for its title: the number of entries of a
    /// list, `on` for a ticked action, `set` for a filled field or a
    /// machine-scoped variant (`folders-<host>`, which the form does not
    /// show); empty when unused.
    private String inUse(List<Field> members) {
        for (Field field : members) {
            Object seed = seeds.get(field.key());
            if (seed instanceof List<?> list && !list.isEmpty()) {
                return list.size() == 1 ? "1 entry" : list.size() + " entries";
            }
            if (Boolean.TRUE.equals(seed)) {
                return "on";
            }
            if (seed instanceof String text && !text.isBlank() && field.type() != FrontmatterCatalog.Type.ENUM) {
                return "set";
            }
        }
        for (Field field : members) {
            String top = field.parent() == null ? field.key() : field.parent();
            if (fileKeys.stream().anyMatch(key -> key.startsWith(top + "-")
                    || top.equals("directories") && key.startsWith("folders-"))) {
                return "set for a machine";
            }
        }
        return "";
    }

    /// One field's row, its control in place.
    private Node row(Field field) {
        Region control = controls.get(field.key());
        // A text field's buttons stand in a list row's columns — go to, copy,
        // browse, trash can (`ListFieldEditor`) — with invisible stand-ins
        // where it has none, so the icons of one pane line up.
        Node row = switch (field.type()) {
            case DESKTOP -> FieldForm.row(field.label(), field.help(), control,
                    desktopRefresh(control), copyButton(control), placeholder(16), placeholder(14));
            case STRING, HOST -> FieldForm.row(field.label(), field.help(), control,
                    goTo(field, control), copyButton(control), placeholder(16), placeholder(14));
            case LIST -> urlActions != null && field.key().equals("browser.urls")
                    ? FieldForm.rowWithCaptionActions(field.label(), field.help(), control,
                            urlButtons((ListFieldEditor) control, urlActions))
                    : FieldForm.row(field.label(), field.help(), control);
            default -> FieldForm.row(field.label(), field.help(), control);
        };
        // A section's settings show only while its checkbox (`terminal`, `intellij`) is ticked:
        // unticking drops them from the file anyway.
        if (field.parent() != null && controls.get(field.parent()) instanceof CheckBox section) {
            row.visibleProperty().bind(section.selectedProperty());
            row.managedProperty().bind(section.selectedProperty());
        }
        return row;
    }

    /// Highlights the `browser.urls` entry of the browser's tab in view (null:
    /// none known).
    // [impl->dsn~browser-url-links~1]
    void showBrowserTab(@Nullable String tabUrl) {
        if (controls.get("browser.urls") instanceof ListFieldEditor urls) {
            urls.highlight(tabUrl);
        }
    }

    /// The buttons on the *Browser URLs* caption: the task's browser window, and
    /// the list taking over the browser's tab order. Each is disabled for its
    /// round-trip.
    private Node[] urlButtons(ListFieldEditor editor, BrowserUrlActions actions) {
        Button sync = captionButton(editor.getId() + "-sync", MDIInterface.SYNC,
                "Sync order — arrange this list the way the tabs stand in the browser");
        sync.setOnAction(event -> {
            sync.setDisable(true);
            List<String> lines = editor.values().stream().filter(line -> !line.isBlank()).toList();
            actions.inTabOrder(lines, ordered -> {
                sync.setDisable(false);
                if (!ordered.equals(lines)) {
                    editor.setValues(ordered);
                    save.run();
                }
            });
        });
        if (!actions.hasTabGroup()) {
            return new Node[] {sync};
        }
        Button window = captionButton(editor.getId() + "-window", MDIInterface.DOCK_WINDOW,
                "Open new browser window with a group containing all the tabs "
                        + "— or bring it to the front if it exists");
        window.setOnAction(event -> {
            window.setDisable(true);
            actions.openWindow(editor.values().stream().filter(line -> !line.isBlank()).toList(),
                    () -> window.setDisable(false));
        });
        return new Node[] {window, sync};
    }

    /// An icon-only button of the form, 16px, taking no focus: leaving the
    /// form saves it.
    static Button iconButton(String svgPath, String tooltip) {
        Button button = new Button(null, new SvgNode(svgPath, 16));
        button.getStyleClass().addAll(Styles.BUTTON_ICON, Styles.FLAT, Styles.SMALL);
        button.setFocusTraversable(false);
        button.setTooltip(new Tooltip(tooltip));
        return button;
    }

    /// An invisible button holding the place of a missing one.
    private static Button placeholder(int size) {
        Button button = new Button(null, new SvgNode(MDIInterface.TRASH_CAN_OUTLINE.path(), size));
        button.getStyleClass().addAll(Styles.BUTTON_ICON, Styles.FLAT, Styles.SMALL);
        button.setVisible(false);
        return button;
    }

    /// The go-to button: does what a switch does with the field's value.
    // [impl->dsn~task-field-form~10]
    static Button goToButton(Region field, String tooltip) {
        Button button = iconButton(MDIInterface.ARROW_RIGHT_CIRCLE_OUTLINE.path(), tooltip);
        if (field.getId() != null) {
            button.setId(field.getId() + "-go");
        }
        return button;
    }

    /// A link field's (`note`, `chat`) go-to button opening it as a switch
    /// does, a local directory field's (`claude.cwd`, `terminal.directory`)
    /// opening it in the file manager like a *Local directories* entry; a
    /// placeholder for any other field.
    private Button goTo(Field field, Region control) {
        boolean link = field.key().equals("note") || field.key().equals("chat");
        boolean directory = field.key().equals("claude.cwd") || field.key().equals("terminal.directory");
        if (urlActions == null || !(link || directory) || !(control instanceof TextField text)) {
            return placeholder(16);
        }
        Button button = goToButton(control, link ? "Open, as a switch does" : "Open this directory in the file manager");
        button.setOnAction(event -> {
            String value = text.getText().strip();
            if (value.isEmpty()) {
                return;
            }
            if (link) {
                // Both lines of OneNote's *Copy Link to Page* glued together
                // open the desktop link, as a switch does.
                urlActions.openLink(Objects.requireNonNull(OneNoteLink.preferDesktop(value)));
            } else {
                button.setDisable(true);
                urlActions.openFolder(value, () -> button.setDisable(false));
            }
        });
        return button;
    }

    private static Button captionButton(String id, MDIInterface icon, String tooltip) {
        Button button = new Button(null, new SvgNode(icon.path(), 16));
        button.getStyleClass().addAll(Styles.BUTTON_ICON, Styles.FLAT, Styles.SMALL);
        // A click must not pull the focus: leaving the form saves it.
        button.setFocusTraversable(false);
        button.setId(id);
        button.setTooltip(new Tooltip(tooltip));
        return button;
    }

    /// The desktop field's refresh button: reads the desktop names again — a
    /// desktop created or renamed since the form was built — and opens the
    /// suggestions with them. Disabled for the round-trip.
    /// Copies the field's text to the clipboard — a session id or a path is
    /// wanted elsewhere more often than it is edited.
    // [impl->dsn~task-field-form~10]
    static Button copyButton(Region field) {
        Button copy = iconButton(MDITechnology.CONTENT_COPY.path(), "Copy");
        if (field.getId() != null) {
            copy.setId(field.getId() + "-copy");
        }
        copy.setOnAction(event -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(field instanceof ComboBox<?> combo
                    ? combo.getEditor().getText()
                    : ((TextField) field).getText());
            Clipboard.getSystemClipboard().setContent(content);
        });
        return copy;
    }

    private Button desktopRefresh(Region field) {
        Button refresh = new Button(null, new SvgNode(MDIInterface.RELOAD.path(), 16));
        refresh.getStyleClass().addAll(Styles.BUTTON_ICON, Styles.FLAT, Styles.SMALL);
        refresh.setId(field.getId() + "-refresh");
        refresh.setTooltip(new Tooltip("Refresh — read this machine's virtual desktops again"));
        refresh.setOnAction(event -> {
            refresh.setDisable(true);
            refreshDesktops.get().whenComplete((names, error) -> {
                if (names != null) {
                    desktops = List.copyOf(names);
                }
                refresh.setDisable(false);
                field.requestFocus();
                showDesktops.run();
            });
        });
        return refresh;
    }

    // --- seeding -----------------------------------------------------------

    private static String stringSeed(Map<String, Object> data, String key) {
        // `desktop:` comes as the plain name or as {name, completeControl}.
        Object value = key.equals("desktop") && data.get("desktop") instanceof Map<?, ?> nested
                ? nested.get("name")
                : key.equals("terminal.directory") && Frontmatter.get(data, key) == null
                ? Frontmatter.get(data, "terminal.folder")
                : Frontmatter.get(data, key);
        return value == null ? "" : String.valueOf(value);
    }

    private static boolean booleanSeed(Map<String, Object> data, String key) {
        return switch (key) {
            // The bare `intellij:` key already enables the action — its mere
            // presence is the checkbox, the path below it is optional.
            case "intellij" -> data.containsKey("intellij");
            // [impl->dsn~local-terminal-focus~8]
            case "terminal" -> data.containsKey("terminal");
            case "completeControl" -> data.get("desktop") instanceof Map<?, ?> nested
                    && Boolean.parseBoolean(String.valueOf(nested.get("completeControl")));
            default -> Boolean.parseBoolean(String.valueOf(Frontmatter.get(data, key)));
        };
    }

    private static List<String> listSeed(Map<String, Object> data, String key) {
        return switch (key) {
            case "tags" -> TaskTags.parse(data.get("tags"));
            case "directories" -> folders(data);
            case "browser.urls" -> urlLines(data);
            default -> stringList(Frontmatter.get(data, key));
        };
    }

    /// The local directories as the parser reads them: the `directories`
    /// list, else the single `directory:` scalar a local category seeds, else
    /// their old spellings `folders`/`folder`.
    // [impl->dsn~explorer-folder-focus~5]
    // [impl->dsn~directory-keys~1]
    private static List<String> folders(Map<String, Object> data) {
        for (String key : DIRECTORY_KEYS) {
            if (data.get(key) != null) {
                return stringList(data.get(key));
            }
        }
        return List.of();
    }

    /// Every spelling of the local directories, the current list first.
    private static final List<String> DIRECTORY_KEYS = List.of("directories", "directory", "folders", "folder");

    /// `browser.urls` as editable lines: the address, and — for an entry that
    /// carries one — its title after the separator.
    // [impl->dsn~browser-url-title~1]
    private static List<String> urlLines(Map<String, Object> data) {
        if (!(Frontmatter.get(data, "browser.urls") instanceof List<?> urls)) {
            return List.of();
        }
        List<String> lines = new ArrayList<>();
        for (Object entry : urls) {
            if (entry instanceof Map<?, ?> map) {
                Object url = map.get("url");
                Object title = map.get("title");
                Object pinned = map.get("browser");
                // [impl->dsn~browser-url-pinned-browser~1]
                lines.add((pinned == null ? "" : "[" + pinned + "] ")
                        + (title == null ? String.valueOf(url) : url + FrontmatterCatalog.URL_TITLE_SEPARATOR + title));
            } else if (entry != null) {
                lines.add(String.valueOf(entry));
            }
        }
        return lines;
    }

    private static List<String> stringList(@Nullable Object value) {
        if (value instanceof List<?> list) {
            return list.stream().filter(Objects::nonNull).map(String::valueOf)
                    .filter(item -> !item.isBlank()).toList();
        }
        return value == null || String.valueOf(value).isBlank()
                ? List.of()
                : List.of(String.valueOf(value));
    }

    // --- writing back ------------------------------------------------------

    /// Reads the controls and patches the result back into `content` — see
    /// [#merge]. Every field is optional: a blank title drops the key, and
    /// the task then shows its id.
    String mergeInto(String content) {
        Map<String, @Nullable Object> values = new LinkedHashMap<>();
        for (Field field : fields) {
            Object value = read(field, controls.get(field.key()));
            if (value instanceof String text) {
                value = TaskFileParser.keepLineBreaks(text, stringSeeds.get(field.key()));
            }
            values.put(field.key(), value);
        }
        return merge(content, fields, values);
    }

    /// Patches every changed field back into `content`, leaving untouched keys,
    /// comments and unknown keys exactly as they were. `values` holds one entry
    /// per field — the shapes [#seeds] hands out, null for an unset field.
    static String merge(String content, List<Field> fields,
            Map<String, @Nullable Object> values) {
        Map<String, Object> data = Frontmatter.parse(content);
        // A field whose key is also some other field's parent is that section's
        // on/off switch (`intellij:`), not a value of its own.
        Set<String> sections = fields.stream().map(Field::parent).filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));

        Map<String, @Nullable Object> desired = new LinkedHashMap<>();
        Map<String, Map<String, Object>> children = new LinkedHashMap<>();
        Map<String, Boolean> enabled = new LinkedHashMap<>();
        for (Field field : fields) {
            Object value = normalize(field, values.get(field.key()));
            if (sections.contains(field.key())) {
                enabled.put(field.key(), value != null);
            } else if (field.parent() != null) {
                // Seeded from the current section, so children the form does
                // not show (claude.workspace, intellij.ide) survive.
                Map<String, Object> section = children.computeIfAbsent(field.parent(),
                        parent -> currentSection(data, parent));
                // The old spelling goes once the form writes the section.
                // [impl->dsn~directory-keys~1]
                if (field.key().equals("terminal.directory")) {
                    section.remove("folder");
                }
                if (value == null) {
                    section.remove(field.child());
                } else {
                    section.put(field.child(), value);
                }
            } else {
                desired.put(field.key(), value);
            }
        }
        for (String parent : sections) {
            Map<String, Object> section =
                    children.computeIfAbsent(parent, key -> currentSection(data, key));
            // An enabled section with no children stays as the bare `{}` form
            // the parser reads as "configured, all defaults".
            desired.put(parent, enabled.getOrDefault(parent, !section.isEmpty()) ? section : null);
        }
        applyDesktopForm(desired);

        String out = content;
        boolean foldersChanged = false;
        for (Map.Entry<String, @Nullable Object> entry : desired.entrySet()) {
            if (Objects.equals(entry.getValue(), currentValue(data, entry.getKey()))) {
                continue;
            }
            out = Frontmatter.set(out, entry.getKey(), entry.getValue());
            foldersChanged |= entry.getKey().equals("directories");
        }
        // The `directories` list subsumes the single `directory:` a local
        // category seeds and the old `folders`/`folder` spellings — writing
        // the one must not leave the others behind, or the file would name
        // two sets of directories.
        // [impl->dsn~directory-keys~1]
        if (foldersChanged) {
            for (String old : DIRECTORY_KEYS.subList(1, DIRECTORY_KEYS.size())) {
                if (data.containsKey(old)) {
                    out = Frontmatter.set(out, old, null);
                }
            }
        }
        return out;
    }

    /// `desktop:` is written as the plain name, or as the nested
    /// `{name, completeControl}` form when the desktop is cleared on suspend —
    /// the two shapes the parser reads. The checkbox is not a key of its own.
    // [impl->dsn~complete-control-desktop~1]
    private static void applyDesktopForm(Map<String, @Nullable Object> desired) {
        if (!desired.containsKey("completeControl")) {
            return;
        }
        boolean completeControl = desired.remove("completeControl") != null;
        Object name = desired.get("desktop");
        if (name == null || !completeControl) {
            return;
        }
        Map<String, Object> nested = new LinkedHashMap<>();
        nested.put("name", name);
        nested.put("completeControl", true);
        desired.put("desktop", nested);
    }

    /// The value of `key` as the file currently holds it, normalized the way
    /// the form writes it — so a `tags: a, b` string, a `folder:` scalar or a
    /// quoted `pinned: "true"` does not read as a change and get rewritten.
    private static @Nullable Object currentValue(Map<String, Object> data, String key) {
        return switch (key) {
            case "tags" -> nullIfEmpty(TaskTags.parse(data.get("tags")));
            case "directories" -> nullIfEmpty(folders(data));
            case "pinned", "autoDelete" -> Boolean.parseBoolean(String.valueOf(data.get(key)))
                    ? Boolean.TRUE
                    : null;
            default -> data.get(key);
        };
    }

    private static Map<String, Object> currentSection(Map<String, Object> data, String key) {
        Map<String, Object> section = new LinkedHashMap<>();
        if (data.get(key) instanceof Map<?, ?> current) {
            current.forEach((child, value) -> section.put(String.valueOf(child), value));
        }
        return section;
    }

    /// The control's value in the shape [#seeds] hands out.
    private static Object read(Field field, Region control) {
        return switch (field.type()) {
            case STRING, DESKTOP -> ((TextField) control).getText();
            case BOOLEAN -> ((CheckBox) control).isSelected();
            case ENUM -> ((ComboBox<?>) control).getValue();
            case LIST -> ((ListFieldEditor) control).values();
            // The editor's text, not the value: a typed destination is the
            // value only once committed, and Apply must not lose it.
            case HOST -> ((ComboBox<?>) control).getEditor().getText();
        };
    }

    /// A field's value as it is written, or null when the field is unset — a
    /// blank text, an unticked box, an empty list. The list fields drop blank
    /// lines, and the URL lines become `browser.urls` entries.
    private static @Nullable Object normalize(Field field, @Nullable Object value) {
        if (value == null) {
            return null;
        }
        return switch (field.type()) {
            case STRING, ENUM, HOST, DESKTOP -> nullIfBlank(String.valueOf(value));
            case BOOLEAN -> Boolean.TRUE.equals(value) ? Boolean.TRUE : null;
            case LIST -> {
                List<String> lines = asStringList(value).stream()
                        .map(String::strip).filter(line -> !line.isEmpty()).toList();
                yield lines.isEmpty()
                        ? null
                        : field.key().equals("browser.urls") ? urlEntries(lines) : lines;
            }
        };
    }

    /// The URL lines as `browser.urls` entries: a plain scalar for the common
    /// untitled address, a `{url, title}` map for one carrying a title.
    // [impl->dsn~browser-url-title~1]
    private static List<Object> urlEntries(List<String> lines) {
        List<Object> entries = new ArrayList<>();
        for (String line : lines) {
            Task.UrlEntry parsed = urlEntry(line);
            if (parsed.title() == null && parsed.browser() == null) {
                entries.add(parsed.url());
                continue;
            }
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("url", parsed.url());
            if (parsed.title() != null) {
                entry.put("title", parsed.title());
            }
            if (parsed.browser() != null) {
                entry.put("browser", parsed.browser().key());
            }
            entries.add(entry);
        }
        return entries;
    }

    /// One `url — title` line of the form.
    // [impl->dsn~browser-url-title~1]
    /// A leading `[chrome] ` (or `[firefox] `) pins the entry to that browser;
    /// a bracket naming no browser stays part of the line.
    // [impl->dsn~browser-url-pinned-browser~1]
    static Task.UrlEntry urlEntry(String line) {
        String rest = line.strip();
        Browser pinned = null;
        int close = rest.indexOf(']');
        if (rest.startsWith("[") && close > 0) {
            pinned = Browser.named(rest.substring(1, close));
            if (pinned != null) {
                rest = rest.substring(close + 1).strip();
            }
        }
        int separator = rest.indexOf(FrontmatterCatalog.URL_TITLE_SEPARATOR);
        return separator < 0
                ? new Task.UrlEntry(rest, null, pinned)
                : new Task.UrlEntry(rest.substring(0, separator).strip(), rest.substring(
                        separator + FrontmatterCatalog.URL_TITLE_SEPARATOR.length()).strip(), pinned);
    }

    private static @Nullable String nullIfBlank(String value) {
        return value.isBlank() ? null : value.strip();
    }

    private static @Nullable List<String> nullIfEmpty(List<String> value) {
        return value.isEmpty() ? null : value;
    }
}
