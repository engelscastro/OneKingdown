# OneKingdown — Arquitetura, Estrutura e Manual do Desenvolvedor

> **Propósito deste documento:** Servir como fonte única de verdade (contexto completo) sobre o mod **OneKingdown**. Ao iniciar uma nova sessão de chat ou configurar o projeto em uma nova máquina, forneça este arquivo para que o assistente ou desenvolvedor conheça exatamente o estado atual do código, as versões exatas das APIs e o roadmap.

## 1. Visão Geral do Projeto

O **OneKingdown** é um mod de gerenciamento procedural de reinos para **Minecraft 26.3 (NeoForge 26.3.0.117)**. Ele transforma a experiência multiplayer/singleplayer em um sistema de construção, economia, recrutamento e defesa de reinos em formação circular simétrica ao redor de um portal central de invasões.

### Funcionalidades Já Implementadas

* **Lobby Aéreo de Espera e Configuração de Sala (`KingdomManager` & `RoomSetupScreen`):**
  * **Sala de Espera no Céu (`Y = 220`):** Ao entrar em um mundo sem reino ativo, `openRoomSetupForPlayer` constrói uma arena fechada de pedra, quartzo, lanternas do mar e vidro em `Y = 220` (`LOBBY_HALF_SIZE = 7`, `LOBBY_HEIGHT = 5`) e teleporta o jogador para lá com proteção (`RESISTANCE` e `SATURATION`) enquanto configura ou aguarda o início da partida.
  * **Tela Responsiva (`RoomSetupScreen`):** Adaptável a qualquer resolução/GUI Scale com texto escalado e barra de rolagem vertical ativada apenas quando necessário:
    * **Modo Host (dono da sala):** Gera e exibe o **Código da Sala** (`OKD-XXXX`) com botão para copiar, permite escolher de **1 a 5 reinos**, alternar **Mapa: Aberto / Fechado**, escolher o **Tamanho do Mapa** (**Pequeno: 300**, **Médio: 600** ou **Grande: 1000** blocos de raio até o centro) e configurar por slot: **Host / NPC / Player** e **Cor da Bandeira**.
    * **Modo Convidado:** Exibe o campo para digitar o código `OKD-XXXX` e entrar no próximo slot disponível (mantendo o convidado no lobby caso a contagem regressiva ainda esteja ativa).
  * **Geração em Fila + Contagem Regressiva:** Ao confirmar a sala, todos os reinos configurados (Host + slots `NPC`) entram na `kingdomBuildQueue` (`PendingKingdomBuild`) e são construídos gradualmente (**1 reino por segundo** no `onServerTick`) enquanto um timer regressivo de **5 segundos** (`LOBBY_COUNTDOWN_SECONDS`) é exibido na tela (*Title*, *Subtitle* e *ActionBar*). Ao concluir, todos os jogadores são teleportados simultaneamente para seus castelos — com `resetFallDistance()` e `MobEffects.SLOW_FALLING` (5 segundos) em `teleportToKingdom` para impedir dano de queda — e o lobby aéreo é removido (`removeSkyLobby`).

* **Formação Circular Rígida, Nível do Mar e Adaptação Dinâmica ao Bioma (`KingdomManager`, `KingdomData` & `CastleStructureBuilder`):**
  * **Formação Circular Travada (`ensureRoomFormationInitialized`):** Trata o centro da sala e todos os `N` slots como uma formação rígida (`centerX`, `centerZ`, `circleBaseAngle` salvos em `KingdomData.Room`), garantindo que todos os reinos nasçam exatamente sobre a circunferência de raio `room.kingdomSpacing` e igualmente espaçados ($\theta = \text{baseAngle} + \frac{2\pi \cdot \text{slotIndex}}{\text{totalSlots}}$).
  * **Restrição ao Nível do Mar (`SEA_LEVEL_Y = 63`):** Busca terra firme seca entre **`Y = 63` (`MIN_KINGDOM_Y`) e `Y = 68` (`MAX_KINGDOM_Y`)** (com bordas até `Y = 76`), evitando oceanos (`isSeaOrWaterAt`) e montanhas, e nivela o piso dos reinos e do portal central em **`Y = 63`**.
  * **Adaptação Dinâmica ao Bioma Real (`CastleStructureBuilder.resolveBiomePalette`):** Preserva 100% o bioma natural do mapa (sem sobrescrever biomas) e amostra o terreno natural ao redor do perímetro externo do reino para montar dinamicamente a `BiomePalette` (superfície, subsolo, borda, caminho, madeira, tronco, laje, cerca e pedra), adaptando plataforma, caminhos, construções procedurais e muralha a qualquer bioma (Planície, Deserto, Terras Áridas, Cerejeira, Bétula, Carvalho Escuro, Jardim Pálido, Taiga, Neve/Gelo, Savana, Selva, Pântano, Mangue, Cogumelos, Costa Pedregosa, etc.).
  * **Fundação Sólida Anti-Flutuação:** `prepareTerritoryPlatform` roda apenas na criação inicial (`tier <= 1`) e preenche abaixo da plataforma até encostar em terreno sólido natural (limitado a 18 blocos de profundidade) usando `FAST_BLOCK_FLAGS`.

