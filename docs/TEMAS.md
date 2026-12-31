# Registro dos temas

Os visuais que o FitTreino já teve, em ordem. Um tema novo entra no fim, com o próximo número.

| Tema | Nome | Período | Código |
|---|---|---|---|
| 1 | Inicial | até 31/12/2026 | commit `d76e15c` |
| 2 | Ficha de treino | desde 31/12/2026 | atual |

As imagens mostram Treinos, Ver treino, Treino iniciado e Treinos no modo escuro.

## Tema 1: Inicial

Fundo cinza-claro, cartões sem contorno, cantos arredondados, um único destaque em ciano, letra sem serifa.

| | Fundo | Texto | Destaque |
|---|---|---|---|
| Claro | `#F4F6F6` | `#12181B` | `#006A73` |
| Escuro | `#0E1113` | `#ECEFF1` | `#4FDDE6` |

![Tema 1](temas/tema-1.png)

## Tema 2: Ficha de treino

Inspirado na ficha de papel da academia: tinta azul-marinho, linhas de tabela, títulos com serifa e
lápis vermelho para o que mudou. Usa a letra que já vem no Android, sem arquivos de fonte no app. O ícone é um halter
sobre papel pautado azul-marinho, sublinhado a lápis.

| | Fundo | Texto | Linhas | Botão | Vermelho |
|---|---|---|---|---|---|
| Claro | `#FBFCFE` | `#1E2B4F` | `#C9D3E8` | `#1E2B4F` | `#C02A23` |
| Escuro | `#10182B` | `#E6ECFA` | `#34415F` | `#C7D5F8` | `#FF8A80` |

![Tema 2](temas/tema-2.png)

## Para voltar a um tema

As cores, letras e cantos ficam em `app/src/main/java/com/example/ui/theme/`, as cores dos desenhos em
`ui/components/ExerciseFigure.kt` e o fundo de abertura em `res/values*/colors.xml`. A disposição das
telas do tema 1 está no commit indicado.
