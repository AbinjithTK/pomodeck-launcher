# Pomo memory: requirements

## Story
As a user, I want Pomo to remember what I tell it and learn what helps me, and I want to see it, change it and delete it.

## Acceptance criteria (EARS)
1. THE launcher SHALL store memories in the on-phone database with a kind (fact, goal, note, works), a source (told or learned), a sensitivity (cloud ok or device only) and a weight.
2. WHEN the user types "remember: ..." THE launcher SHALL save a fact. WHEN the user types "forget ..." THE launcher SHALL remove matching told memories and SHALL NOT remove learned ones.
3. THE goal SHALL be one memory that is replaced, not stacked, and a blank goal SHALL clear it.
4. WHEN the user accepts or dismisses an insight THE launcher SHALL move a "works" weight by 1 up or down, kept between -5 and 5.
5. THE orchestrator SHALL rank insights using these weights.
6. WHEN a prompt may go to the cloud THE recall SHALL contain the goal text only.
7. WHEN a prompt stays on the phone THE recall MAY also contain facts and notes, and SHALL NOT contain learned weights.
8. THE recall SHALL be at most 600 characters and 8 lines.
9. WHEN the app upgrades the database THE launcher SHALL keep every existing table and row, and SHALL import the old goal and notes once.
