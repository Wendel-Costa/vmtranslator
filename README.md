# VMTranslator

Tradutor da linguagem VM para Assembly Hack, desenvolvido
em Java como atividade da disciplina de Compiladores.

O projeto segue as especificacoes dos Projects 07 e 08
do curso Nand2Tetris (The Elements of Computing Systems).

## Integrantes

| Integrante | Matrícula |
|---|---|
| Wendel Davi Reis Costa | 2023035735 |
| Yasmin Mendes Ferreira | 2022003156 |

## Tecnologias

- Java 17
- Apache Maven
- JUnit 5
- Git e GitHub
- Nand2Tetris CPU Emulator

A linguagem Java foi escolhida por oferecer tipagem
estatica, organizacao modular, tratamento de excecoes, recursos adequados para implementar e testar
tradutores de linguagens, e também por ser a linguagem que utilizamos nas atividades anteriores.

## Objetivo

Implementar um tradutor capaz de converter programas
escritos na linguagem VM para instrucoes Assembly
da arquitetura Hack.

O desenvolvimento foi dividido em duas etapas:

- Parte 1: acesso a memoria e comandos aritmeticos
  e logicos.
- Parte 2: controle de fluxo, funcoes, chamadas,
  retornos, bootstrap e traducao de diretorios.

## Estrutura do projeto

```text
vmtranslator/
├── scripts/
│   ├── test-oficiais.sh
│   └── test-parte1.sh
├── src/
│   ├── main/
│   │   └── java/
│   │       ├── parser/
│   │       │   ├── Command.java
│   │       │   ├── CommandType.java
│   │       │   └── Parser.java
│   │       ├── codewriter/
│   │       │   └── CodeWriter.java
│   │       └── main/
│   │           └── Main.java
│   └── test/
│       └── java/
│           ├── parser/
│           │   └── ParserTest.java
│           ├── codewriter/
│           │   ├── CodeWriterTest.java
│           │   ├── MemoryAccessTest.java
│           │   └── StaticAccessTest.java
│           └── main/
│               └── MainTest.java
├── .gitignore
├── pom.xml
└── README.md
```

## Arquitetura

O tradutor e organizado em tres modulos principais.

### Parser

Responsavel pela leitura e interpretacao dos arquivos VM.

Suas responsabilidades incluem:

- Remocao de comentarios e linhas vazias.
- Tokenizacao dos comandos.
- Identificacao dos tipos de comandos.
- Extracao dos argumentos.
- Validacao sintatica.
- Identificacao de erros de entrada.

### CodeWriter

Responsavel pela traducao dos comandos VM para
instrucoes Assembly Hack.

Suas responsabilidades incluem:

- Gerenciamento da pilha.
- Operacoes aritmeticas e logicas.
- Comparacoes com tratamento de overflow.
- Acesso aos segmentos de memoria.
- Geracao de simbolos e rotulos unicos.
- Escrita do Assembly gerado.

### Main

Responsavel pela integracao dos modulos Parser e
CodeWriter.

Suas responsabilidades incluem:

- Recebimento dos argumentos da linha de comando.
- Validacao dos arquivos de entrada.
- Definicao do arquivo Assembly de saida.
- Encaminhamento dos comandos ao CodeWriter.
- Tratamento de erros.
- Preservacao de arquivos de saida anteriores
  quando uma traducao falha.

### Fluxo de traducao

```mermaid
flowchart TD
    A[Arquivo VM] --> B[Parser]
    B --> C[Comandos interpretados]
    C --> D[CodeWriter]
    D --> E[Arquivo Assembly Hack]
    E --> F[CPU Emulator]
```

## Requisitos

- Java Development Kit 17 ou superior.
- Apache Maven.
- Git.
- Ferramentas do Nand2Tetris para os testes oficiais.

No Fedora, as dependencias podem ser instaladas com:

```bash
sudo dnf install java-17-openjdk-devel maven git
```

## Compilacao

Clone o repositorio:

```bash
git clone https://github.com/Wendel-Costa/vmtranslator.git

cd vmtranslator
```

Compile o projeto e execute os testes:

```bash
mvn clean package
```

O executavel sera gerado em:

```text
target/vmtranslator.jar
```

## Execucao

Para traduzir um arquivo VM:

```bash
java -jar target/vmtranslator.jar caminho/Arquivo.vm
```

O arquivo Assembly sera gerado na mesma pasta:

```text
caminho/Arquivo.asm
```

Para traduzir um programa formado por vários arquivos VM, passe o diretório como entrada.

```bash
java -jar target/vmtranslator.jar caminho/Programa
```

O tradutor lê os arquivos `.vm` diretamente em `Programa/`, em ordem alfabética, e gera `caminho/Programa/Programa.asm`. Cada arquivo mantém seus próprios símbolos `static`. Quando o diretório contém `Sys.vm`, o Assembly começa com `SP = 256` e uma chamada a `Sys.init` com zero argumentos. A tradução de um arquivo individual começa pelo primeiro comando VM.

