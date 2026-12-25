# OneKingdown — Arquitetura, Estrutura e Manual do Desenvolvedor

> **Propósito deste documento:** Servir como fonte única de verdade (contexto completo) sobre o mod **OneKingdown**. Ao iniciar uma nova sessão de chat ou configurar o projeto em uma nova máquina, forneça este arquivo para que o assistente ou desenvolvedor conheça exatamente o estado atual do código, as versões exatas das APIs e o roadmap.
>
> **Regra de Atualização deste Arquivo:** Sempre que o usuário pedir para atualizar o `DEV_GUIDE.md`, o assistente **deve** entregar o arquivo Markdown **completo** (nunca apenas trechos, diffs parciais ou resumos) pronto para download/exportação no editor.

## 1. Visão Geral do Projeto

O **OneKingdown** é um mod de gerenciamento procedural de reinos para **Minecraft 26.3 (NeoForge 26.3.0.117)**. Ele transforma a experiência multiplayer/singleplayer em um sistema de construção, economia, recrutamento, divindades, heróis, magos elementais, defesa de reinos, guerra autônoma entre reinos NPC, ranking em tempo real e ambientação sonora medieval.

### Funcionalidades Implementadas

* **Sistema de Áudio Medieval (`ModSounds` + `KingdomAudioPayload` + `KingdomSoundManager`):**

  * **4 Eventos de Som (`.ogg` em `assets/onekingdown/sounds/`):**
    * `music/city_medieval.ogg` (`music.city_medieval`): trilha ambiente medieval da cidade (alaúde, flauta e percussão leve), com `"stream": true`.
    * `music/invasion_battle.ogg` (`music.invasion_battle`): trilha de batalha com tambores de guerra, metais tensos e **sino de alerta medieval** (*pein, pein, pein*) integrado, com `"stream": true`.
    * `event/invasion_horn.ogg` (`event.invasion_horn`): trombeta de guerra ao iniciar invasões.
    * `event/invasion_victory.ogg` (`event.invasion_victory`): fanfarra de vitória ao derrotar a invasão.
  * **Sincronização Inteligente:** `KingdomManager` monitora a posição do jogador (`findKingdomNear(pos, 16)` para não cortar o som na borda da muralha) e só envia `KingdomAudioPayload` quando o modo muda (`NONE`, `CITY`, `INVASION`). `InvasionManager` dispara `"INVASION"` + `"HORN"` ao iniciar e `"VICTORY"` ao vencer.
  * **Controle Anti-Sobreposição (`KingdomSoundManager`):** Interrompe continuamente o `MusicManager` vanilla enquanto uma trilha medieval está ativa e aplica atrasos dedicados (`70` ticks após trombeta, `110` ticks após fanfarra de vitória e `20` ticks entre loops) para impedir cortes abruptos ou sobreposição de faixas.

* **Sistema de Reinos, Salas, Terreno Adaptativo, Estradas Suaves e Performance:** Criação de reinos individuais com formação circular ao redor do centro da sala, lobby aéreo de espera e suporte para até 5 jogadores/NPCs por sala dinâmica (com opções de mapa Aberto/Fechado e tamanho `Pequeno 300`, `Médio 600` ou `Grande 1000`).

  * **Busca de Formação Sem Chunks (`KingdomManager.ensureRoomFormationInitialized`):** A busca do centro e dos slots em terra firme usa amostragem matemática direta via `ChunkGenerator.getBaseHeight(...)` (`WORLD_SURFACE_WG` / `OCEAN_FLOOR_WG`) e `level.getUncachedNoiseBiome(...)` (`QuartPos`), eliminando o congelamento síncrono de chunks (\~123s → poucos milissegundos).
  * **Nivelamento Adaptativo ao Terreno (`computeBestKingdomSurfaceY` + `getFastCornersPenalty`):** Em vez de forçar todos os reinos para `Y = 63` (o que criava "buracos" cercados por montanhas), `computeBestKingdomSurfaceY` calcula a altura média real da superfície ao redor do centro do reino, e `getFastCornersPenalty` penaliza desníveis acentuados (`diff > 6`) entre o centro e os cantos para priorizar áreas planas.
  * **Estradas Suaves com Pontes e Cortes em Montanhas (`CastleStructureBuilder`):** `buildDirtRoadBetween` e `buildDirtRoadToCenter` geram estradas de 5 blocos de largura niveladas, com base de `PACKED_MUD` sobre água/ar e corte limpo de `4` blocos de altura (`AIR`) em morros e florestas.
  * Cada reino inicia com **4 Guardas Reais**, 1 Mineiro, 1 Fazendeiro, 1 Madeireiro, 1 Construtor Real e o **Herói da Divindade escolhida**.

* **Evolução Automática e Guerra entre Reinos NPC (`KingdomManager` + `NpcKingdomWarManager`):**

  * **Progressão Autônoma de Reinos NPC (`tickNpcKingdomProgression`):** No tick do servidor, Reinos NPC executam produção de recursos, reparo de estruturas (`StructureHealthManager.tickBuilderRepair`), barras de vida e ganham **30 XP a cada 30 segundos** (`NPC_PROGRESS_INTERVAL_SECONDS = 30`, `NPC_XP_PER_CYCLE = 30`). Ao subir de Era, atualizam castelo/estruturas automaticamente com aviso no chat e recrutam guardas gradualmente (`2 + currentTier * 2`).
  * **Guerra entre Reinos (`NpcKingdomWarManager`):** A cada **90 segundos** (primeiro ataque após 45s, limite de 10 soldados simultâneos), um Reino NPC lança um esquadrão de soldados (`minecraft:vindicator` via `BuiltInRegistries.ENTITY_TYPE`, com quantidade, vida e espada escalando conforme a Era) contra **outro Reino NPC** ou contra o **reino do jogador**.
  * **Marcha, Combate Corpo-a-Corpo Real e Defesa Ativa (`rallyKingdomDefenders` + `StructureHealthManager.getClosestSolidBlock`):** Os soldados marcham com carregamento dinâmico de chunks e anti-travamento (`handleUnstuck`), atacam NPCs, jogadores (fora do Criativo) e avançam até o **bloco sólido real mais próximo** da parede da estrutura (`distToWall <= 2.4`) antes de golpear — eliminando ataques à distância na borda invisível da `OccupiedArea`. Quando o alvo é o jogador, dispara o diálogo de emergência do Rei. Ao entrarem no raio de 65 blocos do reino alvo, `rallyKingdomDefenders` mobiliza os guardas do reino atacado para contra-atacar.