* **Sistema de Diálogos e Alertas do Rei (`KingDialogueOverlay`, `KingDialoguePose` & `KingDialoguePayload`):**
  * **Overlay Não Bloqueante:** Exibe pergaminhos animados no topo da tela (abaixo da BossBar) sem pausar o jogo nem prender o cursor, com animação de entrada/saída e quebra automática de linhas adaptada à silhueta de cada pose.
  * **Três Poses Suportadas (`KingDialoguePose`):**
    * **`NORMAL` (`king_normal.png`):** Interação com o Rei (`KingdomNpcManager.handleNpcInteract`), saída do Lobby no início da partida (`KingdomManager.onServerTick`), subida de Tier (`KingdomManager.addXpAndCheckUpgrade`) e vitória sobre uma invasão (`InvasionManager.finishInvasion`).
    * **`EMERGENCY` (`king_emergency.png`):** Disparo imediato de alerta de emergência ao iniciar qualquer invasão (`InvasionManager.startInvasion`).
    * **`COMMAND` (`king_command.png`):** Confirmação visual de ordens táticas emitidas às tropas (`KingdomNpcManager.executeTroopCommand`) e de obras autorizadas ao Construtor Real (`PlaceStructurePayload`).

* **Estradas de Barro Conectando ao Centro (`buildDirtRoadToCenter`):** Todo reino gerado (Host, Convidado ou NPC) é conectado automaticamente ao ponto central de invasão da sala (`roomCenter`) por uma estrada de **5 blocos de largura** feita 100% de barro (`Blocks.MUD`), com base de barro compacto (`Blocks.PACKED_MUD`) ao cruzar água ou vazios e limpeza vertical de 4 blocos para passagem livre.

* **Progressão em Tiers e Preservação de Construções (`KingdomManager` & `CastleStructureBuilder`):**
  * Evolução de nível do reino e melhoria das estruturas sem teletransportar o jogador ao subir de tier (`KingdomManager.addXpAndCheckUpgrade`), disparando invasões no centro da sala ao atingir o tier correspondente.
  * **Limpeza Cirúrgica em Upgrades (`clearStructureFootprint`):** Nos upgrades (`tier >= 2`), apenas o espaço exato das 4 construções originais (Castelo, Quartel, Mina e Fazenda) é limpo e reconstruído, preservando intactas a Muralha da Cidade e todas as construções e baús feitos pelo jogador ou pelo Construtor.

* **Estruturas Principais, Líderes NPC, Construtor Real e Deduplicação (`CastleStructureBuilder` & `KingdomNpcManager`):** Posicionadas proporcionalmente ao tamanho do reino (`KingdomData.getBarracksPos()`, `getMinePos()` e `getFarmPos()`, ficando a $\approx 38$ blocos do centro em reinos $120 \times 120$):
  * **Castelo:** Abriga o **Rei** (núcleo do reino e ponto de respawn). No Tier 3+, utiliza o `.nbt` **`castelo_nv3.nbt`** ajustado em `-1` bloco no eixo Y (`.below()`). Todos os `.nbt` são colados com `.setIgnoreEntities(true)` para impedir duplicação de NPCs durante upgrades.
  * **Quartel (Barracks):** Abriga o **Líder da Guarda** (recrutamento de Guerreiros e Arqueiros).
  * **Mina (Mine):** Abriga o **Mestre da Mina** (recrutamento de Mineiros e produção de minérios).
  * **Fazenda (Farm):** Abriga o **Mestre da Fazenda** (recrutamento de Fazendeiros e produção de alimentos), evoluindo com `.nbt` específicos (`farm_house_nv2_by_potatoplaysgames` no Tier 2+ e `farm_house_nv4_by_norcik1` com `Rotation.CLOCKWISE_180` no Tier 4+) e baú de coleta na borda Sul.
  * **Construtor Real (`ROLE_BUILDER_UNIT`):** NPC dedicado que nasce no reino equipado com picareta de ferro, caminha até o canteiro de obras (seja uma estrutura `.nbt` ou a Muralha da Cidade) e ergue os blocos **de baixo para cima** com animação de braço e som de construção.
  * **Deduplicação Automática (`syncKingdomNpcs`):** Varre uma área ampliada (`centerY - 30` até `centerY + 80`) e garante no máximo 1 titular de cada liderança (`ROLE_KING`, `ROLE_GUARD_LEADER`, `ROLE_MINE_MASTER`, `ROLE_FARM_MASTER`, `ROLE_BUILDER_UNIT`), descartando cópias excedentes.

