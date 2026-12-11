package br.com.cacaestrelas.jogo;

/** Condições de encerramento de uma partida. */
public enum MotivoFim {
    /** O cronômetro chegou a zero. */
    TEMPO_ESGOTADO,
    /** O jogador tocou em meteoros até perder as três vidas. */
    SEM_VIDAS
}