* **Sistema de Divindades por Era (`KingdomDeity` + `DeityPowerManager`):**

  * Na tela inicial de configuração da sala (`RoomSetupScreen`), cada slot escolhe uma entre **5 Divindades**, sincronizadas via `ConfirmRoomSetupPayload` e persistidas em `KingdomData.Room.slotDeities` e `KingdomData.Kingdom.deityOrdinal`.
  * Os bônus são **cumulativos** da Era 1 à Era 4 (focados em combate, defesa, construção e economia, sem alterar o ganho de XP do reino), com passivos automáticos nas Eras 1–3 e uma habilidade ativa na Era 4 acionada por `/reino poder` ou pelo botão na aba **Divindade** do menu `[G]` (cooldown de 60s; sem restrição de Era/recarga no Criativo). A evolução de Era anuncia o novo poder no pergaminho do Rei.
  * **Mystra (Deusa da Magia):**
    * *Era 1 — Mãos Arcanas:* Construtor Real +35% mais rápido (`ProgressiveStructureBuilder`) e Visão Noturna no território.
    * *Era 2 — Economia da Trama:* -20% custo em construções (`PlaceStructurePayload`) e Guardas encantados (Nv. 1 — Afiação/Força + Proteção).
    * *Era 3 — Vigília Rúnica:* Raios arcanos periódicos atingem invasores perto do Castelo e aplicam *Glowing*.
    * *Era 4 — Explosão da Trama (Ativo):* Onda mágica em área ao redor do General causando dano mágico, empurrão e Lentidão II.
  * **Kelemvor (Morte e Julgamento):**
    * *Era 1 — Lâmina da Balança:* +25% dano do General, Guardas e Herói contra monstros abaixo de 50% de vida.
    * *Era 2 — Sentença Sombria:* Invasores no território sofrem Fraqueza I e têm 25% de chance de dropar ferro ou ouro extra ao morrer.
    * *Era 3 — Colheita de Almas:* Abater monstros cura o General, os Guardas e o Herói próximos.
    * *Era 4 — Julgamento Final (Ativo):* Aplica *Wither II* em área e executa instantaneamente monstros comuns abaixo de 25% de vida.
  * **Silvanus (Natureza Selvagem):**
    * *Era 1 — Colheita Fértil:* +50% produção na Fazenda e na Carpintaria; General recupera fome lentamente no território.
    * *Era 2 — Raízes Protetoras:* Invasores sofrem Lentidão I e o General recebe Regeneração I no território.
    * *Era 3 — Espinhos da Floresta:* Reflete dano e aplica Veneno I em monstros que atacam aliados do reino.
    * *Era 4 — Chamado Selvagem (Ativo):* Cura aliados próximos e invoca 3 lobos guardiões temporários (30s).
  * **Tempus (Guerra e Soldados):**
    * *Era 1 — Doutrina Marcial:* +2 limite máximo de cidadãos (`KingdomData.getMaxCitizens()`) e -20% custo no recrutamento do Quartel.
    * *Era 2 — Forja de Batalha:* +40% ferro e carvão na Mina; Guardas e Herói recebem Força I permanente.
    * *Era 3 — Sede de Vitória:* General, Guardas e Herói ganham Velocidade I e Resistência I quando há inimigos próximos.
    * *Era 4 — Grito de Guerra (Ativo):* Concede Força II, Velocidade II e Absorção II ao General, Guardas e Herói por 20s.
  * **Torm (Luz e Lealdade):**
    * *Era 1 — Juramento Real:* Rei e Guardas recebem +40% de vida máxima e regeneração lenta fora de combate.
    * *Era 2 — Bastião da Fé:* General, Guardas e Herói ganham Resistência I no território; -25% custo nas Muralhas.
    * *Era 3 — Aura Purificadora:* Invasores perto do Castelo/Rei incendeiam sob a luz e sofrem recuo.
    * *Era 4 — Égide Inabalável (Ativo):* Cura total no Rei, General, Guardas e Herói + Absorção III (20s) e Resistência II (10s).

* **Heróis das Divindades (`DeityHeroEntity` + 5 skins `64x64`):**

  * Cada reino possui 1 Herói único vinculado à sua divindade (não consome limite de cidadãos), nascendo automaticamente na Era 1 no piso térreo do Castelo, obedecendo às ordens táticas individuais do menu `[G]` (`ROLE_HERO_UNIT`) e acessível via `/reino heroi`, `/reino heroi chamar` ou pelo botão **Chamar Herói** na aba Divindade.
  * **Escalonamento Automático por Era (`DeityPowerManager.configureHeroForEra`):**
    * *Vida:* 60 (E1) → 90 (E2) → 130 (E3) → 170 (E4) → 210 (E5) (`+35%` para Torm).
    * *Dano:* 7 → 9 → 12 → 15 → 18 (`+2` para Tempus e Kelemvor).
    * *Armadura:* aplicada diretamente via `Attributes.ARMOR` (6 → 10 → 14 → 18; `+4` para Torm) sem peças de armadura vanilla para manter as skins `64x64` totalmente visíveis.
  * **Reviver Automático (`onHeroDied` + `tickHeroRespawn`):** Se o Herói cair em batalha, ele entra em recuperação por **90 segundos** e renasce automaticamente no Castelo com aviso no diálogo do Rei.
  * **Habilidades Automáticas em Combate (`DeityHeroEntity.triggerSignatureAbility`):**
    * *Mystra — Arquimago da Trama (`hero_mystra.png`):* Ataque mágico à distância (Vara de Blaze encantada) + **Nova Arcana (8s)** (dano mágico em área, *Glowing* e Lentidão II).
    * *Kelemvor — Juiz dos Mortos (`hero_kelemvor.png`):* Espada encantada + **Marca do Julgamento (10s)** (*Wither II* em área, dano extra em inimigos ≤50% HP e autocura).
    * *Silvanus — Guardião Ancestral (`hero_silvanus.png`):* Machado natural + **Raízes da Floresta (12s)** (Lentidão III, Veneno I, cura aliados próximos e invoca até 2 lobos temporários por 20s).
    * *Tempus — Campeão da Guerra (`hero_tempus.png`):* Machado pesado + **Fúria de Tempus (10s)** (varredura em área com recuo, Força II em si e Força I no General e Guardas próximos).
    * *Torm — Paladino da Luz (`hero_torm.png`):* Espada + Escudo + **Chama da Lealdade (12s)** (provoca monstros próximos, incendeia/empurra inimigos e concede Absorção aos aliados).

* **Mago Mestre e Magos Elementais (`KingdomMageEntity` + 5 skins `64x64`):**

  * **Mago Mestre (`MASTER_MAGE`, `ROLE_MAGE_MASTER`, `mestre_mago.png`):** Desbloqueado na **Era 3** ao concluir a **Torre do Mago** (`TORRE_MAGO`, `torre_mago_nv3.nbt`, com porta orientada para o jogador). Ao interagir, abre a `RecruiterScreen` com 4 abas elementais (**Fogo**, **Gelo**, **Elétrico**, **Terra**) e níveis **Nv. 1 a Nv. 5**.
  * **Magos Ofensivos (`KingdomMageEntity`, Nv. 1–5):**
    * **Fogo (`MAGE_FIRE`, `mago_fogo.png`):** Dano mágico direto + incendeia o alvo; a partir do Nv. 3, explosão de chamas em área.
    * **Gelo (`MAGE_ICE`, `mago_gelo.png`):** Controle de horda com *Slowness*; a partir do Nv. 3, congela inimigos próximos ao impacto.
    * **Elétrico (`MAGE_LIGHTNING`, `mago_eletrico.png`):** Raio em cadeia em monstros vizinhos; no Nv. 4+, relâmpago visual (`EntityTypes.LIGHTNING_BOLT`).
    * **Terra (`MAGE_EARTH`, `mago_terra.png`):** Maior vida e armadura, disparo com *knockback* + *Weakness*; a partir do Nv. 3, onda de choque em área.

* **Skins Customizadas `64x64` e Modelos Corrigidos:**

  * **NPCs Humanoides (`KingdomHumanoidRenderer`):** Rei (`rei.png`), 6 Mestres (`mestre_guarda.png`, `mestre_mina.png`, `mestre_fazenda.png`, `mestre_carpinteiro.png`, `mestre_clerigo.png`, `mestre_mago.png`), Clérigo (`clerigo.png`), 4 Magos Elementais (`mago_fogo.png`, `mago_gelo.png`, `mago_eletrico.png`, `mago_terra.png`) e os 5 Heróis (`hero_*.png`).
  * **Drows (`DrowModel`):** Coordenadas `texOffs` corrigidas para o padrão `64x64`, mantendo as **orelhas élficas 3D simétricas** mapeadas em `(56, 16)` e `(56, 22)` nas 3 texturas (`drow.png`, `drow2.png`, `drow3.png`).
  * **Orcs:** Pacote de 3 skins `64x64` (`orc_1.png`, `orc_2.png`, `orc_3.png`) além do modelo `OrcNv1Model` (`orc_nv1.png`).

* **Entidade Montável — Tapete Voador (`TapeteVoadorEntity` + `TapeteVoadorModel` + `TapeteVoadorRenderer`):**

  * Modelo Blockbench convertido para a API 26.3 (`32x32`, `textures/entity/tapete_voador.png`), com flutuação contínua e ondulação do tecido em `setupAnim`.
  * Voo livre 3D (`Mob implements PlayerRideable`) guiado pelo *pitch/yaw* da câmera (W/S/A/D), partículas `END_ROD` em movimento, imunidade a dano de queda e **pouso suave automático ao ejetar no `Shift`**.

