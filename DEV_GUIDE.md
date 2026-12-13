# OneKingdown — Arquitetura, Estrutura e Manual do Desenvolvedor

> **Propósito deste documento:** Servir como fonte única de verdade (contexto completo) sobre o mod **OneKingdown**. Ao iniciar uma nova sessão de chat ou configurar o projeto em uma nova máquina, forneça este arquivo para que o assistente ou desenvolvedor conheça exatamente o estado atual do código, as versões exatas das APIs e o roadmap.

## 1. Visão Geral do Projeto

O **OneKingdown** é um mod de gerenciamento procedural de reinos para **Minecraft 26.3 (NeoForge 26.3.0.117)**. Ele transforma a experiência multiplayer/singleplayer em um sistema de construção, economia, recrutamento e defesa de reinos.

### Funcionalidades Implementadas

* **Sistema de Reinos e Salas:** Criação de reinos individuais com formação circular ao redor do centro da sala, lobby aéreo de espera e suporte para até 5 jogadores/NPCs por sala dinâmica. Cada reino inicia com **4 Guardas Reais** (enfileirados sem sobreposição), 1 Mineiro, 1 Fazendeiro e 1 Madeireiro.

* **Progressão em Tiers (Tier 1 a Tier 5):** Evolução de nível do reino (a cada 10 níveis sobe 1 Tier) com melhoria automática das estruturas (`castelo_nv3.nbt`, `castelo_nv4.nbt`, `castelo_nv5.nbt` com ajuste individual de altura `getCastleYOffsetForTier`), **limpeza completa de vestígios** da construção anterior (incluindo `BlockEntity` e 2 camadas de fundação) e gatilhos automáticos de invasão por nível (`InvasionManager.onKingdomLevelReached`) e por Tier (`InvasionManager.onCastleTierReached`).

* **Estruturas Principais e Líderes NPC:**

  * **Castelo (Centro):** Abriga o **Rei** (núcleo do reino e ponto de respawn).

  * **Quartel / Barracks (Leste):** Abriga o **Líder da Guarda** (`ROLE_GUARD_LEADER` — recruta Guerreiros e Arqueiros customizados `KINGDOM_GUARD`).

  * **Mina / Mine (Oeste):** Abriga o **Mestre da Mina** (`ROLE_MINE_MASTER` — recruta Mineiros e produz pedra, carvão, ferro, ouro, diamante e esmeralda conforme o nível).

  * **Fazenda / Farm (Norte):** Abriga o **Mestre da Fazenda** (`ROLE_FARM_MASTER` — recruta Fazendeiros e produz trigo, pão, carne, batata assada, maçã e maçã dourada conforme o nível).

  * **Carpintaria / Carpenter (Sul):** Abriga o **Mestre Carpinteiro** (`ROLE_CARPENTER_MASTER` — abre a `RecruiterScreen` com abas **Madeireiro** e **Construtor**), o **Construtor Real** (`ROLE_BUILDER_UNIT`) e os **Madeireiros** (`ROLE_LUMBERJACK_UNIT`), responsáveis pela produção de madeira (`OAK_LOG` e `OAK_PLANKS`) nos baús da Carpintaria.

* **Proteção contra Sobreposição de Construções:**

  * Cada obra erguida pelo General registra sua área ocupada (`KingdomData.OccupiedArea`) em `kingdom.builtStructures`.

  * Antes de descontar recursos, `PlaceStructurePayload` calcula o tamanho real do `.nbt` (considerando a rotação) e valida via `kingdom.isAreaOccupied(...)` contra as 5 construções base e contra todas as estruturas já construídas.

* **Limite Global de Cidadãos e Casas (`house_nv1.nbt`):**

  * Os limites individuais por profissão foram substituídos por um **limite global de cidadãos** (`Guardas + Mineiros + Fazendeiros + Madeireiros`).

  * Fórmula: `10 + (Tier * 5) + bonusCitizens` (Base: T1=15, T2=20, T3=25, T4=30, T5=35).

  * Cada estrutura **`house_nv1.nbt`** construída pelo General concede **`+5`** permanentes em `bonusCitizens`, atualizando o disco e a HUD imediatamente.

