package com.contextswitcher.local;

import java.util.List;

import org.jspecify.annotations.Nullable;

/// The virtual desktops in Task View order, the one in view, and the one
/// that was in view before it: what a press of the Stream Deck's *Desktop*
/// key goes back to. `back` is a state, not a time window: it holds until the
/// desktop changes again, so pressing twice goes there and back.
///
/// @param current the id of the desktop in view, empty while unknown
/// @param back the id of the desktop in view before, null without one
// [impl->dsn~stream-deck-desktops~1]
public record DesktopPlaces(List<Place> all, String current, @Nullable String back) {

    public static final DesktopPlaces NONE = new DesktopPlaces(List.of(), "", null);

    /// @param id the desktop's GUID
    /// @param name its name, empty for one never renamed
    public record Place(String id, String name) {
    }

    /// The next state, after the desktops were read as `all` with `now` in
    /// view. A desktop removed since is nothing to go back to.
    DesktopPlaces next(List<Place> all, String now) {
        String left = current.isEmpty() || current.equals(now) ? back : current;
        boolean there = left != null && !left.equals(now) && all.stream().anyMatch(place -> place.id().equals(left));
        return new DesktopPlaces(List.copyOf(all), now, there ? left : null);
    }

    /// Counted from 1 as Windows does; 0 for an unknown one.
    public int number(@Nullable String id) {
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id().equals(id)) {
                return i + 1;
            }
        }
        return 0;
    }

    /// The desktop's name, empty for an unnamed or unknown one.
    public String name(@Nullable String id) {
        int number = number(id);
        return number == 0 ? "" : all.get(number - 1).name();
    }

    /// Number and name, `3 JabRef`; `Desktop 3` without a name.
    public String label(@Nullable String id) {
        String name = name(id);
        return name.isEmpty() ? "Desktop " + number(id) : number(id) + " " + name;
    }
}
