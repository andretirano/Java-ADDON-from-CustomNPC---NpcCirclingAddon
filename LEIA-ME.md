# NPC Circling AI — addon para CustomNPCs (Forge 1.20.1)

Faz NPCs do CustomNPCs circularem o alvo e revezarem os ataques (estilo "Wait Your Turn"):
só algumas vagas de ataque por alvo (padrão 5); quem fica sem vaga circula a 6–8 blocos
e entra quando uma vaga abre.

## Como usar no jogo
1. Coloque o `.jar` deste addon na pasta `mods`, junto com o CustomNPCs (Forge 1.20.1).
2. Abra o menu do NPC (varinha do CustomNPCs, em criativo) e vá na aba **AI**.
3. Logo **abaixo da janela** aparece o botão **"IA de circulação (revezar)"**. Clique nele.
4. Ligue a circulação, ajuste vagas / raio / agressividade e clique em **Salvar**.

A opção é por NPC e vem **desligada** por padrão, então nada muda nos NPCs que você não ativar.
Ela só age quando "On Found Enemy" está em Retaliate e o NPC não usa arma de longo alcance.
O modo de movimento (terrestre/voador/nadador) é lido do próprio CustomNPCs.

## Como gerar o .jar sem instalar nada (GitHub)
1. Crie uma conta em github.com e um repositório novo (pode ser privado).
2. Envie para ele **o conteúdo desta pasta** (arraste os arquivos e pastas, incluindo `.github`).
   Importante: a pasta oculta `.github` precisa ir junto.
3. Abra a aba **Actions** do repositório. O build começa sozinho (leva uns 5–10 minutos).
4. Quando terminar (check verde), clique na execução e baixe **npccircling-jar** em *Artifacts*.
   Dentro do zip está o `npccircling-1.0.0.jar`.
5. Se o build falhar (X vermelho), abra a execução, copie o erro e me envie.

## Compatibilidade
- Nenhum mixin e nenhuma dependência de compilação do CustomNPCs: o addon fala com ele só por
  reflexão e por eventos do Forge. Se algo não for encontrado, usa um valor padrão.
- Os dados ficam nos dados persistentes da entidade (salvos junto com o NPC).
- O botão é desenhado por eventos de tela, sem alterar os botões do CustomNPCs.
- Suposição não verificada: movementType 1 = voador, 2 = nadador.

## Estrutura
- `ai/` — gerenciador de vagas e o goal de combate com circulação.
- `NpcGoalInjector` — adiciona/remove o goal nos NPCs conforme a configuração salva.
- `NpcCompat` — leitura (por reflexão) dos dados do CustomNPCs.
- `client/` — botão na aba AI e tela de configuração.
