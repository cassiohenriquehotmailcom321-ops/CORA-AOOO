# Origem — plugin do Coração Primordial (Paper)

O item que foi o primeiro e depois se partiu nas 7 relíquias.

## Como instalar
1. Precisa de Java 21 e Maven.
2. Na pasta do projeto: `mvn package`
3. Copie `target/Origem.jar` para a pasta `plugins/` do servidor e reinicie.
4. Se o seu Paper não for 1.21.11, troque `paper.version` no `pom.xml`.
5. Para o visual, os jogadores precisam do resource pack "Origem Unica"
   (usa os modelos `breach:origin` e `breach:ghost`, `breach:zombie` etc.).

## Comandos (permissão `origem.admin`)
- `/origem give [jogador]` entrega o Coração Primordial
- `/origem reset` libera a Auto Repartição de novo (ela só acontece 1x por vez que o servidor liga)
- `/origem reload` recarrega o config.yml

## Habilidades
| Tecla | Habilidade | Recarga |
|---|---|---|
| Botão direito | Eco Primordial | 25 s |
| Shift + botão direito | Fragmentação | 50 s |
| Botão esquerdo (ou bater em alguém) | Clear: limpa quem está no cone à frente | 20 s |
| F | Auto Repartição (especial) | 1x por servidor ligado |

**Passiva:** quem carrega o Coração é invencível (menos na contagem da Auto Repartição, no void e com /kill).

**Fragmentos:** cada nick em `fragment-owners` (config.yml) recebe o seu fragmento do céu, automaticamente, depois da Auto Repartição.

Tudo pode ser ajustado em `config.yml`.

## Compilar sem instalar nada (GitHub Actions)
1. Crie um repositório vazio no github.com (pode ser privado).
2. Envie TODO o conteúdo desta pasta (inclusive a pasta oculta `.github`) pelo botão "Add file > Upload files".
3. Abra a aba **Actions**, espere o "Build Origem" ficar verde (1-2 min).
4. Clique na execução, baixe o **Origem-jar** em "Artifacts" e extraia o `Origem.jar`.
