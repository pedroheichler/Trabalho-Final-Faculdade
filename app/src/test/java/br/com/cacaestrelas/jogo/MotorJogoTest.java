package br.com.cacaestrelas.jogo;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Testes das regras do jogo. O motor não depende do Android, então roda direto na JVM.
 */
public class MotorJogoTest {

    /** Guarda tudo o que o motor avisou, para os testes conferirem. */
    private static class OuvinteGravador implements MotorJogo.Ouvinte {
        final List<String> eventos = new ArrayList<>();
        ResultadoPartida resultado;
        int ultimoGanho;
        boolean ultimoRapido;
        int ultimoNivel;

        @Override public void aoSurgirItem(int celula, TipoItem tipo, long tempoVidaMs) {
            eventos.add("surgiu:" + tipo);
        }
        @Override public void aoAcertar(int celula, TipoItem tipo, int pontosGanhos, boolean toqueRapido, int multiplicador) {
            ultimoGanho = pontosGanhos;
            ultimoRapido = toqueRapido;
            eventos.add("acertou:" + tipo);
        }
        @Override public void aoGanharTempo(int celula, long bonusMs) {
            eventos.add("tempo:" + bonusMs);
        }
        @Override public void aoAtingirMeteoro(int celula, int pontosPerdidos, int vidasRestantes) {
            eventos.add("meteoro:" + pontosPerdidos + ":" + vidasRestantes);
        }
        @Override public void aoExpirarItem(int celula, TipoItem tipo) {
            eventos.add("expirou:" + tipo);
        }
        @Override public void aoSubirNivel(int novoNivel) {
            ultimoNivel = novoNivel;
            eventos.add("nivel:" + novoNivel);
        }
        @Override public void aoTerminar(ResultadoPartida r) {
            resultado = r;
            eventos.add("fim:" + r.getMotivo());
        }
    }

    private OuvinteGravador ouvinte;
    private MotorJogo motor;

    @Before
    public void preparar() {
        ouvinte = new OuvinteGravador();
        motor = new MotorJogo(Dificuldade.NORMAL, new Random(42), ouvinte);
    }

    /** Avança o tempo em passos de 50 ms, como os quadros da tela fariam. */
    private void avancar(long ms) {
        while (ms > 0) {
            long passo = Math.min(50, ms);
            motor.atualizar(passo);
            ms -= passo;
        }
    }

    /** Coloca uma estrela "velha" (sem bônus de toque rápido) na casa indicada. */
    private void colocarEstrelaLenta(int celula) {
        motor.colocarItem(celula, TipoItem.ESTRELA, 5_000, 1_000);
    }

    @Test
    public void partidaComecaZerada() {
        assertEquals(0, motor.getPontos());
        assertEquals(MotorJogo.VIDAS_INICIAIS, motor.getVidas());
        assertEquals(MotorJogo.DURACAO_INICIAL_MS, motor.getTempoRestanteMs());
        assertEquals(1, motor.getMultiplicador());
        assertEquals(1, motor.getNivel());
        assertFalse(motor.isTerminado());
    }

    @Test
    public void primeiroItemSurgeLogoNoInicio() {
        avancar(300);
        assertEquals(1, motor.getQuantidadeItens());
        assertTrue(ouvinte.eventos.get(0).startsWith("surgiu:"));
    }

    @Test
    public void itensSurgemNoIntervaloDaDificuldade() {
        avancar(300); // primeiro item
        long intervalo = Dificuldade.NORMAL.getIntervaloSurgimentoMs();
        avancar(intervalo - 1);
        assertEquals(1, motor.getQuantidadeItens());
        avancar(1);
        assertEquals(2, motor.getQuantidadeItens());
    }

    @Test
    public void tocarEstrelaDaDezPontos() {
        colocarEstrelaLenta(0);
        motor.tocar(0);
        assertEquals(10, motor.getPontos());
        assertEquals(10, ouvinte.ultimoGanho);
        assertFalse(ouvinte.ultimoRapido);
        assertNull(motor.getTipoNaCelula(0));
        assertEquals(1, motor.getAcertos());
    }

    @Test
    public void toqueRapidoGanhaBonus() {
        motor.colocarItem(3, TipoItem.ESTRELA, 5_000, 200);
        motor.tocar(3);
        assertTrue(ouvinte.ultimoRapido);
        assertEquals(10 + MotorJogo.BONUS_TOQUE_RAPIDO, motor.getPontos());
    }

    @Test
    public void estrelaDouradaValeTrintaPontos() {
        motor.colocarItem(5, TipoItem.ESTRELA_DOURADA, 5_000, 1_000);
        motor.tocar(5);
        assertEquals(30, motor.getPontos());
    }

    @Test
    public void comboDeCincoAcertosDobraOsPontos() {
        for (int i = 0; i < 5; i++) {
            colocarEstrelaLenta(i);
            motor.tocar(i);
        }
        assertEquals(50, motor.getPontos());
        assertEquals(2, motor.getMultiplicador());

        colocarEstrelaLenta(9);
        motor.tocar(9);
        assertEquals(20, ouvinte.ultimoGanho);
        assertEquals(70, motor.getPontos());
    }

