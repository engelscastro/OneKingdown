# OneKingdown — Arquitetura, Estrutura e Manual do Desenvolvedor

> **Propósito deste documento:** Servir como fonte única de verdade (contexto completo) sobre o mod **OneKingdown**. Ao iniciar uma nova sessão de chat ou configurar o projeto em uma nova máquina, forneça este arquivo para que o assistente ou desenvolvedor conheça exatamente o estado atual do código, as versões exatas das APIs e o roadmap.

## 1. Visão Geral do Projeto

O **OneKingdown** é um mod de gerenciamento procedural de reinos para **Minecraft 26.3 (NeoForge 26.3.0.117)**. Ele transforma a experiência multiplayer/singleplayer em um sistema de construção, economia, recrutamento e defesa de reinos.

### Funcionalidades Implementadas

* **Sistema de Reinos e Salas:** Criação de reinos individuais com formação circular ao redor do centro da sala, lobby aéreo de espera e suporte para até 5 jogadores/NPCs por sala dinâmica. Cada reino inicia com **4 Guardas Reais** (enfileirados sem sobreposição), 1 Mineiro, 1 Fazendeiro, 1 Madeireiro e 1 Construtor Real.

* **Progressão em Tiers (Tier 1 a Tier 5):** Evolução de nível do reino (a cada 10 níveis sobe 1 Tier) com melhoria automática das estruturas (`castelo_nv3.nbt`, `castelo_nv4.nbt`, `castelo_nv5.nbt` com ajuste individual de altura `getCastleYOffsetForTier` e minas `novo_mina_nv1/2/3.nbt`), **limpeza completa de vestígios** da construção anterior (incluindo `BlockEntity`, subsolo e fundações) e gatilhos automáticos de invasão por nível (`InvasionManager.onKingdomLevelReached`) e por Tier (`InvasionManager.onCastleTierReached`).

* **Estruturas Principais e Líderes NPC:**

  * **Castelo (Centro):** Abriga o **Rei** (núcleo do reino e ponto de respawn).
  * **Quartel / Barracks (Leste):** Abriga o **Líder da Guarda** (`ROLE_GUARD_LEADER` — recruta Guerreiros e Arqueiros customizados `KINGDOM_GUARD`).
  * **Mina / Mine (Oeste — Subterrânea):** Carrega `novo_mina_nv1.nbt` (Era 1), `novo_mina_nv2.nbt` (Era 2) e `novo_mina_nv3.nbt` (Era 3+) rotacionadas em `CLOCKWISE_90` (entrada voltada para o Leste / Castelo). A estrutura é enterrada automaticamente (`tryPlaceMineNbt`), mantendo apenas a entrada acima da superfície, preservando o terreno natural ao redor sem abrir buracos externos e convertendo `GRAVEL` em `STONE` para evitar desabamentos. Todos os baús internos/decorativos do `.nbt` são removidos (`removeChestsInArea`), deixando apenas um **baú único de coleta** na frente da entrada (`getMineFrontChestPos`). O **Mestre da Mina** (`ROLE_MINE_MASTER`) fica posicionado no chão ao lado da entrada (`getMineMasterPos`, verificando céu aberto para nunca subir no telhado nos upgrades), enquanto os **Mineiros** nascem e permanecem dentro do subsolo da mina (`findSafeMineInteriorPos`).
  * **Fazenda / Farm (Norte):** Abriga o **Mestre da Fazenda** (`ROLE_FARM_MASTER` — recruta Fazendeiros e produz trigo, pão, carne, batata assada, maçã e maçã dourada conforme o nível).
  * **Carpintaria / Carpenter (Sul):** Abriga o **Mestre Carpinteiro** (`ROLE_CARPENTER_MASTER` — abre a `RecruiterScreen` com abas **Madeireiro** e **Construtor**), o **Construtor Real** (`ROLE_BUILDER_UNIT`) e os **Madeireiros** (`ROLE_LUMBERJACK_UNIT`), responsáveis pela produção de madeira (`OAK_LOG` e `OAK_PLANKS`) nos baús da Carpintaria.
  * **Igreja (`igreja_nv2.nbt` — Construível pelo General):** Ao concluir a construção da `igreja_nv2.nbt` (`ProgressiveStructureBuilder.onJobCompleted`), o reino ativa `hasChurch = true`, registra a posição frontal externa (`setChurchPos`) e invoca o **Mestre Clérigo** (`ROLE_CLERIC_MASTER`), liberando o recrutamento de **Clérigos** (`ROLE_CLERIC_UNIT`) que curam o General e qualquer NPC ferido do próprio reino (com partículas, som e efeito de Regeneração a partir do Nv. 3).

