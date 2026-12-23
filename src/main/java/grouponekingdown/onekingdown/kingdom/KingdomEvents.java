package grouponekingdown.onekingdown.kingdom;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import grouponekingdown.onekingdown.Config;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Optional;
import java.util.UUID;

public class KingdomEvents {

    private static final int MAX_NATURAL_MONSTERS_PER_KINGDOM = 12;
    private static final int KINGDOM_SPAWN_BUFFER = 48;

    public static void onServerStarting(ServerStartingEvent event) {
        KingdomManager.init(event.getServer());
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        KingdomManager.shutdown();
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        KingdomManager manager = KingdomManager.get();
        if (manager != null) {
            manager.onServerTick(event.getServer());
        }
    }

    public static void onMobSpawnPositionCheck(MobSpawnEvent.PositionCheck event) {
        EntitySpawnReason reason = event.getSpawnType();
        if (reason != EntitySpawnReason.NATURAL
                && reason != EntitySpawnReason.REINFORCEMENT
                && reason != EntitySpawnReason.PATROL) {
            return;
        }
        if (!(event.getEntity() instanceof Monster)) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (level != level.getServer().overworld()) return;

        KingdomManager manager = KingdomManager.get();
        if (manager == null) return;

        BlockPos spawnPos = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        Optional<KingdomData.Kingdom> kingdomOpt = manager.findKingdomNear(spawnPos, KINGDOM_SPAWN_BUFFER);
        if (kingdomOpt.isEmpty()) return;

        if (reason == EntitySpawnReason.REINFORCEMENT || reason == EntitySpawnReason.PATROL) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
            return;
        }

