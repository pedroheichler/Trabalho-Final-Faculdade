package br.com.cacaestrelas.jogo;

import java.util.Random;

/**
 * Regras do Caça-Estrelas, em Java puro (sem nenhuma classe do Android).
 *
 * <p>A tela do jogo chama {@link #atualizar(long)} a cada quadro, informando quantos
 * milissegundos se passaram, e {@link #tocar(int)} quando o jogador toca uma casa da grade.
 * O motor decide o que acontece e avisa a tela pelo {@link Ouvinte}, que cuida só da parte
 * visual (animações, sons e placar). Separar as regras da interface permite testá-las com JUnit.</p>
 *
 * <p>Resumo das regras:</p>
 * <ul>
 *     <li>A partida dura 45 s; relógios tocados somam +3 s (no máximo +30 s por partida).</li>
 *     <li>Estrela = 10 pts, estrela dourada = 30 pts; tocar em até 0,5 s dá +5 de bônus.</li>
 *     <li>A cada 5 acertos seguidos o multiplicador sobe (x2, x3, até x4).</li>
 *     <li>Meteoro tocado: -15 pts, -1 vida e o combo volta a x1. Sem vidas, a partida acaba.</li>
 *     <li>Estrela que some sem ser tocada também zera o combo.</li>
 *     <li>A cada 150 pontos o nível sobe: itens surgem mais rápido, somem mais cedo e há mais meteoros.</li>
 * </ul>
 */
public final class MotorJogo {

    public static final int COLUNAS = 4;
    public static final int LINHAS = 4;
    public static final int TOTAL_CELULAS = COLUNAS * LINHAS;

    public static final long DURACAO_INICIAL_MS = 45_000L;
    public static final int VIDAS_INICIAIS = 3;
    public static final long BONUS_RELOGIO_MS = 3_000L;
    /** Os relógios somam no máximo 30 s por partida, então nenhuma partida passa de 75 s. */
    public static final long BONUS_MAXIMO_MS = 30_000L;
    public static final long LIMITE_TOQUE_RAPIDO_MS = 500L;
    public static final int BONUS_TOQUE_RAPIDO = 5;
    public static final int ACERTOS_POR_MULTIPLICADOR = 5;
    public static final int MULTIPLICADOR_MAXIMO = 4;
    public static final int PONTOS_POR_NIVEL = 150;
    public static final int NIVEL_MAXIMO = 6;

    static final double CHANCE_ESTRELA_DOURADA = 0.08;
    static final double CHANCE_RELOGIO = 0.05;
    /** A cada nível, intervalos e tempo de vida dos itens ficam 12% menores. */
    private static final double ACELERACAO_POR_NIVEL = 0.88;
    private static final double METEOROS_EXTRA_POR_NIVEL = 0.03;
    private static final double CHANCE_METEORO_MAXIMA = 0.45;
    /** Maior passo aceito por quadro: evita que uma travada do aparelho "pule" metade da partida. */
    private static final long MAIOR_PASSO_MS = 250L;
    /** O primeiro item aparece 300 ms após o início, sem esperar o intervalo inteiro. */
    private static final long ATRASO_PRIMEIRO_ITEM_MS = 300L;

    /** Recebe os acontecimentos da partida (todos chamados na mesma thread que chamou o motor). */
    public interface Ouvinte {
        void aoSurgirItem(int celula, TipoItem tipo, long tempoVidaMs);

        void aoAcertar(int celula, TipoItem tipo, int pontosGanhos, boolean toqueRapido, int multiplicador);

        void aoGanharTempo(int celula, long bonusMs);

        void aoAtingirMeteoro(int celula, int pontosPerdidos, int vidasRestantes);

        void aoExpirarItem(int celula, TipoItem tipo);

        void aoSubirNivel(int novoNivel);

        void aoTerminar(ResultadoPartida resultado);
    }

    /** Um item ocupando uma casa da grade. */
    private static final class Item {
        final TipoItem tipo;
        final long tempoVidaMs;
        long idadeMs;

        Item(TipoItem tipo, long tempoVidaMs, long idadeMs) {
            this.tipo = tipo;
            this.tempoVidaMs = tempoVidaMs;
            this.idadeMs = idadeMs;
        }
    }

    private final Dificuldade dificuldade;
    private final Random aleatorio;
    private final Ouvinte ouvinte;
    private final Item[] celulas = new Item[TOTAL_CELULAS];

    private int pontos;
    private int vidas = VIDAS_INICIAIS;
    private long tempoRestanteMs = DURACAO_INICIAL_MS;
    private long bonusGanhoMs;
    private long tempoJogadoMs;
    private long acumuladorSurgimentoMs;
    private int nivel = 1;