    @Test
    public void multiplicadorTemLimite() {
        for (int i = 0; i < 40; i++) {
            colocarEstrelaLenta(i % MotorJogo.TOTAL_CELULAS);
            motor.tocar(i % MotorJogo.TOTAL_CELULAS);
        }
        assertEquals(MotorJogo.MULTIPLICADOR_MAXIMO, motor.getMultiplicador());
    }

    @Test
    public void meteoroTiraPontosVidaEZeraCombo() {
        for (int i = 0; i < 6; i++) {
            colocarEstrelaLenta(i);
            motor.tocar(i);
        }
        int antes = motor.getPontos();
        motor.colocarItem(10, TipoItem.METEORO, 5_000, 100);
        motor.tocar(10);

        assertEquals(antes - 15, motor.getPontos());
        assertEquals(MotorJogo.VIDAS_INICIAIS - 1, motor.getVidas());
        assertEquals(1, motor.getMultiplicador());
        assertEquals(1, motor.getErros());
        assertTrue(ouvinte.eventos.contains("meteoro:15:2"));
    }

    @Test
    public void pontuacaoNuncaFicaNegativa() {
        colocarEstrelaLenta(0);
        motor.tocar(0); // 10 pontos
        motor.colocarItem(1, TipoItem.METEORO, 5_000, 100);
        motor.tocar(1);
        assertEquals(0, motor.getPontos());
        assertTrue(ouvinte.eventos.contains("meteoro:10:2"));
    }

    @Test
    public void tresMeteorosEncerramAPartida() {
        for (int i = 0; i < 3; i++) {
            motor.colocarItem(i, TipoItem.METEORO, 5_000, 100);
            motor.tocar(i);
        }
        assertTrue(motor.isTerminado());
        assertEquals(0, motor.getVidas());
        assertNotNull(ouvinte.resultado);
        assertEquals(MotivoFim.SEM_VIDAS, ouvinte.resultado.getMotivo());
        assertEquals(3, ouvinte.resultado.getErros());
    }

    @Test
    public void relogioSomaTresSegundos() {
        avancar(10_000);
        long antes = motor.getTempoRestanteMs();
        motor.colocarItem(7, TipoItem.RELOGIO, 5_000, 100);
        motor.tocar(7);
        assertEquals(antes + MotorJogo.BONUS_RELOGIO_MS, motor.getTempoRestanteMs());
        assertEquals(0, motor.getPontos());
        assertTrue(ouvinte.eventos.contains("tempo:3000"));
    }

    @Test
    public void relogiosSomamNoMaximoTrintaSegundos() {
        for (int i = 0; i < 12; i++) { // 12 relógios valeriam 36 s
            motor.colocarItem(0, TipoItem.RELOGIO, 5_000, 100);
            motor.tocar(0);
        }
        assertEquals(MotorJogo.DURACAO_INICIAL_MS + MotorJogo.BONUS_MAXIMO_MS, motor.getTempoRestanteMs());
        assertTrue(ouvinte.eventos.contains("tempo:0"));
    }

    @Test
    public void partidaNuncaPassaDoTempoMaximo() {
        // Jogador "perfeito": pega todo relógio e toda estrela, nunca toca em meteoro.
        MotorJogo rapido = new MotorJogo(Dificuldade.DIFICIL, new Random(7), ouvinte);
        long limite = MotorJogo.DURACAO_INICIAL_MS + MotorJogo.BONUS_MAXIMO_MS;
        while (!rapido.isTerminado() && rapido.getTempoJogadoMs() <= limite) {
            rapido.atualizar(50);
            for (int i = 0; i < MotorJogo.TOTAL_CELULAS; i++) {
                TipoItem tipo = rapido.getTipoNaCelula(i);
                if (tipo != null && tipo != TipoItem.METEORO) {
                    rapido.tocar(i);
                }
            }
        }
        assertTrue(rapido.isTerminado());
        assertTrue(rapido.getTempoJogadoMs() <= limite);
        assertEquals(MotivoFim.TEMPO_ESGOTADO, ouvinte.resultado.getMotivo());
    }

    @Test
    public void estrelaQueSomeZeraComboEContaComoPerdida() {
        for (int i = 0; i < 5; i++) {
            colocarEstrelaLenta(i);
            motor.tocar(i);
        }
        assertEquals(2, motor.getMultiplicador());

        motor.colocarItem(15, TipoItem.ESTRELA, 1_000, 900);
        motor.atualizar(100);

        assertNull(motor.getTipoNaCelula(15));
        assertEquals(1, motor.getMultiplicador());
        assertEquals(1, motor.getEstrelasPerdidas());
        assertTrue(ouvinte.eventos.contains("expirou:ESTRELA"));
    }

    @Test
    public void meteoroQueSomeNaoPenaliza() {
        colocarEstrelaLenta(0);
        motor.tocar(0);
        motor.colocarItem(15, TipoItem.METEORO, 1_000, 950);
        motor.atualizar(100);
        assertEquals(10, motor.getPontos());
        assertEquals(MotorJogo.VIDAS_INICIAIS, motor.getVidas());
        assertEquals(0, motor.getEstrelasPerdidas());
    }