* **Progressão em Tiers (Tier 1 a Tier 5), Trava por Era e Upgrades Progressivos (`BuildableStructure` + `ProgressiveStructureBuilder` + `CastleStructureBuilder`):**

  * Evolução de nível do reino (a cada 10 níveis sobe 1 Tier) e evolução individual das estruturas principais e extras pelos Mestres (Castelo, Quartel, Mina, Fazenda, Carpintaria e Igreja).
  * **Trava Estrita por Era (`BuildableStructure.requiredTier` + `PlaceStructurePayload` + `UpgradeStructurePayload`):** Todas as estruturas exigem a Era correspondente ao seu nível (`Nv.1 → Era 1`, `Nv.2 → Era 2`, `Nv.3 → Era 3`, `Nv.4 → Era 4`, `Nv.5 → Era 5`), validada tanto na invocação pelo General quanto nos upgrades pelos Mestres e na evolução da Muralha (liberado no Modo Criativo).
  * **Seleção Exata de Estrutura por Mestre (`KingdomNpcManager` + `UpgradeStructurePayload`):** `LAST_INTERACTED_NPC_POS` e `LAST_INTERACTED_NPC_IS_EXTRA` registram a posição e o tipo do último Mestre interagido. Upgrades, abertura da `RecruiterScreen` e limite de nível de recrutamento atuam diretamente na estrutura correspondente (nativa ou extra), evitando evoluir a estrutura nativa por engano.
  * **Evolução por Sobreposição Segura (`ProgressiveStructureBuilder`):**
    * A estrutura antiga permanece intacta até o Construtor Real chegar ao local (`upgradeCleaned`), quando os itens dos baús são salvos e os NPCs são evacuados (`evacuateNpcsFromUpgradeArea`) para não sufocarem.
    * As novas estruturas são coladas camada por camada por cima das antigas; especificamente nos upgrades de **Castelo** (`CASTLE_NV1..5`), `placeNbtLayer` limpa apenas a fatia horizontal atual (`worldY > surfaceCenter.getY()`) antes de colocar a nova camada, evitando que restos do Castelo anterior fiquem dentro do novo salão.
    * Ao concluir upgrades de estruturas extras (Mina, Fazenda, Carpintaria), `repositionExtraMaster` + `findGroundFrontSpot` reposicionam o Mestre extra no chão livre da entrada (`center.getY() + 1`), impedindo que fique no telhado ou distante da fachada.
  * **Orientação Unificada (`getNativeFront` + `UpgradeStructurePayload.fixedFront`):**
    * `UpgradeStructurePayload` fixa a frente de todos os upgrades nativos (`CASTLE` → `SOUTH`, `MINE` → `EAST`, `GUARD/BARRACKS` → `WEST`, `FARM` → `SOUTH`, `CARPENTER` → `NORTH`) e, para estruturas extras, calcula a frente fixa a partir da posição do Mestre em relação ao centro (`dx`/`dz`), impedindo que a estrutura gire durante o upgrade.
    * `getNativeFront` alinha `BARRACKS_NV1..3`, `MINA_NV1..3`, `FARM_NV1..3`, `CARPENTER_NV1..3`, `HOUSE_NV1`, `IGREJA_NV1..2`, `TORRE_MAGO` e `CASTLE_NV3` como `Direction.NORTH`, e `HOUSE_NV2` como `Direction.EAST` (porta voltada para o jogador).
  * **Alinhamento Vertical da Mina (`startConstructionInternal` + `tryPlaceMineNbt`):** `ProgressiveStructureBuilder` calcula `placeY` com a mesma fórmula exata de `CastleStructureBuilder.tryPlaceMineNbt` (`center.getY() + above - size.getY() + 1`), eliminando sobreposição vertical na Mina Nv. 3.
  * **Baú Frontal Fixado no Chão (`placeFrontChest`):** Posiciona o baú exatamente em `pos.getY()` (nível do chão do reino), garantindo piso sólido abaixo e ar acima — impedindo baús flutuantes em estruturas maiores.
  * **Preservação Segura de Itens e Bloqueio de Loot Vanilla:**
    * Na criação inicial (`tier <= 1`), `CastleStructureBuilder` não importa itens pré-existentes (`preserveItems = tier > 1`), garantindo que os baús iniciais nasçam vazios.
    * Tanto `CastleStructureBuilder.collectAndClearArea` quanto `ProgressiveStructureBuilder.collectAndClearChestsInArea` ignoram qualquer baú com `LootTable` vanilla (`chest.getLootTable() != null`), e o upgrade progressivo varre apenas a superfície (`-2` a `+8`), impedindo que loot de dungeons subterrâneas vá para o baú da Mina.
    * Os itens salvos durante upgrades pelo Construtor são restaurados automaticamente no novo baú frontal (`restoreItemsIntoChest`), criando baús extras ao lado caso o principal encha.

* **Barras de Vida e Nomes de Estruturas (`StructureHealthManager`):**

  * **Altura Dinâmica por Telhado (`getStructureBarY`):** Mede a altura real do ponto mais alto da estrutura via `Heightmap.Types.MOTION_BLOCKING_NO_LEAVES` dentro da área ocupada e posiciona o nome e a barra `1.5` blocos acima do telhado (com mínimo `baseY + 6` e teto `baseY + 42`), evitando que fiquem embaixo da terra ou dentro de telhados.
  * **Posicionamento Dedicado do Castelo (`syncStructureHealthBars`):** Posiciona o nome e a barra de vida do Castelo logo acima da porta frontal (`z = area.getCenterZ() - frontOffset + 0.5`, `y = baseY + 9.0`, com `frontOffset` escalando por nível: `8, 10, 12, 15, 18`), garantindo visibilidade a partir do chão.
  * **Auto-Correção de Entidades (`upsertStructureMarker`):** Reforça `setNoGravity(true)`, `setInvisible(true)` e teleporta automaticamente qualquer barra desalinhada (busca vertical ampliada para `centerY - 64` até `+80`).

* **Estruturas Principais e Líderes NPC:**

  * **Castelo (Centro):** Abriga o **Rei** (`KINGDOM_KING`, skin `rei.png`, núcleo do reino e ponto de respawn). Posicionado com `findSafeKingPos` + `getExactStandingY` (centralizado no bloco `+0.5` e com os pés apoiados na altura exata do bloco/carpete/laje abaixo via `shape.max(Axis.Y)`), evitando sufocamento em paredes e flutuação com `NoAI = true`.
  * **Quartel / Barracks (Leste):** Abriga o **Líder da Guarda** (`MASTER_GUARD`, `ROLE_GUARD_LEADER` — recruta Guerreiros e Arqueiros customizados `KINGDOM_GUARD`).
  * **Mina / Mine (Oeste — Subterrânea):** Carrega `mina_nv1.nbt` (Nv. 1), `mina_nv2.nbt` (Nv. 2) e `mina_nv3.nbt` (Nv. 3) rotacionadas em `CLOCKWISE_90` (entrada voltada para o Leste / Castelo). Enterrada automaticamente (`tryPlaceMineNbt`), preservando o terreno natural ao redor, convertendo `GRAVEL` em `STONE` e removendo baús internos (`removeChestsInArea`), deixando apenas um **baú único de coleta** na frente da entrada (`getMineFrontChestPos`). O **Mestre da Mina** (`MASTER_MINE`, `ROLE_MINE_MASTER`) fica no chão ao lado da entrada (`getMineMasterPos`), enquanto os **Mineiros** permanecem dentro do subsolo (`findSafeMineInteriorPos`, com busca ampliada `dx/dz = -8..8`, `maxY = minePos.getY() + 1` e fallback seguro no chão).
  * **Fazenda / Farm (Norte):** Abriga o **Mestre da Fazenda** (`MASTER_FARM`, `ROLE_FARM_MASTER` — recruta Fazendeiros e produz trigo, pão, carne, batata assada, maçã e maçã dourada conforme o nível).
  * **Carpintaria / Carpenter (Sul):** Abriga o **Mestre Carpinteiro** (`MASTER_CARPENTER`, `ROLE_CARPENTER_MASTER` — abre a `RecruiterScreen` com abas **Madeireiro** e **Construtor**), o **Construtor Real** (`ROLE_BUILDER_UNIT`) e os **Madeireiros** (`ROLE_LUMBERJACK_UNIT`).
  * **Igreja (`igreja_nv1.nbt` / `igreja_nv2.nbt` — Construível pelo General):** Ao concluir a obra (`ProgressiveStructureBuilder.onJobCompleted`), o reino ativa `hasChurch = true`, registra a posição interna segura (`findSafeChurchInteriorPos`) e invoca o **Mestre Clérigo** (`MASTER_CLERIC`, `ROLE_CLERIC_MASTER`), liberando o recrutamento de **Clérigos** (`KINGDOM_CLERIC`, `ROLE_CLERIC_UNIT`) que curam o General e qualquer NPC ferido do próprio reino (com Regeneração a partir do Nv. 3).
  * **Torre do Mago (`torre_mago_nv3.nbt` — Construível na Era 3):** Ao concluir a obra, ativa `hasMageTower = true`, registra a posição interna (`setMageTowerPos`) e invoca o **Mago Mestre** (`MASTER_MAGE`, `ROLE_MAGE_MASTER`).