* **Custos Padronizados e Escalonamento Real por Nível (Nv. 1 a Nv. 5):**

  * **Custo Padrão (`payLeveledUnitCost` — válido para Guerreiro, Arqueiro, Mineiro, Fazendeiro, Madeireiro e Construtor):**
    * **Nv. 1:** 15 Madeiras (qualquer tipo via `isWoodItem`)
    * **Nv. 2:** 30 Pedras (`COBBLESTONE`, `STONE`, `COBBLED_DEEPSLATE`, `DEEPSLATE`)
    * **Nv. 3:** 45 Barras de Ferro
    * **Nv. 4:** 20 Diamantes
    * **Nv. 5:** 25 Barras de Netherita

  * `produceKingdomResources` lê o `TAG_LEVEL` de cada trabalhador vivo no reino via `collectWorkerLevels(...)`, escalando quantidade e desbloqueando recursos raros por nível:

    * **Mineiros:** Nv.1 (pedregulho, carvão) → Nv.2 (+50% ferro) → Nv.3 (+ferro garantido, 35% ouro) → Nv.4 (+ouro garantido, 25% diamante) → Nv.5 (+50% diamante, 30% esmeralda).

    * **Fazendeiros:** Nv.1 (trigo, pão) → Nv.2 (+40% bife) → Nv.3 (+bife garantido, 50% batata assada) → Nv.4 (+maçã) → Nv.5 (+35% maçã dourada).

    * **Madeireiros:** Nv.1 (2 troncos) → Nv.2 (3 troncos, 2 tábuas) → Nv.3 (4 troncos, 4 tábuas) → Nv.4 (6 troncos, 6 tábuas) → Nv.5 (8 troncos, 8 tábuas).

  * **Guardas (Guerreiros e Arqueiros):** `equipUnitByLevel` escala armadura, arma e atributos reais de combate:

    * **Vida (`MAX_HEALTH`):** 20 → 28 → 38 → 50 → 65 HP.

    * **Dano (`ATTACK_DAMAGE`):** 4.0 → 5.5 → 7.0 → 9.0 → 12.0.

    * **Velocidade (`MOVEMENT_SPEED`):** 0.28 → 0.29 → 0.30 → 0.31 → 0.33.

* **Sistema de NPCs, Status de Tropas e Anti-Fogo Amigo:**

  * Recrutamento, ordens táticas e proteção gerenciados via tags persistentes (`TAG_ROLE`, `TAG_OWNER`, `TAG_PROTECTED`, `TAG_LEVEL`, `TAG_STATUS`, `TAG_BASE_NAME`).

  * **Spawn Único Inicial:** `syncKingdomNpcs` é chamado apenas na fundação do reino (`createKingdomAtSlot`) e em upgrades de Tier (`addXpAndCheckUpgrade`), evitando duplicação de NPCs ao sair do Lobby aéreo ou ao teleportar.

  * **Status dos Guardas:** Cada guarda possui status visível no nome: **`[Ocioso]`** (`IDLE`), **`[Em Guarda]`** (`GUARDING`) e **`[Patrulhando]`** (`PATROLLING`). Ao receber novos comandos táticos do General, o sistema seleciona prioritariamente os guardas **Ociosos**, depois **Em Guarda** e por último **Patrulhando** (com desempate por distância).

  * **Sistema Anti-Fogo Amigo:** `KingdomEvents.onLivingIncomingDamage` escuta `LivingIncomingDamageEvent` e cancela qualquer dano (corpo a corpo ou flechas) entre aliados do mesmo reino (incluindo o General dono do reino, o Rei, Guardas e Trabalhadores), limpando alvos para evitar retaliação entre aliados.

  * **Contagem Global de Guardas:** `KingdomEvents.onLivingDeath` escuta `LivingDeathEvent`, identifica guardas via `ROLE_GUARD_UNIT` em qualquer coordenada do mundo e chama `KingdomManager.onGuardDied(...)`, atualizando o disco e a HUD em tempo real.

