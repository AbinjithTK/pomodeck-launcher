# v1.4 design references from Mobbin

Research only. No app code was touched and no images were saved.

## How this was made

- Date: 2026-11-30.
- 8 searches with the Mobbin `search_screens` tool, 6 results each, standard mode. No call failed. No web fallback was needed.
- Mobbin only offers iOS and web screens, so every reference is an iOS screen. Take the layout and hierarchy, not the iOS chrome. Android needs its own back gesture, status bar and 48dp touch targets.
- Most references are light or mixed. The dark ones are called out. Each "Take" line is written for the PomoDeck palette: bg #040507, cards #0C1017, tiles #141922, text #E8EAED, muted #8B95A5, green #05EC8C, red #D03535 for Pomo only, blue #3C82E6 for the cloud chip.
- What each screen does well comes from looking at the preview image. Motion hints are inferred from the still, since Mobbin returns single frames. Treat the motion notes as suggestions.
- "Take" lines carry no brand names, as asked.

---

## 1. Assistant bottom sheet over other screens

Search: "AI assistant bottom sheet over app dark".

### 1.1 [Video Q&A sheet](https://mobbin.com/screens/1b4e0389-5385-4f6b-9741-edb9d26601f3) (YouTube)
- Does well: a short sheet slides up over the video, so the page behind stays visible. Grab handle, title on the left, close on the right. Suggested questions are full-width outlined rows with a small leading glyph. The input pill is at the bottom, with a small "AI can make mistakes" line above it.
- Take: Pomo's bubble expands into a bottom sheet that covers about 55 percent of the screen and leaves the home visible and dimmed behind it. Suggested asks are full-width rows on tile #141922 with a one-colour glyph, no fill colour. Keep the one-line "Pomo can be wrong" note small and muted.

### 1.2 [Greeting plus recent chats sheet](https://mobbin.com/screens/4fbbe5c4-e614-4170-a996-1ab1a0d73ed0) (DoorDash)
- Does well: a greeting in a larger weight, one muted sentence of disclosure, then pill chips for starter asks. A white sheet lists past threads as title plus a muted "Yesterday". Very little chrome.
- Take: the thread list is a sheet with a title line and a muted time line per row, divided by hairlines, no card per row. Starter asks are rounded chips in tile colour. The disclosure sentence says plainly what stays on the phone.

### 1.3 [Dark action sheet over a chat](https://mobbin.com/screens/5a3fb3b8-ad60-4bc1-b065-11276c444f91) (Snapchat)
- Does well: a near-black sheet with a handle, centred title, one muted instruction line, then a single bright content card. A clear "working" state with a waveform.
- Take: the sheet background is card colour #0C1017 with a 28dp top radius. One light card inside for the answer is not needed. Keep the answer on #141922 with text #E8EAED. The working state is a thin green line, not a spinner.

### 1.4 [Sheet with a mode switcher](https://mobbin.com/screens/1ed90129-5c8e-43d8-b2f0-926d478ed4f5) (WhatsApp)
- Does well: handle, a small segmented control for modes, the assistant name with a small mark, grey skeleton lines while it loads, and a lock line "Private processing".
- Take: show a skeleton of two grey lines on #141922 while Pomo thinks. Put a small lock glyph and "On this phone" or "Cloud" in the status row. This is where the green and blue chips live.

### 1.5 [Settings sheet for an AI feature](https://mobbin.com/screens/8cd51d89-41aa-46b8-b587-bdbfb16510ce) (stoic.)
- Does well: a list of white rows with big switches, each row one plain sentence, a short section label in tiny letters above, then the plan block.
- Take: the Deck's Pomo switches use the same pattern. One sentence per row, switch on the right, section label in small capitals in muted #8B95A5. Switch on state is green #05EC8C.

---

## 2. Floating assistant bubble and its expanded state

Search: "floating assistant overlay bubble expanded with quick actions". This returned few true overlays. The closest are a mascot head that sits on top of a chat and two action menus. These are still the best pattern matches.

### 2.1 [Mascot head floating over the thread](https://mobbin.com/screens/3c210bef-a10c-4953-ab0d-abce88f174da) (Muse)
- Does well: a small character sits above the content with a one-word name and a status pill underneath, here "Needs approval". The approval card below it has a question title, a plain explanation, two buttons of unequal weight (muted Deny, bright Allow) and a bottom tab row.
- Take: the floating Pomo gets a status pill under the face with one or two words ("Asking", "Done"). Confirm cards put the safe choice on the left in tile colour and the action on the right in green. Pomo's face stays red, the pill stays neutral.