* **Comandos do General, Muralha da Cidade e Cobrança Híbrida (`GeneralCommandScreen`, `BuildableStructure`, `PlaceStructurePayload`, `ProgressiveStructureBuilder`):**
  * Overlay recolhível com **`K`**, menu de estruturas e tropas com **`G`**, guia 3D azul em partículas com rotação (**`R`**), cancelamento (**`X`**) e confirmação livre com **Clique Direito**.
  * **Muralha da Cidade (`CITY_WALL`):** Construída automaticamente ao redor de todo o perímetro `120 × 120` do reino, adaptada à paleta do bioma local, com torres de canto, passarela interna, ameias, portões cardeais e aberturas automáticas onde a estrada de barro encosta na borda — erguida camada por camada de baixo para cima pelo Construtor Real.
  * **Custos por Tier e Cobrança Híbrida (`KingdomNpcManager.consumeHybridResources`):** Cada estrutura possui custo em Madeira e Minérios escalado pelo `currentTier` do reino. A cobrança consome primeiro do inventário do General e completa retirando dos baús dentro do território do reino (isento no Criativo).
  * **Filtro por Modo de Jogo:** No modo **Sobrevivência**, apenas estruturas com `requiredTier <= currentTier` aparecem no menu e são aceitas pelo servidor (`Muralha` T1, `Fazenda Nv.2` T2, `Castelo Nv.3` T3, `Fazenda Nv.4` T4); no modo **Criativo**, todas ficam liberadas.
  * Movimentação contínua de tropas sem teleporte (`KING`, `GOTO_GENERAL`, `FOLLOW_GENERAL`, `SURROUND`) via `TroopCommandPayload`.

* **GUI de Contratação com Níveis (1 a 5) e Guarda Humanoide (`RecruiterScreen`, `KingdomGuardEntity`):** Recrutamento com custos escalados (`level * 15`), feedback dinâmico de saldo e entidade humanoide própria (`onekingdown:kingdom_guard`) para Guerreiros e Arqueiros.

* **Sistema de Invasões Centralizadas Simultâneas (`invasion/`):**
  * **Invocação Central e Fundação Sólida (`InvasionCommand` & `InvasionManager`):** Tanto `/invasao start <id>` quanto o gatilho por Tier invocam a cidadela (`infernal_blackstone_citadel.nbt`) no **centro do círculo da sala**, preenchendo colunas de **`Blocks.BLACKSTONE`** abaixo da estrutura até o solo natural (até `baseY - 24`). Ao derrotar a invasão ou executar `/invasao stop`, a cidadela desaparece e o terreno original (`savedOriginalBlocks`) é restaurado.
  * **Marcha Simultânea e Chunks Forçados:** Cada onda divide os monstros igualmente (*round-robin*) contra **todos os reinos ativos da sala** ao mesmo tempo, mantendo os chunks do trajeto carregados (`forcedChunks`), aplicando `FOLLOW_RANGE = 64.0`, `FIRE_RESISTANCE` contra luz solar, desbloqueio automático de obstáculos (`TAG_INV_STUCK_COUNT`) e trava contra dificuldade `PEACEFUL`.
  * **Limpeza de Sessão (`InvasionManager.reset()`):** Registrado em `ServerStartingEvent` e `ServerStoppingEvent` para evitar vazamento de BossBar ou estado entre mundos na mesma sessão.