    private int acertosSeguidos;
    private int maiorCombo;
    private int acertos;
    private int erros;
    private int estrelasPerdidas;
    private long somaReacaoMs;
    private int estrelasTocadas;
    private boolean terminado;

    public MotorJogo(Dificuldade dificuldade, Random aleatorio, Ouvinte ouvinte) {
        if (dificuldade == null || aleatorio == null || ouvinte == null) {
            throw new IllegalArgumentException("Dificuldade, gerador aleatório e ouvinte são obrigatórios");
        }
        this.dificuldade = dificuldade;
        this.aleatorio = aleatorio;
        this.ouvinte = ouvinte;
        this.acumuladorSurgimentoMs = Math.max(0, getIntervaloSurgimentoMs() - ATRASO_PRIMEIRO_ITEM_MS);
    }

    // ------------------------------------------------------------------ ações

    /** Avança o relógio da partida em {@code deltaMs} milissegundos. */
    public void atualizar(long deltaMs) {
        if (terminado || deltaMs <= 0) {
            return;
        }
        long passo = Math.min(Math.min(deltaMs, MAIOR_PASSO_MS), tempoRestanteMs);
        tempoRestanteMs -= passo;
        tempoJogadoMs += passo;

        envelhecerItens(passo);

        if (tempoRestanteMs <= 0) {
            tempoRestanteMs = 0;
            terminar(MotivoFim.TEMPO_ESGOTADO);
            return;
        }

        acumuladorSurgimentoMs += passo;
        long intervalo = getIntervaloSurgimentoMs();
        while (acumuladorSurgimentoMs >= intervalo) {
            acumuladorSurgimentoMs -= intervalo;
            surgirItem();
        }
    }

    /** O jogador tocou na casa {@code celula} (0 a 15, da esquerda para a direita, de cima para baixo). */
    public void tocar(int celula) {
        if (terminado || celula < 0 || celula >= TOTAL_CELULAS) {
            return;
        }
        Item item = celulas[celula];
        if (item == null) {
            return; // casa vazia: sem efeito nem penalidade
        }
        celulas[celula] = null;

        switch (item.tipo) {
            case ESTRELA:
            case ESTRELA_DOURADA:
                acertarEstrela(celula, item);
                break;
            case RELOGIO:
                long bonus = Math.min(BONUS_RELOGIO_MS, BONUS_MAXIMO_MS - bonusGanhoMs);
                tempoRestanteMs += bonus;
                bonusGanhoMs += bonus;
                registrarAcerto();
                ouvinte.aoGanharTempo(celula, bonus);
                break;
            case METEORO:
                atingirMeteoro(celula);
                break;
        }
    }

    // ------------------------------------------------------------------ regras internas

    private void envelhecerItens(long passo) {
        for (int i = 0; i < TOTAL_CELULAS; i++) {
            Item item = celulas[i];
            if (item == null) {
                continue;
            }
            item.idadeMs += passo;
            if (item.idadeMs >= item.tempoVidaMs) {
                celulas[i] = null;
                if (item.tipo.isEstrela()) {
                    estrelasPerdidas++;
                    acertosSeguidos = 0;
                }
                ouvinte.aoExpirarItem(i, item.tipo);
            }
        }
    }

    private void surgirItem() {
        int livres = 0;
        for (Item item : celulas) {
            if (item == null) {
                livres++;
            }
        }
        if (livres == 0) {
            return;
        }
        int sorteada = aleatorio.nextInt(livres);
        for (int i = 0; i < TOTAL_CELULAS; i++) {
            if (celulas[i] != null) {
                continue;
            }
            if (sorteada == 0) {
                TipoItem tipo = sortearTipo();
                long vida = getTempoVidaItemMs();
                celulas[i] = new Item(tipo, vida, 0);
                ouvinte.aoSurgirItem(i, tipo, vida);
                return;
            }
            sorteada--;
        }
    }

    private TipoItem sortearTipo() {
        double sorteio = aleatorio.nextDouble();
        double chanceMeteoro = getChanceMeteoro();
        if (sorteio < chanceMeteoro) {
            return TipoItem.METEORO;
        }
        sorteio -= chanceMeteoro;
        if (sorteio < CHANCE_ESTRELA_DOURADA) {
            return TipoItem.ESTRELA_DOURADA;
        }
        sorteio -= CHANCE_ESTRELA_DOURADA;
        if (sorteio < CHANCE_RELOGIO && podeSurgirRelogio()) {
            return TipoItem.RELOGIO;
        }
        return TipoItem.ESTRELA;
    }

    /** Só surge relógio enquanto houver bônus a conceder (contando os relógios já na grade). */
    private boolean podeSurgirRelogio() {
        long prometido = bonusGanhoMs;
        for (Item item : celulas) {
            if (item != null && item.tipo == TipoItem.RELOGIO) {
                prometido += BONUS_RELOGIO_MS;
            }
        }
        return prometido + BONUS_RELOGIO_MS <= BONUS_MAXIMO_MS;
    }

