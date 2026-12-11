package br.com.cacaestrelas.rede;

import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import br.com.cacaestrelas.util.JsonBonito;

/**
 * Executa requisições HTTP com {@link HttpURLConnection} (biblioteca padrão do Java/Android).
 *
 * <p>Toda chamada é registrada no Logcat com a tag {@value #TAG} (método, URL, código,
 * tempo e o JSON enviado/recebido, formatado) e no {@link MonitorHttp}, visível dentro do app.
 * Os métodos aqui são bloqueantes: quem chama ({@link PartidaService}) já está numa thread
 * de fundo, nunca na thread principal.</p>
 */
final class ClienteHttp {

    /** Filtre o Logcat por esta tag para ver todas as chamadas ao WebService. */
    static final String TAG = "CacaEstrelasHTTP";

    private static final int TEMPO_CONEXAO_MS = 5_000;
    private static final int TEMPO_LEITURA_MS = 8_000;

    /** Código HTTP e corpo de uma resposta. */
    static final class Resposta {
        final int codigo;
        final String corpo;

        Resposta(int codigo, String corpo) {
            this.codigo = codigo;
            this.corpo = corpo;
        }
    }

    private ClienteHttp() {
    }

    static Resposta get(String url) throws IOException {
        return executar("GET", url, null);
    }

    static Resposta post(String url, String corpoJson) throws IOException {
        return executar("POST", url, corpoJson);
    }

    private static Resposta executar(String metodo, String url, String corpoJson) throws IOException {
        long inicio = System.currentTimeMillis();
        Log.d(TAG, "--> " + metodo + " " + url
                + (corpoJson == null ? "" : "\n" + JsonBonito.formatar(corpoJson)));

        HttpURLConnection conexao = null;
        try {
            conexao = (HttpURLConnection) new URL(url).openConnection();
            conexao.setRequestMethod(metodo);
            conexao.setConnectTimeout(TEMPO_CONEXAO_MS);
            conexao.setReadTimeout(TEMPO_LEITURA_MS);
            conexao.setRequestProperty("Accept", "application/json");
            // Uma conexão nova por chamada. Reaproveitar a conexão da chamada anterior fazia o POST do
            // fim da partida falhar ("unexpected end of stream") quando ela tinha ficado parada durante
            // a partida e o servidor ou um proxy já a tinha fechado. O GET é repetido sozinho pelo
            // Android nesse caso; o POST não.
            conexao.setRequestProperty("Connection", "close");

            if (corpoJson != null) {
                byte[] bytes = corpoJson.getBytes(StandardCharsets.UTF_8);
                conexao.setDoOutput(true);
                conexao.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                conexao.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream saida = conexao.getOutputStream()) {
                    saida.write(bytes);
                }
            }

            int codigo = conexao.getResponseCode();
            InputStream entrada = codigo >= 400 ? conexao.getErrorStream() : conexao.getInputStream();
            String corpo = entrada == null ? "" : lerTudo(entrada);
            long duracao = System.currentTimeMillis() - inicio;

            Log.d(TAG, "<-- " + codigo + " " + metodo + " " + url + " (" + duracao + " ms)\n" + JsonBonito.formatar(corpo));
            MonitorHttp.registrar(new RegistroHttp(inicio, metodo, url, corpoJson, codigo, corpo, null, duracao));
            return new Resposta(codigo, corpo);

        } catch (IOException e) {
            long duracao = System.currentTimeMillis() - inicio;
            String descricao = e.getClass().getSimpleName() + ": " + e.getMessage();
            Log.w(TAG, "<-- FALHA " + metodo + " " + url + " (" + duracao + " ms): " + descricao);
            MonitorHttp.registrar(new RegistroHttp(inicio, metodo, url, corpoJson, -1, null, descricao, duracao));
            throw e;
        } finally {
            if (conexao != null) {
                conexao.disconnect();
            }
        }
    }

    private static String lerTudo(InputStream entrada) throws IOException {
        try (InputStream in = entrada; ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
            byte[] bloco = new byte[4096];
            int lidos;
            while ((lidos = in.read(bloco)) != -1) {
                buffer.write(bloco, 0, lidos);
            }
            return buffer.toString(StandardCharsets.UTF_8.name());
        }
    }
}
