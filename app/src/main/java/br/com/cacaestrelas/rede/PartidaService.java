package br.com.cacaestrelas.rede;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import br.com.cacaestrelas.R;
import br.com.cacaestrelas.dados.Partida;
import br.com.cacaestrelas.dados.Preferencias;

/**
 * Consumo do WebService de partidas (troca de dados em JSON).
 *
 * <table>
 *     <tr><td>POST</td><td>/api/partidas</td><td>registra uma partida</td></tr>
 *     <tr><td>GET</td><td>/api/partidas?ordem=recentes&amp;limite=10</td><td>últimas partidas</td></tr>
 *     <tr><td>GET</td><td>/api/partidas?ordem=pontuacao&amp;limite=10</td><td>maiores pontuações</td></tr>
 *     <tr><td>GET</td><td>/api/status</td><td>verifica se o servidor está no ar</td></tr>
 * </table>
 *
 * <p>As chamadas de rede rodam numa thread de fundo (o Android proíbe rede na thread principal)
 * e o resultado volta para a thread principal pelo {@link Callback}, pronto para atualizar a tela.</p>
 */
public class PartidaService {

    /** Resultado assíncrono de uma chamada; os dois métodos são chamados na thread principal. */
    public interface Callback<T> {
        void aoSucesso(T resultado);

        void aoFalhar(ErroServico erro);
    }

    /** Ordenação pedida ao servidor no GET de partidas. */
    public enum Ordem {
        RECENTES("recentes"),
        MELHORES("pontuacao");

        final String parametro;

        Ordem(String parametro) {
            this.parametro = parametro;
        }
    }

    /** Trabalho que roda fora da thread principal e pode falhar com {@link ErroServico}. */
    interface Tarefa<T> {
        T executar() throws ErroServico;
    }

    private interface ChamadaHttp {
        ClienteHttp.Resposta executar() throws IOException;
    }

    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(3);
    private static final Handler THREAD_PRINCIPAL = new Handler(Looper.getMainLooper());

    private final Context context;
    private final String urlBase;

    /** Usa o endereço do servidor salvo nas preferências. */
    public PartidaService(Context context) {
        this(context, new Preferencias(context).getUrlServidor());
    }

    /** Usa um endereço específico (ex.: para testar um endereço antes de salvá-lo). */
    public PartidaService(Context context, String urlBase) {
        this.context = context.getApplicationContext();
        this.urlBase = Preferencias.normalizarUrl(urlBase);
    }

    public String getUrlBase() {
        return urlBase;
    }

    // ------------------------------------------------------------------ operações do WebService

    /** POST /api/partidas — registra a partida no servidor e devolve o registro criado. */
    public void registrarPartida(Partida partida, Callback<Partida> callback) {
        emSegundoPlano(() -> registrarPartidaAgora(partida), callback);
    }

    /** Versão bloqueante do POST, para quem já está numa thread de fundo. */
    Partida registrarPartidaAgora(Partida partida) throws ErroServico {
        String corpo = partida.paraJson().toString();
        ClienteHttp.Resposta resposta = chamar(() -> ClienteHttp.post(urlBase + "/api/partidas", corpo));
        // 201 = criada agora; 200 = o servidor já tinha esta partida (mesmo id), nada foi duplicado.
        if (resposta.codigo != 201 && resposta.codigo != 200) {
            throw erroHttp(resposta);
        }
        try {
            return Partida.deJson(new JSONObject(resposta.corpo));
        } catch (JSONException e) {
            throw new ErroServico(context.getString(R.string.erro_json), resposta.codigo);
        }
    }

    /** GET /api/partidas — as partidas mais recentes ou as maiores pontuações. */
    public void listarPartidas(Ordem ordem, int limite, Callback<List<Partida>> callback) {
        String url = urlBase + "/api/partidas?ordem=" + ordem.parametro + "&limite=" + limite;
        emSegundoPlano(() -> {
            ClienteHttp.Resposta resposta = chamar(() -> ClienteHttp.get(url));
            if (resposta.codigo != 200) {
                throw erroHttp(resposta);
            }
            try {
                JSONObject json = new JSONObject(resposta.corpo);
                return Partida.listaDeJson(json.getJSONArray("partidas"));
            } catch (JSONException e) {
                throw new ErroServico(context.getString(R.string.erro_json), resposta.codigo);
            }
        }, callback);
    }

    /** GET /api/status — confirma que o servidor responde e devolve quantas partidas ele guarda. */
    public void consultarStatus(Callback<Integer> callback) {
        emSegundoPlano(() -> {
            ClienteHttp.Resposta resposta = chamar(() -> ClienteHttp.get(urlBase + "/api/status"));
            if (resposta.codigo != 200) {
                throw erroHttp(resposta);
            }
            try {
                return new JSONObject(resposta.corpo).getInt("totalPartidas");
            } catch (JSONException e) {
                throw new ErroServico(context.getString(R.string.erro_json), resposta.codigo);
            }
        }, callback);
    }

    // ------------------------------------------------------------------ infraestrutura

    /** Roda a tarefa numa thread de fundo e entrega o resultado na thread principal. */
    static <T> void emSegundoPlano(Tarefa<T> tarefa, Callback<T> callback) {
        EXECUTOR.execute(() -> {
            try {
                T resultado = tarefa.executar();
                THREAD_PRINCIPAL.post(() -> callback.aoSucesso(resultado));
            } catch (ErroServico erro) {
                THREAD_PRINCIPAL.post(() -> callback.aoFalhar(erro));
            } catch (RuntimeException inesperado) {
                ErroServico erro = new ErroServico(String.valueOf(inesperado.getMessage()), ErroServico.SEM_RESPOSTA);
                THREAD_PRINCIPAL.post(() -> callback.aoFalhar(erro));
            }
        });
    }

    /** Executa a chamada HTTP traduzindo falhas de rede em mensagens amigáveis. */
    private ClienteHttp.Resposta chamar(ChamadaHttp chamada) throws ErroServico {
        try {
            return chamada.executar();
        } catch (SocketTimeoutException e) {
            throw new ErroServico(context.getString(R.string.erro_tempo_esgotado), ErroServico.SEM_RESPOSTA);
        } catch (IOException e) {
            throw new ErroServico(context.getString(R.string.erro_conexao), ErroServico.SEM_RESPOSTA);
        }
    }

    /** Monta o erro de uma resposta HTTP fora do esperado, usando a mensagem {"erro": "..."} do servidor se houver. */
    private ErroServico erroHttp(ClienteHttp.Resposta resposta) {
        String mensagem = context.getString(R.string.erro_http, resposta.codigo);
        try {
            String doServidor = new JSONObject(resposta.corpo).optString("erro", "");
            if (!doServidor.isEmpty()) {
                mensagem += " " + doServidor;
            }
        } catch (JSONException ignorada) {
            // corpo não é JSON: fica só o código
        }
        return new ErroServico(mensagem, resposta.codigo);
    }
}