    private void acertarEstrela(int celula, Item item) {
        int multiplicador = getMultiplicador();
        boolean rapido = item.idadeMs <= LIMITE_TOQUE_RAPIDO_MS;
        int ganho = (item.tipo.getPontosBase() + (rapido ? BONUS_TOQUE_RAPIDO : 0)) * multiplicador;
        pontos += ganho;
        somaReacaoMs += item.idadeMs;
        estrelasTocadas++;
        registrarAcerto();
        ouvinte.aoAcertar(celula, item.tipo, ganho, rapido, multiplicador);
        verificarNivel();
    }

    private void registrarAcerto() {
        acertos++;
        acertosSeguidos++;
        maiorCombo = Math.max(maiorCombo, acertosSeguidos);
    }

    private void atingirMeteoro(int celula) {
        int perda = Math.min(-TipoItem.METEORO.getPontosBase(), pontos);
        pontos -= perda;
        vidas--;
        erros++;
        acertosSeguidos = 0;
        ouvinte.aoAtingirMeteoro(celula, perda, vidas);
        if (vidas <= 0) {
            vidas = 0;
            terminar(MotivoFim.SEM_VIDAS);
        }
    }

    private void verificarNivel() {
        int calculado = Math.min(NIVEL_MAXIMO, 1 + pontos / PONTOS_POR_NIVEL);
        if (calculado > nivel) {
            nivel = calculado;
            ouvinte.aoSubirNivel(nivel);
        }
    }

    private void terminar(MotivoFim motivo) {
        terminado = true;
        for (int i = 0; i < TOTAL_CELULAS; i++) {
            celulas[i] = null;
        }
        long reacaoMedia = estrelasTocadas == 0 ? 0 : somaReacaoMs / estrelasTocadas;
        ResultadoPartida resultado = new ResultadoPartida(pontos, tempoJogadoMs, acertos, erros,
                estrelasPerdidas, nivel, maiorCombo, reacaoMedia, motivo, dificuldade);
        ouvinte.aoTerminar(resultado);
    }

    // ------------------------------------------------------------------ consultas

    public int getPontos() {
        return pontos;
    }

    public int getVidas() {
        return vidas;
    }

    public long getTempoRestanteMs() {
        return tempoRestanteMs;
    }

    public long getTempoJogadoMs() {
        return tempoJogadoMs;
    }

    public int getNivel() {
        return nivel;
    }

    public int getAcertos() {
        return acertos;
    }

    public int getErros() {
        return erros;
    }

    public int getEstrelasPerdidas() {
        return estrelasPerdidas;
    }

    public boolean isTerminado() {
        return terminado;
    }

    public Dificuldade getDificuldade() {
        return dificuldade;
    }

    /** Multiplicador que valerá no próximo acerto: x1, x2, x3 ou x4. */
    public int getMultiplicador() {
        return Math.min(MULTIPLICADOR_MAXIMO, 1 + acertosSeguidos / ACERTOS_POR_MULTIPLICADOR);
    }

    public long getIntervaloSurgimentoMs() {
        return Math.round(dificuldade.getIntervaloSurgimentoMs() * fatorNivel());
    }

    public long getTempoVidaItemMs() {
        return Math.round(dificuldade.getTempoVidaItemMs() * fatorNivel());
    }

    public double getChanceMeteoro() {
        return Math.min(CHANCE_METEORO_MAXIMA,
                dificuldade.getChanceMeteoro() + METEOROS_EXTRA_POR_NIVEL * (nivel - 1));
    }

    private double fatorNivel() {
        return Math.pow(ACELERACAO_POR_NIVEL, nivel - 1);
    }

    /** Tipo do item na casa, ou {@code null} se ela estiver vazia. */
    public TipoItem getTipoNaCelula(int celula) {
        Item item = celulas[celula];
        return item == null ? null : item.tipo;
    }

    /** Fração (1 = acabou de surgir, 0 = vai sumir) do tempo de vida que resta ao item da casa; -1 se vazia. */
    public float getFracaoVidaRestante(int celula) {
        Item item = celulas[celula];
        if (item == null) {
            return -1f;
        }
        return Math.max(0f, 1f - (float) item.idadeMs / item.tempoVidaMs);
    }

    public int getQuantidadeItens() {
        int total = 0;
        for (Item item : celulas) {
            if (item != null) {
                total++;
            }
        }
        return total;
    }

    /** Usado só nos testes: coloca um item específico numa casa, com a idade desejada. */
    void colocarItem(int celula, TipoItem tipo, long tempoVidaMs, long idadeMs) {
        celulas[celula] = new Item(tipo, tempoVidaMs, idadeMs);
    }
}
