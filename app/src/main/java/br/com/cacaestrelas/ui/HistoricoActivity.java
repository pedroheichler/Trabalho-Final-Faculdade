package br.com.cacaestrelas.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButtonToggleGroup;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import br.com.cacaestrelas.R;
import br.com.cacaestrelas.dados.Partida;
import br.com.cacaestrelas.dados.Preferencias;
import br.com.cacaestrelas.rede.ErroServico;
import br.com.cacaestrelas.rede.PartidaService;
import br.com.cacaestrelas.rede.SincronizadorPendentes;
import br.com.cacaestrelas.util.Janela;

/**
 * Histórico de Jogadas.
 *
 * <p>Consulta o WebService (GET) e mostra, num RecyclerView, as 10 partidas mais recentes
 * e o Top 10 de pontuações, cada lista numa aba. Informa quando não há registros ou quando
 * a consulta falha. Nada aqui é fixo no código: tudo vem das respostas do servidor.</p>
 */
public class HistoricoActivity extends AppCompatActivity {

    private static final int LIMITE = 10;
    private static final String ESTADO_ABA = "aba";

    private enum Aba { RECENTES, MELHORES }

    /** Situação de cada aba: carregando, com dados, ou com erro. */
    private static final class EstadoAba {
        boolean carregando;
        List<Partida> partidas;
        String erro;
    }

    private final Map<Aba, EstadoAba> estados = new EnumMap<>(Aba.class);
    private Aba abaAtual = Aba.RECENTES;
    private int geracao; // descarta respostas de consultas antigas

    private PartidaService service;
    private PartidaAdapter adapter;
    private String apelidoLocal;

    private SwipeRefreshLayout swipe;
    private RecyclerView lista;
    private TextView txtDescricao;
    private TextView txtErroMensagem;
    private TextView txtErroUrl;
    private View painelCarregando;
    private View painelVazio;
    private View painelErro;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Janela.ativarTelaCheia(this);
        setContentView(R.layout.activity_historico);
        Janela.respeitarBarras(findViewById(R.id.raiz));

        for (Aba aba : Aba.values()) {
            estados.put(aba, new EstadoAba());
        }
        if (savedInstanceState != null) {
            abaAtual = Aba.valueOf(savedInstanceState.getString(ESTADO_ABA, Aba.RECENTES.name()));
        }

        Preferencias prefs = new Preferencias(this);
        apelidoLocal = prefs.getApelido();
        service = new PartidaService(this);