* **Spawn, Vínculo de Origem e Depósito por Estrutura (`KingdomNpcManager`):**

  * **Vínculo Individual (`TAG_HOME_X/Y/Z`):** Ao contratar Mineiros, Fazendeiros, Madeireiros, Clérigos ou Magos pelo Mestre de uma estrutura (nativa ou extra), `resolveStructureCenterForPlayer` localiza a estrutura exata (ignorando nativas quando o Mestre é extra) e salva sua coordenada em `TAG_HOME_X/Y/Z`. A unidade nasce nessa estrutura e sempre retorna para ela em `tickTroopOrders` e `syncKingdomNpcs`.
  * **Depósito Exclusivo no Próprio Baú (`collectWorkerProduction` + `depositNear`):** Cada trabalhador deposita os itens produzidos no baú da sua estrutura de origem (raio `±16` para estruturas extras, `±8` para nativas), aceitando exclusivamente **`ChestBlockEntity`** sem *loot table* vanilla (`getLootTable() == null`) e ignorando fornalhas/barris internos dos schematics `.nbt`.

* **Navegação Aprimorada dos Clérigos (`KingdomNpcEntity` + `KingdomNpcManager`):**

  * `KingdomNpcEntity` possui `FloatGoal`, `OpenDoorGoal`, `GroundPathNavigation.setCanOpenDoors(true)`, `MOVEMENT_SPEED = 0.30` e `FOLLOW_RANGE = 48.0`, permitindo que Clérigos abram as portas da Igreja e acompanhem ordens de longa distância sem travar.
  * Em `spawnLeveledClericAt`, os Clérigos recebem velocidade escalonada por nível (`0.30 + unitLevel * 0.01`), `FOLLOW_RANGE = 48.0`, `TAG_BASE_NAME` e status inicial `[Ocioso]`.
  * Na ordem `FOLLOW_GENERAL`, se um Clérigo ficar preso a mais de `28` blocos do General, ele é teleportado com segurança para perto do General.

* **Preview 3D Holográfico de Estruturas (`StructurePlacementManager`):**

  * Renderiza um **holograma 3D azul translúcido exato** do arquivo `.nbt` da estrutura escolhida via `SubmitCustomGeometryEvent` + `RenderTypes.debugQuads()`.
  * Faz leitura do `.nbt` pelo classpath com cache em memória (`STRUCTURE_CACHE`) e *face-culling*, acompanhando a rotação em incrementos de 90° em tempo real.

* **Proteção contra Sobreposição e Torre de Vigia Iluminada (`torre_vigia_nv2.nbt`):**

  * Cada obra erguida pelo General registra sua área ocupada (`KingdomData.OccupiedArea`) em `kingdom.builtStructures` e valida via `kingdom.isAreaOccupied(...)` antes de descontar recursos.
  * **Torre de Vigia Nv. 2 (`TORRE_VIGIA_NV2`):** Ao concluir a construção progressiva, aciona `emitWatchtowerLight(...)`, gerando um **domo 3D de iluminação invisível** (`Blocks.LIGHT`, nível 15, `Block.UPDATE_ALL`) em um **raio de 25 blocos**.

* **Limite Global de Cidadãos, Casas e Limite Individual por Estrutura (`KingdomData` + `KingdomNpcManager`):**

  * Limite global unificado (`Guardas + Mineiros + Fazendeiros + Madeireiros + Clérigos + Magos + Mestres Extras`).
  * Fórmula global: `10 + (Tier * 5) + bonusCitizens + (Tempus ? 2 : 0)` (Base: T1=15, T2=20, T3=25, T4=30, T5=35; +2 se a divindade for Tempus).
  * Cada **`house_nv1.nbt`** / **`house_nv2.nbt`** construída concede **`+5`** permanentes em `bonusCitizens`.
  * **Limite Individual por Prédio (`checkStructureUnitCapacity` + `countUnitsInStructure`):**
    * **Quartel:** máximo de **20** Guardas por Quartel vivo.
    * **Mina, Fazenda, Carpintaria, Igreja e Torre do Mago:** máximo de **10** unidades vinculadas por estrutura viva (estruturas destruídas não contam). Para contratar mais, o jogador deve construir novas estruturas.

* **Custos Padronizados e Escalonamento Real por Nível (Nv. 1 a Nv. 5):**

  * **Custo Padrão (`payLeveledUnitCost` — com desconto de 20% no Quartel para Tempus):**
    * **Nv. 1:** 15 Madeiras (`isWoodItem`)
    * **Nv. 2:** 30 Pedras (`COBBLESTONE`, `STONE`, `COBBLED_DEEPSLATE`, `DEEPSLATE`)
    * **Nv. 3:** 45 Barras de Ferro
    * **Nv. 4:** 20 Diamantes
    * **Nv. 5:** 25 Barras de Netherita
  * `produceKingdomResources` lê o `TAG_LEVEL` de cada trabalhador vivo via `collectWorkerProduction(...)` e aplica os multiplicadores de divindade (**Silvanus:** +50% Fazenda/Carpintaria; **Tempus Era 2+:** +40% carvão/ferro na Mina).

* **Controle de Spawn Natural de Monstros:**

  * `KingdomEvents.onMobSpawnPositionCheck` intercepta `MobSpawnEvent.PositionCheck` no território + margem de **48 blocos** (`KingdomManager.findKingdomNear`), bloqueando `REINFORCEMENT` e `PATROL`, reduzindo spawn natural em 70% e limitando a **4 monstros naturais** simultâneos — sem afetar invasões PvE.

* **Sistema de NPCs, Prevenção de Duplicação, Interatividade e Anti-Fogo Amigo:**

  * Gerenciamento via tags persistentes (`TAG_ROLE`, `TAG_OWNER`, `TAG_PROTECTED`, `TAG_LEVEL`, `TAG_STATUS`, `TAG_BASE_NAME`, `TAG_HEAL_COOLDOWN`, `TAG_EXTRA_MASTER`, `TAG_HOME_X/Y/Z`).
  * **Prevenção de Duplicação no Login:** Carência de 5 segundos (`KingdomManager.scheduleLoginSync` / `loginSyncGraceUntil`), checagem de chunks carregados (`areAllKingdomChunksLoaded`), raio unificado de busca (`±64` blocos), reconciliação não-inflacionária (`reconcileLiveNpcCounts` nunca aumenta contadores automaticamente), descarte de excedentes em `syncKingdomNpcs` e comando `/reino definir <unidade> <qtd>`.
  * **Interatividade com `NoAI` (`faceEntityToward`):** Ao interagir com o Rei, Mestres, Construtor ou Herói em `handleNpcInteract`, o NPC gira corpo e cabeça na direção do jogador mesmo estando com `NoAI = true`.
  * **Spawn no Piso Térreo do Castelo (`findSafeCastleGroundPos` + `tryGroundSpot`):** Impede que Guardas e Heróis nasçam ou fiquem presos no telhado.
  * **Status e Prioridade:** **`[Ocioso]`** (`IDLE`) → **`[Em Guarda]`** (`GUARDING`) → **`[Patrulhando]`** (`PATROLLING`).

