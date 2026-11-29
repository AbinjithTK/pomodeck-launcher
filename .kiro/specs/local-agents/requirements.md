# Local agents: requirements

## Story
As someone who wants to understand my phone habits, I want small helpers on the phone to read my usage and tell me one useful thing at a time, without sending my usage anywhere.

## Acceptance criteria (EARS)
1. THE agents SHALL read only from the on-phone store and SHALL NOT call the network.
2. WHEN Usage Access is granted THE launcher SHALL copy foreground and background events into the store, and SHALL keep 30 days.
3. THE sessionizer SHALL turn events into sessions: one app in front at a time, screen off closes everything, an open session is capped at 4 hours, and gaps under 5 seconds in the same app merge.
4. THE analytics SHALL give per app per day time, opens and checks (an open under 1 minute is a check), time per hour of day, bursts of repeated opens, late night time and the longest focus stretch.
5. THE agents SHALL cover: checking habit, late night use, peak distraction hour, focus progress, haunt effect and ghosts waiting.
6. WHEN one agent fails THE others SHALL still run.
7. THE orchestrator SHALL drop an insight shown within 3 days, keep the best one per key, rank them, and save them.
8. IF an on-device model is available THEN THE orchestrator MAY reword an insight in Pomo's voice, and SHALL keep its own text when the model is missing or fails.
9. THE rewording SHALL run on the phone only, because the prompt is built from usage data.
10. Insights SHALL be shown only as Pomo lines, one at a time, and a suggested action SHALL need a tap.
