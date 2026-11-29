# OneKingdown — Arquitetura, Estrutura e Manual do Desenvolvedor

> **Propósito deste documento:** Servir como fonte única de verdade (contexto completo) sobre o mod **OneKingdown**. Ao iniciar uma nova sessão de chat ou configurar o projeto em uma nova máquina, forneça este arquivo para que o assistente ou desenvolvedor conheça exatamente o estado atual do código, as versões exatas das APIs e o roadmap.

## 1. Visão Geral do Projeto

O **OneKingdown** é um mod de gerenciamento procedural de reinos para **Minecraft 26.3 (NeoForge 26.3.0.117)**. Ele transforma a experiência multiplayer/singleplayer em um sistema de construção, economia, recrutamento e defesa de reinos.

### Funcionalidades Já Implementadas

* **Lobby Responsivo e Configuração de Sala (`RoomSetupScreen`):** Ao entrar em um mundo sem reino, o jogador é direcionado para uma tela responsiva (adaptável a qualquer resolução/GUI Scale com modo compacto automático) antes do início da partida:

  * **Modo Host (dono da sala):** Gera e exibe um **Código da Sala** (`OKD-XXXX`) com botão para copiar, permite escolher de **1 a 5 jogadores**, alternar a visibilidade do mapa da partida (**`Mapa: Aberto`** / **`Mapa: Fechado`**) e configurar individualmente o **Terreno** e a **Cor da Bandeira** de cada reino.

  * **Modo Convidado:** Exibe o campo para digitar o código da sala e entrar automaticamente no próximo slot disponível.

* **Terrenos Temáticos e Estandartes (`KingdomTheme`):** Suporte a 5 temas de território (`Planície`, `Deserto (Areia)`, `Cidade do Gelo`, `Floresta Taiga` e `Terras Vulcânicas`) que personalizam superfície, subsolo, borda e caminhos, além de 8 cores de estandartes (`BannerColor`) posicionados ao lado do trono e nos portões do castelo.

* **Sistema de Reinos e Posicionamento Compacto:** Território expandido de $120 \times 120$ blocos por reino com espaçamento compacto de **150** blocos entre centros na mesma sala (`COMPACT_KINGDOM_STEP = 150`), mantendo 30 blocos livres entre muralhas vizinhas para facilitar interação e disputas sem sobreposição.

* **Progressão em Tiers (Tier 1 a Tier 5+):** Evolução de nível do reino e melhoria das estruturas sem teletransportar o jogador ao subir de tier (`KingdomManager.addXpAndCheckUpgrade`).

* **Estruturas Principais e Líderes NPC:** Posicionadas proporcionalmente ao tamanho do reino (`KingdomData.getBarracksPos()`, `getMinePos()` e `getFarmPos()`, ficando a $\approx 38$ blocos do centro em reinos $120 \times 120$ para afastar construções e NPCs da muralha do castelo):

  * **Castelo:** Abriga o **Rei** (núcleo do reino e ponto de respawn). No Tier 3+, utiliza o `.nbt` **`castelo_nv3.nbt`** ajustado em `-1` bloco no eixo Y (`.below()`) para nivelamento correto do piso.

  * **Quartel (Barracks):** Abriga o **Líder da Guarda** (recrutamento de Guerreiros e Arqueiros).

  * **Mina (Mine):** Abriga o **Mestre da Mina** (recrutamento de Mineiros e produção de minérios).

  * **Fazenda (Farm):** Abriga o **Mestre da Fazenda** (recrutamento de Fazendeiros e produção de alimentos), evoluindo com estruturas `.nbt` específicas (`farm_house_nv2_by_potatoplaysgames` no Tier 2+ e `farm_house_nv4_by_norcik1` com rotação `Rotation.CLOCKWISE_180` no Tier 4+), além de posicionar automaticamente um baú de coleta colado na borda Sul da estrutura `.nbt`.

* **Comandos do General e Construção Progressiva (`GeneralCommandOverlay`, `StructurePlacementManager`, `ProgressiveStructureBuilder`):**

  * **Overlay Recolhível do General:** Posicionada dinamicamente abaixo da HUD do Reino (`KingdomHudOverlay.getBottomY() + 4`), alternável com **`K`**.

  * **Menu de Estruturas (`GeneralCommandScreen`):** Aberto com **`G`**, lista as estruturas configuradas em `BuildableStructure` com dimensões e tempo de construção.

  * **Guia 3D Azul e Construção Livre:** Ao selecionar uma estrutura, o `StructurePlacementManager` desenha um contorno 3D azul em partículas (`DustParticleOptions`) do tamanho exato do `.nbt` acompanhando a mira do jogador. Permite rotacionar em $90^\circ$ (**`R`**), cancelar (**`X`**) e confirmar com **Clique Direito** em **qualquer lugar do mapa** (inclusive fora do reino ou em territórios inimigos).

  * **Construção Camada por Camada:** O `ProgressiveStructureBuilder` ergue a estrutura de baixo para cima no servidor (via `BoundingBox` horizontal por camada no `ServerTickEvent.Post`), respeitando o tempo de construção configurado para cada estrutura (`buildTimeSeconds`).

