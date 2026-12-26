# LiftPlan: plan

Personal, offline Android app that shows the next workout. Logging stays on pen and paper.

## Exercises and media
- MoveKit is dropped: its animations need a paid licence.
- First choice: wger videos (93 exercises, all main lifts), CC BY-SA 4.0. Trimmed to one short loop, muted and compressed; the originals total 1.7 GB.
- Fallback: Everkinetic start/end drawings (about 250 exercises), CC BY-SA 4.0, looped as two frames.
- Everything is bundled in the app. `MEDIA_LICENSES.md` and an in-app credits screen list author, source and changes per file.
- Exercises without media show tips only; you can add your own image or video on the phone.
- Library: search, filter by muscle or equipment. Detail view: looping media and bullet tips you can add, edit, reorder and reset. The starter tips are our own text.

## Plans
- Plan > weeks (A, B, C, repeating) > sessions (Lift I, II, III) > exercises with sets, reps and % of 1RM.
- Also supported: total-rep targets, optional exercises, notes, reps per side, reps in reserve and planned deload weeks. Details are in issue #2.
- You enter a 1RM per exercise; the app shows kg, rounded to 2.5 (adjustable). No 1RM means it shows only the %. Bodyweight exercises can omit the %.
- Sessions follow order, not calendar days. Plans are edited in the app or by file.

## Home screen
- Shows the next session with sets, reps and kg. Tapping an exercise opens its detail view.
- Finished and Skipped both move to the next session. The last action can be undone.
- Comeback deload: this session only, same sets and reps, weight x 0.8.
- Deload week: the rest of the current week, half the sets (rounded up), weight x 0.6; then the rotation continues.
- Deloads can be switched off again before finishing. They never stack, the deload week button is off in planned deload weeks, and the percentages are adjustable.

## Import and export
- One versioned schema for JSON and YAML, documented with examples in `docs/plan-format.md`.
- Files hold the plan and custom tips; 1RMs are an optional extra on export.
- Import checks the whole file first, names the exact field at fault, and asks before replacing a plan.

## Technical
- Kotlin, Jetpack Compose, Room, Media3, kotlinx.serialization. Android 10+. No account, no network permission.
- Rotation, deload and kg logic live in a pure Kotlin module with unit tests.
- Code is MIT; media stays CC BY-SA 4.0. APKs are published on GitHub Releases.

## Milestones
1. Install JDK, Android SDK and ffmpeg; project skeleton; CI that builds and tests.
2. Schema, parser, rotation and deload logic, format README. Check: export then import gives an identical plan.
3. Media script, library, detail view and adding your own media. Check: main lifts play in flight mode, and every file has a credit.
4. Home screen. Check: a full A-B-C cycle with both deloads and undo, including after an app restart.
5. Plan editor and import/export screens. Check: a plan built on the phone survives export and import.
6. Signed release APK. Check: installed and used on your phone.

## Risks
- I have not watched the wger videos yet. Milestone 3 starts by reviewing the main lifts; poor ones use the drawing.
- Bundled video could make the app large. Target: under 150 MB, with drawings replacing less-used videos if needed.