        if (level.getRandom().nextFloat() < 0.70f) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
            return;
        }

        KingdomData.Kingdom kingdom = kingdomOpt.get();
        AABB box = new AABB(
                kingdom.getMinX() - KINGDOM_SPAWN_BUFFER, kingdom.centerY - 20, kingdom.getMinZ() - KINGDOM_SPAWN_BUFFER,
                kingdom.getMaxX() + KINGDOM_SPAWN_BUFFER, kingdom.centerY + 60, kingdom.getMaxZ() + KINGDOM_SPAWN_BUFFER
        );
        int currentMonsters = level.getEntitiesOfClass(Monster.class, box, Monster::isAlive).size();

        if (currentMonsters >= MAX_NATURAL_MONSTERS_PER_KINGDOM) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }

    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (KingdomManager.get() == null) return;

        ServerLevel overworld = player.level().getServer().overworld();
        if (KingdomNpcManager.handleNpcInteract(overworld, player, event.getTarget())) {
            event.setCanceled(true);
        }
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        KingdomManager manager = KingdomManager.get();
        if (manager == null) return;

        var server = player.level().getServer();
        ServerLevel overworld = server.overworld();
        Optional<KingdomData.Kingdom> existing = manager.getKingdomByPlayer(player.getUUID());

        if (existing.isEmpty()) {
            server.execute(() -> manager.openRoomSetupForPlayer(player));
        } else {
            manager.scheduleLoginSync(overworld, player);
            manager.sendHudSnapshot(overworld, player, existing.get(), false);
        }
    }

    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        KingdomManager manager = KingdomManager.get();
        if (manager == null) return;

        Optional<KingdomData.Kingdom> existing = manager.getKingdomByPlayer(player.getUUID());
        if (existing.isEmpty()) return;

        var server = player.level().getServer();
        ServerLevel overworld = server.overworld();
        KingdomData.Kingdom kingdom = existing.get();

        server.execute(() -> {
            manager.teleportToKingdom(overworld, player, kingdom);
            player.sendSystemMessage(Component.literal("§6[OneKingdown] Voce renasceu no seu castelo!"));
        });
    }

    public static void onBlockBreak(BreakBlockEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        if (player.isCreative()) return;

        KingdomManager manager = KingdomManager.get();
        if (manager == null) return;

        Optional<KingdomData.Kingdom> ownerKingdom = manager.findKingdomAt(event.getPos());
        if (ownerKingdom.isPresent() && !ownerKingdom.get().ownerUuid.equals(player.getUUID().toString())) {
            event.setCanceled(true);
            player.sendSystemMessage(Component.literal(
                    "§c[OneKingdown] Este territorio pertence ao reino de " + ownerKingdom.get().ownerName + "!"
            ));
        }
    }

    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative()) return;

        KingdomManager manager = KingdomManager.get();
        if (manager == null) return;

        Optional<KingdomData.Kingdom> ownerKingdom = manager.findKingdomAt(event.getPos());
        if (ownerKingdom.isPresent() && !ownerKingdom.get().ownerUuid.equals(player.getUUID().toString())) {
            event.setCanceled(true);
            player.sendSystemMessage(Component.literal(
                    "§c[OneKingdown] Voce nao pode construir no reino de " + ownerKingdom.get().ownerName + "!"
            ));
        }
    }

    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        Entity victim = event.getEntity();

        if (victim.getPersistentData().getBoolean(KingdomNpcManager.TAG_PROTECTED).orElse(false)) {
            event.setCanceled(true);
            if (victim instanceof Mob victimMob) {
                victimMob.setTarget(null);
            }
            return;
        }

        Entity attacker = event.getSource().getEntity();
        if (attacker != null) {
            String attackerOwner = attacker.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse("");
            if (!attackerOwner.isEmpty()) {
                boolean isOwnerPlayer = victim.getUUID().toString().equals(attackerOwner);
                String victimOwner = victim.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse("");
                boolean isSameKingdomNpc = attackerOwner.equals(victimOwner);

                if (isOwnerPlayer || isSameKingdomNpc) {
                    event.setCanceled(true);

                    if (attacker instanceof Mob attackerMob && attackerMob.getTarget() == victim) {
                        attackerMob.setTarget(null);
                    }
                    if (victim instanceof Mob victimMob && victimMob.getTarget() == attacker) {
                        victimMob.setTarget(null);
                    }
                    return;
                }
            }
        }

        // Bonus de combate das Divindades (Kelemvor Era 1 e Silvanus Era 3)
        DeityPowerManager.onCombatIncomingDamage(event);
    }

    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;

        Entity entity = event.getEntity();

        // Bonus ao abater monstros (Kelemvor Era 2 e Era 3)
        if (entity instanceof Monster monster) {
            DeityPowerManager.onMonsterKilled(level.getServer().overworld(), monster, event.getSource().getEntity());
            return;
        }

        String role = entity.getPersistentData().getString(KingdomNpcManager.TAG_ROLE).orElse("");

        // Morte do Heroi da Divindade -> inicia contagem de 90s para renascer no Castelo
        if (KingdomNpcManager.ROLE_HERO_UNIT.equals(role)) {
            String ownerUuidStr = entity.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse("");
            if (!ownerUuidStr.isEmpty()) {
                try {
                    DeityPowerManager.onHeroDied(level.getServer().overworld(), UUID.fromString(ownerUuidStr));
                } catch (IllegalArgumentException ignored) {
                }
            }
            return;
        }

        if (!KingdomNpcManager.ROLE_GUARD_UNIT.equals(role)
                && !KingdomNpcManager.ROLE_MINER_UNIT.equals(role)
                && !KingdomNpcManager.ROLE_FARMER_UNIT.equals(role)
                && !KingdomNpcManager.ROLE_LUMBERJACK_UNIT.equals(role)
                && !KingdomNpcManager.ROLE_CLERIC_UNIT.equals(role)) {
            return;
        }

        String ownerUuidStr = entity.getPersistentData().getString(KingdomNpcManager.TAG_OWNER).orElse("");
        if (ownerUuidStr.isEmpty()) return;

        KingdomManager manager = KingdomManager.get();
        if (manager == null) return;

        try {
            UUID ownerUuid = UUID.fromString(ownerUuidStr);
            ServerLevel overworld = level.getServer().overworld();
            manager.onCitizenDied(overworld, ownerUuid, role);
        } catch (IllegalArgumentException ignored) {
        }
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("reino")
                        .executes(ctx -> {
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "§6[OneKingdown] Comandos: §f/reino info§7, §f/reino divindade§7, §f/reino poder§7, §f/reino heroi [chamar]§7, §f/reino codigo§7, §f/reino casa§7, §f/reino contratar <unidade>§7, §f/reino definir <unidade> <qtd>§7, §f/reino listar§7, §f/reino addxp <qtd>"
                            ), false);
                            return 1;
                        })
                        .then(Commands.literal("divindade").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            ServerLevel overworld = ctx.getSource().getServer().overworld();
                            KingdomData.Kingdom k = KingdomManager.get().getOrCreateKingdom(overworld, player);
                            DeityPowerManager.sendDeityOverview(player, k);
                            return 1;
                        }))
                        .then(Commands.literal("poder").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            ServerLevel overworld = ctx.getSource().getServer().overworld();
                            DeityPowerManager.activateEra4Power(overworld, player);
                            return 1;
                        }))
                        .then(Commands.literal("heroi")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    ServerLevel overworld = ctx.getSource().getServer().overworld();
                                    KingdomData.Kingdom k = KingdomManager.get().getOrCreateKingdom(overworld, player);
                                    DeityPowerManager.sendHeroStatus(overworld, player, k, false);
                                    return 1;
                                })
                                .then(Commands.literal("chamar").executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    ServerLevel overworld = ctx.getSource().getServer().overworld();
                                    KingdomData.Kingdom k = KingdomManager.get().getOrCreateKingdom(overworld, player);
                                    DeityPowerManager.sendHeroStatus(overworld, player, k, true);
                                    return 1;
                                })))
                        .then(Commands.literal("codigo").executes(ctx -> {
                            KingdomManager manager = KingdomManager.get();
                            KingdomData.Room room = manager.getOrCreatePrimaryRoom();
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "§6[OneKingdown] Codigo da Sala #" + room.roomId + ": §e§l" + room.roomCode
                                            + " §7(" + room.kingdoms.size() + "/" + room.maxPlayers + " jogadores)"
                            ), false);
                            return 1;
                        }))
                        .then(Commands.literal("info").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            KingdomManager manager = KingdomManager.get();
                            ServerLevel overworld = ctx.getSource().getServer().overworld();
                            KingdomData.Kingdom k = manager.getOrCreateKingdom(overworld, player);
                            KingdomData.Room room = manager.getRoom(k.roomId).orElse(null);

                            String roomCount = room != null ? (room.kingdoms.size() + "/" + room.maxPlayers) : "?";
                            String roomCode = room != null ? room.roomCode : "?";
                            int nextUpgradeLevel = k.currentTier * 10;
                            KingdomDeity deity = k.getDeity();

                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "§6=== Reino do General " + k.ownerName + " ===\n"
                                            + "§7Sala: §f#" + k.roomId + " (" + roomCount + " jogadores) §7| Codigo: §e" + roomCode + "\n"
                                            + "§7Divindade: " + deity.chatColor + deity.displayName + " §7(" + deity.domain + ")\n"
                                            + "§7Herói: " + deity.chatColor + DeityPowerManager.getHeroTitle(deity) + "\n"
                                            + "§7Terreno: §f" + k.getTheme().displayName + " §7| Bandeira: §f" + k.getBannerColor().displayName + "\n"
                                            + "§7Nivel: §f" + k.level + " §7(XP: §f" + k.xp + "/" + Config.xpPerLevel + "§7) | §eEra " + k.currentTier + " §7(prox. nivel " + nextUpgradeLevel + ")\n"
                                            + "§eCidadaos: §f" + k.getTotalCitizens() + "/" + k.getMaxCitizens() + "\n"
                                            + "§9Guardas: §f" + k.guardsCount
                                            + " §7| §bMineiros: §f" + k.minersCount
                                            + " §7| §aFazendeiros: §f" + k.farmersCount
                                            + " §7| §6Madeireiros: §f" + k.lumberjacksCount
                                            + " §7| §dClerigos: §f" + k.clericsCount
                            ), false);
                            return 1;
                        }))
                        .then(Commands.literal("casa").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            KingdomManager manager = KingdomManager.get();
                            ServerLevel overworld = ctx.getSource().getServer().overworld();
                            KingdomData.Kingdom k = manager.getOrCreateKingdom(overworld, player);
                            manager.teleportToKingdom(overworld, player, k);
                            ctx.getSource().sendSuccess(() -> Component.literal("§a[OneKingdown] Teleportado para o trono do seu castelo!"), false);
                            return 1;
                        }))
                        .then(Commands.literal("contratar")
                                .then(Commands.argument("unidade", StringArgumentType.word())
                                        .suggests((ctx, builder) -> {
                                            builder.suggest("guarda");
                                            builder.suggest("mineiro");
                                            builder.suggest("fazendeiro");
                                            builder.suggest("madeireiro");
                                            builder.suggest("clerigo");
                                            return builder.buildFuture();
                                        })
                                        .executes(ctx -> {
                                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                                            String unit = StringArgumentType.getString(ctx, "unidade");
                                            ServerLevel overworld = ctx.getSource().getServer().overworld();
                                            KingdomData.Kingdom k = KingdomManager.get().getOrCreateKingdom(overworld, player);
                                            KingdomNpcManager.hireUnit(overworld, player, k, unit);
                                            return 1;
                                        })))
                        .then(Commands.literal("definir")
                                .then(Commands.argument("unidade", StringArgumentType.word())
                                        .suggests((ctx, builder) -> {
                                            builder.suggest("guarda");
                                            builder.suggest("mineiro");
                                            builder.suggest("fazendeiro");
                                            builder.suggest("madeireiro");
                                            builder.suggest("clerigo");
                                            return builder.buildFuture();
                                        })
                                        .then(Commands.argument("quantidade", IntegerArgumentType.integer(0, 50))
                                                .executes(ctx -> {
                                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                                    String unit = StringArgumentType.getString(ctx, "unidade");
                                                    int qty = IntegerArgumentType.getInteger(ctx, "quantidade");
                                                    ServerLevel overworld = ctx.getSource().getServer().overworld();
                                                    KingdomData.Kingdom k = KingdomManager.get().getOrCreateKingdom(overworld, player);
                                                    KingdomNpcManager.setUnitCount(overworld, player, k, unit, qty);
                                                    return 1;
                                                }))))
                        .then(Commands.literal("listar").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            KingdomManager manager = KingdomManager.get();
                            ServerLevel overworld = ctx.getSource().getServer().overworld();
                            KingdomData.Kingdom myKingdom = manager.getOrCreateKingdom(overworld, player);
                            Optional<KingdomData.Room> roomOpt = manager.getRoom(myKingdom.roomId);

                            if (roomOpt.isEmpty()) return 0;
                            KingdomData.Room room = roomOpt.get();
                            StringBuilder sb = new StringBuilder("§6=== Sala #" + room.roomId
                                    + " [" + room.roomCode + "] (" + room.kingdoms.size() + "/" + room.maxPlayers + ") ===");
                            for (KingdomData.Kingdom k : room.kingdoms) {
                                KingdomDeity d = k.getDeity();
                                sb.append("\n§e- ").append(k.ownerName)
                                        .append(" §7| ").append(d.chatColor).append(d.displayName)
                                        .append(" §7| ").append(k.getTheme().displayName)
                                        .append(" (").append(k.getBannerColor().displayName).append(")")
                                        .append(" | Nv ").append(k.level)
                                        .append(" (Era ").append(k.currentTier).append(")");
                            }
                            ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
                            return 1;
                        }))
                        .then(Commands.literal("addxp")
                                .then(Commands.argument("quantidade", IntegerArgumentType.integer(1))
                                        .executes(ctx -> {
                                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                                            int amount = IntegerArgumentType.getInteger(ctx, "quantidade");
                                            ServerLevel overworld = ctx.getSource().getServer().overworld();
                                            KingdomManager.get().addXpAndCheckUpgrade(overworld, player, amount);
                                            return 1;
                                        })))
                        .then(Commands.literal("sala_max")
                                .then(Commands.argument("limite", IntegerArgumentType.integer(1, 5))
                                        .executes(ctx -> {
                                            int novoLimite = IntegerArgumentType.getInteger(ctx, "limite");
                                            Config.maxPlayersPerRoom = novoLimite;
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "§a[OneKingdown] Limite das proximas salas configurado para " + novoLimite + " jogadores."
                                            ), true);
                                            return 1;
                                        })))
        );
    }
}