    @Test
    public void tocarCasaVaziaNaoMudaNada() {
        motor.tocar(4);
        assertEquals(0, motor.getPontos());
        assertEquals(MotorJogo.VIDAS_INICIAIS, motor.getVidas());
        assertTrue(ouvinte.eventos.isEmpty());
    }

    @Test
    public void tocarForaDaGradeEhIgnorado() {
        motor.tocar(-1);
        motor.tocar(MotorJogo.TOTAL_CELULAS);
        assertEquals(0, motor.getPontos());
    }

    @Test
    public void tempoEsgotadoEncerraAPartida() {
        long restante = MotorJogo.DURACAO_INICIAL_MS;
        while (!motor.isTerminado() && restante > 0) {
            motor.atualizar(100);
            restante -= 100;
        }
        assertTrue(motor.isTerminado());
        assertEquals(0, motor.getTempoRestanteMs());
        assertEquals(MotivoFim.TEMPO_ESGOTADO, ouvinte.resultado.getMotivo());
        assertEquals(45, ouvinte.resultado.getDuracaoSegundos());
    }

    @Test
    public void passoMuitoGrandeEhLimitado() {
        // Depois de uma travada do aparelho, um único quadro não pode "comer" a partida inteira.
        motor.atualizar(60_000);
        assertFalse(motor.isTerminado());
        assertEquals(MotorJogo.DURACAO_INICIAL_MS - 250, motor.getTempoRestanteMs());
    }

    @Test
    public void nivelSobeComOsPontosEAceleraOJogo() {
        long intervaloInicial = motor.getIntervaloSurgimentoMs();
        long vidaInicial = motor.getTempoVidaItemMs();
        int celula = 0;
        while (motor.getPontos() < MotorJogo.PONTOS_POR_NIVEL) {
            colocarEstrelaLenta(celula);
            motor.tocar(celula);
            celula = (celula + 1) % MotorJogo.TOTAL_CELULAS;
        }
        assertEquals(2, motor.getNivel());
        assertEquals(2, ouvinte.ultimoNivel);
        assertTrue(motor.getIntervaloSurgimentoMs() < intervaloInicial);
        assertTrue(motor.getTempoVidaItemMs() < vidaInicial);
        assertTrue(motor.getChanceMeteoro() > Dificuldade.NORMAL.getChanceMeteoro());
    }

    @Test
    public void depoisDoFimToquesEAtualizacoesSaoIgnorados() {
        for (int i = 0; i < 3; i++) {
            motor.colocarItem(i, TipoItem.METEORO, 5_000, 100);
            motor.tocar(i);
        }
        int eventosAntes = ouvinte.eventos.size();
        motor.atualizar(1_000);
        motor.tocar(5);
        assertEquals(eventosAntes, ouvinte.eventos.size());
    }

    @Test
    public void resultadoTrazEstatisticas() {
        motor.colocarItem(0, TipoItem.ESTRELA, 5_000, 400);
        motor.tocar(0);
        motor.colocarItem(1, TipoItem.ESTRELA, 5_000, 600);
        motor.tocar(1);
        for (int i = 2; i < 5; i++) {
            motor.colocarItem(i, TipoItem.METEORO, 5_000, 100);
            motor.tocar(i);
        }
        ResultadoPartida r = ouvinte.resultado;
        assertEquals(2, r.getAcertos());
        assertEquals(3, r.getErros());
        assertEquals(2, r.getMaiorCombo());
        assertEquals(500, r.getTempoMedioReacaoMs());
        assertEquals(Dificuldade.NORMAL, r.getDificuldade());
    }

    @Test
    public void dificuldadeDificilEhMaisRapidaQueFacil() {
        assertTrue(Dificuldade.DIFICIL.getIntervaloSurgimentoMs() < Dificuldade.FACIL.getIntervaloSurgimentoMs());
        assertTrue(Dificuldade.DIFICIL.getTempoVidaItemMs() < Dificuldade.FACIL.getTempoVidaItemMs());
        assertTrue(Dificuldade.DIFICIL.getChanceMeteoro() > Dificuldade.FACIL.getChanceMeteoro());
        assertEquals(Dificuldade.NORMAL, Dificuldade.deNome("qualquer"));
        assertEquals(Dificuldade.DIFICIL, Dificuldade.deNome("dificil"));
    }

    @Test
    public void sorteioGeraTodosOsTiposDeItem() {
        // Em várias partidas inteiras (sem toques), todos os tipos devem aparecer em algum momento.
        for (int semente = 0; semente < 5; semente++) {
            MotorJogo partida = new MotorJogo(Dificuldade.NORMAL, new Random(semente), ouvinte);
            while (!partida.isTerminado()) {
                partida.atualizar(50);
            }
        }
        for (TipoItem tipo : TipoItem.values()) {
            assertTrue("Tipo nunca sorteado: " + tipo, ouvinte.eventos.contains("surgiu:" + tipo));
        }
    }
}
