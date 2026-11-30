---
name: onboarding-architect
version: 1.0.0
description: Designs, audits, and codes high-converting user onboarding flows, activation checklists, pre-permission primers, and paywalls for web and mobile apps. Use whenever building signup, welcome, setup, first-run experiences, empty states, or user activation UI.
---

# Onboarding Architect Skill

Design and build onboarding experiences engineered for **Time-to-Value (TTV)**, **Aha Moments**, and **Habit Formation**--never generic feature tours.

---

## 1. Strategic Triage (Run Before Designing or Coding)

Before generating screens or code, classify the product to select the right onboarding archetype. **Myth-buster:** "Keep it short" is not universal (industry average is ~25 screens; iOS averages 26.5, Web averages 21). Perceived effort matters more than screen count.

### Archetype Selection Matrix

| Product Type | Target Length | Recommended Flow Pattern | Examples |
| :--- | :--- | :--- | :--- |
| **Self-Evident / AI Chat / Content Browse** | **0-4 screens** | **Get Out of the Way:** Drop directly into core prompt/feed. Defer signup until save/export/limit. | Claude, Copilot, Google News, Mobbin |
| **Habit, Learning & Consumer SaaS** | **12-60+ screens** | **Value-First (Deferred Auth):** Interactive trial/lesson -> Quick win -> Personalization -> Signup -> Paywall. | Duolingo, Alma, Speak, Brilliant |
| **Productivity, B2B & Workspace Tools** | **5-12 screens** | **Setup-to-Sandbox:** Social-proof Auth -> Role/Intent routing -> Pre-populated workspace + persistent 5-step checklist. | Superhuman, Notion, Mural, Basecamp |
| **High-Trust, Finance & Health/Fitness** | **25-45+ screens** | **Guided Micro-Steps:** Conversational 1-question-per-screen quiz -> Reassuring tooltips -> Custom Outcome Plan -> KYC/Auth. | Acorns, BitePal, Headspace, Cake Equity |

### Core Loop Architecture
Every flow must map to four stages (order of Signup and Aha Moment may flip):
1. **Hook / Outcome Pitch** (Why care?)
2. **Setup / Personalization** (Make it mine)
3. **Aha Moment** (Experience core value firsthand)
4. **Habit & Commitment** (Auth, notifications, or trial start)

---

## 2. Behavioral UX & Conversion Rules

### A. Sell the Outcome, Never List Features
* **Ban 3-slide static feature carousels** (users skip them).
* **Show the product in action:** Use live interactive components (e.g., Alma letting users log a meal via AI before signup; Speak prompting voice input on screen 3) or wordless state animations (Runbuds).
* **Turn Auth into a Value Pitch:** Pair signup inputs with quantifiable outcomes and social proof (e.g., Superhuman: *"Save 4 hours per person every single week"* + client logos).

