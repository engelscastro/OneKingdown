package grouponekingdown.onekingdown.kingdom;

import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.network.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;

public record KingdomHudPayload(
        int ores,
        int wood,
        int food,
        int guards,
        int miners,
        int farmers,
        int lumberjacks,
        int builders,
        int animals,
        int monsters,
        int level,
        int tier,
        int totalCitizens,
        int maxCitizens,
        int deityOrdinal,
        List<RankingEntry> rankings
) implements CustomPacketPayload {

    public record RankingEntry(
            String ownerName,
            int tier,
            int level,
            int score,
            boolean isSelf
    ) {}

    public static final CustomPacketPayload.Type<KingdomHudPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(Onekingdown.MODID, "kingdom_hud"));

    public static final StreamCodec<RegistryFriendlyByteBuf, KingdomHudPayload> STREAM_CODEC =
            CustomPacketPayload.codec(KingdomHudPayload::write, KingdomHudPayload::read);

    public static volatile KingdomHudPayload clientState = null;

    private static void write(KingdomHudPayload payload, RegistryFriendlyByteBuf buf) {
        buf.writeInt(payload.ores);
        buf.writeInt(payload.wood);
        buf.writeInt(payload.food);
        buf.writeInt(payload.guards);
        buf.writeInt(payload.miners);
        buf.writeInt(payload.farmers);
        buf.writeInt(payload.lumberjacks);
        buf.writeInt(payload.builders);
        buf.writeInt(payload.animals);
        buf.writeInt(payload.monsters);
        buf.writeInt(payload.level);
        buf.writeInt(payload.tier);
        buf.writeInt(payload.totalCitizens);
        buf.writeInt(payload.maxCitizens);
        buf.writeInt(payload.deityOrdinal);

        List<RankingEntry> list = payload.rankings != null ? payload.rankings : List.of();
        buf.writeInt(list.size());
        for (RankingEntry entry : list) {
            buf.writeUtf(entry.ownerName());
            buf.writeInt(entry.tier());
            buf.writeInt(entry.level());
            buf.writeInt(entry.score());
            buf.writeBoolean(entry.isSelf());
        }
    }

    private static KingdomHudPayload read(RegistryFriendlyByteBuf buf) {
        int ores = buf.readInt();
        int wood = buf.readInt();
        int food = buf.readInt();
        int guards = buf.readInt();
        int miners = buf.readInt();
        int farmers = buf.readInt();
        int lumberjacks = buf.readInt();
        int builders = buf.readInt();
        int animals = buf.readInt();
        int monsters = buf.readInt();
        int level = buf.readInt();
        int tier = buf.readInt();
        int totalCitizens = buf.readInt();
        int maxCitizens = buf.readInt();
        int deityOrdinal = buf.readInt();

        int count = buf.readInt();
        List<RankingEntry> rankings = new ArrayList<>(Math.max(0, count));
        for (int i = 0; i < count; i++) {
            rankings.add(new RankingEntry(
                    buf.readUtf(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readBoolean()
            ));
        }

        return new KingdomHudPayload(
                ores, wood, food,
                guards, miners, farmers, lumberjacks, builders,
                animals, monsters,
                level, tier, totalCitizens, maxCitizens, deityOrdinal,
                rankings
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(TYPE, STREAM_CODEC, (payload, context) -> clientState = payload);
        registrar.playToClient(
                KingDialoguePayload.TYPE,
                KingDialoguePayload.STREAM_CODEC,
                KingDialoguePayload::handleOnClient
        );
        registrar.playToClient(
                OpenRecruiterPayload.TYPE,
                OpenRecruiterPayload.STREAM_CODEC,
                OpenRecruiterPayload::handleOnClient
        );
        registrar.playToServer(
                HireUnitPayload.TYPE,
                HireUnitPayload.STREAM_CODEC,
                HireUnitPayload::handleOnServer
        );
        registrar.playToServer(
                UpgradeStructurePayload.TYPE,
                UpgradeStructurePayload.STREAM_CODEC,
                UpgradeStructurePayload::handleOnServer
        );
        registrar.playToServer(
                RequestMapPayload.TYPE,
                RequestMapPayload.STREAM_CODEC,
                RequestMapPayload::handleOnServer
        );
        registrar.playToClient(
                OpenMapPayload.TYPE,
                OpenMapPayload.STREAM_CODEC,
                OpenMapPayload::handleOnClient
        );
        registrar.playToClient(
                OpenRoomSetupPayload.TYPE,
                OpenRoomSetupPayload.STREAM_CODEC,
                OpenRoomSetupPayload::handleOnClient
        );
        registrar.playToServer(
                ConfirmRoomSetupPayload.TYPE,
                ConfirmRoomSetupPayload.STREAM_CODEC,
                ConfirmRoomSetupPayload::handleOnServer
        );
        registrar.playToServer(
                JoinRoomCodePayload.TYPE,
                JoinRoomCodePayload.STREAM_CODEC,
                JoinRoomCodePayload::handleOnServer
        );
        registrar.playToServer(
                PlaceStructurePayload.TYPE,
                PlaceStructurePayload.STREAM_CODEC,
                PlaceStructurePayload::handleOnServer
        );
        registrar.playToServer(
                TroopCommandPayload.TYPE,
                TroopCommandPayload.STREAM_CODEC,
                TroopCommandPayload::handleOnServer
        );
        registrar.playToClient(
                KingdomAudioPayload.TYPE,
                KingdomAudioPayload.STREAM_CODEC,
                KingdomAudioPayload::handleOnClient
        );
    }
}
