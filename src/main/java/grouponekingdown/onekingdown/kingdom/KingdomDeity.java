package grouponekingdown.onekingdown.kingdom;

public enum KingdomDeity {
    MYSTRA(
            "Mystra",
            "Deusa da Magia",
            0xFF55AAFF,
            "§b",
            "Mãos Arcanas: Construtor +35% rápido e Visão Noturna no território.",
            "Economia da Trama: -20% custo em construções e Guardas encantados (Nv.1).",
            "Vigília Rúnica: Raios arcanos atingem invasores perto do Castelo e aplicam Brilho.",
            "Explosão da Trama (Ativo): Onda mágica ao redor do General com dano e Lentidão II."
    ),
    KELEMVOR(
            "Kelemvor",
            "Morte e Julgamento",
            0xFFAA66CC,
            "§5",
            "Lâmina da Balança: +25% dano do General e Guardas em monstros abaixo de 50% de vida.",
            "Sentença Sombria: Invasores no território sofrem Fraqueza I e podem dropar ferro/ouro.",
            "Colheita de Almas: Abater monstros cura o General e os Guardas próximos.",
            "Julgamento Final (Ativo): Aplica Wither II em área e executa monstros abaixo de 25% de vida."
    ),
    SILVANUS(
            "Silvanus",
            "Natureza Selvagem",
            0xFF55CC55,
            "§2",
            "Colheita Fértil: +50% produção na Fazenda e Carpintaria; recupera fome no território.",
            "Raízes Protetoras: Invasores sofrem Lentidão I e o General ganha Regeneração I no reino.",
            "Espinhos da Floresta: Reflete dano e aplica Veneno I em monstros que ataquem aliados.",
            "Chamado Selvagem (Ativo): Invoca 3 lobos guardiões temporários e cura aliados próximos."
    ),
    TEMPUS(
            "Tempus",
            "Guerra e Soldados",
            0xFFEE5544,
            "§c",
            "Doutrina Marcial: +2 limite máximo de cidadãos e -20% custo no recrutamento do Quartel.",
            "Forja de Batalha: +40% ferro e carvão na Mina; Guardas recebem Força I permanente.",
            "Sede de Vitória: General e Guardas ganham Velocidade I e Resistência I perto de inimigos.",
            "Grito de Guerra (Ativo): Força II, Velocidade II e Absorção II no General e Guardas por 20s."
    ),
    TORM(
            "Torm",
            "Luz e Lealdade",
            0xFFFFD755,
            "§e",
            "Juramento Real: Rei e Guardas recebem +40% de vida máxima e regeneração fora de combate.",
            "Bastião da Fé: Resistência I no território e -25% no custo da Muralha da Cidade.",
            "Aura Purificadora: Invasores perto do Castelo/Rei incendeiam sob a luz e sofrem recuo.",
            "Égide Inabalável (Ativo): Cura total no Rei, General e Guardas + Absorção III por 20s."
    );

    public final String displayName;
    public final String domain;
    public final int argbColor;
    public final String chatColor;
    public final String era1Desc;
    public final String era2Desc;
    public final String era3Desc;
    public final String era4Desc;

    KingdomDeity(String displayName, String domain, int argbColor, String chatColor,
                 String era1Desc, String era2Desc, String era3Desc, String era4Desc) {
        this.displayName = displayName;
        this.domain = domain;
        this.argbColor = argbColor;
        this.chatColor = chatColor;
        this.era1Desc = era1Desc;
        this.era2Desc = era2Desc;
        this.era3Desc = era3Desc;
        this.era4Desc = era4Desc;
    }

    public KingdomDeity next() {
        KingdomDeity[] vals = values();
        return vals[(this.ordinal() + 1) % vals.length];
    }

    public static KingdomDeity byOrdinal(int idx) {
        KingdomDeity[] vals = values();
        if (idx < 0 || idx >= vals.length) return MYSTRA;
        return vals[idx];
    }

    public String getEraDescription(int era) {
        return switch (era) {
            case 1 -> era1Desc;
            case 2 -> era2Desc;
            case 3 -> era3Desc;
            default -> era4Desc;
        };
    }

    public double getStructureCostMultiplier(int tier, boolean isPerimeterWall) {
        if (this == MYSTRA && tier >= 2) {
            return 0.80;
        }
        if (this == TORM && tier >= 2 && isPerimeterWall) {
            return 0.75;
        }
        return 1.0;
    }

    public double getBuilderSpeedMultiplier(int tier) {
        if (this == MYSTRA && tier >= 1) {
            return 1.35;
        }
        return 1.0;
    }

    public double getRecruitCostMultiplier(int tier, String sectorTag) {
        if (this == TEMPUS && tier >= 1 && "Quartel".equals(sectorTag)) {
            return 0.80;
        }
        return 1.0;
    }
}
