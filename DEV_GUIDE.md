# OneKingdown — Arquitetura, Estrutura e Manual do Desenvolvedor

> **Propósito deste documento:** Servir como fonte única de verdade (contexto completo) sobre o mod **OneKingdown**. Ao iniciar uma nova sessão de chat ou configurar o projeto em uma nova máquina, forneça este arquivo para que o assistente ou desenvolvedor conheça exatamente o estado atual do código, as versões exatas das APIs e o roadmap.

## 1. Visão Geral do Projeto

O **OneKingdown** é um mod de gerenciamento procedural de reinos para **Minecraft 26.3 (NeoForge 26.3.0.117)**. Ele transforma a experiência multiplayer/singleplayer em um sistema de construção, economia, recrutamento e defesa de reinos.

### Funcionalidades Já Implementadas

* **Lobby Responsivo e Configuração de Sala (`RoomSetupScreen`):** Ao entrar em um mundo sem reino, o jogador é direcionado para uma tela responsiva (adaptável a qualquer resolução/GUI Scale com texto escalado e barra de rolagem vertical ativada apenas quando a altura da tela não comporta todos os slots):

  * **Modo Host (dono da sala):** Gera e exibe um **Código da Sala** (`OKD-XXXX`) com botão para copiar, permite escolher de **1 a 5 reinos**, alternar **Mapa: Aberto / Fechado**, escolher o **Tamanho do Mapa** (**Pequeno: 300**, **Médio: 600** ou **Grande: 1000** blocos entre centros) e configurar individualmente por slot: **Host / NPC / Player**, **Terreno** e **Cor da Bandeira**.

  * **Modo Convidado:** Exibe o campo para digitar o código da sala e entrar automaticamente no próximo slot disponível.

* **Terrenos Temáticos, Bioma Real e Estandartes (`KingdomTheme` & `CastleStructureBuilder`):** Suporte a 5 temas (`Planície`, `Deserto (Areia)`, `Cidade do Gelo`, `Floresta Taiga` e `Terras Vulcânicas`) com 8 cores de estandartes (`BannerColor`). Ao gerar um reino:

  * **Bioma Real + Borda Orgânica (`applyKingdomBiome` & `blendSurroundingTerrain`):** Aplica o bioma real do Minecraft (`plains`, `desert`, `snowy_plains`, `taiga`, `basalt_deltas`) via `fillBiomesFromNoise` e reenvia os chunks (`resendBiomesForChunks`) em um raio expandido de `+20` blocos além das muralhas, mesclando a superfície ao redor (incluindo gelo na água e neve no tema Gelo).

  * **Fundação Sólida Anti-Flutuação:** `prepareTerritoryPlatform` preenche abaixo da plataforma até encostar em terreno sólido natural (limitado a 18 blocos de profundidade) usando `FAST_BLOCK_FLAGS`, evitando ilhas quadradas flutuando em montanhas.

* **Estradas de Barro Conectando os Reinos (`buildDirtRoadBetween`):** Todo novo reino gerado (NPC ou Convidado) é conectado automaticamente ao reino central (Slot 0) por uma estrada de **5 blocos de largura** feita 100% de barro (`Blocks.MUD`), com base de barro compacto (`Blocks.PACKED_MUD`) ao cruzar água ou vazios e limpeza vertical de 4 blocos para passagem livre.

* **Reinos NPC e Geração em Fila Assíncrona (`KingdomManager`):** Slots marcados como **NPC** no lobby são enfileirados (`npcBuildQueue`) e construídos gradualmente (1 reino por segundo no `onServerTick`) com castelo, bioma, NPCs e estrada de barro, evitando travamentos ao iniciar a partida.

* **Sistema de Reinos e Espaçamento Dinâmico:** Território de $120 \times 120$ blocos por reino com espaçamento configurável pela sala (`room.kingdomSpacing`: `300`, `600` ou `1000` blocos entre centros).

* **Progressão em Tiers (Tier 1 a Tier 5+):** Evolução de nível do reino e melhoria das estruturas sem teletransportar o jogador ao subir de tier (`KingdomManager.addXpAndCheckUpgrade`).

* **Estruturas Principais e Líderes NPC:** Posicionadas proporcionalmente ao tamanho do reino (`KingdomData.getBarracksPos()`, `getMinePos()` e `getFarmPos()`, ficando a $\approx 38$ blocos do centro em reinos $120 \times 120$):

  * **Castelo:** Abriga o **Rei** (núcleo do reino e ponto de respawn). No Tier 3+, utiliza o `.nbt` **`castelo_nv3.nbt`** ajustado em `-1` bloco no eixo Y (`.below()`).

  * **Quartel (Barracks):** Abriga o **Líder da Guarda** (recrutamento de Guerreiros e Arqueiros).

  * **Mina (Mine):** Abriga o **Mestre da Mina** (recrutamento de Mineiros e produção de minérios).

  * **Fazenda (Farm):** Abriga o **Mestre da Fazenda** (recrutamento de Fazendeiros e produção de alimentos), evoluindo com `.nbt` específicos (`farm_house_nv2_by_potatoplaysgames` no Tier 2+ e `farm_house_nv4_by_norcik1` com `Rotation.CLOCKWISE_180` no Tier 4+) e baú de coleta na borda Sul.

* **Comandos do General e Construção Progressiva (`GeneralCommandOverlay`, `StructurePlacementManager`, `ProgressiveStructureBuilder`):**

  * Overlay recolhível com **`K`**, menu de estruturas com **`G`**, guia 3D azul em partículas com rotação (**`R`**), cancelamento (**`X`**) e confirmação livre com **Clique Direito**.

  * Construção camada por camada no servidor via `ServerTickEvent.Post`.