### 2.2 [Mascot over a long answer](https://mobbin.com/screens/84f71518-4225-42a7-894d-9415d1c1f779) (Muse)
- Does well: the character floats at the top centre while the text scrolls under it. A suggested reply sits in a dashed outline chip so it reads as a tap target, not a message.
- Take: when the bubble is open, the face stays pinned at the side edge and text scrolls under a soft fade. Quick replies use a dashed 1dp outline in muted colour.

### 2.3 [Small action menu above the input](https://mobbin.com/screens/ea6ee18c-00df-4dd3-b918-701911387163) (Venmo)
- Does well: a tiny floating menu with two rows (glyph plus label) that appears just above the menu button. Rounded, soft shadow, no title.
- Take: a long-press on the floating Pomo opens a two or three row menu in the same shape: "Ask", "Hide Pomo", "Hide for today". Each row 48dp tall, glyph plus label, on #141922.

### 2.4 [Compact chat sheet that starts from a corner](https://mobbin.com/screens/e2d76ada-6ae9-44f0-8afe-3cb47c227db2) (On)
- Does well: a short sheet with a sparkle mark at the left, an overflow and a close at the right, one user message in a sharp-cornered box, a faint "Working on it" line, and a single text field at the bottom with an arrow.
- Take: the one-line ask from the floating Pomo opens a compact sheet of this kind. The user's line sits in a tile, the status line is muted, the field has one arrow button in green.

---

## 3. Chat with rich cards and confirm actions

Search: "AI chat with rich cards and confirm action buttons".

### 3.1 [Approval card in the thread](https://mobbin.com/screens/3c210bef-a10c-4953-ab0d-abce88f174da) (Muse)
- Does well: title with a glyph ("Place this order?"), one explanation line, a preview of the thing being changed, then Deny and Allow. The details are shown before the button, not after.
- Take: Pomo's Confirm card shows what will change in plain words ("Limit Reels to 30 minutes a day") with the real current value, then "Not now" and "Set limit". Nothing runs until the green button.

### 3.2 [Support bot with a record card](https://mobbin.com/screens/2749972e-07dd-4fd3-8912-3ffb9c561f2a) (Klook)
- Does well: a pinned context strip at the top (item name, date, status chip), a bubble that carries a compact record card inside the message, and two chips above the field for quick jumps.
- Take: an app chip or limit card sits inside Pomo's bubble, with the app glyph, name, minutes today and a muted status word. Two or three chips above the field for common asks.

### 3.3 [Suggested replies as gradient-outline pills](https://mobbin.com/screens/50355271-1076-45df-a1f9-deec4b86072e) (DoorDash)
- Does well: input is a floating rounded card with an attach button and a circular send. Suggestions disappear once a thread starts.
- Take: the field is a floating card 16dp from the edges with a 56dp circular green send. Starter chips hide after the first message.

### 3.4 [Structured long answer with feedback buttons](https://mobbin.com/screens/9d22e46c-fe68-4745-a636-9af1e754325a) (WhatsApp)
- Does well: section headings in bold, bullet groups, a row of copy, share, thumbs actions under the bubble in a lighter weight.
- Take: for a long Pomo answer, bold lead-ins and short bullets, with a quiet action row under the bubble. Keep answers to one or two sentences by default, as the product rule says. This pattern is for the rare long one.

### 3.5 [Plain thread with markdown answer](https://mobbin.com/screens/638add40-a39a-4a1c-b489-7743d6fadfa7) (Messenger)
- Does well: user messages are saturated bubbles on the right, assistant text is on a neutral bubble with generous 12 to 16dp padding, and numbered headings.
- Take: user bubble in tile #141922 with a 1dp border, Pomo's text on the card #0C1017. No bright fill for the user, so green stays reserved for actions.

---

## 4. Screen time and wellbeing dashboards

Searches: "screen time dashboard dark with daily usage chart per app" and the app-limit search.

