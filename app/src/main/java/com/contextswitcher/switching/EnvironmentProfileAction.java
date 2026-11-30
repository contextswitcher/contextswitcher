package com.contextswitcher.switching;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import com.contextswitcher.config.EnvironmentProfile;
import com.contextswitcher.config.EnvironmentProfiles;
import com.contextswitcher.tasks.Task;
import org.jspecify.annotations.Nullable;

/// Puts the machine into the task's category's environment profile (chip
/// `profile`): `settings.yaml`'s `default`, under the category's `profile:`,
/// under the status bar's manual override — layered per key
/// ([EnvironmentProfiles#effective]).
///
/// Configured whenever `settings.yaml` defines any profile: a task of a
/// category without `profile:` still applies `default`, which is what turns
/// the lecture-hall look back into the desk look. The machine-level keys go
/// to an injected applier (`WindowsEnvironment`, which itself skips what is
/// already in place); the bookmarks bar to the browser extension, sent only
/// when it differs from what was last put into effect — so a desk session
/// with Firefox closed does not fail every switch over a bar nobody asked to
/// change.
///
/// [#reapply] re-runs the last category's profile without a switch — the
/// status bar's override toggle, which must take effect right away.
// [impl->dsn~environment-profiles~1]
public class EnvironmentProfileAction implements SwitchAction {

    private final Supplier<EnvironmentProfiles> profiles;
    /// A group's `CONTEXTSWITCHER.md` `profile:` by group key; null when the
    /// group has no config file or names none.
    private final Function<String, @Nullable String> groupProfile;
    private final Supplier<@Nullable String> override;
    /// The profile the connected screens chose (null: no `screenProfiles:`
    /// rule matches) — the layer between `default` and the category's.
    private final Supplier<@Nullable String> screenProfile;
    private final Function<EnvironmentProfile, ActionResult> machine;
    private final Function<Boolean, ActionResult> bookmarksBar;

    /// The group of the task last switched to (`""`: a root-level task) —
    /// what [#reapply] re-applies; null before the first switch.
    private @Nullable String lastGroup;
    /// The bookmarks-bar state last put into effect; null when unknown.
    private EnvironmentProfile.@Nullable BookmarksBar appliedBookmarksBar;
    /// Told the automatic layers ([#automatic]) on every apply.
    private Consumer<@Nullable String> onAutomatic = layers -> { };

    public EnvironmentProfileAction(Supplier<EnvironmentProfiles> profiles,
            Function<String, @Nullable String> groupProfile, Supplier<@Nullable String> override,
            Function<EnvironmentProfile, ActionResult> machine,
            Function<Boolean, ActionResult> bookmarksBar) {
        this(profiles, groupProfile, () -> null, override, machine, bookmarksBar);
    }

    // [impl->dsn~screen-chosen-profile~1]
    public EnvironmentProfileAction(Supplier<EnvironmentProfiles> profiles,
            Function<String, @Nullable String> groupProfile, Supplier<@Nullable String> screenProfile,
            Supplier<@Nullable String> override, Function<EnvironmentProfile, ActionResult> machine,
            Function<Boolean, ActionResult> bookmarksBar) {
        this.profiles = profiles;
        this.groupProfile = groupProfile;
        this.screenProfile = screenProfile;
        this.override = override;
        this.machine = machine;
        this.bookmarksBar = bookmarksBar;
    }

    /// Reports the automatic layers ([#automatic]) of every apply — what
    /// the override menu's "Automatic (…)" item shows. Called on the
    /// applying thread.
    // [impl->dsn~environment-profile-override~3]
    public void onAutomatic(Consumer<@Nullable String> listener) {
        onAutomatic = listener;
    }

    @Override
    public String name() {
        return "profile";
    }

    @Override
    public boolean isConfigured(Task task) {
        return !profiles.get().isEmpty();
    }

    @Override
    public ActionResult run(Task task) {
        int slash = task.id().lastIndexOf('/');
        return apply(slash < 0 ? "" : task.id().substring(0, slash));
    }

    /// Applies the profile of the category last switched to (the default
    /// profile before any switch) under the current override.
    public ActionResult reapply() {
        String group;
        synchronized (this) {
            group = lastGroup;
        }
        return apply(group == null ? "" : group);
    }

    private synchronized ActionResult apply(String group) {
        lastGroup = group;
        EnvironmentProfiles all = profiles.get();
        String categoryProfile = group.isEmpty() ? null : groupProfile.apply(group);
        String manual = override.get();
        String screens = screenProfile.get();
        EnvironmentProfile effective;
        try {
            effective = all.effective(screens, categoryProfile, manual);
        } catch (IllegalArgumentException e) {
            return ActionResult.failure(e.getMessage());
        }
        String label = label(screens, categoryProfile, manual);
        onAutomatic.accept(automatic(screens, categoryProfile));
        List<String> changes = new ArrayList<>();
        List<String> failures = new ArrayList<>();
        ActionResult machineResult = machine.apply(effective);
        (machineResult.ok() ? changes : failures).add(machineResult.detail());
        EnvironmentProfile.BookmarksBar bar = effective.bookmarksBar();
        if (bar != null && bar != appliedBookmarksBar) {
            ActionResult barResult = bookmarksBar.apply(bar == EnvironmentProfile.BookmarksBar.HIDDEN);
            if (barResult.ok()) {
                appliedBookmarksBar = bar;
                changes.add("bookmarks bar " + bar.key());
            } else {
                failures.add("bookmarks bar: " + barResult.detail());
            }
        }
        changes.removeIf(String::isBlank);
        failures.removeIf(String::isBlank);
        if (!failures.isEmpty()) {
            return ActionResult.failure(label + ": " + String.join("; ", failures));
        }
        return ActionResult.success(label + ": "
                + (changes.isEmpty() ? "already in place" : String.join(", ", changes)));
    }

    /// The layers chosen without an override, bottom up: `desk + lecture`;
    /// null when only `default` applies.
    // [impl->dsn~environment-profile-override~3]
    static @Nullable String automatic(@Nullable String screens, @Nullable String category) {
        List<String> layers = new ArrayList<>();
        if (screens != null) {
            layers.add(screens);
        }
        if (category != null) {
            layers.add(category);
        }
        return layers.isEmpty() ? null : String.join(" + ", layers);
    }

    /// The layers in effect, bottom up: `desk (screens) + lecture`;
    /// `default` when none but the default applies; with an override just
    /// `default + screenshare`, which replaces the others.
    // [impl->dsn~environment-profile-override~3]
    static String label(@Nullable String screens, @Nullable String category, @Nullable String manual) {
        if (manual != null) {
            return manual.equals(EnvironmentProfiles.DEFAULT)
                    ? EnvironmentProfiles.DEFAULT
                    : EnvironmentProfiles.DEFAULT + " + " + manual;
        }
        List<String> layers = new ArrayList<>();
        if (screens != null) {
            layers.add(screens + " (screens)");
        }
        if (category != null) {
            layers.add(category);
        }
        if (layers.isEmpty()) {
            layers.add(EnvironmentProfiles.DEFAULT);
        }
        return String.join(" + ", layers);
    }
}
