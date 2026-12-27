#!/bin/sh
# Prints the section of CHANGELOG.md for a version, for example: tools/release_notes.sh 1.0.0
# Fails if there is none.
awk -v heading="## $1" '
    /^## / { inside = ($0 == heading); next }
    inside { print; if (NF) found = 1 }
    END { exit !found }
' CHANGELOG.md