* **Posicionamento Seguro de NPCs (`findSafeStandingY`):** O `KingdomNpcManager` busca automaticamente o primeiro piso sólido com 2 blocos livres acima ao posicionar ou sincronizar o Rei, os 3 gerenciadores, guardas e trabalhadores, impedindo que fiquem presos dentro de estruturas `.nbt`.

* **Limpeza Segura de Terreno:** A preparação da plataforma limpa de cima para baixo a partir do topo real do mundo (`Heightmap.Types.WORLD_SURFACE`) usando `Block.UPDATE_CLIENTS`, eliminando montanhas flutuantes e evitando drops de sementes/mudas, seguida de varredura de `ItemEntity` no território.

* **GUI de Contratação com Níveis (1 a 5):** Tela reutilizável (`RecruiterScreen`) com textura própria de pergaminho e espadas (`recruiter_gui.png`, $220 \times 220$). Permite escolher o tipo de unidade (incluindo abas de Guerreiro/Arqueiro no Quartel), exibe o saldo real do inventário (`Ferro`, `Mad`, `Pao`) e mostra os preços de cada nível (Nv. 1 ao 5) com feedback dinâmico de cor (**verde** quando disponível ou em Criativo; **vermelho** quando faltam recursos).

* **Entidade Customizada de Guarda (`KingdomGuardEntity`):** Entidade humanoide própria (`onekingdown:kingdom_guard`) que substituiu os Golems de Ferro. Suporta combate corpo a corpo (Guerreiro) e à distância com arco (Arqueiro), ataca apenas monstros (`Monster`) e renderiza armaduras e armas equipadas nativamente.

* **Sistema de Invasões PvE (`invasion/`):** Sistema modular de invasões por ondas com estrutura `.nbt` gerada e validada dinamicamente (`data/onekingdown/structure/infernal_blackstone_citadel.nbt`), barra de chefe (`ServerBossEvent`), disparo automático conectado ao `KingdomManager` ao atingir o Tier 5 do castelo, carregamento garantido de chunks e comandos administrativos (`/invasao start|stop|status`).

* **Economia, Ciclos de Produção e Isolamento de Inventário:** Produção periódica de recursos nos baús/containers do território, contagem em tempo real de minérios, madeiras, comida, animais e monstros, e preservação de itens separada por setor (`Fazenda`, `Mina`, `Quartel` e `Castelo`) durante upgrades no `CastleStructureBuilder`, limpando containers nativos dos `.nbt` recém-posicionados antes de restaurar os itens salvos para evitar duplicação.

* **Sistema de NPCs:** Recrutamento, interação, sincronização de inventário no consumo de itens e proteção gerenciados via tags persistentes (`TAG_ROLE`, `TAG_OWNER`, `TAG_PROTECTED`, `TAG_LEVEL`), com separação independente de `ROLE_MINER_UNIT` e `ROLE_FARMER_UNIT` (incluindo migração automática do legado `ROLE_WORKER_UNIT`).

* **Respawn Customizado:** Ao morrer, o jogador é teleportado diretamente para o trono do seu Castelo.

* **HUD Reativa e Recolhível (`KingdomHudOverlay`):** Painel discreto no canto superior direito sincronizado via rede (`CustomPacketPayload`), exibindo nível, tier, recursos, trabalhadores, tropas e ameaças. Recolhe e expande a qualquer momento com a tecla **`H`** (configurável nos controles do jogo).

* **Minimapa Estilo JourneyMap e Mapa em Tela Cheia (`KingdomMinimapOverlay` & `KingdomFullscreenMapScreen`):**
  * **Minimapa Compacto ($84 \times 84$ px):** Exibido no canto superior esquerdo com moldura dourada, 4 pontos cardeais (`N`, `S`, `L`, `O`), coordenadas `X, Y, Z`, seta direcional do jogador, borda real do reino ($120 \times 120$), marcadores do reino/invasão e **radar de entidades em tempo real** (Guardas em azul, Trabalhadores em verde, Monstros em vermelho e Animais em amarelo).
  * **Zoom e Tela Cheia:** Alterna visibilidade com **`M`**, níveis de zoom (`2x`, `1x`, `0.5x`) com **`Z`** e abre o **Mapa em Tela Cheia (`KingdomFullscreenMapScreen`)** com **`J`**, contendo navegação direcional, zoom, centralização e marcadores nomeados.
  * **Cache em Tempo Real (`WorldMapCache`):** Sombreamento de relevo em 2 eixos (Norte + Oeste), reescaneamento contínuo em rodízio para refletir construções e upgrades ao vivo e limpeza automática do cache ao gerar/alterar o reino.
  * **Controle de Sala (`mapOpen`):** Respeita a configuração **Mapa: Aberto / Fechado** definida no lobby pelo Host (ocultando o minimapa e bloqueando a tela cheia quando fechado).

