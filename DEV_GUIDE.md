# OneKingdown — Arquitetura, Estrutura e Manual do Desenvolvedor

> **Propósito deste documento:** Servir como fonte única de verdade (contexto completo) sobre o mod **OneKingdown**. Ao iniciar uma nova sessão de chat ou configurar o projeto em uma nova máquina, forneça este arquivo para que o assistente ou desenvolvedor conheça exatamente o estado atual do código, as versões exatas das APIs e o roadmap.

## 1. Visão Geral do Projeto

O **OneKingdown** é um mod de gerenciamento procedural de reinos para **Minecraft 26.3 (NeoForge 26.3.0.117)**. Ele transforma a experiência multiplayer/singleplayer em um sistema de construção, economia, recrutamento e defesa de reinos em formação circular ao redor de um portal central de invasões.

### Funcionalidades Já Implementadas

* **Lobby Aéreo de Espera e Configuração de Sala (`KingdomManager` & `RoomSetupScreen`):**
  * **Sala de Espera no Céu (`Y = 220`):** Ao entrar em um mundo sem reino ativo, `openRoomSetupForPlayer` constrói uma arena fechada de pedra, quartzo, lanternas do mar e vidro em `Y = 220` (`LOBBY_HALF_SIZE = 7`, `LOBBY_HEIGHT = 5`) e teleporta o jogador para lá com proteção (`RESISTANCE` e `SATURATION`) enquanto configura ou aguarda o início da partida.
  * **Tela Responsiva (`RoomSetupScreen`):** Adaptável a qualquer resolução/GUI Scale com texto escalado e barra de rolagem vertical ativada apenas quando necessário:
    * **Modo Host (dono da sala):** Gera e exibe o **Código da Sala** (`OKD-XXXX`) com botão para copiar, permite escolher de **1 a 5 reinos**, alternar **Mapa: Aberto / Fechado**, escolher o **Tamanho do Mapa** (**Pequeno: 300**, **Médio: 600** ou **Grande: 1000** blocos de raio até o centro) e configurar por slot: **Host / NPC / Player** e **Cor da Bandeira** (a escolha manual de terreno foi removida).
    * **Modo Convidado:** Exibe o campo para digitar o código `OKD-XXXX` e entrar no próximo slot disponível (mantendo o convidado no lobby caso a contagem regressiva ainda esteja ativa).
  * **Geração em Fila + Contagem Regressiva:** Ao confirmar a sala, todos os reinos configurados (Host + slots `NPC`) entram na `kingdomBuildQueue` (`PendingKingdomBuild`) e são construídos gradualmente (**1 reino por segundo** no `onServerTick`) enquanto um timer regressivo de **5 segundos** (`LOBBY_COUNTDOWN_SECONDS`) é exibido na tela (*Title*, *Subtitle* e *ActionBar*). Ao concluir, todos os jogadores são teleportados simultaneamente para seus castelos e o lobby aéreo é removido (`removeSkyLobby`).

* **Distribuição Circular, Restrições de Terreno e Bioma Automático (`KingdomManager`, `KingdomTheme` & `CastleStructureBuilder`):**
  * **Formação Circular (`getCircularSlotOffset`):** Os reinos são distribuídos em circunferência ($\theta = \frac{2\pi \cdot \text{slotIndex}}{\text{totalSlots}}$) ao redor do ponto central da sala (`getRoomCenterPos`).
  * **Bloqueio de Altitude Alta e Oceano (`findSuitableKingdomGround` & `isValidKingdomLand`):** Restringe a geração de reinos e do portal central a terra firme com altitude entre **`Y = 63` (`MIN_KINGDOM_Y`) e `Y = 95` (`MAX_KINGDOM_Y`)**. Rejeita coordenadas com água na superfície (`FluidState`), biomas oceânicos (`"ocean"`) e ilhotas pequenas (validando o centro e os **4 cantos** do território), realizando busca radial de até `640` blocos para encontrar terra firme próxima.
  * **Adaptação Automática ao Bioma (`detectThemeFromBiome`):** A cidade assume automaticamente os blocos do bioma natural onde nasce (sem sobrescrever o bioma do mapa), suportando **9 temas** (`Planície`, `Deserto`, `Terras Áridas`, `Savana`, `Neve e Gelo`, `Taiga`, `Selva`, `Pântano` e `Terras Vulcânicas`) e **8 cores de estandartes** (`BannerColor`).
  * **Fundação Sólida Anti-Flutuação:** `prepareTerritoryPlatform` preenche abaixo da plataforma até encostar em terreno sólido natural (limitado a 18 blocos de profundidade) usando `FAST_BLOCK_FLAGS`, evitando ilhas quadradas flutuando em encostas.