* **Proteção contra Sobreposição e Torre de Vigia Iluminada (`torre_vigia_nv2.nbt`):**

  * Cada obra erguida pelo General registra sua área ocupada (`KingdomData.OccupiedArea`) em `kingdom.builtStructures` e valida via `kingdom.isAreaOccupied(...)` antes de descontar recursos.
  * **Torre de Vigia Nv. 2 (`TORRE_VIGIA_NV2`):** Desbloqueada no Tier 2. Ao concluir a construção progressiva (`ProgressiveStructureBuilder.onJobCompleted`), aciona `emitWatchtowerLight(...)`, gerando um **domo 3D de iluminação invisível** (`Blocks.LIGHT`, nível 15, `Block.UPDATE_ALL`) em um **raio de 25 blocos** (iluminando a própria torre, o chão/telhados e camadas aéreas em `+6` e `+12` blocos).

* **Limite Global de Cidadãos e Casas (`house_nv1.nbt`):**

  * Os limites individuais por profissão foram substituídos por um **limite global de cidadãos** (`Guardas + Mineiros + Fazendeiros + Madeireiros + Clérigos`).
  * Fórmula: `10 + (Tier * 5) + bonusCitizens` (Base: T1=15, T2=20, T3=25, T4=30, T5=35).
  * Cada estrutura **`house_nv1.nbt`** construída pelo General concede **`+5`** permanentes em `bonusCitizens`, atualizando o disco e a HUD imediatamente.

* **Custos Padronizados e Escalonamento Real por Nível (Nv. 1 a Nv. 5):**

  * **Custo Padrão (`payLeveledUnitCost` — válido para Guerreiro, Arqueiro, Mineiro, Fazendeiro, Madeireiro, Clérigo e Construtor):**
    * **Nv. 1:** 15 Madeiras (qualquer tipo via `isWoodItem`)
    * **Nv. 2:** 30 Pedras (`COBBLESTONE`, `STONE`, `COBBLED_DEEPSLATE`, `DEEPSLATE`)
    * **Nv. 3:** 45 Barras de Ferro
    * **Nv. 4:** 20 Diamantes
    * **Nv. 5:** 25 Barras de Netherita
  * `produceKingdomResources` lê o `TAG_LEVEL` de cada trabalhador vivo no reino via `collectWorkerLevels(...)`, escalando quantidade e desbloqueando recursos raros por nível:
    * **Mineiros (depositam no baú frontal da Mina):** Nv.1 (pedregulho, carvão) → Nv.2 (+50% ferro) → Nv.3 (+ferro garantido, 35% ouro) → Nv.4 (+ouro garantido, 25% diamante) → Nv.5 (+50% diamante, 30% esmeralda).
    * **Fazendeiros:** Nv.1 (trigo, pão) → Nv.2 (+40% bife) → Nv.3 (+bife garantido, 50% batata assada) → Nv.4 (+maçã) → Nv.5 (+35% maçã dourada).
    * **Madeireiros:** Nv.1 (2 troncos) → Nv.2 (3 troncos, 2 tábuas) → Nv.3 (4 troncos, 4 tábuas) → Nv.4 (6 troncos, 6 tábuas) → Nv.5 (8 troncos, 8 tábuas).
  * **Clérigos (`tickClericHealing`):** Patentes `Noviço` (Nv.1), `Acólito` (Nv.2), `Padre` (Nv.3), `Bispo` (Nv.4) e `Cardeal` (Nv.5). Escalam vida (20 → 52 HP), alcance de busca/cura, valor curado (3 → 14 HP), cooldown (5s → 2s) e aplicam `REGENERATION` a partir do Nv. 3 (Regen II no Nv. 5).
  * **Guardas (Guerreiros e Arqueiros):** `equipUnitByLevel` escala armadura, arma e atributos reais de combate:
    * **Vida (`MAX_HEALTH`):** 20 → 28 → 38 → 50 → 65 HP.
    * **Dano (`ATTACK_DAMAGE`):** 4.0 → 5.5 → 7.0 → 9.0 → 12.0.
    * **Velocidade (`MOVEMENT_SPEED`):** 0.28 → 0.29 → 0.30 → 0.31 → 0.33.