* **GUIs, Pergaminho Medieval, HUD e Ranking de Reinos:**

  * **Configuração de Sala (`RoomSetupScreen`):** Seleção de quantidade de reinos (1–5), papel (`Host`/`NPC`/`Player`), **Divindade** com resumo do poder da Era 1, cor da bandeira, mapa Aberto/Fechado e tamanho do mapa.
  * **Pergaminho Real do General (`[G]` — `GeneralCommandScreen`):** Interface 100% customizada em estilo RPG medieval (rolos de madeira com ponteiras douradas, folha de pergaminho, botões próprios sem visual cinza padrão do Minecraft e tinta preto-carvão sem sombra borrada). Possui 3 abas:
    * **Estruturas:** Filtradas por 6 sub-abas de Era (`Era 1 | Era 2 | Era 3 | Era 4 | Era 5 | Todas`) com rolagem; estruturas de Eras futuras aparecem como **`✖ Bloqueada · Requer Era X`** com botão desabilitado no Sobrevivência.
    * **Tropas:** Comandos individuais por tipo de combatente (`Guardas | Clérigos | Magos | Herói | Todos`) + seletor de quantidade, enviando `TroopCommandPayload(order, groupSize, targetType)`.
    * **Divindade:** Exibe nome, domínio, Era atual, Herói consagrado, cartões das Eras 1–4 (`[ATIVA]` / `[Bloqueada]`) e botões rápidos **`Ativar Poder (Era 4)`** e **`Chamar Herói`**.
  * **Minimapa (`KingdomMinimapOverlay`):** Inicia em modo **zoom out (`0.25x`)** para visão ampla do território, alternável ciclicamente via tecla **`[Z]`** (`0.25x`, `0.5x`, `1x`, `2x`), além de `[M]` (ocultar) e `[J]` (tela cheia).
  * **Recrutamento (`RecruiterScreen`):** Pergaminho com abas duplas no Quartel e Carpintaria, 4 abas elementais no Mago Mestre (`Fogo | Gelo | Elét. | Terra`), custos Nv. 1–5 e validação visual em tempo real.
  * **HUD Recolhível (`[H]` — `KingdomHudOverlay`) + Ranking de Reinos:** Painel no canto superior direito sincronizado via `KingdomHudPayload` (15 campos + `List<RankingEntry> rankings`). Conta apenas itens em **`ChestBlockEntity`** na faixa `centerY - 24` a `centerY + 40`. Em **Minérios** (`isOreOrMetal`), soma **Pedregulho (`COBBLESTONE`)**, Ferro, Ouro, Cobre, Diamante, Esmeralda, Redstone, Lápis-Lazúli, `*_ore`, `raw_*` e `*_ingot`, **excluindo Carvão (`COAL` / `CHARCOAL`)**. Logo abaixo, exibe o **Ranking de Reinos** ordenado por pontuação (`Tier × 500 + Nível × 100 + Cidadãos × 15 + Guardas × 25`), destacando o próprio jogador em verde e o líder em dourado.

* **Sistema Modular de Invasões PvE:**

  * Baseado em `InvasionRegistry` + `InvasionDefinition`, com barra de progresso (`ServerBossEvent`), marchas guiadas com passo de `14` blocos, anti-travamento baseado em aproximação real (`TAG_INV_LAST_DIST` / `handleProgressAndUnstuck`) e ataque corpo-a-corpo real contra estruturas (`StructureHealthManager.getClosestSolidBlock` com `distToWall <= 2.4`), áudio épico (trombeta, batalha com sino e fanfarra de vitória) e comando `/invasao` (`start`, `stop`, `status`).
  * **Invasão Orc Nv. 1 (`orc_invasion_lv1`):** Nível 7, sem `.nbt`, 2 ondas (`orc_nv1`, `fera_do_pantano`, `verme`).
  * **Invasão Drow (`drow_invasion`):** Nível 12, sem `.nbt`, 3 ondas (`drow_1`, `drow_2`, `drow_3`, `escorpiao_drow`, `minecraft:spider`).
  * **Invasão da Cidadela Infernal (`infernal_citadel`):** Tier 5, carrega `infernal_blackstone_citadel.nbt` e restaura o terreno ao término.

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
    * Renderers herdam de `MobRenderer<E, LivingEntityRenderState, M>` (como `SimpleMobRenderer` e `TapeteVoadorRenderer`) ou `HumanoidMobRenderer` (`KingdomHumanoidRenderer`), implementando `createRenderState()` e `getTextureLocation(...)`.
    * As `ModelLayerLocation` são registradas em `EntityRenderersEvent.RegisterLayerDefinitions` e os renderers em `EntityRenderersEvent.RegisterRenderers`.
 3. **Geometria Customizada no Mundo (`SubmitCustomGeometryEvent`):**
    * Para desenhar hologramas/quads 3D no mundo (como o preview em `StructurePlacementManager`), registre `SubmitCustomGeometryEvent` no `NeoForge.EVENT_BUS`, use `event.getLevelRenderState().cameraRenderState.pos` e envie vértices via `event.getSubmitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, consumer) -> ...)`.
 4. **Constantes de Entidades Vanilla (`EntityTypes` / `BuiltInRegistries`):**
    * Constantes como `LIGHTNING_BOLT`, `WOLF` e `VINDICATOR` foram movidas de `EntityType` para **`net.minecraft.world.entity.EntityTypes`**.
    * Para lookup seguro por string (sem depender de constantes estáticas), use `BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.fromNamespaceAndPath("minecraft", "vindicator"))`.
 5. **Sons (`SoundEvents` e `ModSounds`):**
    * Constantes legadas como `SoundEvents.WOLF_AMBIENT` não existem mais diretamente. Prefira constantes confirmadas como `SoundEvents.BONE_MEAL_USE`, `SoundEvents.ENCHANTMENT_TABLE_USE`, `SoundEvents.WITHER_AMBIENT`, `SoundEvents.RAID_HORN.value()` ou `SoundEvents.TOTEM_USE`.
    * Sons customizados são registrados via `DeferredRegister.create(Registries.SOUND_EVENT, Onekingdown.MODID)` com `SoundEvent.createVariableRangeEvent(id)` e reproduzidos no cliente via `SimpleSoundInstance.forMusic(...)` / `SimpleSoundInstance.forUI(...)`.
 6. **PersistentData (`CompoundTag`):**
    * Métodos como `getString(...)`, `getInt(...)`, `getLong(...)`, `getDouble(...)`, `getList(...)`, `getCompound(...)` e `getBoolean(...)` retornam `Optional` no 26.3.
 7. **Navegação (`GroundPathNavigation`):**
    * `setCanPassDoors(boolean)` foi removido no 26.3; utilize apenas `nav.setCanOpenDoors(true)` junto de `OpenDoorGoal`.
 8. **Permissões de Comandos (`Commands`):**
    * `source.hasPermission(2)` foi removido. Use `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)`.
 9. **Barra de Chefe (`ServerBossEvent`):**
    * O construtor exige um `UUID` como primeiro parâmetro:

      ```java
      new ServerBossEvent(UUID.randomUUID(), Component.literal("..."), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
      ```
10. **Estruturas NBT (`StructureTemplateManager`):**
    * Caminho padrão no datapack no **singular**: `src/main/resources/data/onekingdown/structure/<nome>.nbt`.
    * Apenas letras minúsculas, números, `_` e `-`.
11. **Renderização de HUD e Telas (`GuiGraphicsExtractor`):**
    * `RenderGuiEvent.Post` e `Screen.extractRenderState` recebem `GuiGraphicsExtractor`, e não `GuiGraphics`.
    * Métodos confirmados: `pose().pushMatrix()`, `fill(...)`, `outline(...)`, `horizontalLine(...)`, `text(font, text, x, y, color, shadow)`, `centeredText(...)`, `blit(...)`.
