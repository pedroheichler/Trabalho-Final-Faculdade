package br.com.cacaestrelas.util;

import org.junit.Test;

import java.time.ZoneId;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class FormatadoresTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    @Test
    public void formataDataParaExibicao() {
        assertEquals("11/12/2026 14:30", Formatadores.dataParaExibicao("2026-12-11T14:30:00-03:00", SAO_PAULO));
    }

    @Test
    public void converteFusoHorario() {
        assertEquals("11/12/2026 14:30", Formatadores.dataParaExibicao("2026-12-11T17:30:00Z", SAO_PAULO));
    }

    @Test
    public void dataInvalidaVoltaComoVeio() {
        assertEquals("ontem", Formatadores.dataParaExibicao("ontem", SAO_PAULO));
        assertEquals("—", Formatadores.dataParaExibicao(null, SAO_PAULO));
    }

    @Test
    public void dataAtualEstaEmIso8601ComFuso() {
        String agora = Formatadores.dataIsoAgora();
        assertTrue(agora, agora.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}([+-]\\d{2}:\\d{2}|Z)"));
    }

    @Test
    public void formataDuracao() {
        assertEquals("45 s", Formatadores.duracao(45));
        assertEquals("1 min", Formatadores.duracao(60));
        assertEquals("1 min 05 s", Formatadores.duracao(65));
        assertEquals("0 s", Formatadores.duracao(-3));
    }

    @Test
    public void cronometroArredondaParaCima() {
        assertEquals("0:45", Formatadores.cronometro(45_000));
        assertEquals("0:45", Formatadores.cronometro(44_001));
        assertEquals("0:01", Formatadores.cronometro(1));
        assertEquals("0:00", Formatadores.cronometro(0));
        assertEquals("1:03", Formatadores.cronometro(63_000));
    }
}
