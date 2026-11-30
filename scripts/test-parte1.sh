#!/usr/bin/env bash
set -euo pipefail

if (( $# < 1 || $# > 2 )); then
    echo "Uso: $0 <pasta-nand2tetris> [pasta-project-07]" >&2
    exit 1
fi

exec bash "$(dirname "${BASH_SOURCE[0]}")/test-oficiais.sh" \
    "$1/tools" "$1/projects" "${2:-$1/projects/07}"