* **GUI de Comandos do General (`[G]` — `GeneralCommandScreen`):**

  * **Aba Estruturas:** Catálogo baseado no enum `BuildableStructure` com **barra de rolagem** via mouse scroll (para mais de 6 itens), listando Muralha da Cidade, Casa Nv.1, Fazendas Nv.2/4/5, Castelos Nv.3/4/5, Estábulo Nv.3, Oficina Nv.3 e Fortaleza Sombria.

  * **Aba Tropas:** Seletor de tamanho de grupo e 4 ordens táticas (`KING`, `GOTO_GENERAL`, `FOLLOW_GENERAL`, `SURROUND`).

* **GUI de Recrutamento (`RecruiterScreen`):** Tela de pergaminho (`recruiter_gui.png`) aberta ao interagir com os mestres de cada setor, com abas duplas para o **Líder da Guarda** (`Guerreiro` / `Arqueiro`) e para o **Mestre Carpinteiro** (`Madeireiro` / `Construtor`), exibindo os custos padronizados de Nv. 1 a Nv. 5 com validação visual verde/vermelha em tempo real.

* **Respawn Customizado:** Ao morrer, o jogador é teleportado diretamente para o trono do seu Castelo.

* **HUD Reativa e Recolhível:** Painel discreto no canto superior direito sincronizado via rede (`CustomPacketPayload`), exibindo nível, tier, recursos, trabalhadores, tropas, ameaças e o contador global de **`Cidadaos: X/Y`**. Recolhe e expande com a tecla **`H`**.

* **Sistema Modular de Invasões PvE:**

  * Arquitetura extensível baseada em registro (`InvasionRegistry` + `InvasionDefinition`), com suporte a invasões **com ou sem estrutura `.nbt`** (`structureId == null`), barra de progresso (`ServerBossEvent`), marchas guiadas contra os reinos da sala e comando `/invasao` (`start`, `stop`, `status`).

  * **Invasão Orc Nv. 1 (`orc_invasion_lv1`):** Dispara automaticamente quando o reino atinge o **Nível 7** (antes do Tier 2), sem estrutura `.nbt`, com 2 ondas, barra verde e 3 entidades customizadas com modelos Blockbench: **Orc Nv. 1** (`orc_nv1`), **Fera do Pântano** (`fera_do_pantano`) e **Verme** (`verme`).

  * **Invasão Drow (`drow_invasion`):** Dispara automaticamente quando o reino atinge o **Nível 12**, sem estrutura `.nbt`, com 3 ondas, barra roxa e pool composto por 3 variações de **Drow** (`drow_1`, `drow_2`, `drow_3`), **Escorpião Drow** (`escorpiao_drow`) e **Aranhas** vanilla (`minecraft:spider`).

  * **Invasão da Cidadela Infernal (`infernal_citadel`):** Dispara no **Tier 5**, carregando `infernal_blackstone_citadel.nbt` no **nível do mar** (`level.getSeaLevel()`) sem gerar blocos de fundação abaixo do solo, limpando apenas blocos acima da base e restaurando o terreno original ao término.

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

**ATENÇÃO PARA NOVOS CHATS / IA:** O Minecraft 26.3 alterou diversas classes e assinaturas em comparação com versões antigas (1.20.x / 1.21.x). Sempre respeite as assinaturas abaixo, já validadas diretamente no `.jar` do projeto:

1. **Identificadores (`Identifier`):**
   * Usa `net.minecraft.resources.Identifier.fromNamespaceAndPath(Onekingdown.MODID, "...")` em vez de `ResourceLocation`.
2. **Modelos e Renderers de Entidades (Blockbench → 26.3):**
   * Modelos herdam de `EntityModel<LivingEntityRenderState>` (e não `EntityModel<Entity>`), usando `setupAnim(LivingEntityRenderState state)`.
   * Renderers herdam de `MobRenderer<E, LivingEntityRenderState, M>` (como o `SimpleMobRenderer`), implementando `createRenderState()` e `getTextureLocation(LivingEntityRenderState state)`.
   * As `ModelLayerLocation` são registradas em `EntityRenderersEvent.RegisterLayerDefinitions` e os renderers em `EntityRenderersEvent.RegisterRenderers`.