12. **Teclas de Atalho (`KeyMapping`):**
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
        │   ├── Onekingdown.java                    # Entrypoint do mod e registro de eventos/renderers/sons
        │   ├── Config.java                         # Configurações do mod
        │   ├── sound/
        │   │   └── ModSounds.java                  # Registro DeferredRegister dos 4 SoundEvents medievais
        │   ├── client/
        │   │   ├── KingdomSoundManager.java        # Gerenciador de trilhas (CITY/INVASION), cues e bloqueio de música vanilla
        │   │   ├── StructurePlacementManager.java  # Holograma 3D azul (.nbt), getNativeFront unificado e posicionamento
        │   │   ├── map/
        │   │   │   └── WorldMapCache.java          # Cache do mapa do mundo para minimapa
        │   │   ├── gui/
        │   │   │   ├── RoomSetupScreen.java        # GUI inicial da sala (Papel, Divindade, Bandeira, Mapa)
        │   │   │   ├── GeneralCommandScreen.java   # Pergaminho medieval [G] (6 abas Era 1..5/Todas com trava visual, Tropas, Divindade)
        │   │   │   ├── GeneralCommandOverlay.java  # Overlay e tecla de atalho do General
        │   │   │   ├── KingdomMinimapOverlay.java  # Minimapa (inicia em zoom out 0.25x, alterna via [Z])
        │   │   │   ├── KingDialogueOverlay.java    # Pergaminho não-bloqueante do Rei
        │   │   │   └── RecruiterScreen.java        # GUI de recrutamento (Quartel, Carpintaria, Clérigo, 4 abas de Magos)
        │   │   ├── model/
        │   │   │   ├── OrcNv1Model.java            # Modelo 26.3 do Orc Nv. 1
        │   │   │   ├── FeraDoPantanoModel.java     # Modelo 26.3 da Fera do Pântano
        │   │   │   ├── VermeModel.java             # Modelo 26.3 do Verme (corrigido 180°)
        │   │   │   ├── DrowModel.java              # Modelo 26.3 do Drow (UV 64x64 + orelhas 3D em 56,16/56,22)
        │   │   │   ├── EscorpiaoDrowModel.java     # Modelo 26.3 do Escorpião Drow
        │   │   │   └── TapeteVoadorModel.java      # Modelo 26.3 (32x32) do Tapete Voador
        │   │   └── renderer/
        │   │       ├── KingdomGuardRenderer.java   # Renderer do guarda customizado
        │   │       ├── KingdomHumanoidRenderer.java# Renderer humanoide (Rei, Mestres, Clérigo, Magos, 5 Heróis)
        │   │       ├── SimpleMobRenderer.java      # Renderer genérico para mobs das invasões
        │   │       └── TapeteVoadorRenderer.java   # Renderer do Tapete Voador
        │   ├── network/
        │   │   ├── KingdomAudioPayload.java        # Sincronização Server → Client de música (CITY/INVASION) e cues (HORN/VICTORY)
        │   │   ├── OpenRoomSetupPayload.java       # Abertura da RoomSetupScreen no cliente
        │   │   ├── ConfirmRoomSetupPayload.java    # Envio da configuração da sala (inclui deityOrdinals)
        │   │   ├── JoinRoomCodePayload.java        # Entrada em sala via código
        │   │   ├── KingDialoguePayload.java        # Diálogos do Rei (normal, comando, alerta)
        │   │   ├── PlaceStructurePayload.java      # Validação de Era, sobreposição, descontos de Divindade e obra
        │   │   ├── UpgradeStructurePayload.java    # Evolução da estrutura exata do Mestre interagido, trava de direção para nativas e extras
        │   │   ├── TroopCommandPayload.java        # Ordens individuais (order, groupSize, targetType) + DEITY_POWER/CALL_HERO
        │   │   ├── OpenRecruiterPayload.java       # Abertura da RecruiterScreen com saldo do jogador
        │   │   └── HireUnitPayload.java            # Envio de contratação/evolução de unidades
        │   ├── npc/
        │   │   ├── ModEntities.java                # Registro de entidades (Guard, Rei, Mestres, Clérigo, 4 Magos, Invasões, Tapete, 5 Heróis)
        │   │   ├── KingdomGuardEntity.java         # IA melee/ranged dos Guardas Reais
        │   │   ├── KingdomNpcEntity.java           # Entidade humanoide do Rei, Mestres e Clérigo (OpenDoorGoal, FloatGoal, FOLLOW_RANGE 48)
        │   │   ├── KingdomMageEntity.java          # IA elemental à distância (Fogo, Gelo, Elétrico, Terra)
        │   │   ├── DeityHeroEntity.java            # Entidade dos 5 Heróis (habilidades automáticas em combate)
        │   │   ├── TapeteVoadorEntity.java         # Montaria voadora 3D com pouso automático no Shift
        │   │   └── OrcInvasionMob.java             # Classe base com IA e atributos dos mobs das invasões
        │   ├── structure/
        │   │   ├── BuildableStructure.java         # Catálogo (enum) com requiredTier alinhado ao structureLevel (Nv.1..5 → Era 1..5)
        │   │   ├── ProgressiveStructureBuilder.java# Construção camada a camada, evacuação de NPCs na chegada, limpeza por fatia no Castelo, repositionExtraMaster/findGroundFrontSpot e luz 3D
        │   │   └── StructureHealthManager.java     # Vida das estruturas, altura dinâmica de barras por telhado, barra frontal do Castelo e reparo
        │   ├── kingdom/
        │   │   ├── KingdomDeity.java               # Enum das 5 Divindades, descrições por Era e multiplicadores
        │   │   ├── DeityPowerManager.java          # Passivos por tick, combate/abate, poder ativo Era 4 e gestão de Heróis
        │   │   ├── KingdomData.java                # Modelo de dados, slotDeities, deityOrdinal, hasMageTower, OccupiedArea e limite global
        │   │   ├── KingdomManager.java             # Busca sem chunks, altura adaptativa, evolução NPC, guerra, áudio, ranking e HUD (ChestBlockEntity + Pedregulho - Carvão)
        │   │   ├── NpcKingdomWarManager.java       # Guerra entre reinos NPC/jogador, ataque corpo-a-corpo real e defesa ativa
        │   │   ├── KingdomNpcManager.java          # NPCs, limite individual por prédio (10/20), vínculo TAG_HOME_X/Y/Z, produção no próprio baú, findSafeKingPos/getExactStandingY e ordens individuais
        │   │   ├── CastleStructureBuilder.java     # Terraplanagem, minas subterrâneas (mina_nv1..3), baú frontal limpo na criação (tier > 1) e bloqueio de loot tables
        │   │   ├── KingdomEvents.java              # Spawn cap, proteção NPC, morte de Herói/cidadãos e comandos /reino
        │   │   ├── KingdomHudPayload.java          # Registro de payloads e pacote da HUD (15 campos + List<RankingEntry>)
        │   │   └── KingdomHudOverlay.java          # Renderização da HUD recolhível [H] e painel de Ranking de Reinos
        │   └── invasion/
        │       ├── InvasionDefinition.java         # Record que define o molde de qualquer invasão
        │       ├── InvasionRegistry.java           # Registro central (ORC_INVASION_LV1, DROW_INVASION, INFERNAL_CITADEL)
        │       ├── InvasionManager.java            # Ciclo de vida, ondas, marcha, ataque real na parede, boss bar e áudio
        │       └── InvasionCommand.java            # Comando /invasao (start, stop, status)
        └── resources/
            ├── META-INF/
            │   └── neoforge.mods.toml
            ├── assets/
            │   └── onekingdown/
            │       ├── sounds.json                 # Mapeamento dos 4 eventos de áudio medievais
            │       ├── sounds/
            │       │   ├── music/
            │       │   │   ├── city_medieval.ogg
            │       │   │   └── invasion_battle.ogg
            │       │   └── event/
            │       │       ├── invasion_horn.ogg
            │       │       └── invasion_victory.ogg
            │       └── textures/
            │           └── entity/
            │               ├── rei.png
            │               ├── mestre_guarda.png
            │               ├── mestre_mina.png
            │               ├── mestre_fazenda.png
            │               ├── mestre_carpinteiro.png
            │               ├── mestre_clerigo.png
            │               ├── mestre_mago.png
            │               ├── clerigo.png
            │               ├── mago_fogo.png
            │               ├── mago_gelo.png
            │               ├── mago_eletrico.png
            │               ├── mago_terra.png
            │               ├── tapete_voador.png
            │               ├── hero_mystra.png
            │               ├── hero_kelemvor.png
            │               ├── hero_silvanus.png
            │               ├── hero_tempus.png
            │               ├── hero_torm.png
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
                        ├── castelo_nv1.nbt
                        ├── castelo_nv2.nbt
                        ├── castelo_nv3.nbt
                        ├── castelo_nv4.nbt
                        ├── castelo_nv5.nbt
                        ├── quartel_nv1.nbt
                        ├── quartel_nv2.nbt
                        ├── quartel_nv3.nbt
                        ├── mina_nv1.nbt
                        ├── mina_nv2.nbt
                        ├── mina_nv3.nbt
                        ├── fazenda_nv1.nbt
                        ├── fazenda_nv2.nbt
                        ├── fazenda_nv3.nbt
                        ├── carpintaria_nv1.nbt
                        ├── carpintaria_nv2.nbt
                        ├── carpintaria_nv3.nbt
                        ├── dark_fortress_by_matheus.nbt
                        ├── estabulo_nv3.nbt
                        ├── house_nv1.nbt
                        ├── igreja_nv2.nbt
                        ├── infernal_blackstone_citadel.nbt
                        ├── torre_mago_nv3.nbt
                        ├── torre_vigia_nv2.nbt
                        └── workshop_nv3.nbt
