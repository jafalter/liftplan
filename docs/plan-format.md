# Workout plan format

LiftPlan imports and exports workout plans as YAML or JSON. Both use the same fields and
structure. This page describes `formatVersion: 2`.

[Version 1](#version-1) files stay valid. A full 8-week plan in version 1 is in
[`examples/sustain.yaml`](../examples/sustain.yaml) and
[`examples/sustain.json`](../examples/sustain.json).

## Example

```yaml
formatVersion: 2
name: Example plan
routines:
  mobility-flow:
    group: { type: flow, rounds: 2, restBetweenRounds: 60 }
    exercises:
      - exercise: inchworm
        sets:
          - { count: 1, reps: 5 }
      - exercise: hip-opener
        perSide: true
        sets:
          - { count: 1, seconds: 30 }
  jump-rope:
    interval: { work: 30, rest: 30, rounds: 10 }
weeks:
  - name: Week A
    sessions:
      - name: Lift I
        kind: lift
        exercises:
          - exercise: barbell-squat
            sets:
              - { count: 1, reps: 5, percent: 70 }
              - { count: 3, reps: 5, percent: 80, restSeconds: 180 }
          - exercise: barbell-reverse-lunge
            perSide: true
            sets:
              - { count: 3, reps: 10, rir: 1-2 }
          - exercise: lat-pulldown
            optional: true
            sets:
              - { totalReps: 100, percent: 60, dropRule: Go lighter when a set falls under 5 reps }
      - name: Regen
        kind: regen
        durationMinutes: 40
        exercises:
          - exercise: face-pull
            sets:
              - { count: 3, reps: 15, band: medium }
          - chooseOne:
              - routine: jump-rope
              - routine: mobility-flow
                hint: Pick when tired
  - name: Week B
    deload: true
    sessions:
      - name: Lift I
        exercises:
          - exercise: barbell-squat
            sets:
              - { count: 2, reps: 3, percent: 80 }
tips:
  barbell-squat:
    - Brace before you descend
oneRepMaxKg:
  barbell-squat: 100
```

The same plan as JSON:

```json
{
  "formatVersion": 2,
  "name": "Example plan",
  "routines": {
    "mobility-flow": {
      "group": { "type": "flow", "rounds": 2, "restBetweenRounds": 60 },
      "exercises": [
        { "exercise": "inchworm", "sets": [{ "count": 1, "reps": 5 }] },
        {
          "exercise": "hip-opener",
          "perSide": true,
          "sets": [{ "count": 1, "seconds": 30 }]
        }
      ]
    },
    "jump-rope": { "interval": { "work": 30, "rest": 30, "rounds": 10 } }
  },
  "weeks": [
    {
      "name": "Week A",
      "sessions": [
        {
          "name": "Lift I",
          "kind": "lift",
          "exercises": [
            {
              "exercise": "barbell-squat",
              "sets": [
                { "count": 1, "reps": 5, "percent": 70 },
                { "count": 3, "reps": 5, "percent": 80, "restSeconds": 180 }
              ]
            },
            {
              "exercise": "barbell-reverse-lunge",
              "perSide": true,
              "sets": [{ "count": 3, "reps": 10, "rir": "1-2" }]
            },
            {
              "exercise": "lat-pulldown",
              "optional": true,
              "sets": [
                {
                  "totalReps": 100,
                  "percent": 60,
                  "dropRule": "Go lighter when a set falls under 5 reps"
                }
              ]
            }
          ]
        },
        {
          "name": "Regen",
          "kind": "regen",
          "durationMinutes": 40,
          "exercises": [
            {
              "exercise": "face-pull",
              "sets": [{ "count": 3, "reps": 15, "band": "medium" }]
            },
            {
              "chooseOne": [
                { "routine": "jump-rope" },
                { "routine": "mobility-flow", "hint": "Pick when tired" }
              ]
            }
          ]
        }
      ]
    },
    {
      "name": "Week B",
      "deload": true,
      "sessions": [
        {
          "name": "Lift I",
          "exercises": [
            {
              "exercise": "barbell-squat",
              "sets": [{ "count": 2, "reps": 3, "percent": 80 }]
            }
          ]
        }
      ]
    }
  ],
  "tips": { "barbell-squat": ["Brace before you descend"] },
  "oneRepMaxKg": { "barbell-squat": 100 }
}
```

## Fields

An **id** consists of lowercase letters, digits and single hyphens, for example `barbell-squat`.

### Plan

| Field | Required | Meaning |
| --- | --- | --- |
| `formatVersion` | yes | `2` |
| `name` | yes | Name of the plan |
| `weeks` | yes | List of weeks. After the last one, the plan starts again from the first |
| `routines` | no | [Routines](#routines) by id |
| `weekTemplates` | no | [Week templates](#week-templates) by id |
| `tips` | no | Your tips per exercise id, each a list of short texts |
| `oneRepMaxKg` | no | Your one-rep max in kg per exercise id, above 0 and up to 1000 |
| `library` | no | [Your own exercises and tips](#library), for a backup |

### Week

Use either `sessions` or `template`.

| Field | Required | Meaning |
| --- | --- | --- |
| `name` | yes | For example `Week A` |
| `sessions` | yes, or `template` | List of training sessions, in order. They are not tied to calendar days |
| `template` | yes, or `sessions` | Id of a week template that has the sessions |
| `deload` | no | `true` if the week is already a deload as written, so the app does not reduce it again. Default `false` |

### Session

| Field | Required | Meaning |
| --- | --- | --- |
| `name` | yes | For example `Lift I` |
| `exercises` | yes | List of entries, in order. See below |
| `kind` | no | `lift`, `regen` or `challenge` |
| `durationMinutes` | no | About how long it takes, 1 to 1000 |
| `score` | no | `rounds` or `time`: what to compare with last time. Only with `kind: challenge` |

### Entries of a session

Each entry in `exercises` is one of these:

| Entry | Recognised by | More fields |
| --- | --- | --- |
| Exercise | `exercise` | See [Exercise](#exercise) |
| Group | `group` | `exercises`, and optionally a `name`. See [Group](#group) |
| Routine | `routine` | None. The id must be defined in `routines` |
| Choice | `chooseOne` | None. See [Choice](#choice) |

All of them can also have:

| Field | Meaning |
| --- | --- |
| `optional` | `true` for something you may leave out, such as a finisher. Default `false` |
| `note` | Short text for this entry in this session. General advice belongs in `tips` |

### Exercise

| Field | Required | Meaning |
| --- | --- | --- |
| `exercise` | yes | Exercise id |
| `perSide` | no | `true` if all work is per arm or leg. Default `false` |

It also needs exactly one of these:

| Field | Meaning |
| --- | --- |
| `sets` | List of [sets](#set) |
| `interval` | `work` and `rest` in seconds, and `rounds`. For example `{ work: 30, rest: 30, rounds: 10 }` |
| `scheme: ladder` | One set per entry in `steps`, which are the reps. See [Ladder](#ladder) |

### Set

One entry stands for `count` equal sets. If the weight or reps change, add another entry.

| Field | Meaning |
| --- | --- |
| `count` | Number of sets, 1 to 1000. Required, but not possible with `totalReps` |
| `perSide` | Optional. `true` if only this set is per arm or leg |
| `restSeconds` | Optional. Rest after each set, 1 to 86400 |
| `rir` | Optional. Reps in reserve: a number from 0 to 10, or a range such as `1-2`. In JSON a range needs quotes |
| `dropRule` | Optional, only with `totalReps`. Short text on what to do when the sets get too short |

Exactly one target:

| Field | Meaning |
| --- | --- |
| `reps` | Reps in each set, 1 to 1000 |
| `seconds` | Duration of each set, 1 to 86400 |
| `meters` | Distance of each set, 1 to 100000 |
| `totalReps` | This many reps in as few sets as possible, 1 to 1000 |

At most one load. Leave it out for bodyweight:

| Field | Meaning |
| --- | --- |
| `percent` | Percentage of your one-rep max, above 0 and up to 200. Without a one-rep max the app shows the percentage |
| `kg` | Fixed weight, above 0 and up to 1000 |
| `band` | `light`, `medium` or `heavy` |
| `rm` | The weight you could lift for this many reps, for example `15` |

### Ladder

```yaml
- exercise: single-arm-row
  scheme: ladder
  steps: [15, 10, 5]
  rm: 15
  restSeconds: [60, 30]
```

`steps` needs at least 2 entries. `restSeconds` is either one number for every pause, or a list
with one rest between each two steps. The load fields and `rir` are the same as for a set.

### Group

Several exercises done as one unit. `exercises` can only contain exercises.

| Field in `group` | Required | Meaning |
| --- | --- | --- |
| `type` | yes | `circuit`, `flow` or `superset` |
| `rounds` | yes | How many times to go through it, 1 to 1000 |
| `restBetweenRounds` | no | Seconds, 1 to 86400 |

### Choice

`chooseOne` lists at least 2 entries, of which you do one. An option can be an exercise, group or
routine, but not another choice. Each can have a `hint`, such as `Pick when tired`.

### Routines

A routine is defined once under `routines` and used with `routine: <id>`. It is either a group or
an exercise. For an exercise you can leave out `exercise` if it has the same id as the routine,
like `jump-rope` above. A `note` where the routine is used replaces the one in the routine.

### Week templates

```yaml
weekTemplates:
  rotation-x:
    sessions:
      - name: Lift I
        exercises:
          - exercise: barbell-squat
            sets:
              - { count: 3, reps: 5, percent: 80 }
weeks:
  - { name: Week 1, template: rotation-x }
  - { name: Week 3, template: rotation-x }
```

### Library

An export with your own data has this section. It changes the exercise library of the app, not only
this plan.

```yaml
library:
  exercises:
    clamshell:
      name: Clamshell
      muscles: [glutes]
      equipment: [band]
  tips:
    barbell-squat:
      - Belt from 100 kg
```

| Field | Meaning |
| --- | --- |
| `exercises` | Own exercises by id. `name` is required |
| `tips` | Edited tips by exercise id. They replace all other tips for the exercise, also those in the `tips` of the plan. An empty list means no tips |

`muscles` lists the main one first: `chest`, `back`, `lower-back`, `traps`, `shoulders`, `biceps`,
`triceps`, `forearms`, `core`, `glutes`, `quads`, `hamstrings`, `adductors`, `abductors`, `calves`.

`equipment`: `barbell`, `ez-bar`, `dumbbell`, `cable`, `machine`, `smith-machine`, `bodyweight`,
`band`, `other`.

## Deloads

| | Comeback | Deload week |
| --- | --- | --- |
| `percent` and `kg` | × 80% | × 60% |
| Sets, `totalReps` and interval rounds | as written | half, rounded up |
| Groups | as written | half the rounds. With 1 round, half the sets instead |
| Ladder steps, `band`, `rm`, `seconds`, `meters` | as written | as written |

Reps in reserve are not shown during a deload.

## What happens on import

- The whole file is checked first. If anything is wrong, nothing is imported and every problem
  is listed with its location, for example
  `weeks[0].sessions[1].exercises[2].sets[0].reps: is missing`.
- Field names that are not listed here are errors, so that typing mistakes are noticed.
- An exercise id that is not in the app's library gives a warning only. The exercise is imported
  and shown without a demonstration. You can add your own image or video to it in the app.
- Tips that you edited in the app stay as they are, also if the plan has other `tips` for the same
  exercise. Only a file with a `library` replaces them. "Bring back the original tips" shows those of the plan.
- Lists must have at least one entry, and texts must not be empty. Only the tips in `library` can be
  an empty list.

## Good to know

- Comments in a YAML file are not kept when the plan is exported again. Use `note` or `tips`
  for anything you want to keep.
- Exports always use version 2, also if the plan was imported from version 1.
- Not supported: rep ranges.

## Version 1

Version 1 files have `formatVersion: 1` and can only use these fields:

- Plan: `name`, `weeks`, `tips`, `oneRepMaxKg`
- Week: `name`, `sessions`, `deload`
- Session: `name`, `exercises`
- Exercise: `exercise`, `sets`, `optional`, `note`, `perSide`
- Set: `count` and `reps`, or `totalReps`; `percent`, `rir`

To use anything else, change the first line to `formatVersion: 2`. Nothing else has to change.
