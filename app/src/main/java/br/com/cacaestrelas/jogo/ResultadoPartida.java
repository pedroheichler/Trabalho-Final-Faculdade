package br.com.cacaestrelas.jogo;

/**
 * Resumo imutável de uma partida encerrada, entregue pelo {@link MotorJogo}.
 */
public final class ResultadoPartida {

    private final int pontos;
    private final long duracaoMs;
    private final int acertos;
    private final int erros;
    private final int estrelasPerdidas;
    private final int nivelAlcancado;
    private final int maiorCombo;
    private final long tempoMedioReacaoMs;
    private final MotivoFim motivo;
    private final Dificuldade dificuldade;

    public ResultadoPartida(int pontos, long duracaoMs, int acertos, int erros, int estrelasPerdidas,
                            int nivelAlcancado, int maiorCombo, long tempoMedioReacaoMs,
                            MotivoFim motivo, Dificuldade dificuldade) {
        this.pontos = pontos;
        this.duracaoMs = duracaoMs;
        this.acertos = acertos;
        this.erros = erros;
        this.estrelasPerdidas = estrelasPerdidas;
        this.nivelAlcancado = nivelAlcancado;
        this.maiorCombo = maiorCombo;
        this.tempoMedioReacaoMs = tempoMedioReacaoMs;
        this.motivo = motivo;
        this.dificuldade = dificuldade;
    }

    public int getPontos() {
        return pontos;
    }

    public long getDuracaoMs() {
        return duracaoMs;
    }

    /** Duração arredondada para segundos inteiros (é o valor enviado ao WebService). */
    public int getDuracaoSegundos() {
        return (int) Math.round(duracaoMs / 1000.0);
    }

    /** Estrelas e relógios tocados. */
    public int getAcertos() {
        return acertos;
    }

    /** Meteoros tocados. */
    public int getErros() {
        return erros;
    }

    /** Estrelas que sumiram sem serem tocadas. */
    public int getEstrelasPerdidas() {
        return estrelasPerdidas;
    }

    public int getNivelAlcancado() {
        return nivelAlcancado;
    }

    /** Maior sequência de acertos seguidos. */
    public int getMaiorCombo() {
        return maiorCombo;
    }

    /** Tempo médio entre o surgimento de uma estrela e o toque do jogador (0 se não houve toque). */
    public long getTempoMedioReacaoMs() {
        return tempoMedioReacaoMs;
    }

    public MotivoFim getMotivo() {
        return motivo;
    }

    public Dificuldade getDificuldade() {
        return dificuldade;
    }
}