* **Estradas de Barro Conectando ao Centro (`buildDirtRoadToCenter`):** Todo reino gerado (Host, Convidado ou NPC) é conectado automaticamente ao ponto central de invasão da sala (`roomCenter`) por uma estrada de **5 blocos de largura** feita 100% de barro (`Blocks.MUD`), com base de barro compacto (`Blocks.PACKED_MUD`) ao cruzar água ou vazios e limpeza vertical de 4 blocos para passagem livre.

* **Sistema de Reinos e Espaçamento Dinâmico:** Território de $120 \times 120$ blocos por reino distribuído em círculo com raio configurável pela sala (`room.kingdomSpacing`: `300`, `600` ou `1000` blocos até o centro).

* **Progressão em Tiers (Tier 1 a Tier 5+):** Evolução de nível do reino e melhoria das estruturas sem teletransportar o jogador ao subir de tier (`KingdomManager.addXpAndCheckUpgrade`), disparando invasões no centro da sala ao atingir o tier correspondente.

* **Estruturas Principais, Líderes NPC e Deduplicação (`CastleStructureBuilder` & `KingdomNpcManager`):** Posicionadas proporcionalmente ao tamanho do reino (`KingdomData.getBarracksPos()`, `getMinePos()` e `getFarmPos()`, ficando a $\approx 38$ blocos do centro em reinos $120 \times 120$):
  * **Castelo:** Abriga o **Rei** (núcleo do reino e ponto de respawn). No Tier 3+, utiliza o `.nbt` **`castelo_nv3.nbt`** ajustado em `-1` bloco no eixo Y (`.below()`). Todos os `.nbt` são colados com `.setIgnoreEntities(true)` para impedir duplicação de NPCs durante upgrades.
  * **Quartel (Barracks):** Abriga o **Líder da Guarda** (recrutamento de Guerreiros e Arqueiros).
  * **Mina (Mine):** Abriga o **Mestre da Mina** (recrutamento de Mineiros e produção de minérios).
  * **Fazenda (Farm):** Abriga o **Mestre da Fazenda** (recrutamento de Fazendeiros e produção de alimentos), evoluindo com `.nbt` específicos (`farm_house_nv2_by_potatoplaysgames` no Tier 2+ e `farm_house_nv4_by_norcik1` com `Rotation.CLOCKWISE_180` no Tier 4+) e baú de coleta na borda Sul.
  * **Deduplicação Automática (`syncKingdomNpcs`):** Varre uma área ampliada (`centerY - 30` até `centerY + 80`) e garante no máximo 1 titular de cada liderança (`ROLE_KING`, `ROLE_GUARD_LEADER`, `ROLE_MINE_MASTER`, `ROLE_FARM_MASTER`), descartando cópias excedentes.

* **Comandos do General e Construção Progressiva (`GeneralCommandOverlay`, `StructurePlacementManager`, `ProgressiveStructureBuilder`):**
  * Overlay recolhível com **`K`**, menu de estruturas com **`G`**, guia 3D azul em partículas com rotação (**`R`**), cancelamento (**`X`**) e confirmação livre com **Clique Direito**.
  * Movimentação contínua de tropas sem teleporte e construção camada por camada no servidor via `ServerTickEvent.Post`.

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