* **Economia, HUD Otimizada e Minimapa/Tela Cheia:**
  * `sendHudSnapshot` otimizado para iterar apenas `BlockEntities` dos chunks carregados do reino (eliminando varredura bloco a bloco).
  * HUD recolhível com **`H`** (`KingdomHudOverlay`).
  * Minimapa $84 \times 84$ (`M`, zoom `Z`), Mapa em Tela Cheia (`J`) e cache em tempo real (`WorldMapCache`), respeitando a trava `mapOpen` definida no lobby.

## 2. Stack Tecnológica e Requisitos de Ambiente

| Componente | Versão / Especificação | Observação Crítica |
| :--- | :--- | :--- |
| **Minecraft** | `26.3` (`26.3.0.117`) | API moderna com mudanças significativas em relação à 1.20/1.21 |
| **Mod Loader** | `NeoForge 26.3.0.117` | Utiliza `net.neoforged.devlaunch.Main` |
| **Java / JDK** | **Java 25 (Obrigatório)** | Bytecode `class file version 69.0`. **Não roda em Java 21 (`65.0`)** |
| **Build Tool** | `Gradle 8.14.3` | Wrapper incluído no repositório |
| **IDE** | `IntelliJ IDEA 2025.2` | Windows |
| **Repositório Git** | `https://github.com/engelscastro/OneKingdown` | Branch principal: `main` |

## 3. Peculiaridades da API (Minecraft 26.3 / NeoForge 26.3.0.117)

**ATENÇÃO PARA NOVOS CHATS / IA:** Sempre respeite as assinaturas abaixo, já validadas diretamente no `.jar` do projeto:

1. **Identificadores (`Identifier`):**
   * Usa `net.minecraft.resources.Identifier.fromNamespaceAndPath(Onekingdown.MODID, "...")` em vez de `ResourceLocation`.

2. **Abertura de Telas e Opções no Cliente (`Minecraft` / `Options`):**
   * Usa **`Minecraft.getInstance().setScreenAndShow(Screen)`** em vez de `setScreen(...)`.
   * O campo público `mc.options.hideGui` não existe em `Options` nesta versão; em overlays de HUD, valide apenas `mc.player == null`.

3. **Renderização de HUD e Telas (`GuiGraphicsExtractor`):**
   * `RenderGuiEvent.Post` e `Screen.extractRenderState(...)` utilizam `GuiGraphicsExtractor`.
   * Métodos confirmados: `gui.pose().pushMatrix()` / `translate(x, y)` / `scale(s, s)` / `popMatrix()`, `gui.fill(...)`, `gui.outline(...)`, `gui.text(...)`, `gui.centeredText(...)`, `gui.blit(RenderPipelines.GUI_TEXTURED, ...)`.

4. **Recursos e Texturas (`assets/onekingdown/textures/`):**
   * Todos os nomes de arquivos precisam estar estritamente em **letras minúsculas** (`a-z`, `0-9`, `_`, `-`) e codificados em formato **PNG real** (arquivos `.jpg` apenas renomeados para `.png` falham e apresentam quadriculado roxo e preto).

5. **`ChunkPos` é um `record`:**
   * Os campos `x` e `z` são privados; utilize sempre **`cp.x()`** e **`cp.z()`** (nunca `cp.x` ou `cp.z`).

6. **Animação de Entidades (`Mob.swing`):**
   * `Mob.swing(InteractionHand, SwingAnimation)` exige o segundo parâmetro `net.minecraft.world.item.component.SwingAnimation.DEFAULT`.

7. **Entidades, Blocos, Renderers e Armaduras:**
   * `EntityType.Builder.build(...)` exige `ResourceKey<EntityType<?>>`.
   * `ModelLayers.PLAYER_ARMOR` com `ArmorModelSet.bake(...)` no `HumanoidArmorLayer`.
   * Mobs e blocos coloridos vanilla: `BuiltInRegistries.ENTITY_TYPE.getValue(...)` e `BuiltInRegistries.BLOCK.getValue(...)`.
   * Colocação rápida de blocos em massa: `Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE`.

8. **Invasões, Comandos e Estruturas:**
   * Permissões: `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)`.
   * `ServerBossEvent` exige `UUID` no construtor.
   * Templates `.nbt` ficam em `src/main/resources/data/<modid>/structure/<nome>.nbt` (pasta no singular) e devem ser colados com `.setIgnoreEntities(true)`.

9. **Teclas de Atalho (`KeyMapping`) e Rede:**
   * Códigos de tecla via `com.mojang.blaze3d.platform.InputConstants` (não importar `GLFW`).
   * Rede: `PacketDistributor.sendToPlayer(player, payload)` e `ClientPacketDistributor.sendToServer(payload)`.

