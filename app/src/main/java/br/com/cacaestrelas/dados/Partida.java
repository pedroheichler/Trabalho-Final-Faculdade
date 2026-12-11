package br.com.cacaestrelas.dados;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import br.com.cacaestrelas.jogo.ResultadoPartida;

/**
 * Uma partida registrada no WebService. É o objeto trocado em JSON nas chamadas HTTP.
 *
 * <pre>
 * {
 *   "id": "5f0c3c9e-...",            // gerado no celular: evita registro duplicado
 *   "jogador": "Pedro",
 *   "data": "2026-12-11T14:30:00-03:00",
 *   "pontuacao": 350,
 *   "duracaoSegundos": 45,
 *   "novoRecorde": true,
 *   "dificuldade": "NORMAL",
 *   "acertos": 30,
 *   "erros": 2
 * }
 * </pre>
 */
public class Partida {

    public static final String CAMPO_ID = "id";
    public static final String CAMPO_JOGADOR = "jogador";
    public static final String CAMPO_DATA = "data";
    public static final String CAMPO_PONTUACAO = "pontuacao";
    public static final String CAMPO_DURACAO = "duracaoSegundos";
    public static final String CAMPO_NOVO_RECORDE = "novoRecorde";
    public static final String CAMPO_DIFICULDADE = "dificuldade";
    public static final String CAMPO_ACERTOS = "acertos";
    public static final String CAMPO_ERROS = "erros";

    private final String id;
    private final String jogador;
    private final String data;
    private final int pontuacao;
    private final int duracaoSegundos;
    private final boolean novoRecorde;
    private final String dificuldade;
    private final int acertos;
    private final int erros;

    public Partida(String id, String jogador, String data, int pontuacao, int duracaoSegundos,
                   boolean novoRecorde, String dificuldade, int acertos, int erros) {
        this.id = id;
        this.jogador = jogador;
        this.data = data;
        this.pontuacao = pontuacao;
        this.duracaoSegundos = duracaoSegundos;
        this.novoRecorde = novoRecorde;
        this.dificuldade = dificuldade;
        this.acertos = acertos;
        this.erros = erros;
    }

    /** Monta a partida que será enviada ao servidor a partir do resultado do jogo. */
    public static Partida criar(String jogador, ResultadoPartida resultado, boolean novoRecorde, String dataIso) {
        return new Partida(
                UUID.randomUUID().toString(),
                jogador,
                dataIso,
                resultado.getPontos(),
                resultado.getDuracaoSegundos(),
                novoRecorde,
                resultado.getDificuldade().name(),
                resultado.getAcertos(),
                resultado.getErros());
    }

    // ------------------------------------------------------------------ JSON

    public JSONObject paraJson() {
        try {
            JSONObject json = new JSONObject();
            json.put(CAMPO_ID, id);
            json.put(CAMPO_JOGADOR, jogador);
            json.put(CAMPO_DATA, data);
            json.put(CAMPO_PONTUACAO, pontuacao);
            json.put(CAMPO_DURACAO, duracaoSegundos);
            json.put(CAMPO_NOVO_RECORDE, novoRecorde);
            json.put(CAMPO_DIFICULDADE, dificuldade);
            json.put(CAMPO_ACERTOS, acertos);
            json.put(CAMPO_ERROS, erros);
            return json;
        } catch (JSONException e) {
            // Só acontece com números inválidos (NaN/infinito), o que não existe aqui.
            throw new IllegalStateException("Falha ao montar o JSON da partida", e);
        }
    }

    /** Lê uma partida do JSON do servidor. Campos opcionais ausentes recebem valores padrão. */
    public static Partida deJson(JSONObject json) throws JSONException {
        if (!json.has(CAMPO_JOGADOR) || !json.has(CAMPO_PONTUACAO)) {
            throw new JSONException("Partida sem os campos obrigatórios 'jogador' e 'pontuacao'");
        }
        return new Partida(
                json.optString(CAMPO_ID, ""),
                json.getString(CAMPO_JOGADOR),
                json.optString(CAMPO_DATA, ""),
                json.getInt(CAMPO_PONTUACAO),
                json.optInt(CAMPO_DURACAO, 0),
                json.optBoolean(CAMPO_NOVO_RECORDE, false),
                json.optString(CAMPO_DIFICULDADE, "NORMAL"),
                json.optInt(CAMPO_ACERTOS, 0),
                json.optInt(CAMPO_ERROS, 0));
    }

    public static List<Partida> listaDeJson(JSONArray array) throws JSONException {
        List<Partida> partidas = new ArrayList<>(array.length());
        for (int i = 0; i < array.length(); i++) {
            partidas.add(deJson(array.getJSONObject(i)));
        }
        return partidas;
    }

    public static JSONArray listaParaJson(List<Partida> partidas) {
        JSONArray array = new JSONArray();
        for (Partida p : partidas) {
            array.put(p.paraJson());
        }
        return array;
    }

    // ------------------------------------------------------------------ getters

    public String getId() {
        return id;
    }

    public String getJogador() {
        return jogador;
    }

    public String getData() {
        return data;
    }

    public int getPontuacao() {
        return pontuacao;
    }

    public int getDuracaoSegundos() {
        return duracaoSegundos;
    }

    public boolean isNovoRecorde() {
        return novoRecorde;
    }

    public String getDificuldade() {
        return dificuldade;
    }

    public int getAcertos() {
        return acertos;
    }

    public int getErros() {
        return erros;
    }
}