### 4.1 [Seven-day bar chart with a breakdown list](https://mobbin.com/screens/933b5f24-7f06-42cf-a5a2-c54aabdd5468) (Ladder)
- Does well: a dark sheet with a date range and arrows, one large number with a small delta and a muted average beside it, tall thin bars with a goal line, then a short "Daily breakdown" list with one number per row.
- Take: the usage insight screen is a sheet with the range at the top, today's total in Instrument Serif at about 40sp, a thin dashed goal line for the limit, seven slim bars in muted #8B95A5 with today's bar in green, then a per-app list.

### 4.2 [Pill-shaped bars with a week, month, all toggle](https://mobbin.com/screens/72c59538-21b7-46a6-a628-c8945775b3b0) (How We Feel)
- Does well: a small segmented toggle in the corner, a card with a serif heading, tall capsule bars with only the active one coloured, labels in small mono-style text under each bar. The floating pill nav sits below.
- Take: capsule bars on #141922, active one filled. Labels in JetBrains Mono at 11sp. The Deck's floating pill nav can use the same pill shape.

### 4.3 [Minimal stats with big numbers and hairlines](https://mobbin.com/screens/4b007651-1507-4c44-9f28-ca99172b0723) (Open)
- Does well: pure black, hairline dividers, tiny uppercase labels, two columns of big numerals with a small caption under each. Almost no colour.
- Take: the closest match to the target look. Use it for the "Memory" and "Privacy counts" pages: large numerals in Mona Sans, captions in muted capitals, hairlines at 8 percent white, no cards.

### 4.4 [Trend view with a delta chip](https://mobbin.com/screens/e2217a0e-7bb4-4aac-9edb-20a890bd9788) (WHOOP)
- Does well: a selector row at the top, one average figure with a small coloured delta chip, a one-sentence plain reading of the chart ("below your average"), then the chart.
- Take: put one plain sentence above the chart in Pomo's voice: "Less than last week." Delta chip uses text colour with a small up or down glyph. Do not use red here, red is for Pomo only.

### 4.5 [Lifetime summary list](https://mobbin.com/screens/5ca8ed6f-5837-419f-9f99-c0e047e9e9b6) (Insight Timer)
- Does well: a tabbed range (Days, Weeks, Months, All time), then a plain two-column list of label and value with generous row height.
- Take: a no-chart fallback for the usage list: label left, value right, 56dp rows, hairline between.

---

## 5. App limit and pause screens

Search: "app limit reached pause screen with open anyway option". No result was a true pause screen over a blocked app, so these are nearest patterns for the parts.

### 5.1 [Unlock allowance stepper](https://mobbin.com/screens/1ac216a8-d561-4b5c-9e79-72daff36e1aa) (Jomo)
- Does well: one question as the headline, a huge number with minus and plus buttons beside it, a small supporting line ("for 10 min each time"), a computed result chip ("20 min max"), one big black Continue button at the bottom.
- Take: the limit setter in the Deck and in chat: a large number in the middle, round minus and plus at 48dp, a muted line showing the daily result, one green button. This is also a good shape for the pause screen: big minutes used today, one line that asks, a large "Open anyway" and a smaller "Not now".

### 5.2 [Limits list with progress bars](https://mobbin.com/screens/a55f7c94-6084-4b41-b1de-df9df0a57176) (Aave)
- Does well: rows with a label, a coloured "remaining" figure on the left, the limit figure on the right, and a slim rounded bar below. Bars share one hue so the list reads calmly.
- Take: the Deck limits list. App glyph, name, "12 min left" in green text, limit in muted text on the right, 4dp bar in green on a #141922 track.

### 5.3 [Duration picker as a plain radio list](https://mobbin.com/screens/95f02a01-93e4-41fc-bc8a-a7ce84af8359) (Slack)
- Does well: close at the left, Save at the right, six clear time options with a single radio each, Custom separated by a hairline.
- Take: for "Not now" choices on a limit: "15 minutes", "Until tomorrow", "Custom". Same radio-row layout.

### 5.4 [Numeric entry sheet](https://mobbin.com/screens/15fb620f-66f5-470c-af16-9d10d6005e17) (X)
- Does well: a huge number, a min and max hint under it, a keypad, one wide Save button.
- Take: custom limit entry. Show the range hint ("1 to 600 minutes") under the number.

### 5.5 [Calm limit-reached message](https://mobbin.com/screens/ad20f182-7e58-4e96-8375-bbd8f12265f1) (Starling)
- Does well: a soft illustration at the top, a plain bold sentence that says what happened, one muted line that says what to do next, one full-width OK. No scolding.
- Take: the tone for the pause screen. One sentence that asks, one that tells the minutes, nothing locks. Use a Pomo face where the illustration sits.