## 2. Stack Tecnológica e Requisitos de Ambiente

| Componente | Versão / Especificação | Observação Crítica |
| ----- | ----- | ----- |
| **Minecraft** | `26.3` (`26.3.0.117`) | API moderna com mudanças significativas em relação à 1.20/1.21 |
| **Mod Loader** | `NeoForge 26.3.0.117` | Utiliza `net.neoforged.devlaunch.Main` |
| **Java / JDK** | **Java 25 (Obrigatório)** | Bytecode `class file version 69.0`. **Não roda em Java 21 (`65.0`)** |
| **Build Tool** | `Gradle 8.14.3` | Wrapper incluído no repositório |
| **IDE** | `IntelliJ IDEA 2025.2` | Windows |
| **Repositório Git** | `https://github.com/engelscastro/OneKingdown` | Branch principal: `main` |

## 3. Peculiaridades da API (Minecraft 26.3 / NeoForge 26.3.0.117)

**ATENÇÃO PARA NOVOS CHATS / IA:** O Minecraft 26.3 alterou diversas classes e assinaturas em comparação com versões antigas (1.20.x / 1.21.x). Sempre respeite as assinaturas abaixo, já validadas diretamente no `.jar` do projeto:

1. **Identificadores (`Identifier`):**
   * Usa `net.minecraft.resources.Identifier.fromNamespaceAndPath(Onekingdown.MODID, "...")` em vez de `ResourceLocation`.
2. **Abertura de Telas e Mensagens no Cliente (`Minecraft`):**
   * O método `setScreen(...)` foi substituído por **`Minecraft.getInstance().setScreenAndShow(Screen)`**.
   * Campos como `mc.screen` e `mc.options.hideGui` não são acessíveis diretamente como variáveis públicas (`RenderGuiEvent.Post` já respeita o F1 automaticamente e `KeyMapping.consumeClick()` só dispara sem tela aberta).
   * `LocalPlayer.displayClientMessage(...)` e `Gui.setOverlayMessage(...)` não existem com essas assinaturas no 26.3; para feedback visual no cliente, prefira exibir o estado diretamente na overlay (`GeneralCommandOverlay`).
3. **Renderização de HUD e Telas (`GuiGraphicsExtractor`):**
   * `RenderGuiEvent.Post` e `Screen.extractRenderState(...)` utilizam `GuiGraphicsExtractor`, e não `GuiGraphics`.
   * Métodos confirmados:
     * `gui.pose().pushMatrix()` / `gui.pose().translate(x, y)` / `gui.pose().scale(scale, scale)` / `gui.pose().popMatrix()`
     * `gui.fill(x1, y1, x2, y2, color)` / `gui.outline(x1, y1, x2, y2, color)` / `gui.horizontalLine(x1, x2, y, color)`
     * `gui.text(font, String, x, y, color)` / `gui.centeredText(font, Component/String, centerX, y, color)`
     * `gui.blit(Identifier, x1, y1, x2, y2, u0, u1, v0, v1)` (para desenhar texturas `.png` escaladas no retângulo destino).
4. **Entidades, Blocos, Renderers e Armaduras:**
   * `EntityType.Builder.build(...)` exige `ResourceKey<EntityType<?>>`.
   * `HumanoidMobRenderer` utiliza `HumanoidRenderState` e `HumanoidModel<HumanoidRenderState>`.
   * `ModelLayers.PLAYER_INNER_ARMOR` / `PLAYER_OUTER_ARMOR` foram substituídos por **`ModelLayers.PLAYER_ARMOR`** com **`ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), HumanoidModel::new)`** no `HumanoidArmorLayer`.
   * `AbstractArrow` foi movida de pacote (`net.minecraft.world.entity.projectile.arrow.AbstractArrow`); ao usar `ProjectileUtil.getMobArrow(...)`, pode-se usar `var`.
   * Constantes como `EntityType.SKELETON` e `Blocks.RED_BANNER` mudaram ou não existem com o mesmo nome; para mobs e blocos coloridos vanilla, busque via `BuiltInRegistries.ENTITY_TYPE.getValue(...)` e `BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("minecraft", id))`.
