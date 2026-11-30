#!/usr/bin/env bash
set -euo pipefail

if (( $# < 2 || $# > 3 )); then
    echo "Uso: $0 <pasta-tools> <pasta-projects> [pasta-project-07]" >&2
    exit 1
fi

root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
tools=$(cd "$1" && pwd)
projects=$2
project07=${3:-$projects/07}

if [[ ! -f "$tools/CPUEmulator.sh" ]]; then
    echo "CPUEmulator.sh ausente em $tools" >&2
    exit 1
fi

(cd "$root" && mvn clean package)
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT

tests=(07/StackArithmetic/{SimpleAdd,StackTest} 07/MemoryAccess/{BasicTest,PointerTest,StaticTest})
# O script da Parte 1 passa a pasta do Project 07 como terceiro argumento.
if (( $# == 2 )); then
    tests+=(08/ProgramFlow/{BasicLoop,FibonacciSeries}
            08/FunctionCalls/{SimpleFunction,NestedCall,FibonacciElement,StaticsTest})
fi

run_test() {
    local test_path=$1 name=${1##*/} source dest input output
    source="$projects/$test_path"
    if [[ $test_path == 07/* ]]; then
        source="$project07/${test_path#07/}"
    fi
    dest="$work/$name"
    mkdir "$dest" || return 1
    cp "$source/"*.vm "$source/$name.tst" "$source/$name.cmp" "$dest/" || return 1

    case "$name" in
        NestedCall|FibonacciElement|StaticsTest) input=$dest ;;
        *) input="$dest/$name.vm" ;;
    esac
    java -jar "$root/target/vmtranslator.jar" "$input" || return 1
    if ! output=$(cd "$tools" && bash CPUEmulator.sh "$dest/$name.tst" 2>&1); then
        printf '%s\n' "$output" >&2
        return 1
    fi
    printf '%s\n' "$output"
    [[ $output == *"Comparison ended successfully"* ]]
}

passed=0
for test_path in "${tests[@]}"; do
    if run_test "$test_path"; then
        echo "[PASSOU] $test_path"
        passed=$((passed + 1))
    else
        echo "[FALHOU] $test_path"
    fi
done

echo "Aprovados: $passed/${#tests[@]}"
(( passed == ${#tests[@]} ))