* **GUI de Contratação com Níveis (1 a 5) e Guarda Humanoide (`RecruiterScreen`, `KingdomGuardEntity`):** Recrutamento com custos escalados (`level * 15`), feedback dinâmico de saldo e entidade humanoide própria (`onekingdown:kingdom_guard`) para Guerreiros e Arqueiros.

* **Sistema de Invasões PvE (`invasion/`):** Invasões por ondas com `.nbt` (`infernal_blackstone_citadel.nbt`), `ServerBossEvent`, disparo automático no Tier 5 e comandos `/invasao start|stop|status`.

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

4. **Biomas em Chunks (`ChunkAccess` / `ChunkMap`):**
   * `chunk.fillBiomesFromNoise(BiomeResolver)` recebe apenas `(qx, qy, qz) -> Holder<Biome>` (sem parâmetro `sampler`).
   * Reenvio imediato de biomas ao cliente: `level.getChunkSource().chunkMap.resendBiomesForChunks(List<ChunkAccess>)`.
   * Colocação rápida de blocos em massa: `Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE`.

5. **Entidades, Blocos, Renderers e Armaduras:**
   * `EntityType.Builder.build(...)` exige `ResourceKey<EntityType<?>>`.
   * `ModelLayers.PLAYER_ARMOR` com `ArmorModelSet.bake(...)` no `HumanoidArmorLayer`.
   * Mobs e blocos coloridos vanilla: `BuiltInRegistries.ENTITY_TYPE.getValue(...)` e `BuiltInRegistries.BLOCK.getValue(...)`.

6. **Invasões, Comandos e Estruturas:**
   * Permissões: `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)`.
   * `ServerBossEvent` exige `UUID` no construtor.
   * Templates `.nbt` ficam em `src/main/resources/data/<modid>/structure/<nome>.nbt` (pasta no singular).

7. **Teclas de Atalho (`KeyMapping`) e Rede:**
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
        │   ├── Onekingdown.java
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
        │   │   │   └── RoomSetupScreen.java          # Lobby responsivo (Player/NPC, Mapa Aberto/Fechado, Tamanho 300/600/1000, scroll)
        │   │   ├── map/
        │   │   │   └── WorldMapCache.java
        │   │   └── renderer/
        │   │       └── KingdomGuardRenderer.java
        │   ├── invasion/
        │   │   ├── InvasionCommand.java
        │   │   ├── InvasionDefinition.java
        │   │   ├── InvasionManager.java
        │   │   └── InvasionRegistry.java
        │   ├── kingdom/
        │   │   ├── KingdomData.java                  # Room com roomCode, mapOpen, kingdomSpacing, slotNpc
        │   │   ├── KingdomEvents.java
        │   │   ├── KingdomManager.java               # Fila de geração NPC, HUD otimizada por BlockEntities, salas/códigos
        │   │   └── KingdomTheme.java
        │   ├── network/
        │   │   ├── ConfirmRoomSetupPayload.java      # Envia maxPlayers, themes, banners, npcSlots, mapOpen e kingdomSpacing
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
        │   │   ├── KingdomNpcManager.java
        │   │   └── ModEntities.java
        │   └── structure/
        │       ├── BuildableStructure.java
        │       ├── CastleStructureBuilder.java       # Fundação anti-flutuação, applyKingdomBiome, blendSurroundingTerrain, buildDirtRoadBetween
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

## 5. Fluxo de Lobby, Geração de Reinos e Otimizações

1. **Configuração da Sala (`RoomSetupScreen` -> `ConfirmRoomSetupPayload`):** O Host define quantidade de reinos (1 a 5), **Mapa: Aberto / Fechado**, **Tamanho do Mapa** (`300`, `600` ou `1000` blocos) e marca cada slot adicional como **NPC** ou **Player**.
2. **Construção do Host + Fila NPC (`KingdomManager`):** O reino do Host é gerado imediatamente no Slot 0 e os slots marcados como NPC entram na `npcBuildQueue`, sendo gerados em segundo plano (1 por segundo no `onServerTick`).
3. **Bioma, Fundação e Estradas (`CastleStructureBuilder`):**
   * `prepareTerritoryPlatform` limpa o terreno de cima para baixo e preenche a fundação até terreno sólido (máx. 18 blocos) usando `FAST_BLOCK_FLAGS`.
   * `applyKingdomBiome` altera o bioma real no território + `20` blocos ao redor e `blendSurroundingTerrain` adapta a superfície ao tema.
   * `buildDirtRoadBetween` cria a estrada de 5 blocos de largura em `Blocks.MUD` (com base `Blocks.PACKED_MUD` sobre água/ar) ligando cada reino ao Slot 0.
4. **HUD sem Lag (`sendHudSnapshot`):** Lê apenas os `BlockEntities` dos chunks carregados dentro do reino, evitando varredura bloco a bloco a cada segundo.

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

1. **IA e Interação dos Reinos NPC:** Evolução autônoma dos reinos NPC, patrulhas nas estradas de barro e diplomacia/guerra entre reinos.
2. **Demônios Customizados e Invasões:** Substituir placeholders no `InvasionRegistry`, recompensas por vitória e condição de derrota ao perder o Rei.
3. **Balanceamento e Skin Customizada:** Escalar produção por `TAG_LEVEL` e adicionar textura em `assets/onekingdown/textures/entity/kingdom_guard.png`.
4. **Localização:** Criar `src/main/resources/assets/onekingdown/lang/pt_br.json` para traduzir todas as teclas e textos do mod.