package br.com.cacaestrelas.jogo;

/**
 * Níveis de dificuldade escolhidos na tela inicial.
 * Cada um muda a frequência com que os itens surgem, quanto tempo ficam na tela
 * e a chance de o item sorteado ser um meteoro.
 */
public enum Dificuldade {

    FACIL(950, 1800, 0.14),
    NORMAL(750, 1400, 0.22),
    DIFICIL(560, 1100, 0.30);

    private final long intervaloSurgimentoMs;
    private final long tempoVidaItemMs;
    private final double chanceMeteoro;

    Dificuldade(long intervaloSurgimentoMs, long tempoVidaItemMs, double chanceMeteoro) {
        this.intervaloSurgimentoMs = intervaloSurgimentoMs;
        this.tempoVidaItemMs = tempoVidaItemMs;
        this.chanceMeteoro = chanceMeteoro;
    }

    /** Tempo entre o surgimento de dois itens, no nível 1. */
    public long getIntervaloSurgimentoMs() {
        return intervaloSurgimentoMs;
    }

    /** Quanto tempo um item fica na tela antes de sumir, no nível 1. */
    public long getTempoVidaItemMs() {
        return tempoVidaItemMs;
    }

    /** Probabilidade (0 a 1) de o item sorteado ser um meteoro, no nível 1. */
    public double getChanceMeteoro() {
        return chanceMeteoro;
    }

    /** Converte o nome salvo (ex.: "NORMAL") de volta para o enum; usa NORMAL se for inválido. */
    public static Dificuldade deNome(String nome) {
        if (nome != null) {
            for (Dificuldade d : values()) {
                if (d.name().equalsIgnoreCase(nome.trim())) {
                    return d;
                }
            }
        }
        return NORMAL;
    }
}