---

## 6. Premium dark home screens and widgets

Search: "dark premium home screen with widgets and minimal cards".

### 6.1 [One big focus card with a floating nav pill](https://mobbin.com/screens/29d39126-9151-4e4b-9da7-dc0e1c9aad37) (stoic.)
- Does well: a week strip at the top, one large near-black card with a single mark, one question and one button, and a floating pill nav at the bottom. Large radius, very few elements.
- Take: the home keeps one clear card area for Pomo's one line. Radius 28dp. The floating pill holds Search, Ask Pomo and Deck.

### 6.2 [Atmospheric home with a single hero card](https://mobbin.com/screens/512d63f4-8677-4ff4-bc26-0cdfa0385d91) (Open)
- Does well: a blurred dark gradient behind everything, a thin outlined prompt pill at the top, one framed card in the middle, a quiet category row, and a very small bottom nav.
- Take: the background is the near-black with a faint light and static grain from DESIGN.md. A thin outlined pill ("Search or ask") at the top, 1dp border at 12 percent white.

### 6.3 [Dark card list with a mini player](https://mobbin.com/screens/6a0988b7-e697-45f6-a46a-d542228a25e8) (YouTube Music)
- Does well: cards in a dark grey with 12dp radius, small overflow dots, a docked bar above the tabs. Section headers are plain white, bold, no icons.
- Take: Deck cards on #0C1017 with 16dp radius. The docked bar pattern fits the "Working on" task strip.

### 6.4 [Story ring row and dense dark cards](https://mobbin.com/screens/a64ee7a8-066b-4849-8afc-c28608fac3d0) (Ladder)
- Does well: a row of avatar rings with progress, big-radius cards, one accent colour used only on rings and one text link.
- Take: one accent only. Green on the focus ring, the chip and the primary button, nowhere else.

### 6.5 [Widget setup card](https://mobbin.com/screens/e8bb391d-60b8-48dc-a1b6-8259a06e6012) (How We Feel)
- Does well: a dark sheet showing a live preview of the widget, a serif headline, a muted line, and two equal pills "Ask later" and "Add widgets".
- Take: if a home widget is ever offered, show the real widget preview in the sheet and give "Not now" equal size to the action. Never hide the way back.

---

## 7. Onboarding for permissions

Search: "permission request onboarding screen explaining why access is needed, with Not now".

### 7.1 [Reason before the Screen Time permission](https://mobbin.com/screens/120b8a3e-51b0-4c7a-a1ec-f94ecf919e8b) (stoic.)
- Does well: a small illustrated example of the nudge at the top, a bold two-line promise of what the user gets, one muted line with exactly what permission is needed, one black Next. A close in the corner.
- Take: the Usage Access primer. Show the real nudge as the example. Headline says what the user gets. One muted line says what is read and that it stays on the phone. One green "Open settings" and a visible "Not now".

### 7.2 [Two stacked buttons, no pressure](https://mobbin.com/screens/c33921fd-b1a6-4f0e-8c59-70b4121a18c7) (Brilliant)
- Does well: a sample notification shown in place, a plain headline, one dark primary and one outlined "No thanks" of the same width and height.
- Take: the two buttons are the same size. "No thanks" is as easy to hit as "Allow".

### 7.3 [Fake system dialog as preview](https://mobbin.com/screens/021dbea1-92b5-4b3a-bed8-b1d677491e66) (Cal AI)
- Does well: shows the exact system prompt the user is about to see, with a pointer on the Allow side.
- Take: before sending the user to the system screen, show a drawing of it. Keep it clearly a picture and not a real dialog.

### 7.4 [Why we want this, with a settings link](https://mobbin.com/screens/88733c18-c76c-48aa-937c-78a5c55ad046) (Google Pay)
- Does well: a short paragraph, a line saying where to change it later, outlined Yes and Not now buttons.
- Take: every permission screen ends with "You can change this in the Deck, Privacy" so the way back is visible.

### 7.5 [Contacts primer with a small note under the button](https://mobbin.com/screens/39d5c6b4-a55b-4117-843d-6d0d3089358b) (WhatsApp)
- Does well: one icon, one headline, one reassurance sentence ("Your contacts won't be notified"), one button.
- Take: one reassurance sentence that names the real fact: "Nothing leaves your phone."