* **Controle de Spawn Natural de Monstros:**

  * `KingdomEvents.onMobSpawnPositionCheck` intercepta `MobSpawnEvent.PositionCheck` no território do reino + margem de **48 blocos** (`KingdomManager.findKingdomNear`).
  * Bloqueia reforços em cadeia de Zumbis/Cascosos (`EntitySpawnReason.REINFORCEMENT`) e patrulhas (`PATROL`), reduz a frequência de spawn natural em 70% e impõe um teto de **4 monstros naturais** simultâneos na área — sem afetar invasões PvE.

* **Sistema de NPCs, Reconciliação, Vulnerabilidade e Anti-Fogo Amigo:**

  * Recrutamento, ordens táticas e proteção gerenciados via tags persistentes (`TAG_ROLE`, `TAG_OWNER`, `TAG_PROTECTED`, `TAG_LEVEL`, `TAG_STATUS`, `TAG_BASE_NAME`, `TAG_HEAL_COOLDOWN`).
  * **Reconciliação de Contadores Vivos (`reconcileLiveNpcCounts`):** Antes de enviar cada snapshot da HUD, o servidor confere as entidades realmente vivas no território (Guardas, Mineiros, Fazendeiros, Madeireiros, Clérigos e Construtor) e corrige automaticamente qualquer dessincronização.
  * **Permanência nos Setores (`tickTroopOrders`):** Mantém Mineiros dentro do subsolo da mina, Fazendeiros/Madeireiros próximos aos seus setores, Clérigos próximos à Igreja (quando não há feridos) e o Construtor Real perto da Carpintaria.
  * **Status dos Guardas:** Cada guarda possui status visível no nome: **`[Ocioso]`** (`IDLE`), **`[Em Guarda]`** (`GUARDING`) e **`[Patrulhando]`** (`PATROLLING`). Novos comandos priorizam `IDLE` → `GUARDING` → `PATROLLING` (com desempate por distância).
  * **Proteção de Mestres e Vulnerabilidade dos Trabalhadores:** Apenas os Mestres e o Construtor Real mantêm `TAG_PROTECTED = true`. **Mineiros, Fazendeiros, Madeireiros e Clérigos** são vulneráveis (`TAG_PROTECTED = false`) e podem ser atacados ativamente por monstros próximos (`aggroMonstersOntoCitizens`, raio de 18 blocos), mantendo o anti-fogo amigo entre aliados do mesmo reino (`onLivingIncomingDamage`).
  * **Contagem Global de Mortes (`onLivingDeath` + `onCitizenDied`):** Decrementa `guardsCount`, `minersCount`, `farmersCount`, `lumberjacksCount` ou `clericsCount` imediatamente quando qualquer cidadão morre, atualizando o disco e a HUD.

* **GUI de Comandos do General (`[G]` — `GeneralCommandScreen`):**

  * **Aba Estruturas:** Catálogo baseado no enum `BuildableStructure` com **barra de rolagem** via mouse scroll, listando Muralhas (Madeira/Pedra), Casa Nv.1, Minas Nv.1/2/3, Fazenda Nv.2, Torre de Vigia Nv.2, Igreja Nv.2, Fazendas Nv.4/5, Castelos Nv.3/4/5, Estábulo Nv.3, Oficina Nv.3 e Fortaleza Sombria.
  * **Aba Tropas:** Seletor de tamanho de grupo e 4 ordens táticas (`KING`, `GOTO_GENERAL`, `FOLLOW_GENERAL`, `SURROUND`).

