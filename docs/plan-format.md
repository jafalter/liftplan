# Workout plan format

LiftPlan imports and exports workout plans as YAML or JSON. Both use the same fields and
structure. This page describes `formatVersion: 1`.

A full 8-week plan is in [`examples/sustain.yaml`](../examples/sustain.yaml) and
[`examples/sustain.json`](../examples/sustain.json).

## Example

```yaml
formatVersion: 1
name: Example plan
weeks:
  - name: Week A
    sessions:
      - name: Lift I
        exercises:
          - exercise: barbell-squat
            sets:
              - { count: 1, reps: 5, percent: 70 }
              - { count: 3, reps: 5, percent: 80 }
          - exercise: barbell-reverse-lunge
            perSide: true
            sets:
              - { count: 3, reps: 10, rir: 1-2 }
          - exercise: lat-pulldown
            optional: true
            note: Race to 100
            sets:
              - { totalReps: 100, percent: 60 }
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
  "formatVersion": 1,
  "name": "Example plan",
  "weeks": [
    {
      "name": "Week A",
      "sessions": [
        {
          "name": "Lift I",
          "exercises": [
            {
              "exercise": "barbell-squat",
              "sets": [
                { "count": 1, "reps": 5, "percent": 70 },
                { "count": 3, "reps": 5, "percent": 80 }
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
              "note": "Race to 100",
              "sets": [{ "totalReps": 100, "percent": 60 }]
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
  "tips": {
    "barbell-squat": ["Brace before you descend"]
  },
  "oneRepMaxKg": {
    "barbell-squat": 100
  }
}
```

## Fields

### Plan

| Field | Required | Meaning |
| --- | --- | --- |
| `formatVersion` | yes | Always `1` |
| `name` | yes | Name of the plan |
| `weeks` | yes | List of weeks. After the last one, the plan starts again from the first |
| `tips` | no | Your tips per exercise id, each a list of short texts |
| `oneRepMaxKg` | no | Your one-rep max in kg per exercise id, above 0 and up to 1000 |

### Week

| Field | Required | Meaning |
| --- | --- | --- |
| `name` | yes | For example `Week A` |
| `sessions` | yes | List of training sessions, in order. They are not tied to calendar days |
| `deload` | no | `true` if the week is already a deload as written, so the app does not reduce it again. Default `false` |

### Session

| Field | Required | Meaning |
| --- | --- | --- |
| `name` | yes | For example `Lift I` |
| `exercises` | yes | List of exercises, in order |

### Exercise

| Field | Required | Meaning |
| --- | --- | --- |
| `exercise` | yes | Exercise id: lowercase letters, digits and single hyphens, for example `barbell-squat` |
| `sets` | yes | List of sets |
| `optional` | no | `true` for exercises you may leave out, such as a finisher. Default `false` |
| `note` | no | Short text for this exercise in this session. General advice belongs in `tips` |
| `perSide` | no | `true` if the reps are per arm or leg. Default `false` |

### Set

Use either `count` and `reps`, or `totalReps`.

| Field | Meaning |
| --- | --- |
| `count` | Number of sets, 1 to 1000 |
| `reps` | Reps in each set, 1 to 1000 |
| `totalReps` | This many reps in as few sets as possible, 1 to 1000 |
| `percent` | Optional. Percentage of your one-rep max, above 0 and up to 200 |
| `rir` | Optional. Reps in reserve: a number from 0 to 10, or a range such as `1-2`. In JSON a range needs quotes |

If the weight or reps change between sets, add one entry per group of equal sets.

## What happens on import

- The whole file is checked first. If anything is wrong, nothing is imported and every problem
  is listed with its location, for example
  `weeks[0].sessions[1].exercises[2].sets[0].reps: is missing`.
- Field names that are not listed here are errors, so that typing mistakes are noticed.
- An exercise id that is not in the app's library gives a warning only. The exercise is imported
  and shown without a demonstration.
- Lists must have at least one entry, and texts must not be empty.

## Good to know

- Comments in a YAML file are not kept when the plan is exported again. Use `note` or `tips`
  for anything you want to keep.
- Not supported in version 1: rest times, supersets, timed sets, rep ranges and weights fixed
  in kg.