3. **PersistentData (`CompoundTag`):**
   * Métodos como `getString(...)`, `getInt(...)` e `getBoolean(...)` retornam `Optional` no 26.3 (ex.: `entity.getPersistentData().getString(TAG_ROLE).orElse("")`).
4. **Permissões de Comandos (`Commands`):**
   * `source.hasPermission(2)` foi removido. Use `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)`.
5. **Barra de Chefe (`ServerBossEvent`):**
   * O construtor exige um `UUID` como primeiro parâmetro:
     ```java
     new ServerBossEvent(UUID.randomUUID(), Component.literal("..."), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
     ```
6. **Estruturas NBT (`StructureTemplateManager`):**
   * O caminho padrão no datapack é no **singular**: `src/main/resources/data/onekingdown/structure/<nome>.nbt`.
   * Os nomes dos arquivos devem usar apenas letras minúsculas, números, `_` e `-`.
   * Usa `level.getStructureTemplateManager().get(structureId)`.
7. **Constantes de `EntityType`:**
   * Constantes antigas como `EntityType.WITHER_SKELETON` e `EntityType.SKELETON` não compilam diretamente em `EntityType` no 26.3. Use `BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.fromNamespaceAndPath("minecraft", "zombie"))` ou inspecione via `javap`.
8. **Renderização de HUD e Telas (`GuiGraphicsExtractor`):**
   * `RenderGuiEvent.Post` e `Screen.extractRenderState` recebem `GuiGraphicsExtractor`, e não `GuiGraphics`.
   * Métodos confirmados: `pose().pushMatrix()`, `fill(...)`, `outline(...)`, `horizontalLine(...)`, `text(...)`, `centeredText(...)`, `blit(...)`.
9. **Teclas de Atalho (`KeyMapping`):**
   * Construtor validado: `new KeyMapping(String name, int keyCode, KeyMapping.Category category)`.
   * Códigos de tecla vêm de `com.mojang.blaze3d.platform.InputConstants` (ex.: `InputConstants.KEY_H`). **Não importe `org.lwjgl.glfw.GLFW`**.