* **GUI de Recrutamento (`RecruiterScreen`):** Tela de pergaminho (`recruiter_gui.png`) aberta ao interagir com os mestres de cada setor (incluindo o **Mestre Clérigo**), com abas duplas para o **Líder da Guarda** (`Guerreiro` / `Arqueiro`) e para o **Mestre Carpinteiro** (`Madeireiro` / `Construtor`), exibindo os custos padronizados de Nv. 1 a Nv. 5 com validação visual verde/vermelha em tempo real.

* **Respawn Customizado:** Ao morrer, o jogador é teleportado diretamente para o trono do seu Castelo.

* **HUD Reativa e Recolhível (`[H]`):** Painel discreto no canto superior direito sincronizado via rede (`KingdomHudPayload`), exibindo nível, tier, minérios, madeiras, comida, animais, monstros, guardas, mineiros, fazendeiros, **madeireiros**, **construtor** e o contador global de **`Cidadaos: X/Y`**.

* **Sistema Modular de Invasões PvE:**

  * Arquitetura extensível baseada em registro (`InvasionRegistry` + `InvasionDefinition`), com suporte a invasões **com ou sem estrutura `.nbt`** (`structureId == null`), barra de progresso (`ServerBossEvent`), marchas guiadas contra os reinos da sala e comando `/invasao` (`start`, `stop`, `status`).
  * **Invasão Orc Nv. 1 (`orc_invasion_lv1`):** Dispara no **Nível 7**, sem `.nbt`, 2 ondas, barra verde (`orc_nv1`, `fera_do_pantano`, `verme`).
  * **Invasão Drow (`drow_invasion`):** Dispara no **Nível 12**, sem `.nbt`, 3 ondas, barra roxa (`drow_1`, `drow_2`, `drow_3`, `escorpiao_drow`, `minecraft:spider`).
  * **Invasão da Cidadela Infernal (`infernal_citadel`):** Dispara no **Tier 5**, carregando `infernal_blackstone_citadel.nbt` no nível do mar e restaurando o terreno ao término.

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
        │   │   │   └── RecruiterScreen.java        # GUI de recrutamento (incluindo Mestre Clérigo)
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
        │   │   ├── BuildableStructure.java         # Catálogo (enum) incluindo IGREJA_NV2, TORRE_VIGIA_NV2 e MINA_NV1..3
        │   │   └── ProgressiveStructureBuilder.java# Construção camada a camada, luz 3D e invocação do Mestre Clérigo
        │   ├── kingdom/
        │   │   ├── KingdomData.java                # Modelo de dados, OccupiedArea, clericsCount, churchPos e limite global
        │   │   ├── KingdomManager.java             # Regras de negócio, findKingdomNear, onCitizenDied e HUD
        │   │   ├── KingdomNpcManager.java          # NPCs, cura de Clérigos, aggro de monstros, mineiros no subsolo
        │   │   ├── CastleStructureBuilder.java     # Terraplanagem, minas subterrâneas (novo_mina_nv1..3), baú frontal
        │   │   ├── KingdomEvents.java              # Spawn cap natural, proteção NPC, morte de cidadãos e /reino
        │   │   ├── KingdomHudPayload.java          # Pacote de rede (14 campos incluindo Madeireiros e Construtor)
        │   │   └── KingdomHudOverlay.java          # Renderização da HUD recolhível [H] completa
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
                        ├── igreja_nv2.nbt
                        ├── infernal_blackstone_citadel.nbt
                        ├── novo_mina_nv1.nbt
                        ├── novo_mina_nv2.nbt
                        ├── novo_mina_nv3.nbt
                        ├── torre_vigia_nv2.nbt
                        └── workshop_nv3.nbt
