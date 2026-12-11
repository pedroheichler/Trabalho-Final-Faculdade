package br.com.cacaestrelas.dados;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import br.com.cacaestrelas.jogo.Dificuldade;
import br.com.cacaestrelas.jogo.MotivoFim;
import br.com.cacaestrelas.jogo.ResultadoPartida;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PartidaTest {

    private Partida exemplo() {
        return new Partida("abc-123", "Pedro", "2026-12-11T14:30:00-03:00",
                350, 45, true, "DIFICIL", 30, 2);
    }

    @Test
    public void geraJsonComTodosOsCamposExigidos() throws JSONException {
        JSONObject json = exemplo().paraJson();
        assertEquals("Pedro", json.getString("jogador"));
        assertEquals("2026-12-11T14:30:00-03:00", json.getString("data"));
        assertEquals(350, json.getInt("pontuacao"));
        assertEquals(45, json.getInt("duracaoSegundos"));
        assertTrue(json.getBoolean("novoRecorde"));
        assertEquals("DIFICIL", json.getString("dificuldade"));
        assertEquals("abc-123", json.getString("id"));
    }

    @Test
    public void idaEVoltaPeloJsonPreservaOsDados() throws JSONException {
        Partida original = exemplo();
        Partida lida = Partida.deJson(new JSONObject(original.paraJson().toString()));
        assertEquals(original.getId(), lida.getId());
        assertEquals(original.getJogador(), lida.getJogador());
        assertEquals(original.getData(), lida.getData());
        assertEquals(original.getPontuacao(), lida.getPontuacao());
        assertEquals(original.getDuracaoSegundos(), lida.getDuracaoSegundos());
        assertEquals(original.isNovoRecorde(), lida.isNovoRecorde());
        assertEquals(original.getDificuldade(), lida.getDificuldade());
        assertEquals(original.getAcertos(), lida.getAcertos());
        assertEquals(original.getErros(), lida.getErros());
    }

    @Test
    public void camposOpcionaisAusentesRecebemPadrao() throws JSONException {
        JSONObject json = new JSONObject("{\"jogador\":\"Ana\",\"pontuacao\":10}");
        Partida p = Partida.deJson(json);
        assertEquals("Ana", p.getJogador());
        assertEquals(10, p.getPontuacao());
        assertEquals(0, p.getDuracaoSegundos());
        assertFalse(p.isNovoRecorde());
        assertEquals("NORMAL", p.getDificuldade());
    }

    @Test(expected = JSONException.class)
    public void jsonSemCamposObrigatoriosEhRejeitado() throws JSONException {
        Partida.deJson(new JSONObject("{\"data\":\"2026-12-11T14:30:00-03:00\"}"));
    }

    @Test
    public void leListaDoServidor() throws JSONException {
        JSONArray array = new JSONArray("[{\"jogador\":\"A\",\"pontuacao\":1},{\"jogador\":\"B\",\"pontuacao\":2}]");
        List<Partida> partidas = Partida.listaDeJson(array);
        assertEquals(2, partidas.size());
        assertEquals("B", partidas.get(1).getJogador());

        JSONArray deVolta = Partida.listaParaJson(partidas);
        assertEquals(2, deVolta.length());
    }

    @Test
    public void criaPartidaAPartirDoResultadoDoJogo() {
        ResultadoPartida resultado = new ResultadoPartida(420, 44_600, 33, 1, 4, 3, 12, 520,
                MotivoFim.TEMPO_ESGOTADO, Dificuldade.FACIL);
        Partida p = Partida.criar("Pedro", resultado, true, "2026-12-11T10:00:00-03:00");
        assertEquals(420, p.getPontuacao());
        assertEquals(45, p.getDuracaoSegundos());
        assertEquals("FACIL", p.getDificuldade());
        assertTrue(p.isNovoRecorde());
        assertEquals(36, p.getId().length()); // UUID
    }

    @Test
    public void medalhasVaoParaAsTresMaioresPontuacoes() {
        List<Partida> lista = Arrays.asList(
                partida("A", 50, "2026-12-11T10:00:00-03:00"),
                partida("B", 300, "2026-12-11T10:01:00-03:00"),
                partida("C", 120, "2026-12-11T10:02:00-03:00"),
                partida("D", 900, "2026-12-11T10:03:00-03:00"),
                partida("E", 10, "2026-12-11T10:04:00-03:00"));
        int[] medalhas = Destaques.calcularMedalhas(lista);
        assertEquals(Destaques.SEM_MEDALHA, medalhas[0]);
        assertEquals(Destaques.PRATA, medalhas[1]);
        assertEquals(Destaques.BRONZE, medalhas[2]);
        assertEquals(Destaques.OURO, medalhas[3]);
        assertEquals(Destaques.SEM_MEDALHA, medalhas[4]);
    }

    @Test
    public void empateFavoreceQuemPontuouPrimeiro() {
        List<Partida> lista = Arrays.asList(
                partida("Depois", 200, "2026-12-11T12:00:00-03:00"),
                partida("Antes", 200, "2026-12-11T09:00:00-03:00"));
        int[] medalhas = Destaques.calcularMedalhas(lista);
        assertEquals(Destaques.PRATA, medalhas[0]);
        assertEquals(Destaques.OURO, medalhas[1]);
    }

    @Test
    public void listaPequenaEPontuacaoZeradaNaoQuebram() {
        assertEquals(0, Destaques.calcularMedalhas(Arrays.<Partida>asList()).length);
        int[] medalhas = Destaques.calcularMedalhas(Arrays.asList(
                partida("A", 0, "2026-12-11T10:00:00-03:00"),
                partida("B", 5, "data-invalida")));
        assertEquals(Destaques.SEM_MEDALHA, medalhas[0]);
        assertEquals(Destaques.OURO, medalhas[1]);
    }

    private static Partida partida(String jogador, int pontos, String data) {
        return new Partida(jogador, jogador, data, pontos, 45, false, "NORMAL", 0, 0);
    }
}