5. **Invasões, Comandos e Estruturas:**
   * Permissões de comando usam `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)`.
   * `ServerBossEvent` exige `UUID` no construtor: `new ServerBossEvent(UUID.randomUUID(), Component, BossBarColor, BossBarOverlay)`.
   * Carregamento de templates `.nbt` usa `level.getStructureTemplateManager().get(Identifier)` e **exige** que o arquivo esteja em `src/main/resources/data/<modid>/structure/<nome>.nbt` (pasta `structure` no singular). `StructurePlaceSettings` suporta `.setRotation(...)`, `.setRotationPivot(...)` e `.setBoundingBox(...)` (usado para fatiar a construção camada por camada).
6. **Teclas de Atalho (`KeyMapping`) e Interações:**
   * Construtor validado: `new KeyMapping(String name, int keyCode, KeyMapping.Category category)`.
   * Códigos de tecla devem vir de `com.mojang.blaze3d.platform.InputConstants` (ex.: `InputConstants.KEY_H`, `InputConstants.KEY_M`, `InputConstants.KEY_J`, `InputConstants.KEY_Z`, `InputConstants.KEY_K`, `InputConstants.KEY_G`, `InputConstants.KEY_R`, `InputConstants.KEY_X`). **Não importe `org.lwjgl.glfw.GLFW`**.
   * Registro: `RegisterKeyMappingsEvent` no `modEventBus`; leitura por tick em `ClientTickEvent.Post` usando `while (KEY.consumeClick())`.
   * Interceptação de clique direito no cliente: `InputEvent.InteractionKeyMappingTriggered` (`event.isUseItem()`).
7. **Envio de Pacotes (Rede):**
   * Servidor para Cliente: `PacketDistributor.sendToPlayer(player, payload)`.
   * Cliente para Servidor: `ClientPacketDistributor.sendToServer(payload)`.

### Como validar assinaturas desconhecidas no 26.3

Sempre que precisar conferir um método novo antes de codificar, execute no terminal PowerShell do IntelliJ (`Alt + F12`):

```powershell
$javap = Get-ChildItem "$env:USERPROFILE\.jdks","$env:USERPROFILE\.gradle","C:\Program Files" -Filter "javap.exe" -Recurse -ErrorAction SilentlyContinue | Where-Object { $_.FullName -match "25" } | Select-Object -First 1 -ExpandProperty FullName
$mc = "build\moddev\artifacts\minecraft-patched-26.3.0.117.jar"
$nf = Get-ChildItem "$env:USERPROFILE\.gradle\caches" -Filter "neoforge-26.3.0.117-universal.jar" -Recurse -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
& $javap -cp "$mc;$nf" "pacote.completo.NomeDaClasse"
```

## 4. Estrutura do Projeto