```

## 5. Arquitetura Detalhada

### 5.1. Entrypoint (`Onekingdown.java`)

* **`modEventBus`:** Registra `commonSetup`, `KingdomHudPayload::registerPayloads`, `ModEntities::registerAttributes`, `BLOCKS`, `ITEMS`, `CREATIVE_MODE_TABS`, `ModEntities.ENTITY_TYPES`, **`ModSounds.SOUND_EVENTS`** e `addCreative`.
* **`NeoForge.EVENT_BUS` (Servidor/Comum):**
  * Handlers de `KingdomEvents`: `onServerStarting`, `onServerStopping`, `onServerTick`, `onMobSpawnPositionCheck`, `onEntityInteract`, `onPlayerLoggedIn`, `onPlayerRespawn`, `onBlockBreak`, `onBlockPlace`, `onRegisterCommands`, `onLivingDeath`, `onLivingIncomingDamage`.
  * Handlers de Invasão e Construção: `RegisterCommandsEvent` → `InvasionCommand.register(...)`, `ServerTickEvent.Post` → `InvasionManager.tick(...)` e `ProgressiveStructureBuilder.tick(...)`, além de `InvasionManager.reset()` em `ServerStartingEvent` e `ServerStoppingEvent`.
* **`ClientModEvents` (`@EventBusSubscriber(modid = MODID, value = Dist.CLIENT)`):**
  * `onRegisterKeys(RegisterKeyMappingsEvent)` → registra teclas da HUD, minimapa e comandos do General.
  * `onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions)` → registra as camadas dos modelos `OrcNv1Model`, `FeraDoPantanoModel`, `VermeModel`, `DrowModel`, `EscorpiaoDrowModel` e `TapeteVoadorModel`.
  * `onRegisterRenderers(EntityRenderersEvent.RegisterRenderers)` → registra `KingdomGuardRenderer`, `KingdomHumanoidRenderer` (Rei, Mestres incluindo `MASTER_MAGE`, Clérigo, 4 Magos Elementais e 5 Heróis), `TapeteVoadorRenderer` e os `SimpleMobRenderer` das invasões.
  * `onClientSetup(FMLClientSetupEvent)` → registra overlays de HUD, minimapa, comandos do General, diálogo do Rei, `WorldMapCache`, **`KingdomSoundManager::onClientTick`** e **`StructurePlacementManager::onSubmitCustomGeometry`**.

### 5.2. Fluxo de Sincronização da HUD e Ranking (Server → Client)

1. **Coleta no Servidor (`KingdomManager.sendHudSnapshot`):**
   * Quando `allowReconcile == true` (fora da carência de 5s do login), chama `KingdomNpcManager.reconcileLiveNpcCounts(overworld, kingdom)`.
   * Varre todos os **`ChestBlockEntity`** dentro dos limites do reino na faixa vertical `kingdom.centerY - 24` a `kingdom.centerY + 40`, contabilizando `ores` (inclui `COBBLESTONE`, metais e minérios preciosos; exclui `COAL` e `CHARCOAL`), `wood` e `food`.
   * Varre entidades `Animal` e `Monster` dentro da `AABB` do território.
   * Monta e ordena `List<KingdomHudPayload.RankingEntry>` para todos os reinos da sala usando `computeKingdomScore(k)` (`currentTier * 500 + level * 100 + totalCitizens * 15 + guardsCount * 25`).
   * Envia `KingdomHudPayload` via `PacketDistributor.sendToPlayer(player, payload)`.
2. **Transporte (`KingdomHudPayload`):**
   * `record` implementando `CustomPacketPayload` com ID `onekingdown:kingdom_hud`, contendo `ores`, `wood`, `food`, `guards`, `miners`, `farmers`, `lumberjacks`, `builders`, `animals`, `monsters`, `level`, `tier`, `totalCitizens`, `maxCitizens`, `deityOrdinal` e `rankings` (`List<RankingEntry>`).
   * Centraliza o registro de todos os payloads de rede do mod em `registerPayloads`, incluindo `KingdomAudioPayload`.
3. **Renderização (`KingdomHudOverlay`):**
   * Painel recolhível no canto superior direito alternado pela tecla **`H`**, exibindo recursos, tropas/trabalhadores, `Cidadaos: X/Y` e, logo abaixo, o bloco **Ranking de Reinos** (até 5 reinos visíveis).

### 5.3. Sistema de Divindades e Heróis (`KingdomDeity` + `DeityPowerManager` + `DeityHeroEntity`)

* **Ciclo no Servidor (`KingdomManager.onServerTick`):** A cada 20 ticks (1 segundo), invoca `DeityPowerManager.tickKingdomDeity(overworld, kingdom, owner)` para aplicar passivos de território/combate, expirar invocações temporárias (`TAG_SUMMON_UNTIL`) e processar o renascimento do Herói (`tickHeroRespawn`).
* **Ganchos de Combate (`KingdomEvents`):**
  * `onLivingIncomingDamage` → `DeityPowerManager.onCombatIncomingDamage(event)` (Kelemvor Era 1 e Silvanus Era 3).
  * `onLivingDeath` → `DeityPowerManager.onMonsterKilled(...)` (Kelemvor Eras 2–3) e `DeityPowerManager.onHeroDied(...)` (contagem de 90s para renascimento do Herói).
* **Ganchos Econômicos e de Obra:**
  * `PlaceStructurePayload` e `UpgradeStructurePayload` validam `isUnlockedFor(tier)` e aplicam `getStructureCostMultiplier(...)` (Mystra Era 2 e Torm Era 2).
  * `ProgressiveStructureBuilder.startConstruction` aplica `getBuilderSpeedMultiplier(...)` (Mystra Era 1).
  * `KingdomNpcManager.payLeveledUnitCost` aplica `getRecruitCostMultiplier(...)` (Tempus Era 1 no Quartel) e `produceKingdomResources` aplica os bônus de Silvanus e Tempus.
* **Comandos `/reino`:**
  * `/reino info`, `/reino divindade`, `/reino poder`, `/reino heroi [chamar]`, `/reino codigo`, `/reino casa`, `/reino contratar <unidade>`, `/reino definir <unidade> <qtd>`, `/reino listar`, `/reino addxp <qtd>`, `/reino sala_max <1..5>`.

### 5.4. Sistema de NPCs, Tropas Individuais, Magos, Guerra NPC e Construções

* **Ordens Individuais (`TroopCommandPayload` + `KingdomNpcManager`):** O General escolhe o alvo (`GUARD`, `CLERIC`, `MAGE`, `HERO` ou `ALL`) e a quantidade no menu `[G]`. `matchesTargetFilter` filtra apenas o grupo selecionado, `KingdomNpcEntity` garante abertura de portas (`OpenDoorGoal`) e alcance de pathfinding (`FOLLOW_RANGE = 48.0`), e `tickClericHealing` retorna `boolean` para que Clérigos sigam suas ordens táticas (com teleporte de resgate se ficarem a > 28 blocos em `FOLLOW_GENERAL`).
* **Vínculo de Origem, Limite por Prédio e Depósito Seguro (`KingdomNpcManager`):** `resolveStructureCenterForPlayer` vincula novos trabalhadores/clérigos/magos à estrutura exata do Mestre interagido (`TAG_HOME_X/Y/Z`), `checkStructureUnitCapacity` + `countUnitsInStructure` aplicam o limite individual (10 por Mina/Fazenda/Carpintaria/Igreja/Torre do Mago; 20 por Quartel) e `collectWorkerProduction` + `depositNear` depositam os recursos no baú próprio da estrutura (apenas `ChestBlockEntity` sem *loot table* vanilla).
* **Evolução e Guerra NPC (`KingdomManager` + `NpcKingdomWarManager`):** Reinos NPC ganham XP, sobem de Era, recrutam guardas, reparam estruturas e enviam esquadrões de guerra entre si e contra o jogador. `rallyKingdomDefenders` garante que os guardas do reino atacado reajam imediatamente aos invasores.
* **Dano Corpo-a-Corpo Real em Estruturas (`StructureHealthManager.getClosestSolidBlock`):** Tanto `NpcKingdomWarManager` quanto `InvasionManager` buscam o bloco sólido real mais próximo dentro da `OccupiedArea` (`dy = 1..3`) e exigem `distToWall <= 2.4` antes de executar o golpe, garantindo que tropas encostem fisicamente na parede (com som e partículas no bloco atingido).
* **Spawn Seguro no Castelo e Posicionamento do Rei (`KingdomNpcManager`):** `findSafeKingPos` + `getExactStandingY` apoiam o Rei no chão/carpete sem sufocamento ou flutuação; `findSafeCastleGroundPos` valida o piso térreo (`centerY .. centerY + 3`) e o pátio frontal `+Z`, evitando que Guardas e Heróis nasçam ou fiquem presos no telhado.
* **Mina Subterrânea e Upgrades (`CastleStructureBuilder` + `ProgressiveStructureBuilder`):** Usa `mina_nv1/2/3.nbt` rotacionados em `CLOCKWISE_90`, altura unificada (`center.getY() + above - size.getY() + 1`), baú único frontal fixado no chão (`placeFrontChest`), preservação de itens sem *loot tables* vanilla, `repositionExtraMaster` + `findGroundFrontSpot` no chão da entrada e Mineiros restritos ao subsolo (`findSafeMineInteriorPos`).
* **Igreja e Torre do Mago (`ProgressiveStructureBuilder.onJobCompleted`):** O Mestre Clérigo nasce dentro da igreja (`findSafeChurchInteriorPos`) e o Mago Mestre assume a `TORRE_MAGO` (`torre_mago_nv3.nbt`, Era 3), com orientação da frente ajustada em `getNativeFront`.
* **Torre de Vigia (`ProgressiveStructureBuilder.emitWatchtowerLight`):** Posiciona blocos invisíveis `Blocks.LIGHT` (nível 15) em um raio de 25 blocos.
* **Controle de Spawn Natural (`KingdomEvents.onMobSpawnPositionCheck`):** Impede `REINFORCEMENT`, `PATROL` e limita monstros naturais a 4 simultâneos dentro do reino + 48 blocos de margem.

### 5.5. Sistema Modular de Invasões (`invasion/`)

* **`InvasionDefinition` / `InvasionRegistry`:**
  * `ORC_INVASION_LV1`: ID `orc_invasion_lv1`, `structureId = null`, disparada no **Nível 7**, 2 ondas, 5 inimigos base, barra verde.
  * `DROW_INVASION`: ID `drow_invasion`, `structureId = null`, disparada no **Nível 12**, 3 ondas, 6 inimigos base, barra roxa.
  * `INFERNAL_CITADEL`: ID `infernal_citadel`, disparada no **Tier 5**, 3 ondas, 6 inimigos base, barra vermelha, estrutura `onekingdown:infernal_blackstone_citadel`.
* **Navegação e Anti-Travamento (`InvasionManager`):** Passo de navegação de `14` blocos (`moveInvaderStepToward`), `handleProgressAndUnstuck` monitorando redução real da distância (`TAG_INV_LAST_DIST`) e aproximação direta ao bloco sólido real da estrutura (`getClosestSolidBlock` com `distToWall <= 2.4`).
* **`InvasionCommand`:** `/invasao start <id>`, `/invasao stop`, `/invasao status`.

### 5.6. Sistema de Áudio Medieval (`sound/` + `client/KingdomSoundManager.java`)

* **`ModSounds`:** Registra `CITY_MUSIC`, `INVASION_MUSIC`, `INVASION_HORN` e `INVASION_VICTORY`.
* **`KingdomManager.syncPlayerAudioMode`:** Executado no tick do servidor; verifica se há invasão ativa (`INVASION`), se o jogador está dentro de algum reino com margem de 16 blocos (`CITY`) ou fora (`NONE`), enviando `KingdomAudioPayload` apenas na transição.
* **`KingdomSoundManager`:** Recebe `KingdomAudioPayload`, para a música vanilla (`mc.getMusicManager().stopPlaying()`), garante que efeitos pontuais (`HORN` / `VICTORY`) não sobreponham a música de fundo e mantém o loop contínuo da trilha ativa.

## 6. Manual do Desenvolvedor

### 6.1. Configurando o Projeto em uma Nova Máquina

Ao clonar o repositório em outro PC, o erro mais comum é `UnsupportedClassVersionError: class file version 69.0, this version only recognizes up to 65.0` (IntelliJ usando Java 21). Configure:

1. **Project SDK:** `Ctrl + Alt + Shift + S` → **Project** → **JDK 25**.
2. **Gradle JVM:** `Ctrl + Alt + Shift + S` → **Build, Execution, Deployment > Build Tools > Gradle** → **Gradle JVM**: **JDK 25**.
3. **Run Configuration:** Confirme **JDK 25** na configuração de execução (`runClient`) e recarregue o Gradle (`Ctrl + Shift + O`).

### 6.2. Produtividade em Tempo Real (HotSwap e Recarga sem Reiniciar)

* **Código Java (lógica, GUI, IA, fórmulas):** Inicie o cliente em modo **Debug** no IntelliJ e use **`Ctrl + Shift + F9`** (recompilar arquivo) ou **`Ctrl + F9`** (build) para aplicar alterações ao vivo. Para suportar novos métodos/campos sem reiniciar, use **JetBrains Runtime 25 (JBR 25)** com a VM option `-XX:+AllowEnhancedClassRedefinition`.
* **Texturas, sons, modelos e traduções (`assets/`):** **`Ctrl + F9`** no IntelliJ + **`F3 + T`** no jogo.
* **Estruturas `.nbt`, receitas e tags (`data/`):** **`Ctrl + F9`** no IntelliJ + **`/reload`** no chat do jogo.
* **O que exige reinício completo:** novos registros `DeferredRegister` (blocos, itens, entidades, sons, `Payload`, `KeyMapping`), `Mixins` ou estrutura do `Config`.
* **Desempenho em placa integrada:** manter Distância de Renderização/Simulação em `8` chunks, ativar `org.gradle.daemon=true` e `org.gradle.caching=true` em `gradle.properties`, e opcionalmente `earlyWindowControl = false` em `run/config/fml.toml`.

### 6.3. Fluxo de Trabalho com Git (Multi-PC)

```powershell
# Baixar atualizações
git pull origin main