2. **Abertura de Telas e Mensagens no Cliente (`Minecraft`):**
   * Usa **`Minecraft.getInstance().setScreenAndShow(Screen)`** em vez de `setScreen(...)`.

3. **Renderização de HUD e Telas (`GuiGraphicsExtractor`):**
   * `RenderGuiEvent.Post` e `Screen.extractRenderState(...)` utilizam `GuiGraphicsExtractor`.
   * Métodos confirmados: `gui.pose().pushMatrix()` / `translate(x, y)` / `scale(s, s)` / `popMatrix()`, `gui.fill(...)`, `gui.outline(...)`, `gui.text(...)`, `gui.centeredText(...)`, `gui.blit(...)`.

4. **`ChunkPos` é um `record`:**
   * Os campos `x` e `z` são privados; utilize sempre **`cp.x()`** e **`cp.z()`** (nunca `cp.x` ou `cp.z`).

5. **Biomas em Chunks (`ChunkAccess` / `ChunkMap`):**
   * `chunk.fillBiomesFromNoise(BiomeResolver)` recebe apenas `(qx, qy, qz) -> Holder<Biome>` (sem parâmetro `sampler`).
   * Reenvio imediato de biomas ao cliente: `level.getChunkSource().chunkMap.resendBiomesForChunks(List<ChunkAccess>)`.
   * Colocação rápida de blocos em massa: `Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE`.

6. **Entidades, Blocos, Renderers e Armaduras:**
   * `EntityType.Builder.build(...)` exige `ResourceKey<EntityType<?>>`.
   * `ModelLayers.PLAYER_ARMOR` com `ArmorModelSet.bake(...)` no `HumanoidArmorLayer`.
   * Mobs e blocos coloridos vanilla: `BuiltInRegistries.ENTITY_TYPE.getValue(...)` e `BuiltInRegistries.BLOCK.getValue(...)`.

7. **Invasões, Comandos e Estruturas:**
   * Permissões: `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)`.
   * `ServerBossEvent` exige `UUID` no construtor.
   * Templates `.nbt` ficam em `src/main/resources/data/<modid>/structure/<nome>.nbt` (pasta no singular) e devem ser colados com `.setIgnoreEntities(true)`.

8. **Teclas de Atalho (`KeyMapping`) e Rede:**
   * Códigos de tecla via `com.mojang.blaze3d.platform.InputConstants` (não importar `GLFW`).
   * Rede: `PacketDistributor.sendToPlayer(player, payload)` e `ClientPacketDistributor.sendToServer(payload)`.

## 4. Estrutura do Projeto

