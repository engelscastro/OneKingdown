package grouponekingdown.onekingdown.kingdom;

public enum KingDialoguePose {
    NORMAL("textures/gui/king_normal.png", 0.37f, 0xFF3B2314),
    EMERGENCY("textures/gui/king_emergency.png", 0.54f, 0xFF8B0000),
    COMMAND("textures/gui/king_command.png", 0.57f, 0xFF1B365D);

    public final String texturePath;
    /** Fracao horizontal onde comeca a area livre do pergaminho (sem sobrepor o Rei ou sua mao) */
    public final float textStartRatio;
    /** Cor do titulo em tinta escura sobre o pergaminho */
    public final int titleColor;

    KingDialoguePose(String texturePath, float textStartRatio, int titleColor) {
        this.texturePath = texturePath;
        this.textStartRatio = textStartRatio;
        this.titleColor = titleColor;
    }

    public static KingDialoguePose byOrdinal(int ordinal) {
        KingDialoguePose[] values = values();
        if (ordinal < 0 || ordinal >= values.length) return NORMAL;
        return values[ordinal];
    }
}