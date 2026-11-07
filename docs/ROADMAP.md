# After the MVP

| Stage | User-facing change | Implementation and verification |
| --- | --- | --- |
| 1. Optional metadata | Tap **Fetch page details** to suggest a title or description while keeping your own edits. | Add a Room migration for optional metadata and an explicitly triggered, size- and time-bounded HTTPS fetch. Revalidate redirects and block private, loopback, link-local, and reserved destinations before connecting. Verify offline fallback, redirect handling, and manual-title precedence. |
| 2. Local suggestions | See a suggested category based on the hostname and words in the title or note. You choose whether to apply it. | Start with deterministic on-device rules and fixture tests. Record accepted choices locally only if you add personalization. Test ambiguous matches and make the neutral fallback Inbox. |
| 3. Revisit reminders | Choose a link and a date for a reminder. Tapping the notification returns to the saved entry. | Persist the chosen time in Room, schedule approximate delivery with WorkManager, and ask for notification permission when enabling reminders on supported versions. Test changing or deleting a reminder, permission denial, and tapping after the link was deleted. |

Keep share review, duplicate protection, and offline library editing in the regression suite as these features evolve.