### B. Smart Friction & Pacing (Make Long Flows Feel Short)
* **One Concept Per Screen:** Splitting a dense multi-field form into single-question screens increases completion (+15% conversion benchmark, e.g., Houzz) by lowering cognitive load (Hick's Law).
* **Endowed Progress Effect:** Start progress bars at ~10-15% on step 1 rather than 0% so users feel momentum is already underway.
* **Delight Mundane States:** Add tactile micro-feedback to boring steps like OTP/phone verification, password rules, and loading transitions.

### C. High-ROI Personalization (Used by ~23% of top apps; skip for pure AI chat)
* **Use Multi-Intent Selection:** Allow checkboxes ("Select all that apply") instead of radio buttons when asking user goals (+10% trial conversion benchmark, e.g., Headspace). Users rarely have just one pain point.
* **Conversational Microcopy:** Frame questions humanly (*"What part of your morning routine can we help with?"* vs. *"Select category"* -> +5.2% subscription lift).
* **Early Aesthetic Ownership:** Let users pick a theme, avatar, mascot name, or visual style (e.g., FocusFlight map style) during setup to trigger the **IKEA Effect** (psychological ownership).
* **Show the Unlocked Outcome & "Labor Illusion":** Never ask quiz questions and dump users onto a generic home screen. Follow quizzes with:
  1. A 2-4 second **Dynamic Synthesis Loader** checking off steps (*"Analyzing your goals...", "Calibrating schedule..."*) paired with a user testimonial.
  2. A **Personalized Outcome Screen** showing concrete projections (e.g., BitePal's exact target date chart, Endel's *"7x Focus collection ready"*, Brilliant's pre-filtered course home).

### D. Human & Intentional Touches
* Inject warmth at high-emotion milestones (post-signup or Aha moment):
  * A **Founder's Note** with a handwritten signature/sketch (One Year, Basecamp) or short founder welcome video (Airbnb).
  * **Contextual Micro-Celebrations:** Acknowledge real-time user inputs (e.g., subtle confetti if an entered birthday is upcoming, or milestone XP badges).

### E. Teach in Context, Never Upfront
* **Ban multi-step tooltip tours ("1 of 8 Next ->")** on first load--users dismiss them blindly.
* **Pre-Populated Empty States:** Never drop users into a blank canvas. Use interactive starter templates where the tutorial *is* the content (Notion, Things 3).
* **Persistent Activation Checklists:** Replace popups with a collapsible 4-6 item checklist widget (Zeigarnik Effect) with 1-2 items already checked off ("Create account [x]"). Benchmark: +10% 1-week retention.
* **Inline Reassurance:** Place microcopy directly beneath sensitive inputs explaining *why* data is needed (*"We won't email your shareholders; this only links their view"*). Validate password rules in real time with green checkmarks as the user types.

### F. Pre-Permission Priming
* **Never trigger native OS permission dialogs (Notifications, Location, Camera, Mic) cold.**
* Precede OS prompts with a custom primer screen at a moment of clear intent:
  * Frame the user benefit (*"I'll remind you to practice so it becomes a habit"*).
  * **Preview the exact artifact:** Show a realistic UI mockup of the actual notification they will receive (Centr).

### G. High-Converting, Delightful Paywalls (~22% of flows include paywalls)
* **Sequence:** Personalization Quiz -> Social Proof / Authority Screen (awards, review count) -> Custom Outcome Plan -> Paywall.
* **Trial Transparency:** Use a vertical timeline graphic (*Today: Instant access -> Day 5: Reminder email -> Day 7: Billing starts*) to eliminate "forgot-to-cancel" anxiety.
* **Thematic UI & Tailor-Made Plans:** Route users to a recommended tier based on quiz answers (+10-20% upgrade lift, Grammarly) or style offers around the app's metaphor (e.g., FocusFlight printing a boarding-pass discount ticket with haptic feedback).

### H. Cultural & Regional Adaptation
* **Western Markets (US/EU):** Favor generous whitespace, 1 primary action per screen, progressive disclosure.
* **Eastern Markets (CN/JP/KR):** Users often equate higher information density, upfront feature visibility, and scannable badges with transparency and efficiency. Match density to target market norms.

---

## 3. Visual Design, Ergonomics & Motion System

Apply these concrete UI specifications when generating components, CSS/Tailwind, or SwiftUI/React Native layouts.

### A. Layout Architecture & Thumb-Zone Ergonomics
* **Mobile Viewport Structure (Bottom-Up Construction):**
  * **Top Bar (48-56px):** Thin segmented or continuous progress bar (`4px-6px` height, rounded caps), Back chevron (`44x44px` tap target) on left, low-emphasis `Skip` button (`text-sm`, muted color) on right when non-mandatory.
  * **Visual / Hero Stage (Top 40-50%):** Live UI preview, interactive widget, or focused illustration. Avoid generic corporate vector art.
  * **Copy & Input Zone (Middle):** Left-aligned for forms/quizzes (faster vertical scanning); center-aligned *only* for brief celebratory or welcome screens.
  * **Sticky Bottom Action Zone (Thumb Zone):** Pin the primary CTA button at the bottom with `16px-24px` horizontal padding and `24px-34px` safe-area bottom inset. Keep CTA above the virtual keyboard when inputs are focused (`inputMode` / `KeyboardAvoidingView`).
* **Desktop / Web Split Layout:**
  * Left/Center (`max-w-md`, `400-480px`): Clean form, quiz cards, and progress indicator with generous padding (`32px-48px`).
  * Right Panel (`50%` viewport width on `lg+` screens): Live reactive preview of the user's workspace updating in real time as they type their name, pick a theme, or select modules.

### B. Typography & Scannability Scale
95% of onboarding clarity comes from typographic hierarchy. Enforce a 2-second scan test:
* **Step Headline (H1):** `24px-28px` mobile / `28px-32px` desktop, `font-semibold` or `font-bold`, tight tracking (`-0.02em`), line-height `1.2-1.25`. Max 2 lines.
* **Supporting Subtitle:** `15px-16px`, `font-normal`, muted foreground (`65-75%` opacity / neutral-500), line-height `1.45-1.5`. Max `35-45` characters per line on mobile (`60ch` web).
* **Interactive Option Cards / Inputs:** `16px` minimum on mobile inputs (prevents iOS Safari auto-zoom), `font-medium`.
* **Reassurance / Legal Microcopy:** `12px-13px`, muted color, positioned `8px-12px` below CTA or input with a subtle lock/shield icon when addressing privacy.

### C. Color, Surface & Selection States
* **Strict Visual Focal Point:** Exactly **one** high-contrast filled Primary CTA button per screen. Secondary actions ("I already have an account", "Maybe later") must use ghost/text-only styling.
* **Interactive Selection Cards (Quiz / Multi-Intent):**
  * Default state: Subtle surface fill or `1px` neutral border, `12px-16px` border-radius, `14px-18px` internal padding, leading icon/emoji (`20px-24px`) + concise label + optional 1-line sublabel.
  * Selected state: **Never rely on color alone** (WCAG AA). Combine `2px` brand/accent border + `5-10%` tinted background fill + explicit trailing checkmark/filled indicator + subtle scale bounce (`scale: 0.98 -> 1.0`).
* **Contrast:** Maintain ≥ `4.5:1` for body/labels and ≥ `3:1` for input borders, progress tracks, and unselected card outlines in both Light and Dark modes.

### D. Motion, Micro-Interactions & Haptics
Motion makes multi-step flows feel continuous and fast rather than fragmented:
* **Screen-to-Screen Transitions:** Horizontal shared-axis slide + fade (`x: 24px -> 0`, `opacity: 0 -> 1`, `220ms-280ms`, `cubic-bezier(0.22, 1, 0.36, 1)`) while keeping the top progress bar persistent and smoothly interpolating width (`300ms` ease-out).
* **Staggered Option Reveal:** Stagger quiz cards by `30ms-40ms` max (cap total stagger under `200ms` so fast tappers are never blocked).
* **Auto-Advance vs. Explicit Continue:**
  * Single-select quiz steps *may* auto-advance after a `250ms` selection highlight delay so users see their tap registered.
  * Multi-select and text-input steps **must** use an explicit sticky `Continue` button that transitions from disabled/muted to active once ≥1 valid input exists.
* **Tactile Feedback (Mobile):** Trigger light selection haptics on quiz card taps, medium impact on milestone completion, and subtle error shake (`±6px` horizontal, `300ms`) on invalid OTP/form submission.
* **Accessibility:** Always honor `prefers-reduced-motion`--replace spatial slides and confetti bursts with crisp `150ms` cross-fades.

### E. Form & Input Friction Eradication
* **Auth Priority:** Lead with 1-tap SSO (Continue with Apple / Google / Passkeys), followed by magic link or OTP, avoiding password creation unless required.
* **Smart Keyboards & Autofill:** Enforce explicit attributes on every input (`type="email"`, `inputMode="numeric"`, `autoComplete="one-time-code"` for OTPs, `autoFocus` on single-input screens).

---

## 4. Execution Workflow

Whenever asked to design, critique, or build an onboarding experience, execute these steps in order:

1. **Diagnose & Map (Brief Output):**
   * Identify the **Product Archetype**, **Aha Moment**, and **Target Flow Length**.
   * Output a concise screen-by-screen flow map justifying *why* each step exists (cut any step that neither personalizes the product, builds trust, nor advances toward the Aha moment).
2. **Design & Build:**
   * Implement outcome-driven copy, multi-intent selection where relevant, inline validation, labor-illusion synthesis states, and sticky thumb-zone ergonomics.
   * Build responsive, accessible components with smooth transitions and realistic pre-populated empty states (no `Lorem ipsum`).
3. **Self-Audit Against Anti-Patterns (Mandatory Check):**
   * [ ] Did I accidentally build a skippable 3-slide feature tour? *(Replace with interactive value or outcome pitch).*
   * [ ] Are users forced to sign up before seeing value when deferred auth is possible?
   * [ ] If asking personalization questions, do I visibly demonstrate how those answers changed the user's plan/workspace?
   * [ ] Are OS permissions preceded by a benefit-driven primer?
   * [ ] Are mobile inputs `>=16px` with proper `inputMode`/`autoComplete` and sticky bottom CTAs?
   * [ ] Does the post-onboarding destination have a pre-populated state or 4-6 step checklist instead of a blank screen?
