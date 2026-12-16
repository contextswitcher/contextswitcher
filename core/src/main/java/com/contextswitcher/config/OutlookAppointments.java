package com.contextswitcher.config;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.contextswitcher.tasks.AnchorLink;
import com.contextswitcher.tasks.Task;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/// The Outlook appointments a task links to: what `ankd outlook-appointments`
/// and `ankd outlook-appointments-delete` read from stdin and answer.
// [impl->dsn~task-delete-appointments~1]
public final class OutlookAppointments {

    public static final String READ = "outlook-appointments";
    public static final String DELETE = "outlook-appointments-delete";

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE yyyy-MM-dd", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);

    private OutlookAppointments() {
    }

    /// One linked item as Outlook has it now. `state`: `deletable`,
    /// `protected` (with its `reason`: a meeting with others, a series),
    /// `other` (a mail) or `gone`.
    public record Appointment(String link, String state, String reason, String subject, String start, String end,
            boolean allDay) {

        public boolean deletable() {
            return state.equals("deletable");
        }

        /// `Tue 2027-01-05 10:00–11:00 — Blocker`.
        public String label() {
            return when() + " — " + (subject.isBlank() ? "(no subject)" : subject);
        }

        private String when() {
            try {
                LocalDateTime from = LocalDateTime.parse(start);
                LocalDateTime to = LocalDateTime.parse(end);
                if (allDay) {
                    // Outlook ends an all-day appointment at the next midnight.
                    LocalDate last = to.toLocalDate().minusDays(1);
                    return DAY.format(from) + (last.isAfter(from.toLocalDate()) ? " – " + DAY.format(last) : "");
                }
                return DAY.format(from) + " " + TIME.format(from) + "–"
                        + (to.toLocalDate().equals(from.toLocalDate()) ? "" : DAY.format(to) + " ") + TIME.format(to);
            } catch (DateTimeParseException e) {
                return start;
            }
        }
    }

    /// The outcome of a deletion: how many went, and why the others did not.
    public record Deletion(int deleted, List<String> errors) {
        public Deletion {
            errors = List.copyOf(errors);
        }
    }

    /// The links of `task` that may name an appointment: its own, never its
    /// category's, whose appointments outlive the task. A mail has the same
    /// kind of link; only Outlook can tell.
    public static List<String> links(Task task) {
        return task.browser() == null ? List.of()
                : task.browser().urls().stream().filter(AnchorLink::isItem).distinct().toList();
    }

    public static String readRequest(List<String> links) {
        ObjectNode root = JSON.createObjectNode();
        ArrayNode array = root.putArray("links");
        links.forEach(array::add);
        return root.toString();
    }

    /// The start goes along, so that an appointment moved after the user
    /// confirmed is left alone.
    public static String deleteRequest(List<Appointment> appointments) {
        ObjectNode root = JSON.createObjectNode();
        ArrayNode array = root.putArray("appointments");
        appointments.forEach(one -> array.addObject().put("link", one.link()).put("start", one.start()));
        return root.toString();
    }

    /// @throws IllegalArgumentException when `output` is not ankd's answer
    public static List<Appointment> parseRead(String output) {
        JsonNode node = lastLine(output);
        if (!node.isArray()) {
            throw new IllegalArgumentException("Not a JSON array: " + node);
        }
        List<Appointment> appointments = new ArrayList<>();
        for (JsonNode one : node) {
            appointments.add(new Appointment(one.path("link").asText(""), one.path("state").asText(""),
                    one.path("reason").asText(""), one.path("subject").asText(""), one.path("start").asText(""),
                    one.path("end").asText(""), one.path("allDay").asBoolean()));
        }
        return List.copyOf(appointments);
    }

    /// @throws IllegalArgumentException when `output` is not ankd's answer
    public static Deletion parseDeletion(String output, List<Appointment> asked) {
        JsonNode node = lastLine(output);
        if (!node.isObject()) {
            throw new IllegalArgumentException("Not a JSON object: " + node);
        }
        List<String> errors = new ArrayList<>();
        for (JsonNode failure : node.path("failed")) {
            String link = failure.path("link").asText("");
            String name = asked.stream().filter(one -> one.link().equals(link)).map(Appointment::label)
                    .findFirst().orElse(link);
            errors.add(name + ": " + failure.path("error").asText(""));
        }
        return new Deletion(node.path("deleted").asInt(), errors);
    }

    private static JsonNode lastLine(String output) {
        String trimmed = output.strip();
        if (trimmed.isEmpty()) {
            // An ankd that does not know the command.
            throw new IllegalArgumentException("AnchorHub is too old for this, install its latest version");
        }
        String line = trimmed.substring(trimmed.lastIndexOf('\n') + 1).strip();
        try {
            return JSON.readTree(line);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Not JSON: " + line, e);
        }
    }
}
