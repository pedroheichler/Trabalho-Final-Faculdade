package br.com.cacaestrelas.dados;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

import br.com.cacaestrelas.BuildConfig;
import br.com.cacaestrelas.jogo.Dificuldade;

/**
 * Persistência local com SharedPreferences.
 *
 * <p>Guarda o recorde (e quando foi feito), o apelido, a dificuldade escolhida, o endereço do
 * WebService, a preferência de som e a fila de partidas que ainda não foram enviadas ao servidor.
 * Os dados ficam no arquivo {@code caca_estrelas_prefs.xml} e continuam lá depois que o app é fechado.</p>
 */
public class Preferencias {

    private static final String ARQUIVO = "caca_estrelas_prefs";

    private static final String CHAVE_RECORDE = "recorde";
    private static final String CHAVE_RECORDE_DATA = "recorde_data";
    private static final String CHAVE_APELIDO = "apelido";
    private static final String CHAVE_DIFICULDADE = "dificuldade";
    private static final String CHAVE_URL_SERVIDOR = "url_servidor";
    private static final String CHAVE_SOM = "som_ativo";
    private static final String CHAVE_PENDENTES = "partidas_pendentes";

    /** A fila de pendentes é lida e regravada por mais de uma thread: este lock evita perder itens. */
    private static final Object TRAVA_PENDENTES = new Object();

    private final SharedPreferences prefs;

    public Preferencias(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE);
    }

    // ------------------------------------------------------------------ recorde

    public int getRecorde() {
        return prefs.getInt(CHAVE_RECORDE, 0);
    }

    /** Data ISO-8601 em que o recorde foi feito, ou {@code null} se ainda não há recorde. */
    public String getDataRecorde() {
        return prefs.getString(CHAVE_RECORDE_DATA, null);
    }

    /**
     * Salva a pontuação como novo recorde se ela for maior que o atual.
     *
     * @return {@code true} se a pontuação virou o novo recorde.
     */
    @SuppressLint("ApplySharedPref") // commit() de propósito: o recorde precisa estar gravado antes de seguir
    public boolean atualizarRecordeSeMaior(int pontos, String dataIso) {
        if (pontos <= getRecorde()) {
            return false;
        }
        // commit() grava na hora: o recorde não se perde mesmo se o app for fechado em seguida.
        prefs.edit()
                .putInt(CHAVE_RECORDE, pontos)
                .putString(CHAVE_RECORDE_DATA, dataIso)
                .commit();
        return true;
    }

    // ------------------------------------------------------------------ jogador e opções

    public String getApelido() {
        return prefs.getString(CHAVE_APELIDO, "");
    }

    public void setApelido(String apelido) {
        prefs.edit().putString(CHAVE_APELIDO, apelido.trim()).apply();
    }

    public Dificuldade getDificuldade() {
        return Dificuldade.deNome(prefs.getString(CHAVE_DIFICULDADE, Dificuldade.NORMAL.name()));
    }

    public void setDificuldade(Dificuldade dificuldade) {
        prefs.edit().putString(CHAVE_DIFICULDADE, dificuldade.name()).apply();
    }

    public boolean isSomAtivo() {
        return prefs.getBoolean(CHAVE_SOM, true);
    }

    public void setSomAtivo(boolean ativo) {
        prefs.edit().putBoolean(CHAVE_SOM, ativo).apply();
    }

    public String getUrlServidor() {
        return prefs.getString(CHAVE_URL_SERVIDOR, BuildConfig.URL_SERVIDOR_PADRAO);
    }

    public void setUrlServidor(String url) {
        prefs.edit().putString(CHAVE_URL_SERVIDOR, normalizarUrl(url)).apply();
    }

    /** Remove espaços e barras finais: "http://10.0.2.2:8080/" vira "http://10.0.2.2:8080". */
    public static String normalizarUrl(String url) {
        String limpa = url == null ? "" : url.trim();
        while (limpa.endsWith("/")) {
            limpa = limpa.substring(0, limpa.length() - 1);
        }
        return limpa;
    }

    public static boolean isUrlValida(String url) {
        String limpa = normalizarUrl(url).toLowerCase(Locale.ROOT);
        return (limpa.startsWith("http://") || limpa.startsWith("https://")) && limpa.length() > "http://".length() + 2;
    }

    // ------------------------------------------------------------------ fila de partidas não enviadas

    /** Partidas que terminaram sem conexão com o servidor e ainda precisam ser enviadas. */
    public List<Partida> getPendentes() {
        synchronized (TRAVA_PENDENTES) {
            String json = prefs.getString(CHAVE_PENDENTES, "[]");
            try {
                return Partida.listaDeJson(new JSONArray(json));
            } catch (JSONException e) {
                return new ArrayList<>();
            }
        }
    }

    public int contarPendentes() {
        return getPendentes().size();
    }

    public void adicionarPendente(Partida partida) {
        synchronized (TRAVA_PENDENTES) {
            List<Partida> pendentes = getPendentes();
            pendentes.add(partida);
            salvarPendentes(pendentes);
        }
    }

    public void removerPendente(String id) {
        synchronized (TRAVA_PENDENTES) {
            List<Partida> pendentes = getPendentes();
            Iterator<Partida> it = pendentes.iterator();
            while (it.hasNext()) {
                if (it.next().getId().equals(id)) {
                    it.remove();
                }
            }
            salvarPendentes(pendentes);
        }
    }

    @SuppressLint("ApplySharedPref") // commit() de propósito: a fila não pode se perder se o app fechar logo depois
    private void salvarPendentes(List<Partida> pendentes) {
        prefs.edit().putString(CHAVE_PENDENTES, Partida.listaParaJson(pendentes).toString()).commit();
    }
}
