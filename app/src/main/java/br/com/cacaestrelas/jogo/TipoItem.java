package br.com.cacaestrelas.jogo;

/**
 * Objetos que podem surgir nas casas do céu (a grade do jogo).
 */
public enum TipoItem {

    /** Estrela comum: vale 10 pontos (multiplicados pelo combo). */
    ESTRELA(10),

    /** Estrela dourada, mais rara: vale 30 pontos (multiplicados pelo combo). */
    ESTRELA_DOURADA(30),

    /** Relógio, raro: não dá pontos, mas soma 3 segundos ao tempo da partida. */
    RELOGIO(0),

    /** Meteoro: tocar nele tira 15 pontos e uma vida, e zera o combo. */
    METEORO(-15);

    private final int pontosBase;

    TipoItem(int pontosBase) {
        this.pontosBase = pontosBase;
    }

    public int getPontosBase() {
        return pontosBase;
    }

    /** Estrelas são os itens que contam como "perdidos" quando somem sem o toque do jogador. */
    public boolean isEstrela() {
        return this == ESTRELA || this == ESTRELA_DOURADA;
    }
}