## 4. Estrutura do Projeto

```text
OneKingdown/
├── .gitignore
├── build.gradle
├── gradle.properties
├── settings.gradle
├── gradlew / gradlew.bat
├── DEV_GUIDE.md
└── src/
    └── main/
        ├── java/grouponekingdown/onekingdown/
        │   ├── Onekingdown.java                      # Entrypoint, eventos, comandos, overlays e reset de sessão
        │   ├── Config.java
        │   ├── client/
        │   │   ├── StructurePlacementManager.java
        │   │   ├── gui/
        │   │   │   ├── GeneralCommandOverlay.java
        │   │   │   ├── GeneralCommandScreen.java     # Menu de Estruturas (filtrado por Tier no Sobrevivência) + Muralha + Tropas
        │   │   │   ├── KingDialogueOverlay.java      # Overlay animado dos pergaminhos do Rei (sem pausar o jogo)
        │   │   │   ├── KingdomFullscreenMapScreen.java
        │   │   │   ├── KingdomHudOverlay.java
        │   │   │   ├── KingdomMinimapOverlay.java
        │   │   │   ├── RecruiterScreen.java
        │   │   │   └── RoomSetupScreen.java          # Lobby responsivo (Host/NPC/Player, Bandeira, Mapa Aberto/Fechado, Tamanho 300/600/1000)
        │   │   ├── map/
        │   │   │   └── WorldMapCache.java
        │   │   └── renderer/
        │   │       └── KingdomGuardRenderer.java
        │   ├── invasion/
        │   │   ├── InvasionCommand.java              # /invasao start|stop|status centralizado no círculo da sala
        │   │   ├── InvasionDefinition.java
        │   │   ├── InvasionManager.java              # Fundação em blackstone, restauração de terreno, chunks forçados, marcha simultânea e alertas do Rei
        │   │   └── InvasionRegistry.java
        │   ├── kingdom/
        │   │   ├── CastleStructureBuilder.java       # Paleta dinâmica por bioma real, limpeza cirúrgica em upgrades e estradas até o centro
        │   │   ├── KingDialoguePose.java             # Enum NORMAL, EMERGENCY e COMMAND (texturas, margens e cores)
        │   │   ├── KingdomData.java                  # Room com formação travada (centerX, centerZ, circleBaseAngle), roomCode, mapOpen, kingdomSpacing
        │   │   ├── KingdomEvents.java
        │   │   ├── KingdomHudPayload.java            # Snapshot do HUD e registro central de payloads
        │   │   ├── KingdomManager.java               # Lobby aéreo Y=220, countdown, fila, formação circular rígida e nível do mar (Y=63)
        │   │   ├── KingdomNpcManager.java            # Líderes, Construtor Real, cobrança híbrida, deduplicação, produção e ordens táticas
        │   │   └── KingdomTheme.java                 # Cores de estandarte e fallback temático
        │   ├── network/
        │   │   ├── ConfirmRoomSetupPayload.java      # Envia maxPlayers, bannerOrdinals, npcSlots, mapOpen e kingdomSpacing
        │   │   ├── HireUnitPayload.java
        │   │   ├── JoinRoomCodePayload.java
        │   │   ├── KingDialoguePayload.java          # Server -> Client para exibir pergaminhos do Rei
        │   │   ├── OpenMapPayload.java
        │   │   ├── OpenRecruiterPayload.java
        │   │   ├── OpenRoomSetupPayload.java
        │   │   ├── PlaceStructurePayload.java        # Validação por Tier, cobrança híbrida e envio ao Construtor Real
        │   │   ├── RequestMapPayload.java
        │   │   └── TroopCommandPayload.java          # Ordens táticas Client -> Server
        │   ├── npc/
        │   │   ├── KingdomGuardEntity.java
        │   │   └── ModEntities.java
        │   └── structure/
        │       ├── BuildableStructure.java           # Muralha da Cidade + estruturas NBT com requiredTier e custos por Tier
        │       └── ProgressiveStructureBuilder.java  # Construção de baixo para cima (NBT e Muralha) guiada pelo Construtor Real
        └── resources/
            ├── META-INF/neoforge.mods.toml
            ├── data/onekingdown/structure/
            │   ├── infernal_blackstone_citadel.nbt
            │   ├── castelo_nv3.nbt
            │   ├── farm_house_nv2_by_potatoplaysgames.nbt
            │   └── farm_house_nv4_by_norcik1.nbt
            └── assets/onekingdown/textures/gui/
                ├── recruiter_gui.png
                ├── king_normal.png                   # Pergaminho do Rei (diálogo normal)
                ├── king_emergency.png                # Pergaminho do Rei (alerta de invasão)
                └── king_command.png                  # Pergaminho do Rei (ordens de comando)
```