```text
OneKingdown/
├── .gitignore                  # Ignora .gradle, build, run, out/, .idea, *.iml
├── build.gradle                # Configuração NeoForge ModDev e dependências
├── settings.gradle
├── gradlew / gradlew.bat
├── DEV_GUIDE.md                # Este documento
└── src/
    └── main/
        ├── java/grouponekingdown/onekingdown/
        │   ├── Onekingdown.java                      # Entrypoint do mod e registro de eventos
        │   ├── Config.java                           # Configurações do mod
        │   ├── client/
        │   │   ├── StructurePlacementManager.java    # Guia 3D azul em partículas, rotação e envio de construção
        │   │   ├── gui/
        │   │   │   ├── GeneralCommandOverlay.java    # Overlay recolhível do General [K], menu [G], girar [R], cancelar [X]
        │   │   │   ├── GeneralCommandScreen.java     # Menu de seleção de estruturas .nbt do General
        │   │   │   ├── KingdomFullscreenMapScreen.java # Mapa em tela cheia estilo JourneyMap [J] com zoom e navegação
        │   │   │   ├── KingdomHudOverlay.java        # HUD recolhível do Reino e KeyMapping [H]
        │   │   │   ├── KingdomMinimapOverlay.java    # Minimapa estilo JourneyMap (84x84), radar, zoom [Z], [M] e [J]
        │   │   │   ├── RecruiterScreen.java          # GUI padrão de contratação (Nv. 1 a 5 + preços)
        │   │   │   └── RoomSetupScreen.java          # Lobby responsivo, código da sala e opção Mapa Aberto/Fechado
        │   │   ├── map/
        │   │   │   └── WorldMapCache.java            # Cache em tempo real (5 chunks, rodízio contínuo e relevo 2 eixos)
        │   │   └── renderer/
        │   │       └── KingdomGuardRenderer.java     # Renderer humanoide com ArmorModelSet
        │   ├── invasion/
        │   │   ├── InvasionCommand.java              # Comando /invasao <start|stop|status>
        │   │   ├── InvasionDefinition.java           # Record com definição de cada tipo de invasão
        │   │   ├── InvasionManager.java              # Controle de ondas, estrutura .nbt, BossBar e getters de mapa
        │   │   └── InvasionRegistry.java             # Registro de invasões (ex.: INFERNAL_CITADEL)
        │   ├── kingdom/
        │   │   ├── KingdomData.java                  # Modelo de dados, salas (código + mapOpen), dimensões (120x120) e posições
        │   │   ├── KingdomEvents.java                # Listeners de eventos de servidor, comandos (/reino codigo, etc.) e proteção
        │   │   ├── KingdomManager.java               # Regras de negócio, salas/códigos, mapOpen, upgrades, produção, HUD e invasão
        │   │   └── KingdomTheme.java                 # Enums de terrenos temáticos e cores de estandarte
        │   ├── network/
        │   │   ├── ConfirmRoomSetupPayload.java      # Pacote Client -> Server (aplica config do Host + mapOpen)
        │   │   ├── HireUnitPayload.java              # Pacote Client -> Server (solicita contratação)
        │   │   ├── JoinRoomCodePayload.java          # Pacote Client -> Server (valida código de convidado)
        │   │   ├── KingdomHudPayload.java            # Pacote Server -> Client (HUD) + registro central de payloads
        │   │   ├── OpenMapPayload.java               # Pacote Server -> Client (atualiza marcadores e flag mapOpen)
        │   │   ├── OpenRecruiterPayload.java         # Pacote Server -> Client (abre RecruiterScreen)
        │   │   ├── OpenRoomSetupPayload.java         # Pacote Server -> Client (abre RoomSetupScreen)
        │   │   ├── PlaceStructurePayload.java        # Pacote Client -> Server (inicia construção progressiva de NBT)
        │   │   └── RequestMapPayload.java            # Pacote Client -> Server (solicita dados do mapa)
        │   ├── npc/
        │   │   ├── KingdomGuardEntity.java           # Entidade humanoide de guarda (Guerreiro/Arqueiro)
        │   │   ├── KingdomNpcManager.java            # Spawn com findSafeStandingY, tags, contratação com níveis e equipamentos
        │   │   └── ModEntities.java                  # DeferredRegister e atributos das entidades do mod
        │   └── structure/
        │       ├── BuildableStructure.java           # Enum de estruturas construíveis (dimensões, yOffset e tempo)
        │       ├── CastleStructureBuilder.java       # Construção procedural, .nbt (castelo nv3, fazendas nv2/nv4), estandartes e preservação por setor
        │       └── ProgressiveStructureBuilder.java  # Construção progressiva camada por camada no servidor
        └── resources/
            ├── META-INF/
            │   └── neoforge.mods.toml
            ├── data/onekingdown/structure/
            │   ├── infernal_blackstone_citadel.nbt   # Estrutura da Cidadela Infernal (validada)
            │   ├── castelo_nv3.nbt                   # Castelo Tier 3
            │   ├── farm_house_nv2_by_potatoplaysgames.nbt
            │   └── farm_house_nv4_by_norcik1.nbt
            └── assets/onekingdown/textures/gui/
                └── recruiter_gui.png                 # Textura de fundo da GUI (pergaminho com espadas)
```

## 5. Arquitetura Detalhada

### 5.1. Entrypoint (`Onekingdown.java`)

* **`modEventBus`:** Registra `commonSetup`, `KingdomHudPayload::registerPayloads`, `ModEntities::registerAttributes`, `BLOCKS`, `ITEMS`, `CREATIVE_MODE_TABS`, `ModEntities.ENTITY_TYPES` e `addCreative`.
* **`NeoForge.EVENT_BUS` (Servidor/Comum):** Registra todos os handlers de `KingdomEvents`, `InvasionCommand.register` (em `RegisterCommandsEvent`), e no `ServerTickEvent.Post` executa `InvasionManager.tick(...)` e `ProgressiveStructureBuilder.tick(...)`.
* **`ClientModEvents` (`@EventBusSubscriber(modid = MODID, value = Dist.CLIENT)`):**
  * `onRegisterKeys(RegisterKeyMappingsEvent)` registra teclas de `KingdomHudOverlay` (`H`), `KingdomMinimapOverlay` (`M`, `J`, `Z`) e `GeneralCommandOverlay` (`K`, `G`, `R`, `X`).
  * `onRegisterRenderers(EntityRenderersEvent.RegisterRenderers)` registra `KingdomGuardRenderer` para `ModEntities.KINGDOM_GUARD`.
  * `onClientSetup(FMLClientSetupEvent)` registra `KingdomHudOverlay`, `GeneralCommandOverlay` (`onRenderGui`, `onClientTick`, `onInteraction`), `KingdomMinimapOverlay` e `WorldMapCache` no `NeoForge.EVENT_BUS`.