---

## 8. Gentle nudge notifications

Search: "gentle reminder notification settings or push notification permission primer, wellbeing app".

### 8.1 [Reminder primer on pure black](https://mobbin.com/screens/0f622fbe-8afa-4b16-97a4-a9abbb528501) (Nike Training Club)
- Does well: a muted label, a big plain question, two pills side by side ("Not now" outlined, "Set reminders" filled), and a small line of fine print that says what turns on.
- Take: the closest to our dark look. Ask a question, not a demand. Fine print says what exactly is turned on.

### 8.2 [Show the real notification copy](https://mobbin.com/screens/b358c488-b0b2-464f-bd81-71b33cf87bfb) (Stardust)
- Does well: three sample notifications stacked as cards so the user sees the tone before agreeing. Soft gradient, Skip top right.
- Take: before asking for notification permission, show one sample "Pomo check-in" line in the real lock-screen shape. Tone stays warm and short.

### 8.3 [Sheet with a nudge illustration](https://mobbin.com/screens/502f2a58-a768-4285-8fdb-8a94a165103f) (Givingli)
- Does well: a bottom sheet, a calm headline, one short line about benefit, a single dark button, and "You can change this anytime in settings" under it.
- Take: the notification sheet for the daily reminder: one button, one fine line.

### 8.4 [Reminder tied to the user's goal](https://mobbin.com/screens/c33921fd-b1a6-4f0e-8c59-70b4121a18c7) (Brilliant)
- Does well: the sample notification mentions the user's own next step, not a generic prompt.
- Take: the check-in names the goal text or the app that crossed the limit. At most one a day.

---

## Shared design rules

Use these across home, sheets, Deck and chat so they read as one product.

**Spacing scale (dp):** 4, 8, 12, 16, 24, 32, 48. Screen side padding 16. Gap between cards 12. Gap between a heading and its content 8. Touch targets at least 48.

**Corner radius (dp):** chips and pills fully round. Tiles 14. Cards 16. Bottom sheets 28 on the top corners. Floating nav pill fully round. Face bubble 20 with a smaller 6dp corner on the side the tail points to.

**Colour use:** three surface steps only: #040507, #0C1017, #141922. Borders are 1dp at about 8 to 12 percent white. Green is for the one action per screen, the on-phone chip, and the focus ring. Blue only on the cloud chip. Red only on Pomo's face and its status line. No gradients on buttons. Grain and the faint light stay on the home background, not on cards.

**Type sizes (sp):**
- Display numerals and the clock: Instrument Serif, 40 to 64.
- Sheet and Deck headings: Instrument Serif, 28.
- Body and chat text: Mona Sans, 16 on a 24 line.
- Secondary text: Mona Sans, 14, colour #8B95A5.
- Chips, times and small labels: JetBrains Mono, 11 to 12, capitals for section labels with 0.08em spacing.
- Buttons: Mona Sans medium, 16.

**One hero per screen:** one big number or one question, one primary button. Everything else is quiet. The best references (a single focus card, the stats page, the unlock stepper) all do this.

**Motion durations (ms):**
- Press feedback: 100 to 120.
- Chips, switches, small state changes: 150 to 200.
- Sheets opening and closing: 280 to 320, ease-out cubic-bezier(0.22, 1, 0.36, 1), close slightly faster than open (about 220).
- Pomo bubble peek: soft spring, about 350 total, with a small hop on a new line.
- Bar and ring fills: 450 to 600, once on first show only.
- Skeleton or working line: 1200 loop, slow.
- With Android animations off: no springs, no loops, instant state change.
- Do not animate things the user does many times a day, such as opening an app or switching Deck pages.

**Tone rules for every screen:** one or two warm sentences, asks never orders, "Not now" or "No thanks" is always visible and the same size as the action, fine print says what stays on the phone and where to change it later. Plain words, no em dashes, no arrows.

**Pattern checklist before shipping a screen:**
1. Is there exactly one green action?
2. Can the user say no with equal ease?
3. Does it say what stays on the phone?
4. Does it work with animations off?
5. Is every target at least 48dp?

## What was not found

- No Mobbin result showed a real pause screen over a blocked app, or an Android style overlay bubble. Sections 2 and 5 are built from the nearest parts.
- Nothing here was tested on a phone. These are references, not verified designs.