### Como validar assinaturas desconhecidas no 26.3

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
        │   ├── Onekingdown.java                    # Entrypoint do mod e registro de eventos/renderers
        │   ├── Config.java                         # Configurações do mod
        │   ├── client/
        │   │   ├── StructurePlacementManager.java  # Preview e posicionamento de estruturas no cliente
        │   │   ├── gui/
        │   │   │   ├── GeneralCommandScreen.java   # GUI [G] (Estruturas com scroll + Tropas)
        │   │   │   ├── KingDialogueOverlay.java    # Pergaminho não-bloqueante do Rei
        │   │   │   └── RecruiterScreen.java        # GUI de recrutamento com custos padronizados Nv.1-5
        │   │   ├── model/
        │   │   │   ├── OrcNv1Model.java            # Modelo 26.3 do Orc Nv. 1
        │   │   │   ├── FeraDoPantanoModel.java     # Modelo 26.3 da Fera do Pântano
        │   │   │   ├── VermeModel.java             # Modelo 26.3 do Verme
        │   │   │   ├── DrowModel.java              # Modelo 26.3 do Drow (compartilhado entre 3 skins)
        │   │   │   └── EscorpiaoDrowModel.java     # Modelo 26.3 do Escorpião Drow
        │   │   └── renderer/
        │   │       ├── KingdomGuardRenderer.java   # Renderer do guarda customizado
        │   │       └── SimpleMobRenderer.java      # Renderer genérico para mobs das invasões
        │   ├── network/
        │   │   ├── PlaceStructurePayload.java      # Sobreposição, cobrança, obra e bônus +5 de house_nv1
        │   │   ├── OpenRecruiterPayload.java       # Abertura da RecruiterScreen com saldo do jogador
        │   │   └── HireUnitPayload.java            # Envio de contratação/evolução de unidades
        │   ├── npc/
        │   │   ├── ModEntities.java                # Registro de entidades (Guard, Orcs, Drows, Escorpião)
        │   │   └── OrcInvasionMob.java             # Classe base com IA e atributos dos mobs das invasões
        │   ├── structure/
        │   │   └── BuildableStructure.java         # Catálogo (enum) das estruturas construíveis pelo General
        │   ├── kingdom/
        │   │   ├── KingdomData.java                # Modelo de dados, OccupiedArea, 4 guardas e limite global
        │   │   ├── KingdomManager.java             # Regras de negócio, lobby, upgrades, gatilhos Nv.7/12 e HUD
        │   │   ├── KingdomNpcManager.java          # NPCs, custos padronizados, escalonamento Nv.1-5 e produção
        │   │   ├── CastleStructureBuilder.java     # Terraplanagem, limpeza dinâmica de upgrades e NBT
        │   │   ├── KingdomEvents.java              # Listeners (LivingDeath, Anti-Friendly-Fire) e /reino
        │   │   ├── KingdomHudPayload.java          # Pacote de rede (Server -> Client) com estado e cidadãos
        │   │   └── KingdomHudOverlay.java          # Renderização da HUD recolhível [H] com Cidadaos X/Y
        │   └── invasion/
        │       ├── InvasionDefinition.java         # Record que define o molde de qualquer invasão
        │       ├── InvasionRegistry.java           # Registro central (ORC_INVASION_LV1, DROW_INVASION, INFERNAL_CITADEL)
        │       ├── InvasionManager.java            # Ciclo de vida, nível do mar, ondas, marcha e boss bar
        │       └── InvasionCommand.java            # Comando /invasao (start, stop, status)
        └── resources/
            ├── META-INF/
            │   └── neoforge.mods.toml
            ├── assets/
            │   └── onekingdown/
            │       └── textures/
            │           └── entity/
            │               ├── orc_nv1.png
            │               ├── fera_do_pantano.png
            │               ├── verme.png
            │               ├── drow.png
            │               ├── drow2.png
            │               ├── drow3.png
            │               └── escorpiao_drown.png
            └── data/
                └── onekingdown/
                    └── structure/
                        ├── castelo_nv3.nbt
                        ├── castelo_nv4.nbt
                        ├── castelo_nv5.nbt
                        ├── dark_fortress_by_matheus.nbt
                        ├── estabulo_nv3.nbt
                        ├── farm_house_nv2_by_potatoplaysgames.nbt
                        ├── farm_house_nv4_by_norcik1.nbt
                        ├── farm_house_nv5.nbt
                        ├── house_nv1.nbt
                        ├── infernal_blackstone_citadel.nbt
                        └── workshop_nv3.nbt