```text
OneKingdown/
├── .gitignore
├── build.gradle
├── settings.gradle
├── gradlew / gradlew.bat
├── DEV_GUIDE.md
└── src/
    └── main/
        ├── java/grouponekingdown/onekingdown/
        │   ├── Onekingdown.java                      # Entrypoint, eventos, comandos e reset de sessão
        │   ├── Config.java
        │   ├── client/
        │   │   ├── StructurePlacementManager.java
        │   │   ├── gui/
        │   │   │   ├── GeneralCommandOverlay.java
        │   │   │   ├── GeneralCommandScreen.java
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
        │   │   ├── InvasionManager.java              # Fundação em blackstone, restauração de terreno, chunks forçados e marcha simultânea
        │   │   └── InvasionRegistry.java
        │   ├── kingdom/
        │   │   ├── KingdomData.java                  # Room com roomCode, mapOpen, kingdomSpacing, slotNpc
        │   │   ├── KingdomEvents.java
        │   │   ├── KingdomManager.java               # Lobby aéreo Y=220, countdown, fila de build, busca de terra firme (63<=Y<=95) e bioma automático
        │   │   └── KingdomTheme.java                 # 9 paletas temáticas por bioma + 8 cores de estandarte
        │   ├── network/
        │   │   ├── ConfirmRoomSetupPayload.java      # Envia maxPlayers, bannerOrdinals, npcSlots, mapOpen e kingdomSpacing
        │   │   ├── HireUnitPayload.java
        │   │   ├── JoinRoomCodePayload.java
        │   │   ├── KingdomHudPayload.java
        │   │   ├── OpenMapPayload.java
        │   │   ├── OpenRecruiterPayload.java
        │   │   ├── OpenRoomSetupPayload.java
        │   │   ├── PlaceStructurePayload.java
        │   │   └── RequestMapPayload.java
        │   ├── npc/
        │   │   ├── KingdomGuardEntity.java
        │   │   ├── KingdomNpcManager.java            # Spawn, deduplicação de líderes, produção e ordens táticas
        │   │   └── ModEntities.java
        │   └── structure/
        │       ├── BuildableStructure.java
        │       ├── CastleStructureBuilder.java       # Fundação anti-flutuação, .setIgnoreEntities(true) e estradas até o centro
        │       └── ProgressiveStructureBuilder.java
        └── resources/
            ├── META-INF/neoforge.mods.toml
            ├── data/onekingdown/structure/
            │   ├── infernal_blackstone_citadel.nbt
            │   ├── castelo_nv3.nbt
            │   ├── farm_house_nv2_by_potatoplaysgames.nbt
            │   └── farm_house_nv4_by_norcik1.nbt
            └── assets/onekingdown/textures/gui/
                └── recruiter_gui.png
```

## 5. Fluxo de Lobby, Geração Circular e Invasões

1. **Entrada no Lobby Aéreo (`KingdomManager.openRoomSetupForPlayer`):** Ao conectar sem reino ativo, o jogador é teleportado para a sala de espera fechada em `Y = 220` (`ensureSkyLobbyBuilt`) com proteção contra dano e fome enquanto configura a sala ou digita o código de convite.
2. **Configuração da Sala (`RoomSetupScreen` -> `ConfirmRoomSetupPayload`):** O Host define quantidade de reinos (1 a 5), **Mapa: Aberto / Fechado**, **Tamanho do Mapa** (`300`, `600` ou `1000` blocos de raio), **Player / NPC** e **Cor da Bandeira** de cada slot.
3. **Fila de Construção + Contagem Regressiva (`KingdomManager.onServerTick`):** Todos os reinos configurados entram em `kingdomBuildQueue` (`PendingKingdomBuild`) e são gerados a uma taxa de **1 reino por segundo** enquanto o timer regressivo de 5 segundos é exibido na tela. Quando a fila esvazia e o timer zera, todos os jogadores são teleportados para seus castelos e o lobby aéreo é removido (`removeSkyLobby`).
4. **Posicionamento em Terra Firme e Bioma Automático:**
   * Cada reino é posicionado em círculo ao redor do centro da sala (`getCircularSlotOffset`), passando por `findSuitableKingdomGround` para evitar oceanos (`isSeaOrWaterAt`) e montanhas acima de `Y = 95`.
   * `detectThemeFromBiome` lê o bioma natural da coordenada e aplica automaticamente a paleta de blocos correspondente, conectando o reino ao centro via `buildDirtRoadToCenter`.
5. **Invasão Centralizada Simultânea (`InvasionManager`):**
   * Surge no centro do círculo (`getRoomCenterPos`) com fundação sólida em `Blocks.BLACKSTONE` até o chão.
   * Divide cada onda em *round-robin* contra todos os reinos da sala, mantém os chunks do trajeto carregados (`forcedChunks`) e, ao ser derrotada (ou encerrada com `/invasao stop`), restaura o terreno original (`restoreCitadelTerrain`).
6. **HUD sem Lag (`sendHudSnapshot`):** Lê apenas os `BlockEntities` dos chunks carregados dentro do reino, evitando varredura bloco a bloco a cada segundo.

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