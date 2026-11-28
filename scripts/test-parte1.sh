#!/usr/bin/env bash
set -euo pipefail

if (( $# < 1 || $# > 2 )); then
    echo "Uso: $0 <pasta-nand2tetris> [pasta-project-07]" >&2
    exit 1
fi

ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
NAND2TETRIS="$(realpath -e -- "$1")"
PROJECT07="$(realpath -e -- "${2:-$NAND2TETRIS/projects/07}")"

TOOLS="$NAND2TETRIS/tools"
JAR="$ROOT/target/vmtranslator.jar"

if [[ ! -f "$TOOLS/CPUEmulator.sh" || ! -d "$PROJECT07" ]]; then
    echo "Erro: CPUEmulator.sh ou Project 07 nao encontrado." >&2
    exit 1
fi

# Compila o projeto e executa os testes JUnit.
cd "$ROOT"

mvn clean package

# Cria uma pasta temporaria para os testes oficiais.
# Assim, os arquivos originais nao sao modificados.
WORK="$(mktemp -d)"

trap 'rm -rf -- "$WORK"' EXIT

TESTS=(
    "StackArithmetic/SimpleAdd"
    "StackArithmetic/StackTest"
    "MemoryAccess/BasicTest"
    "MemoryAccess/PointerTest"
    "MemoryAccess/StaticTest"
)

PASSED=0
FAILED=0

for TEST in "${TESTS[@]}"; do

    NAME="${TEST##*/}"
    SOURCE="$PROJECT07/$TEST"
    DEST="$WORK/$NAME"

    printf '\n===== %s =====\n' "$NAME"

    mkdir -p -- "$DEST"

    # Copia somente os arquivos necessarios ao teste.
    if ! cp -- "$SOURCE/$NAME.vm" "$SOURCE/$NAME.tst" \
        "$SOURCE/$NAME.cmp" "$DEST/"; then

        echo "[FALHOU] Arquivos oficiais ausentes."

        FAILED=$((FAILED + 1))

        continue
    fi

    # Traduz o arquivo VM para Assembly.
    if ! java -jar "$JAR" "$DEST/$NAME.vm"; then

        echo "[FALHOU] Traducao do arquivo VM."

        FAILED=$((FAILED + 1))

        continue
    fi

    # Executa o teste oficial no CPU Emulator.
    if OUTPUT=$(cd "$TOOLS" && bash CPUEmulator.sh "$DEST/$NAME.tst" 2>&1); then

        printf '%s\n' "$OUTPUT"

        # Confirma explicitamente a mensagem de sucesso.
        if grep -Fq 'Comparison ended successfully' <<< "$OUTPUT"; then

            echo "[PASSOU] $NAME"

            PASSED=$((PASSED + 1))

        else

            echo "[FALHOU] Comparacao nao confirmada: $NAME"

            FAILED=$((FAILED + 1))
        fi

    else

        printf '%s\n' "$OUTPUT"

        echo "[FALHOU] Erro no CPU Emulator: $NAME"

        FAILED=$((FAILED + 1))
    fi
done

# Apresenta o resultado geral.
printf '\n===== RESULTADO DA PARTE 1 =====\n'

printf 'Aprovados: %s/%s\n' "$PASSED" "${#TESTS[@]}"

printf 'Falhas: %s\n' "$FAILED"

if (( FAILED != 0 )); then

    echo "Parte 1 ainda nao validada."

    exit 1
fi

echo "Todos os testes oficiais da Parte 1 passaram."