```

## 5. Arquitetura Detalhada

### 5.1. Entrypoint (`Onekingdown.java`)

* **`modEventBus`:** Registra `commonSetup`, `KingdomHudPayload::registerPayloads`, `ModEntities::registerAttributes`, `BLOCKS`, `ITEMS`, `CREATIVE_MODE_TABS`, `ModEntities.ENTITY_TYPES` e `addCreative`.
* **`NeoForge.EVENT_BUS` (Servidor/Comum):**
  * Handlers de `KingdomEvents`: `onServerStarting`, `onServerStopping`, `onServerTick`, `onMobSpawnPositionCheck`, `onEntityInteract`, `onPlayerLoggedIn`, `onPlayerRespawn`, `onBlockBreak`, `onBlockPlace`, `onLivingDeath`, `onLivingIncomingDamage`, `onRegisterCommands`.
  * Handlers de Invasão e Construção: `RegisterCommandsEvent` → `InvasionCommand.register(...)`, `ServerTickEvent.Post` → `InvasionManager.tick(...)` e `ProgressiveStructureBuilder.tick(...)`, além de `InvasionManager.reset()` em `ServerStartingEvent` e `ServerStoppingEvent`.
* **`ClientModEvents` (`@EventBusSubscriber(modid = MODID, value = Dist.CLIENT)`):**
  * `onRegisterKeys(RegisterKeyMappingsEvent)` → registra teclas da HUD, minimapa e comandos do General.
  * `onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions)` → registra as camadas dos modelos `OrcNv1Model`, `FeraDoPantanoModel`, `VermeModel`, `DrowModel` e `EscorpiaoDrowModel`.
  * `onRegisterRenderers(EntityRenderersEvent.RegisterRenderers)` → registra `KingdomGuardRenderer` e os `SimpleMobRenderer` para `ORC_NV1`, `FERA_DO_PANTANO`, `VERME`, `DROW_1`, `DROW_2`, `DROW_3` e `ESCORPIAO_DROW`.
  * `onClientSetup(FMLClientSetupEvent)` → registra overlays de HUD, minimapa, comandos do General, diálogo do Rei e `WorldMapCache`.

### 5.2. Fluxo de Sincronização da HUD (Server → Client)

1. **Coleta no Servidor (`KingdomManager.sendHudSnapshot`):**
   * Chama `KingdomNpcManager.reconcileLiveNpcCounts(overworld, kingdom)` para sincronizar os contadores com as entidades vivas no reino.
   * Varre todos os `BlockEntity` que implementam `Container` dentro dos limites do reino contabilizando `ores`, `wood` e `food`.
   * Varre entidades `Animal` e `Monster` dentro da `AABB` do território.
   * Envia `KingdomHudPayload` (14 inteiros) via `PacketDistributor.sendToPlayer(player, payload)`.
2. **Transporte (`KingdomHudPayload`):**
   * `record` implementando `CustomPacketPayload` com ID `onekingdown:kingdom_hud`, contendo `ores`, `wood`, `food`, `guards`, `miners`, `farmers`, `lumberjacks`, `builders`, `animals`, `monsters`, `level`, `tier`, `totalCitizens` e `maxCitizens`.
3. **Renderização (`KingdomHudOverlay`):**
   * Painel recolhível no canto superior direito alternado pela tecla **`H`**, exibindo todas as categorias de tropas/trabalhadores (incluindo `Madeireiros` e `Construtor`) e `Cidadaos: X/Y` na linha inferior.

### 5.3. Sistema de NPCs, Tropas e Construções

* **Mina Subterrânea (`CastleStructureBuilder.tryPlaceMineNbt` + `KingdomNpcManager`):** Usa `novo_mina_nv1/2/3.nbt` rotacionados em `CLOCKWISE_90` (entrada para o Leste), enterrados abaixo de `kingdom.centerY`, com restauração do terreno externo, conversão de `GRAVEL` para `STONE`, remoção de baús internos (`removeChestsInArea`) e um único baú de coleta frontal (`getMineFrontChestPos`). O Mestre da Mina é posicionado no chão ao lado da entrada (`getMineMasterPos`) e os Mineiros ficam no interior subterrâneo (`findSafeMineInteriorPos`).
* **Igreja e Clérigos (`ProgressiveStructureBuilder.onJobCompleted` + `KingdomNpcManager.tickClericHealing`):** O Mestre Clérigo só é invocado após a conclusão da `igreja_nv2.nbt` (`kingdom.hasChurch`). Clérigos curam o General e qualquer aliado ferido do reino, escalando cura, alcance, cooldown e Regeneração por nível.
* **Carpintaria (Sul):** Posição `getCarpenterPos()` com construção procedural (ou `carpenter_tier_<tier>.nbt`). Abriga o **Mestre Carpinteiro** (`ROLE_CARPENTER_MASTER`), o **Construtor Real** (`ROLE_BUILDER_UNIT`) e os **Madeireiros** (`ROLE_LUMBERJACK_UNIT`, contador `lumberjacksCount`).
* **Recrutamento Padronizado e População (`KingdomData` + `KingdomNpcManager` + `PlaceStructurePayload`):** `payLeveledUnitCost` aplica a tabela única de custos (15 Madeiras, 30 Pedras, 45 Ferros, 20 Diamantes, 25 Netheritas). `hasCitizenSpace()` valida contra `getMaxCitizens()` (`10 + Tier * 5 + bonusCitizens`), que recebe `+5` a cada `house_nv1.nbt` erguida.
* **Torre de Vigia (`ProgressiveStructureBuilder.emitWatchtowerLight`):** Ao concluir `torre_vigia_nv2`, posiciona blocos invisíveis `Blocks.LIGHT` (nível 15, `Block.UPDATE_ALL`) na estrutura da torre, no chão/telhados e em camadas aéreas (`+6` e `+12`) dentro do raio de 25 blocos.
* **Controle de Spawn Natural (`KingdomEvents.onMobSpawnPositionCheck`):** Impede reforços em cadeia (`REINFORCEMENT`), patrulhas (`PATROL`) e limita monstros naturais a 4 simultâneos dentro do reino + 48 blocos de margem.
* **Proteção, Vulnerabilidade e Anti-Fogo Amigo (`KingdomEvents.onLivingIncomingDamage` + `aggroMonstersOntoCitizens`):** Mestres e Construtor mantêm `TAG_PROTECTED`; trabalhadores e clérigos podem ser atacados por monstros próximos, mantendo bloqueio de fogo amigo entre aliados do mesmo reino.

### 5.4. Sistema Modular de Invasões (`invasion/`)

* **`InvasionDefinition` / `InvasionRegistry`:**
  * `ORC_INVASION_LV1`: ID `orc_invasion_lv1`, `structureId = null`, disparada no **Nível 7**, 2 ondas, 5 inimigos base, barra verde.
  * `DROW_INVASION`: ID `drow_invasion`, `structureId = null`, disparada no **Nível 12**, 3 ondas, 6 inimigos base, barra roxa.
  * `INFERNAL_CITADEL`: ID `infernal_citadel`, disparada no **Tier 5**, 3 ondas, 6 inimigos base, barra vermelha, estrutura `onekingdown:infernal_blackstone_citadel`.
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
2. **Estruturas Dedicadas por Tier:**
   * Adicionar schematics `.nbt` dedicados para `carpenter_tier_1..5` e `barracks_tier_1..5`.
3. **HUD de Clérigos:**
   * Exibir o contador de `Clerigos` diretamente no painel recolhível `[H]` (`KingdomHudPayload` + `KingdomHudOverlay`).
4. **Invasões PvP e Salas Dinâmicas (até 5 jogadores):**
   * Mecânica de ataque entre reinos vizinhos na mesma sala.
5. **Polimento e Localização:**
   * Criar `src/main/resources/assets/onekingdown/lang/pt_br.json` para tradução de teclas, nomes de entidades e mensagens.