### 5.2. Fluxo de Lobby, Salas e Códigos de Convite

1. **Login (`KingdomEvents.onPlayerLoggedIn`):** Se o jogador ainda não possui reino, o servidor envia `OpenRoomSetupPayload` em vez de gerar o reino automaticamente.
2. **Configuração pelo Host (`RoomSetupScreen` -> `ConfirmRoomSetupPayload`):** O Host escolhe de 1 a 5 jogadores, define a visibilidade do mapa (`mapOpen`: **Aberto** ou **Fechado**), seleciona o `KingdomTheme` e a `BannerColor` de cada slot e inicia o jogo. `KingdomManager.applyRoomSetup` grava a configuração na sala (`room.mapOpen`), gera o reino do Host no slot 0 e exibe o código `OKD-XXXX` no chat (também consultável via `/reino codigo`).
3. **Entrada de Convidados (`JoinRoomCodePayload`):** Novos jogadores que entram após a sala configurada recebem o modo de entrada por código. `KingdomManager.joinRoomWithCode` valida o código e a disponibilidade de vagas, atribuindo o próximo slot pré-configurado e herdando a regra `mapOpen` da sala.
4. **Posicionamento Compacto (`COMPACT_KINGDOM_STEP = 150`):** Os 5 slots são posicionados em cruz ao redor da origem da sala: $(0, 0)$, $(150, 0)$, $(-150, 0)$, $(0, 150)$ e $(0, -150)$, deixando 30 blocos livres entre as muralhas dos reinos $120 \times 120$.

### 5.3. Fluxo de Sincronização da HUD (Server -> Client)

1. **Coleta no Servidor (`KingdomManager.sendHudSnapshot`):** Varre containers e entidades dentro dos limites do reino e envia `KingdomHudPayload` via `PacketDistributor.sendToPlayer`.
2. **Transporte (`network/KingdomHudPayload.java`):** ID `onekingdown:kingdom_hud`, armazena snapshot em `clientState` e centraliza o registro de todos os payloads do mod (`registerPayloads`, incluindo `PlaceStructurePayload`).
3. **Renderização (`client/gui/KingdomHudOverlay.java`):** Canto superior direito (`SCALE = 0.70f`), alternado pela tecla **`H`**, expondo `getBottomY()` para ancorar a `GeneralCommandOverlay` logo abaixo.

### 5.4. Sistema de Contratação via GUI, Níveis (1 a 5) e Guarda Humanoide

1. **Abertura (Server -> Client):** Clique direito no `ROLE_GUARD_LEADER`, `ROLE_MINE_MASTER` ou `ROLE_FARM_MASTER` envia `OpenRecruiterPayload` com o saldo de `IRON_INGOT`, `OAK_LOG` e `BREAD` do jogador e abre `RecruiterScreen` via `setScreenAndShow`.
2. **Seleção e Envio (Client -> Server):** `RecruiterScreen` exibe cada nível com preço formatado e colorido dinamicamente (verde/vermelho) e envia `HireUnitPayload(recruiterRole, unitType, level)` via `ClientPacketDistributor.sendToServer`.
3. **Validação e Spawn Equipado (Server):** `npc/KingdomNpcManager.hireUnitWithLevel` desconta o custo (`level * 15`), sincroniza o inventário (`setChanged()` + `broadcastChanges()`), posiciona usando `findSafeStandingY`, spawna `KingdomGuardEntity` (`ROLE_GUARD_UNIT`) ou `villager` (`ROLE_MINER_UNIT` / `ROLE_FARMER_UNIT`) com `TAG_LEVEL` e equipa arma/ferramenta e armadura:

| Nível | Guerreiro (Guarda) | Arqueiro (Guarda) | Mineiro (Mina) | Fazendeiro (Fazenda) | Custo |
| ----- | ----- | ----- | ----- | ----- | ----- |
| **Nv. 1** | Espada de Madeira + Couro | Arco + Couro | Picareta de Madeira | Enxada de Madeira | 15 |
| **Nv. 2** | Espada de Pedra + Malha | Arco + Malha | Picareta de Pedra | Enxada de Pedra | 30 |
| **Nv. 3** | Espada de Ferro + Ferro | Arco + Ferro | Picareta de Ferro | Enxada de Ferro | 45 |
| **Nv. 4** | Espada de Diamante + Diamante | Arco + Diamante | Picareta de Diamante | Enxada de Diamante | 60 |
| **Nv. 5** | Espada de Netherita + Netherita | Arco + Netherita | Picareta de Netherita | Enxada de Netherita | 75 |