# Enviar alterações
git add .
git commit -m "feat: descricao clara da alteracao"
git push origin main
```

## 7. Roadmap e Próximos Passos

1. **Polimento de UI e Custos Dinâmicos:**
   * Refletir visualmente os descontos de Mystra/Torm nos preços exibidos na `GeneralCommandScreen` e o desconto de Tempus na `RecruiterScreen`.
   * Aplicar o mesmo estilo de **pergaminho medieval** (sem botões cinzas vanilla) à `RecruiterScreen` e à `RoomSetupScreen`.
   * Opcional: adicionar fonte medieval customizada (`.ttf` em `assets/onekingdown/font/medieval.json`) para os textos do pergaminho.
2. **Tapete Voador no Fluxo de Jogo:**
   * Criar item próprio para invocar/guardar o `TapeteVoadorEntity` ou liberá-lo como recompensa/craft de Era no Estábulo ou via comandos do General.
3. **Expansão das Invasões PvE:**
   * Adicionar persistência com `SavedData` no `InvasionManager` para manter o estado da invasão ao reiniciar o mundo.
   * Criar entidades customizadas de demônios para substituir os mobs vanilla da `INFERNAL_CITADEL`.
   * Opcional: adicionar estruturas `.nbt` dedicadas (acampamento orc / posto avançado drow) para as invasões de nível 7 e 12.
4. **Estruturas Dedicadas por Tier e HUD:**
   * Exibir os contadores de `Clerigos`, `Magos` e status/cooldown da `Divindade` diretamente no painel recolhível `[H]` (`KingdomHudPayload` + `KingdomHudOverlay`).
5. **Guerra PvP e Diplomacia entre Reinos:**
   * Permitir que jogadores enviem tropas para atacar reinos vizinhos (NPC ou outros jogadores) diretamente pelo menu `[G]` e adicionar sistema de alianças/tréguas.
6. **Localização:**
   * Criar `src/main/resources/assets/onekingdown/lang/pt_br.json` para tradução de teclas, subtítulos de sons (`subtitles.onekingdown.*`), nomes de entidades (incluindo os 5 Heróis, Mestres, Clérigo, Magos e o Tapete Voador) e mensagens.