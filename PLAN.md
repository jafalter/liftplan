# LiftPlan: plan (draft)

Personal, offline Android app that shows the next workout. Logging stays on pen and paper. No app code exists yet; items marked **(assumed)** are open for your decision.

## Media licence
- MoveKit's metadata for 711 exercises is CC BY 4.0: bundle it and show the credit in the app.
- MoveKit's animations are not open. The free ones are watermarked 480p previews for development and evaluation only.
- Clean clips need a paid pack. Barbell squat, bench, deadlift and overhead press start at the Gym Pack (€239); Romanian deadlift needs Complete (€289).
- **(assumed)** Debug builds stream previews. Release builds play clips from a pack you buy and import on the phone.
- No clips, posters or MoveKit coaching text go in this public repo. Tips are our own text.

## Behaviour
- Library: search and filter by muscle or equipment; detail view has the looping animation and editable bullet tips.
- Plan structure: plan > weeks (A, B, C, repeating) > workouts (Lift I, II, III) > exercises. **(assumed)** "Lift I" is one training session.
- Each exercise has sets, reps and intensity. **(assumed)** Intensity is % of 1RM; you enter your 1RM per lift and the app shows kg, rounded to 2.5.
- Home: next workout, with Finished, Skipped and two deload buttons. Finished and Skipped both move to the next workout, with undo.
- **(assumed)** Comeback deload: this workout only, same sets and reps, weight x 0.8.
- **(assumed)** Deload week: the rest of the current week, half the sets, weight x 0.6; the rotation then continues.
- Plans are edited in the app as well as by import. **(assumed)** Rotation follows order, not calendar days.

## Import and export
- One versioned schema for JSON and YAML, documented in `docs/plan-format.md` with examples, using MoveKit slugs as exercise ids.
- Export includes custom tips; 1RMs are optional. Import validates first, reports the exact field at fault, and never overwrites a plan silently.

## Technical
- **(assumed)** Kotlin, Jetpack Compose, Room, Media3 and kotlinx.serialization; Android 10+; installed as an APK from GitHub Releases.
- Plan logic (rotation, deload, kg) is a pure Kotlin module with unit tests. The app never needs an account.
- This PC has no JDK on PATH and no Android SDK in the default location, so setup comes first.

## Milestones
1. Toolchain, project skeleton, CI that builds and tests.
2. Plan schema, JSON/YAML parser, rotation and deload logic, format README. Check: export then import gives an identical plan.
3. Library and detail view with tips and animation. Check: works in flight mode with imported clips.
4. Home screen with all four actions and undo. Check: a full A-B-C cycle, including after an app restart.
5. Plan editor, import/export screens, signed release APK. Check: installed and used on your phone.