```

## 5. Arquitetura Detalhada

### 5.1. Entrypoint (`Onekingdown.java`)
* **`modEventBus`:** Registra `commonSetup`, `KingdomHudPayload::registerPayloads`, `ModEntities::registerAttributes`, `BLOCKS`, `ITEMS`, `CREATIVE_MODE_TABS`, `ModEntities.ENTITY_TYPES` e `addCreative`.
* **`NeoForge.EVENT_BUS` (Servidor/Comum):**
  * Handlers de `KingdomEvents`: `onServerStarting`, `onServerStopping`, `onServerTick`, `onEntityInteract`, `onPlayerLoggedIn`, `onPlayerRespawn`, `onBlockBreak`, `onBlockPlace`, `onLivingDeath`, `onLivingIncomingDamage`, `onRegisterCommands`.
  * Handlers de Invasão e Construção: `RegisterCommandsEvent` → `InvasionCommand.register(...)`, `ServerTickEvent.Post` → `InvasionManager.tick(...)` e `ProgressiveStructureBuilder.tick(...)`, além de `InvasionManager.reset()` em `ServerStartingEvent` e `ServerStoppingEvent`.
* **`ClientModEvents` (`@EventBusSubscriber(modid = MODID, value = Dist.CLIENT)`):**
  * `onRegisterKeys(RegisterKeyMappingsEvent)` → registra teclas da HUD, minimapa e comandos do General.
  * `onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions)` → registra as camadas dos modelos `OrcNv1Model`, `FeraDoPantanoModel`, `VermeModel`, `DrowModel` e `EscorpiaoDrowModel`.
  * `onRegisterRenderers(EntityRenderersEvent.RegisterRenderers)` → registra `KingdomGuardRenderer` e os `SimpleMobRenderer` para `ORC_NV1`, `FERA_DO_PANTANO`, `VERME`, `DROW_1`, `DROW_2`, `DROW_3` e `ESCORPIAO_DROW`.
  * `onClientSetup(FMLClientSetupEvent)` → registra overlays de HUD, minimapa, comandos do General, diálogo do Rei e `WorldMapCache`.

### 5.2. Fluxo de Sincronização da HUD (Server → Client)
1. **Coleta no Servidor (`KingdomManager.sendHudSnapshot`):**
   * Varre todos os `BlockEntity` que implementam `Container` dentro dos limites do reino contabilizando `ores`, `wood` e `food`.
   * Varre entidades `Animal` e `Monster` dentro da `AABB` do território.
   * Lê `guardsCount`, `minersCount`, `farmersCount`, `level`, `currentTier`, `getTotalCitizens()` e `getMaxCitizens()` de `KingdomData.Kingdom`.
   * Envia via `PacketDistributor.sendToPlayer(player, payload)`.
2. **Transporte (`KingdomHudPayload`):**
   * `record` implementando `CustomPacketPayload` com ID `onekingdown:kingdom_hud`, incluindo `totalCitizens` e `maxCitizens` (`VarInt`).
   * No cliente, armazena o último snapshot em `public static volatile KingdomHudPayload clientState`.
3. **Renderização (`KingdomHudOverlay`):**
   * Painel recolhível no canto superior direito alternado pela tecla **`H`**, exibindo `Cidadaos: X/Y` na linha inferior (verde com vagas disponíveis, vermelho quando lotado).

### 5.3. Sistema de NPCs, Tropas e Construções
* **Carpintaria (Sul):** Posição `getCarpenterPos()` com construção procedural (ou `carpenter_tier_<tier>.nbt`). Abriga o **Mestre Carpinteiro** (`ROLE_CARPENTER_MASTER`), o **Construtor Real** (`ROLE_BUILDER_UNIT`) e os **Madeireiros** (`ROLE_LUMBERJACK_UNIT`, contador `lumberjacksCount`), que depositam madeira nos baús da Carpintaria.
* **Recrutamento Padronizado e População (`KingdomData` + `KingdomNpcManager` + `PlaceStructurePayload`):** `payLeveledUnitCost` aplica a tabela única de custos (15 Madeiras, 30 Pedras, 45 Ferros, 20 Diamantes, 25 Netheritas) para todas as unidades. `hasCitizenSpace()` valida contra `getMaxCitizens()` (`10 + Tier * 5 + bonusCitizens`), que recebe `+5` a cada `house_nv1.nbt` erguida.
* **Escalonamento por Nível (`KingdomNpcManager`):** `collectWorkerLevels` lê o `TAG_LEVEL` de cada trabalhador vivo para escalar a produção em `produceKingdomResources`, enquanto `equipUnitByLevel` aplica atributos (`MAX_HEALTH`, `ATTACK_DAMAGE`, `MOVEMENT_SPEED`) e equipamentos de Nv. 1 a Nv. 5 nos guardas.
* **Status e Prioridade de Tropas (`KingdomNpcManager`):** Guardas nascem com status `IDLE` (`§7[Ocioso]`), mudam para `GUARDING` (`§e[Em Guarda]`) nas ordens `KING`, `GOTO_GENERAL` e `FOLLOW_GENERAL`, e para `PATROLLING` (`§b[Patrulhando]`) na ordem `SURROUND`. `executeTroopCommand` ordena sempre por prioridade de status (`IDLE` → `GUARDING` → `PATROLLING`) e distância.
* **Anti-Fogo Amigo (`KingdomEvents.onLivingIncomingDamage`):** Compara `TAG_OWNER` do atacante (resolvendo flechas via `event.getSource().getEntity()`) com o UUID do jogador dono ou o `TAG_OWNER` da vítima, cancelando o dano e zerando o alvo em caso de aliados do mesmo reino.
* **Não Sobreposição (`KingdomData` + `PlaceStructurePayload`):** Áreas ocupadas são salvas em `builtStructures` (`OccupiedArea`) e validadas antes do desconto de recursos.
* **Limpeza Completa em Upgrades (`CastleStructureBuilder`):** `resolveClearRadius` e `resolveClearHeight` medem o `.nbt` atual e o anterior; `clearStructureFootprint` remove `BlockEntity`, limpa do topo até o solo e restaura 2 blocos abaixo do chão.

### 5.4. Sistema Modular de Invasões (`invasion/`)
* **`InvasionDefinition` / `InvasionRegistry`:**
  * `ORC_INVASION_LV1`: ID `orc_invasion_lv1`, `structureId = null`, disparada no **Nível 7** do reino (`KingdomManager.addXpAndCheckUpgrade` → `InvasionManager.onKingdomLevelReached`), 2 ondas, 5 inimigos base, barra verde, pool com `ORC_NV1`, `FERA_DO_PANTANO` e `VERME`.
  * `DROW_INVASION`: ID `drow_invasion`, `structureId = null`, disparada no **Nível 12** do reino (`KingdomManager.addXpAndCheckUpgrade` → `InvasionManager.onKingdomLevelReached`), 3 ondas, 6 inimigos base, barra roxa, pool com `DROW_1`, `DROW_2`, `DROW_3`, `ESCORPIAO_DROW` e `minecraft:spider`.
  * `INFERNAL_CITADEL`: ID `infernal_citadel`, disparada no **Tier 5** do castelo (`InvasionManager.onCastleTierReached`), 3 ondas, 6 inimigos base, barra vermelha, estrutura `onekingdown:infernal_blackstone_citadel`.
* **`InvasionManager`:** Posiciona estruturas no nível do mar (`level.getSeaLevel()`) sem blocos de fundação abaixo do solo, suporta invasões sem `.nbt` (`structureId == null`), gerencia ondas, chunks forçados, `ServerBossEvent`, marcha guiada contra os reinos da sala e restauração do terreno ao final.
* **`InvasionCommand`:** `/invasao start <id>`, `/invasao stop`, `/invasao status`.

## 6. Manual do Desenvolvedor

### 6.1. Configurando o Projeto em uma Nova Máquina
Ao clonar o repositório em outro PC, o erro mais comum é `UnsupportedClassVersionError: class file version 69.0, this version only recognizes up to 65.0` (IntelliJ usando Java 21). Configure:

1. **Project SDK:** `Ctrl + Alt + Shift + S` → **Project** → **JDK 25**.
2. **Gradle JVM:** `Ctrl + Alt + S` → **Build, Execution, Deployment > Build Tools > Gradle** → **Gradle JVM**: **JDK 25**.
3. **Run Configuration:** Confirme **JDK 25** na configuração de execução (`runClient`) e recarregue o Gradle (`Ctrl + Shift + O`).

### 6.2. Fluxo de Trabalho com Git (Multi-PC)

```powershell
# Baixar atualizações
git pull origin main

# Enviar alterações
git add .
git commit -m "feat: descricao clara da alteracao"
git push origin main
```

## 7. Roadmap e Próximos Passos

1. **Expansão das Invasões PvE:**
   * Adicionar persistência com `SavedData` no `InvasionManager` para manter o estado da invasão ao reiniciar o mundo.
   * Criar entidades customizadas de demônios para substituir os mobs vanilla da `INFERNAL_CITADEL`.
   * Opcional: adicionar estruturas `.nbt` dedicadas (acampamento orc / posto avançado drow) para as invasões de nível 7 e 12.
2. **Carpintaria e Interface:**
   * Exibir o contador de **Madeireiros** na HUD recolhível (`[H]`).
   * Adicionar schematics `.nbt` dedicados para `carpenter_tier_1..5`, `barracks_tier_1..5` e `mine_tier_1..5`.
3. **Invasões PvP e Salas Dinâmicas (até 5 jogadores):**
   * Mecânica de ataque entre reinos vizinhos na mesma sala.
4. **Polimento e Localização:**
   * Criar `src/main/resources/assets/onekingdown/lang/pt_br.json` para tradução de teclas, nomes de entidades e mensagens.