### 5.5. Estruturas, Comandos do General e Construção Progressiva (`structure/`)

* **Escala e Posições Proporcionais:** Reinos possuem `sideSize = 120`. Os métodos `getBarracksPos()`, `getMinePos()` e `getFarmPos()` em `KingdomData` calculam o deslocamento proporcional ($\max(22, (\text{sideSize} / 2) - 22)$), afastando prédios e NPCs do castelo sem encostar na borda do reino.
* **Terreno Temático e Limpeza Sem Drops:** `prepareTerritoryPlatform` limpa de cima para baixo desde `Heightmap.Types.WORLD_SURFACE` até `baseY + 1` com `Block.UPDATE_CLIENTS`, aplica os blocos do `KingdomTheme` do reino e descarta eventuais `ItemEntity` soltos com `clearDroppedItems`.
* **Estandartes do Reino:** `placeKingdomBanners` posiciona bandeiras da `BannerColor` escolhida (obtida via `BuiltInRegistries.BLOCK`) ao lado do trono e nos portões Norte e Sul do castelo.
* **Castelo e Fazendas `.nbt`:** O Tier 3+ utiliza `castelo_nv3` deslocado em `-1Y` (`kingdom.getCenterPos().below()`). Nas fazendas, o Tier 2+ utiliza `farm_house_nv2_by_potatoplaysgames` e o Tier 4+ utiliza `farm_house_nv4_by_norcik1` com `Rotation.CLOCKWISE_180` (pivô no centro do template), limpando containers nativos e criando um baú de coleta na borda Sul (`southEdgeZ`).
* **Isolamento por Setor:** Itens são coletados separadamente para Fazenda, Mina, Quartel e Castelo antes de nivelar a plataforma e restaurados nos respectivos setores (`ChestBlockEntity`), evitando duplicação ou contaminação entre setores.
* **Posicionamento Livre e Construção Progressiva:**
  1. No cliente, o General abre `GeneralCommandScreen` (`G`) e escolhe uma entrada de `BuildableStructure`.
  2. `StructurePlacementManager` projeta um contorno 3D azul em partículas na posição mirada (`player.pick(40.0, ...)`), suportando rotação (`R`), cancelamento (`X`) e confirmação (Clique Direito).
  3. Ao confirmar, `PlaceStructurePayload` envia a posição e rotação ao servidor sem restrição de fronteira de reino.
  4. `ProgressiveStructureBuilder.startConstruction` cria um `ConstructionJob` que calcula `ticksPerLayer` com base em `buildTimeSeconds` e posiciona uma camada horizontal (`BoundingBox` de altura 1) por vez durante o `ServerTickEvent.Post`, notificando o General ao concluir.

### 5.6. Sistema de Invasões PvE (`invasion/`)

* **`InvasionDefinition` & `InvasionRegistry`:** Define cada invasão com ID, nome, estrutura `.nbt`, tier de gatilho, número de ondas, inimigos base por onda, cor da `BossBar` e lista de mobs (`enemyPool`). A primeira invasão registrada é `INFERNAL_CITADEL` (`onekingdown:infernal_blackstone_citadel`, Tier 5, 3 ondas, atualmente usando `skeleton` e `blaze` como placeholders até a criação dos demônios customizados).
* **`InvasionManager`:**
  * `onCastleTierReached(level, castlePos, newTier)`: Chamado por `KingdomManager.addXpAndCheckUpgrade` quando o castelo evolui de tier.
  * `startInvasion(...)`: Carrega o chunk a 48 blocos, posiciona o `.nbt` da cidadela (reportando erro explícito no chat/log caso não encontre), cria o `ServerBossEvent` e inicia a Onda 1.
  * `tick(level)`: Atualiza jogadores na barra, monitora `aliveEnemies` e avança as ondas até a derrota total.
  * `getCitadelPos()` / `getActiveInvasionName()`: Expõem a localização e o nome da invasão ativa para o minimapa.
* **`InvasionCommand`:** Comandos `/invasao start <id>`, `/invasao stop` e `/invasao status`.

### 5.7. Minimapa Estilo JourneyMap e Mapa em Tela Cheia (`KingdomMinimapOverlay`, `KingdomFullscreenMapScreen` & `WorldMapCache`)

