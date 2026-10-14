# Adopt Material 3 Expressive as the design system (v2)

Context: the app's current visual direction is the "One UI 8.5 / Calm+Glow" token system
(`docs/design/one_ui_design_spec.md`, Intent 4, only partially delivered), and a flow-first
rebuild started on 2026-10-14. **Decision: the rebuild targets full Material 3 Expressive**
(the `m3e.c5inco.dev` vocabulary; Cider-grade tactility): M3E components and
`MaterialExpressiveTheme`, expressive `MotionScheme` as the default motion, spring physics and
morphing transitions, haptics on primary interactions (reduced-motion accessibility still
honored). Dependencies move to newest-available channels with no version pins (material3 line
was `1.13.0-alpha02` at decision time). `docs/design/` (One UI kit + mockups) becomes
historical; Intent 4's work items are closed as superseded.

Considered options: *hybrid* (M3E components, keep the amber Calm+Glow tokens) — rejected:
two dialects, and "inconsistent" was a core complaint; *stay One UI 8.5* — rejected: direction
already abandoned once and blocks the expressive component set.

Consequences: alpha-API churn on every dependency bump (mitigate: CI gate restored before the
upgrade ticket, which lands before the UI rebuild); agents must stop treating the One UI spec
as authority (pointers updated in `AGENTS.md` / `CLAUDE.md`); surfaces adopt the official app's
vocabulary where it matches (Modos de luz, Escenas capturadas, Acciones rápidas).

Status: accepted (2026-10-14).
