package com.contextswitcher.queue;

import org.jspecify.annotations.Nullable;

/// What a send to a task's chat came to: delivered, failed or refused with a
/// reason short enough for the queue pane's status line.
public sealed interface SendResult {

    record Sent() implements SendResult {
    }

    record Failed(String reason) implements SendResult {
    }

    /// Held back on purpose: the resumed chat is not where its last screen
    /// left it, so the user has to look before the message goes in.
    // [impl->dsn~message-queue-resume-check~1]
    record Refused(String reason) implements SendResult {
    }

    /// The result of a call that reports "null on success, else the reason" —
    /// the contract [MessageSender#send] still has.
    static SendResult of(@Nullable String error) {
        return error == null ? new Sent() : new Failed(error);
    }
}