## Funcionalidades implementadas

### Parte 1 — Project 07

#### Comandos aritmeticos e logicos

- [x] add
- [x] sub
- [x] neg
- [x] eq
- [x] gt
- [x] lt
- [x] and
- [x] or
- [x] not

#### Segmentos de memoria

| Segmento | Push | Pop |
|---|---|---|
| constant | Implementado | Nao permitido |
| local | Implementado | Implementado |
| argument | Implementado | Implementado |
| this | Implementado | Implementado |
| that | Implementado | Implementado |
| temp | Implementado | Implementado |
| pointer | Implementado | Implementado |
| static | Implementado | Implementado |

#### Recursos adicionais

- [x] Remocao de comentarios.
- [x] Validacao dos comandos.
- [x] Validacao dos indices.
- [x] Comentarios VM no Assembly gerado.
- [x] Rotulos exclusivos nas comparacoes.
- [x] Tratamento de overflow em gt e lt.
- [x] Isolamento de variaveis estaticas por arquivo.
- [x] Tratamento de erros de traducao.

### Parte 2 — Project 08

- [x] label
- [x] goto
- [x] if-goto
- [x] function
- [x] call
- [x] return
- [x] Bootstrap
- [x] Traducao de diretorios

## Testes automatizados

Os testes automatizados utilizam JUnit 5.

Para executa-los:

```bash
mvn clean test
```

### Resultados dos testes JUnit

| Classe de teste | Testes aprovados |
|---|---:|
| ParserTest | 8 |
| CodeWriterTest | 13 |
| MemoryAccessTest | 9 |
| StaticAccessTest | 5 |
| MainTest | 16 |
| **Total** | **51** |

## Testes oficiais do Nand2Tetris

Os arquivos oficiais dos Projects 07 e 08 podem ser
obtidos por meio dos materiais disponibilizados
pelo professor ou pelo curso Nand2Tetris.

### Execução dos 11 testes oficiais

Na raiz do repositório, passe a pasta que contém `CPUEmulator.sh` e a pasta que contém os projetos `07/` e `08/`.

```bash
bash scripts/test-oficiais.sh /caminho/nand2tetris/tools /caminho/nand2tetris/projects
```

O script compila o tradutor, executa o JUnit e traduz uma cópia temporária de cada programa de teste. Para cada caso, o CPU Emulator executa o arquivo `.tst` e compara a saída com o arquivo `.cmp`. A execução completa termina com `Aprovados: 11/11`.

### Execucao automatizada do Project 07

```bash
bash scripts/test-parte1.sh /caminho/nand2tetris
```

Caso os arquivos de teste estejam em outra pasta:

```bash
bash scripts/test-parte1.sh \
    /caminho/nand2tetris \
    /caminho/projects/07
```

O script compila o projeto, executa os testes JUnit,
traduz os arquivos VM e utiliza o CPU Emulator para
verificar os resultados.

### Resultados — Project 07

| Teste | Funcionalidade | Resultado |
|---|---|---|
| SimpleAdd | Soma e constantes | Passou |
| StackTest | Aritmetica e logica | Passou |
| BasicTest | Segmentos de memoria | Passou |
| PointerTest | Segmento pointer | Passou |
| StaticTest | Segmento static | Passou |

Total: 5 de 5 testes oficiais aprovados.

### Resultados — Project 08

| Teste | Funcionalidade | Resultado |
|---|---|---|
| BasicLoop | Controle de fluxo | Passou |
| FibonacciSeries | Controle de fluxo | Passou |
| SimpleFunction | Funcoes e retorno | Passou |
| NestedCall | Chamadas aninhadas | Passou |
| FibonacciElement | Recursao e bootstrap | Passou |
| StaticsTest | Multiplos arquivos e static | Passou |

## Versionamento

O desenvolvimento utiliza commits incrementais,
com mensagens descritivas e responsabilidades
bem definidas.

A tag `parte1` identifica a versao correspondente
ao encerramento do Project 07, apos a aprovacao
dos cinco testes oficiais.

Para consultar essa versao:

```bash
git show parte1
```

Para listar as tags:

```bash
git tag
```

## Video de demonstracao

[Assistir à demonstração do VMTranslator no YouTube](https://youtu.be/MffDI7m1bE8?si=rzFJVTZ91tfJSzmH)

## Repositório

[Código e histórico de commits no GitHub](https://github.com/Wendel-Costa/vmtranslator)

## Referencias

- Nand2Tetris: https://www.nand2tetris.org/
- Project 07: https://www.nand2tetris.org/project07
- Project 08: https://www.nand2tetris.org/project08

## Situacao do projeto

As duas partes estão implementadas. Os 51 testes JUnit e os 11 testes oficiais dos Projects 07 e 08 passaram.