        configurarToolbar();
        ligarViews();
        configurarAbas();
        carregarTudo();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(ESTADO_ABA, abaAtual.name());
    }

    private void configurarToolbar() {
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.menu_historico);
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.menu_atualizar) {
                carregarTudo();
                return true;
            }
            if (item.getItemId() == R.id.menu_http) {
                startActivity(new Intent(this, LogHttpActivity.class));
                return true;
            }
            return false;
        });
    }

    private void ligarViews() {
        swipe = findViewById(R.id.swipe);
        lista = findViewById(R.id.lista);
        txtDescricao = findViewById(R.id.txtDescricao);
        txtErroMensagem = findViewById(R.id.txtErroMensagem);
        txtErroUrl = findViewById(R.id.txtErroUrl);
        painelCarregando = findViewById(R.id.painelCarregando);
        painelVazio = findViewById(R.id.painelVazio);
        painelErro = findViewById(R.id.painelErro);

        adapter = new PartidaAdapter();
        lista.setLayoutManager(new LinearLayoutManager(this));
        lista.setAdapter(adapter);

        swipe.setColorSchemeColors(ContextCompat.getColor(this, R.color.amarelo_estrela));
        swipe.setProgressBackgroundColorSchemeColor(ContextCompat.getColor(this, R.color.superficie_alta));
        swipe.setOnRefreshListener(this::carregarTudo);
        findViewById(R.id.btnTentarNovamente).setOnClickListener(v -> carregarTudo());
    }

    private void configurarAbas() {
        MaterialButtonToggleGroup grupo = findViewById(R.id.grupoAbas);
        grupo.check(abaAtual == Aba.RECENTES ? R.id.btnAbaRecentes : R.id.btnAbaMelhores);
        grupo.addOnButtonCheckedListener((g, id, marcado) -> {
            if (marcado) {
                abaAtual = id == R.id.btnAbaMelhores ? Aba.MELHORES : Aba.RECENTES;
                mostrarAba(true);
            }
        });
    }

    // ================================================================== consultas ao WebService

    /**
     * Antes de consultar, tenta enviar partidas que ficaram pendentes (sem conexão),
     * para que elas também apareçam no histórico. Depois faz os dois GETs em paralelo.
     */
    private void carregarTudo() {
        final int consulta = ++geracao;
        for (EstadoAba estado : estados.values()) {
            estado.carregando = true;
        }
        mostrarAba(false);
        SincronizadorPendentes.sincronizar(this, (enviadas, restantes) -> {
            if (consulta != geracao || isDestroyed()) {
                return;
            }
            consultar(Aba.RECENTES, PartidaService.Ordem.RECENTES, consulta);
            consultar(Aba.MELHORES, PartidaService.Ordem.MELHORES, consulta);
        });
    }

    private void consultar(Aba aba, PartidaService.Ordem ordem, int consulta) {
        service.listarPartidas(ordem, LIMITE, new PartidaService.Callback<List<Partida>>() {
            @Override
            public void aoSucesso(List<Partida> partidas) {
                if (consulta != geracao || isDestroyed()) {
                    return;
                }
                EstadoAba estado = estados.get(aba);
                estado.carregando = false;
                estado.partidas = partidas;
                estado.erro = null;
                if (aba == abaAtual) {
                    mostrarAba(true);
                }
            }

            @Override
            public void aoFalhar(ErroServico erro) {
                if (consulta != geracao || isDestroyed()) {
                    return;
                }
                EstadoAba estado = estados.get(aba);
                estado.carregando = false;
                estado.partidas = null;
                estado.erro = erro.getMessage();
                if (aba == abaAtual) {
                    mostrarAba(false);
                }
            }
        });
    }

    // ================================================================== exibição

    /** Mostra exatamente um dos estados: carregando, lista, vazio ou erro. */
    private void mostrarAba(boolean animarLista) {
        EstadoAba estado = estados.get(abaAtual);
        txtDescricao.setText(abaAtual == Aba.RECENTES
                ? R.string.historico_descricao_recentes
                : R.string.historico_descricao_melhores);

        boolean carregando = estado.carregando;
        boolean comErro = !carregando && estado.erro != null;
        boolean vazio = !carregando && !comErro && (estado.partidas == null || estado.partidas.isEmpty());
        boolean comDados = !carregando && !comErro && !vazio;

        // Durante o "puxar para atualizar" o próprio SwipeRefreshLayout mostra o progresso.
        painelCarregando.setVisibility(carregando && !swipe.isRefreshing() ? View.VISIBLE : View.GONE);
        painelErro.setVisibility(comErro ? View.VISIBLE : View.GONE);
        painelVazio.setVisibility(vazio ? View.VISIBLE : View.GONE);
        lista.setVisibility(comDados || (carregando && swipe.isRefreshing()) ? View.VISIBLE : View.INVISIBLE);
        if (!carregando) {
            swipe.setRefreshing(false);
        }

        if (comErro) {
            txtErroMensagem.setText(estado.erro);
            txtErroUrl.setText(service.getUrlBase());
        }
        if (comDados) {
            adapter.atualizar(estado.partidas, abaAtual == Aba.MELHORES, apelidoLocal);
            if (animarLista) {
                lista.scheduleLayoutAnimation();
            }
            lista.scrollToPosition(0);
        }
    }
}
