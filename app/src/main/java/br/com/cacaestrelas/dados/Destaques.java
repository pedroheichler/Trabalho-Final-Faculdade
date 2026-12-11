package br.com.cacaestrelas.dados;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Descobre quais partidas de uma lista recebem medalha (as três maiores pontuações).
 *
 * <p>Critério: maior pontuação primeiro; em caso de empate, quem fez a pontuação antes
 * fica na frente. Partidas com 0 pontos não recebem medalha.</p>
 */
public final class Destaques {

    public static final int SEM_MEDALHA = 0;
    public static final int OURO = 1;
    public static final int PRATA = 2;
    public static final int BRONZE = 3;

    private Destaques() {
    }

    /**
     * @return um vetor do mesmo tamanho da lista: na posição i, a medalha da partida i
     * ({@link #OURO}, {@link #PRATA}, {@link #BRONZE} ou {@link #SEM_MEDALHA}).
     */
    public static int[] calcularMedalhas(List<Partida> partidas) {
        int[] medalhas = new int[partidas.size()];
        List<Integer> indices = new ArrayList<>();
        for (int i = 0; i < partidas.size(); i++) {
            indices.add(i);
        }
        Collections.sort(indices, (a, b) -> {
            Partida pa = partidas.get(a);
            Partida pb = partidas.get(b);
            int porPontos = Integer.compare(pb.getPontuacao(), pa.getPontuacao());
            if (porPontos != 0) {
                return porPontos;
            }
            int porData = Long.compare(instante(pa.getData()), instante(pb.getData()));
            if (porData != 0) {
                return porData;
            }
            return Integer.compare(a, b);
        });
        for (int posicao = 0; posicao < Math.min(3, indices.size()); posicao++) {
            int indice = indices.get(posicao);
            if (partidas.get(indice).getPontuacao() > 0) {
                medalhas[indice] = posicao + 1;
            }
        }
        return medalhas;
    }

    private static long instante(String iso) {
        if (iso == null) {
            return Long.MAX_VALUE;
        }
        try {
            return OffsetDateTime.parse(iso.trim()).toInstant().toEpochMilli();
        } catch (DateTimeParseException e) {
            return Long.MAX_VALUE;
        }
    }
}