## 5. Fluxo de Lobby, Geração Circular, Construção e Invasões

1. **Entrada no Lobby Aéreo (`KingdomManager.openRoomSetupForPlayer`):** Ao conectar sem reino ativo, o jogador é teleportado para a sala de espera fechada em `Y = 220` (`ensureSkyLobbyBuilt`) com proteção contra dano e fome enquanto configura a sala ou digita o código de convite.
2. **Configuração da Sala (`RoomSetupScreen` -> `ConfirmRoomSetupPayload`):** O Host define a quantidade de reinos (1 a 5), **Mapa: Aberto / Fechado**, **Tamanho do Mapa** (`300`, `600` ou `1000` blocos de raio), **Player / NPC** e **Cor da Bandeira** de cada slot.
3. **Formação Circular Rígida no Nível do Mar (`ensureRoomFormationInitialized`):** Trava o centro da sala e o ângulo base em terra firme (`63 <= Y <= 68`), posicionando todos os reinos equidistantes do centro (`room.kingdomSpacing`) e nivelados em `Y = 63`.
4. **Fila de Construção + Contagem Regressiva (`KingdomManager.onServerTick`):** Todos os reinos entram na `kingdomBuildQueue` e são gerados a uma taxa de **1 reino por segundo** com adaptação automática ao bioma natural (`resolveBiomePalette`) e estradas de barro até o centro. Ao finalizar, os jogadores descem com proteção contra queda (`SLOW_FALLING` + `resetFallDistance`), recebem o pergaminho de boas-vindas e o lobby aéreo é removido.
5. **Construção de Estruturas e Muralha (`GeneralCommandScreen` -> `PlaceStructurePayload` -> `ProgressiveStructureBuilder`):**
   * No Sobrevivência, o menu exibe apenas estruturas liberadas para o Tier atual; no Criativo, todas aparecem.
   * Os custos escalam por Tier e são cobrados de forma híbrida (inventário primeiro, completando com os baús do reino).
   * O **Construtor Real** caminha até o canteiro e ergue a estrutura `.nbt` ou a **Muralha da Cidade** camada por camada de baixo para cima.
6. **Invasão Centralizada Simultânea (`InvasionManager`):**
   * Surge no centro do círculo (`getRoomCenterPos`) com fundação sólida em `Blocks.BLACKSTONE` até o chão e dispara o pergaminho de emergência (`KingDialoguePose.EMERGENCY`).
   * Divide cada onda em *round-robin* contra todos os reinos da sala, mantém os chunks carregados (`forcedChunks`) e restaura o terreno original ao terminar.

## 6. Manual do Desenvolvedor

### 6.1. Configurando o Projeto em uma Nova Máquina
1. **Project SDK:** `Ctrl + Alt + Shift + S` -> **Project** -> **JDK 25**.
2. **Gradle JVM:** `Ctrl + Alt + S` -> **Build Tools > Gradle** -> **Gradle JVM: JDK 25**.
3. **Run Configuration:** Confirmar JRE **JDK 25** e recarregar o Gradle (`Ctrl + Shift + O`).

### 6.2. Fluxo de Trabalho com Git
```powershell
git pull origin main
git add .
git commit -m "feat: descricao clara da alteracao"
git push origin main
```

## 7. Roadmap e Próximos Passos

1. **IA e Defesa dos Reinos NPC:** Guarnição inicial automática nos reinos NPC (escalando por tier), redirecionamento de invasores caso um Rei NPC seja derrotado, patrulhas nas estradas de barro e diplomacia/guerra entre reinos.
2. **Demônios Customizados e Recompensas:** Substituir placeholders no `InvasionRegistry`, adicionar espólios por vitória de invasão e condição de derrota ao perder o Rei.
3. **Balanceamento e Skin Customizada:** Escalar produção por `TAG_LEVEL` e adicionar textura em `assets/onekingdown/textures/entity/kingdom_guard.png`.
4. **Localização:** Criar `src/main/resources/assets/onekingdown/lang/pt_br.json` para traduzir todas as teclas e textos do mod.