1. **Cache de Terreno em Tempo Real (`WorldMapCache`):** Escaneia chunks em espiral num raio de 5 chunks a cada 8 ticks (até 6 chunks por ciclo) e mantém um **rodízio contínuo** nos chunks visíveis para refletir a geração de reinos, upgrades e construções progressivas sem sobreposição de terreno antigo. Aplica sombreamento de relevo em 2 eixos (Norte e Oeste usando `surfaceY`) e limpa automaticamente ao trocar de dimensão ou quando o reino é criado/movido (`WorldMapCache.clear()`).
2. **Sincronização de Marcadores e Permissão (`RequestMapPayload` -> `OpenMapPayload`):** A cada 5 segundos (ou ao reexibir o mapa com `M` / abrir a tela cheia com `J`), o cliente solicita os dados ao servidor, que retorna coordenadas do Castelo, Quartel, Mina, Fazenda, Cidadela de Invasão e a flag `mapOpen` (`KingdomManager.isMapOpenForPlayer`).
3. **Renderização Otimizada do Minimapa (`KingdomMinimapOverlay`):** Mantém o tamanho compacto de $84 \times 84$ px ($42 \times 42$ células de $2 \times 2$ px) agrupando pixels horizontais da mesma cor, exibindo 4 pontos cardeais (`N`, `S`, `L`, `O`), seta direcional do jogador, radar de entidades (`LivingEntity`), arestas visíveis da borda do reino ($120 \times 120$), coordenadas `X, Y, Z` e zoom dinâmico (`Z`). Quando `mapOpen == false`, o minimapa fica oculto e a tela cheia bloqueada.
4. **Mapa em Tela Cheia (`KingdomFullscreenMapScreen`):** Aberto pela tecla **`J`** (quando `mapOpen == true`), renderiza todo o terreno explorado no `WorldMapCache` com botões de zoom (`+`/`-`), navegação direcional (`N`, `S`, `L`, `O`), centralização no jogador, borda do reino e marcadores nomeados.

## 6. Manual do Desenvolvedor

### 6.1. Configurando o Projeto em uma Nova Máquina

Ao clonar o repositório em outro PC, o erro mais comum é o `UnsupportedClassVersionError: class file version 69.0, this version only recognizes up to 65.0`. Siga estes 3 passos:

1. **Project SDK:** `Ctrl + Alt + Shift + S` -> **Project** -> selecione **JDK 25** -> Language level: **SDK default**.
2. **Gradle JVM:** `Ctrl + Alt + S` -> **Build, Execution, Deployment > Build Tools > Gradle** -> **Gradle JVM**: selecione **JDK 25**.
3. **Run Configuration:** Confirme que o JRE selecionado é o **JDK 25** e recarregue o Gradle (`Ctrl + Shift + O`).

### 6.2. Desativar o Tutorial Nativo do Minecraft no Ambiente de Testes

1. Com o jogo **fechado**, abra `run/options.txt`.
2. Altere `tutorialStep:...` para `tutorialStep:none` e salve.

### 6.3. Fluxo de Trabalho com Git (Multi-PC)

```powershell
# Baixar atualizações antes de codar
git pull origin main

# Enviar alterações após testar
git add .
git commit -m "feat: descricao clara da alteracao"
git push origin main
```

## 7. Roadmap e Próximos Passos

1. **Demônios Customizados e Regras da Invasão:**
   * Registrar entidades customizadas de demônios no `ModEntities` e substituir os placeholders (`skeleton` / `blaze`) no `InvasionRegistry`.
   * Garantir que o disparo de invasão cubra pulos de múltiplos tiers de uma vez (`getByTierRange`).
   * Recompensa de XP e loot ao derrotar todas as ondas da invasão; condição de derrota caso o Rei seja morto.
2. **Balanceamento por Nível e Proteção de NPCs:**
   * Escalar a produção dos Mineiros e Fazendeiros conforme o `TAG_LEVEL` de cada trabalhador.
   * Reforçar proteção/imunidade dos trabalhadores (`TAG_PROTECTED`) contra dano letal de monstros noturnos e sincronizar a contagem de guardas caso algum morra em combate.
   * Adicionar skin customizada em `assets/onekingdown/textures/entity/kingdom_guard.png` para o `KingdomGuardRenderer`.
3. **Evolução Visual de Estruturas e Custos do General:**
   * Adicionar custos em recursos e/ou cooldown para as estruturas construídas pelo `GeneralCommandScreen`.
   * Expandir o catálogo `BuildableStructure` e os `.nbt` de castelos e demais prédios (incluindo variações por tema de terreno).
4. **Invasões PvP e Salas Dinâmicas (até 5 jogadores):**
   * Mecânica de ataque entre reinos vizinhos na mesma sala e exibição da bandeira/cor dos reinos vizinhos no minimapa e no mapa em tela cheia.
5. **Polimento e Localização:**
   * Criar `src/main/resources/assets/onekingdown/lang/pt_br.json` para traduzir todas as teclas (`toggle_hud`, `open_map`, `fullscreen_map`, `zoom_map`, `toggle_general_hud`, `open_general_menu`, `rotate_structure`, `cancel_placement`).