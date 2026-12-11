package br.com.cacaestrelas.ui;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.view.Choreographer;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.Random;

import br.com.cacaestrelas.R;
import br.com.cacaestrelas.dados.Partida;
import br.com.cacaestrelas.dados.Preferencias;
import br.com.cacaestrelas.jogo.Dificuldade;
import br.com.cacaestrelas.jogo.MotivoFim;
import br.com.cacaestrelas.jogo.MotorJogo;
import br.com.cacaestrelas.jogo.ResultadoPartida;
import br.com.cacaestrelas.jogo.TipoItem;
import br.com.cacaestrelas.rede.ErroServico;
import br.com.cacaestrelas.rede.PartidaService;
import br.com.cacaestrelas.util.Formatadores;
import br.com.cacaestrelas.util.Janela;
import br.com.cacaestrelas.util.Sons;
import br.com.cacaestrelas.util.Textos;
import br.com.cacaestrelas.util.Vibracao;

/**
 * Tela da partida.
 *
 * <p>As regras ficam no {@link MotorJogo}; esta Activity só faz a ponte com a interface:
 * a cada quadro da tela ({@link Choreographer}) avança o tempo do motor e atualiza o placar,
 * repassa os toques na grade e transforma os avisos do motor em animações, sons e vibração.
 * No fim, salva o recorde (SharedPreferences), registra a partida no WebService (POST)
 * e mostra o AlertDialog com o resultado.</p>
 */
public class JogoActivity extends AppCompatActivity implements MotorJogo.Ouvinte, Choreographer.FrameCallback {

    public static final String EXTRA_DIFICULDADE = "br.com.cacaestrelas.DIFICULDADE";

    private enum Estado { CONTAGEM, JOGANDO, PAUSADO, FINALIZADO }

    private enum EstadoEnvio { ENVIANDO, ENVIADO, PENDENTE, RECUSADO }

    private static final long PASSO_CONTAGEM_MS = 700;
    private static final int SEGUNDOS_ALERTA = 10;
    private static final int SEGUNDOS_TIQUE = 5;
    private static final long ATRASO_DIALOGO_FIM_MS = 700;

    /** Componentes visuais de uma casa da grade. */
    private static final class Celula {
        final FrameLayout raiz;
        final View brilho;
        final AnelTempoView anel;
        final ImageView imagem;
        final TextView flutuante;

        Celula(FrameLayout raiz) {
            this.raiz = raiz;
            this.brilho = raiz.findViewById(R.id.brilho);
            this.anel = raiz.findViewById(R.id.anel);
            this.imagem = raiz.findViewById(R.id.imgItem);
            this.flutuante = raiz.findViewById(R.id.txtFlutuante);
        }
    }

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random aleatorio = new Random();

    private Preferencias prefs;
    private Sons sons;
    private Dificuldade dificuldade;
    private MotorJogo motor;
    private Estado estado = Estado.CONTAGEM;
    private long ultimoQuadroNanos;
    private int contagem;
    private boolean pausadoPeloSistema;
    private AlertDialog dialogoAberto;

    // Envio da partida ao WebService e a parte do diálogo de fim que mostra esse envio
    private EstadoEnvio estadoEnvio = EstadoEnvio.ENVIANDO;
    private String mensagemEnvio;
    private ProgressBar progressoEnvio;
    private ImageView imgEnvio;
    private TextView txtEnvio;

    // Placar
    private TextView txtPontos;
    private TextView txtTempo;
    private TextView txtNivel;
    private TextView txtMultiplicador;
    private TextView txtContagem;
    private TextView txtBanner;
    private ImageView imgCronometro;
    private LinearProgressIndicator barraTempo;
    private ImageView[] imgVidas;
    private View flashDano;
    private GridLayout grade;
    private Celula[] celulas;

    // Últimos valores exibidos: só redesenha o que mudou
    private int pontosExibidos;
    private int multiplicadorExibido;
    private int nivelExibido;
    private int vidasExibidas;
    private long segundosExibidos;
    private boolean tempoEmAlerta;

    // Cores
    private int corAmarelo;
    private int corDourada;
    private int corCiano;
    private int corVermelho;
    private int corVerde;
    private int corOuro;
    private int corBranco;
    private int corApagada;

    // ================================================================== ciclo de vida

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Janela.ativarTelaCheia(this);
        setContentView(R.layout.activity_jogo);
        Janela.respeitarBarras(findViewById(R.id.raiz));

        prefs = new Preferencias(this);
        dificuldade = Dificuldade.deNome(getIntent().getStringExtra(EXTRA_DIFICULDADE));
        sons = new Sons(this, prefs.isSomAtivo());
        carregarCores();
        ligarViews();
        montarGrade();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (estado == Estado.FINALIZADO) {
                    finish();
                } else {
                    pausarComDialogo();
                }
            }
        });

        iniciarPartida();
    }

    @Override
    protected void onPause() {
        super.onPause();
        pausarPeloSistema();
    }

    @Override
    protected void onResume() {
        super.onResume();
        retomarAposPausaDoSistema();
    }

    @Override
    public void onWindowFocusChanged(boolean temFoco) {
        super.onWindowFocusChanged(temFoco);
        // Ex.: o jogador puxou a barra de notificações no meio da partida.
        if (temFoco) {
            retomarAposPausaDoSistema();
        } else {
            pausarPeloSistema();
        }
    }

    @Override
    protected void onDestroy() {
        Choreographer.getInstance().removeFrameCallback(this);
        handler.removeCallbacksAndMessages(null);
        fecharDialogo();
        sons.liberar();
        super.onDestroy();
    }

    // ================================================================== montagem da tela

    private void carregarCores() {
        corAmarelo = ContextCompat.getColor(this, R.color.amarelo_estrela);
        corDourada = ContextCompat.getColor(this, R.color.laranja_dourada);
        corCiano = ContextCompat.getColor(this, R.color.ciano);
        corVermelho = ContextCompat.getColor(this, R.color.vermelho);
        corVerde = ContextCompat.getColor(this, R.color.verde);
        corOuro = ContextCompat.getColor(this, R.color.ouro);
        corBranco = ContextCompat.getColor(this, R.color.texto_principal);
        corApagada = ContextCompat.getColor(this, R.color.texto_apagado);
    }

    private void ligarViews() {
        txtPontos = findViewById(R.id.txtPontos);
        txtTempo = findViewById(R.id.txtTempo);
        txtNivel = findViewById(R.id.txtNivel);
        txtMultiplicador = findViewById(R.id.txtMultiplicador);
        txtContagem = findViewById(R.id.txtContagem);
        txtBanner = findViewById(R.id.txtBanner);
        imgCronometro = findViewById(R.id.imgCronometro);
        barraTempo = findViewById(R.id.barraTempo);
        flashDano = findViewById(R.id.flashDano);
        grade = findViewById(R.id.grade);
        imgVidas = new ImageView[]{
                findViewById(R.id.imgVida1), findViewById(R.id.imgVida2), findViewById(R.id.imgVida3)};

        TextView txtDificuldade = findViewById(R.id.txtDificuldade);
        txtDificuldade.setText(Textos.nomeDificuldade(this, dificuldade));
        findViewById(R.id.btnPausar).setOnClickListener(v -> pausarComDialogo());
    }

    /** Cria as 16 casas da grade 4x4, cada uma com o mesmo peso para dividir o espaço igualmente. */
    @SuppressLint("ClickableViewAccessibility") // performClick é chamado no ACTION_UP
    private void montarGrade() {
        LayoutInflater inflater = getLayoutInflater();
        int margem = Math.round(5 * getResources().getDisplayMetrics().density);
        celulas = new Celula[MotorJogo.TOTAL_CELULAS];

        for (int i = 0; i < MotorJogo.TOTAL_CELULAS; i++) {
            FrameLayout raiz = (FrameLayout) inflater.inflate(R.layout.item_celula, grade, false);
            GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                    GridLayout.spec(i / MotorJogo.COLUNAS, 1f),
                    GridLayout.spec(i % MotorJogo.COLUNAS, 1f));
            params.width = 0;
            params.height = 0;
            params.setMargins(margem, margem, margem, margem);
            raiz.setContentDescription(getString(R.string.desc_celula, i + 1));
            raiz.setSoundEffectsEnabled(false);

            final int indice = i;
            // ACTION_DOWN em vez de clique: num jogo de reflexo o toque vale no instante em que o dedo encosta.
            raiz.setOnTouchListener((view, evento) -> {
                if (evento.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    tocarCelula(indice);
                } else if (evento.getActionMasked() == MotionEvent.ACTION_UP) {
                    view.performClick();
                }
                return true;
            });

            grade.addView(raiz, params);
            celulas[i] = new Celula(raiz);
        }
    }

    // ================================================================== fluxo da partida

    private void iniciarPartida() {
        fecharDialogo();
        handler.removeCallbacksAndMessages(null);
        motor = new MotorJogo(dificuldade, aleatorio, this);

        for (Celula celula : celulas) {
            limparCelula(celula);
        }
        pontosExibidos = -1;
        multiplicadorExibido = -1;
        nivelExibido = -1;
        vidasExibidas = -1;
        segundosExibidos = -1;
        tempoEmAlerta = true; // força a primeira atualização das cores do cronômetro
        flashDano.setAlpha(0f);
        txtBanner.setVisibility(View.INVISIBLE);
        progressoEnvio = null;
        imgEnvio = null;
        txtEnvio = null;
        atualizarPlacar();
        iniciarContagem();
    }

    /** Contagem 3, 2, 1, VAI! antes de começar (e ao voltar de uma pausa). */
    private void iniciarContagem() {
        estado = Estado.CONTAGEM;
        contagem = 3;
        handler.removeCallbacks(passoContagem);
        handler.post(passoContagem);
    }

    private final Runnable passoContagem = new Runnable() {
        @Override
        public void run() {
            if (contagem > 0) {
                mostrarContagem(String.valueOf(contagem), corAmarelo);
                sons.tocar(Sons.Efeito.CONTAGEM);
                contagem--;
                handler.postDelayed(this, PASSO_CONTAGEM_MS);
            } else {
                mostrarContagem(getString(R.string.jogo_vai), corVerde);
                sons.tocar(Sons.Efeito.LARGADA);
                txtContagem.animate().alpha(0f).scaleX(1.6f).scaleY(1.6f)
                        .setStartDelay(350).setDuration(250)
                        .setInterpolator(new AccelerateInterpolator())
                        .withEndAction(() -> txtContagem.setVisibility(View.INVISIBLE))
                        .start();
                comecarJogo();
            }
        }
    };

    private void comecarJogo() {
        estado = Estado.JOGANDO;
        ultimoQuadroNanos = 0;
        Choreographer.getInstance().removeFrameCallback(this);
        Choreographer.getInstance().postFrameCallback(this);
    }

    /** Chamado a cada quadro da tela (~60 vezes por segundo) enquanto a partida corre. */
    @Override
    public void doFrame(long quadroNanos) {
        if (estado != Estado.JOGANDO) {
            return;
        }
        if (ultimoQuadroNanos == 0) {
            ultimoQuadroNanos = quadroNanos;
        }
        long deltaMs = (quadroNanos - ultimoQuadroNanos) / 1_000_000L;
        ultimoQuadroNanos += deltaMs * 1_000_000L; // guarda a sobra de nanossegundos para o próximo quadro
        if (deltaMs > 0) {
            motor.atualizar(deltaMs);
        }
        if (estado == Estado.JOGANDO) {
            atualizarPlacar();
            atualizarAneis();
            Choreographer.getInstance().postFrameCallback(this);
        }
    }

    private void tocarCelula(int indice) {
        if (estado != Estado.JOGANDO) {
            return;
        }
        motor.tocar(indice);
        if (estado == Estado.JOGANDO) {
            atualizarPlacar();
        }
    }

    // ================================================================== pausa e desistência

    private void pausar() {
        if (estado == Estado.CONTAGEM) {
            handler.removeCallbacks(passoContagem);
            txtContagem.animate().cancel();
            txtContagem.setVisibility(View.INVISIBLE);
        }
        if (estado == Estado.JOGANDO || estado == Estado.CONTAGEM) {
            Choreographer.getInstance().removeFrameCallback(this);
            estado = Estado.PAUSADO;
        }
    }

    private void pausarComDialogo() {
        if (estado == Estado.FINALIZADO) {
            return;
        }
        pausar();
        mostrarDialogoPausa();
    }

    private void pausarPeloSistema() {
        if (estado == Estado.JOGANDO || estado == Estado.CONTAGEM) {
            pausar();
            pausadoPeloSistema = true;
        }
    }

    private void retomarAposPausaDoSistema() {
        if (pausadoPeloSistema && estado == Estado.PAUSADO) {
            pausadoPeloSistema = false;
            mostrarDialogoPausa();
        }
    }

    /** AlertDialog de pausa, que também serve para confirmar a desistência. */
    private void mostrarDialogoPausa() {
        if (dialogoAberto != null && dialogoAberto.isShowing()) {
            return;
        }
        dialogoAberto = new MaterialAlertDialogBuilder(this)
                .setIcon(R.drawable.ic_pause)
                .setTitle(R.string.pausa_titulo)
                .setMessage(getString(R.string.pausa_mensagem, motor.getPontos()))
                .setPositiveButton(R.string.pausa_continuar, (dialogo, botao) -> retomar())
                .setNegativeButton(R.string.pausa_desistir, (dialogo, botao) -> finish())
                .setOnCancelListener(dialogo -> retomar()) // voltar/tocar fora = continuar
                .show();
    }

    private void retomar() {
        dialogoAberto = null;
        if (estado == Estado.PAUSADO) {
            iniciarContagem();
        }
    }

    private void fecharDialogo() {
        if (dialogoAberto != null) {
            dialogoAberto.dismiss();
            dialogoAberto = null;
        }
    }

    // ================================================================== avisos do motor (MotorJogo.Ouvinte)

    @Override
    public void aoSurgirItem(int indice, TipoItem tipo, long tempoVidaMs) {
        Celula celula = celulas[indice];
        ImageView imagem = celula.imagem;
        imagem.animate().cancel();
        imagem.setImageResource(desenhoDe(tipo));
        imagem.setAlpha(1f);
        imagem.setScaleX(0f);
        imagem.setScaleY(0f);
        imagem.setRotation(tipo == TipoItem.METEORO ? -40f : 0f);
        imagem.setVisibility(View.VISIBLE);
        imagem.animate().scaleX(1f).scaleY(1f).rotation(0f)
                .setDuration(230).setInterpolator(new OvershootInterpolator(2.2f))
                .start();

        celula.anel.setCor(corDe(tipo));
        celula.anel.setFracao(1f);
        celula.anel.setVisibility(View.VISIBLE);
    }

    @Override
    public void aoAcertar(int indice, TipoItem tipo, int pontosGanhos, boolean toqueRapido, int multiplicador) {
        Celula celula = celulas[indice];
        int cor = tipo == TipoItem.ESTRELA_DOURADA ? corDourada : corAmarelo;
        capturarItem(celula);
        piscarCelula(celula, cor);

        SpannableStringBuilder texto = new SpannableStringBuilder(getString(R.string.jogo_ganho, pontosGanhos));
        if (toqueRapido) {
            int inicio = texto.length();
            texto.append('\n').append(getString(R.string.jogo_rapido));
            texto.setSpan(new RelativeSizeSpan(0.5f), inicio, texto.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        flutuarTexto(celula, texto, cor);

        sons.tocar(tipo == TipoItem.ESTRELA_DOURADA ? Sons.Efeito.DOURADA : Sons.Efeito.ACERTO);
        celula.raiz.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }

    @Override
    public void aoGanharTempo(int indice, long bonusMs) {
        Celula celula = celulas[indice];
        capturarItem(celula);
        piscarCelula(celula, corCiano);
        flutuarTexto(celula, getString(R.string.jogo_bonus_tempo, bonusMs / 1000), corCiano);
        pulsar(txtTempo, 1.35f);
        pulsar(imgCronometro, 1.35f);
        sons.tocar(Sons.Efeito.RELOGIO);
        celula.raiz.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }

    @Override
    public void aoAtingirMeteoro(int indice, int pontosPerdidos, int vidasRestantes) {
        Celula celula = celulas[indice];
        celula.anel.setVisibility(View.INVISIBLE);
        ImageView imagem = celula.imagem;
        imagem.animate().cancel();
        imagem.animate().scaleX(1.9f).scaleY(1.9f).rotation(120f).alpha(0f)
                .setDuration(280).setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> imagem.setVisibility(View.INVISIBLE))
                .start();
        piscarCelula(celula, corVermelho);
        if (pontosPerdidos > 0) {
            flutuarTexto(celula, getString(R.string.jogo_perda, pontosPerdidos), corVermelho);
        }

        tremerGrade();
        flashDano.animate().cancel();
        flashDano.setAlpha(0.35f);
        flashDano.animate().alpha(0f).setDuration(450)
                .setInterpolator(new DecelerateInterpolator()).start();
        if (vidasRestantes >= 0 && vidasRestantes < imgVidas.length) {
            ImageView coracao = imgVidas[vidasRestantes];
            coracao.setScaleX(1.8f);
            coracao.setScaleY(1.8f);
            coracao.animate().scaleX(1f).scaleY(1f).setDuration(400)
                    .setInterpolator(new OvershootInterpolator()).start();
        }
        sons.tocar(Sons.Efeito.ERRO);
        Vibracao.vibrar(this, 180);
    }

    @Override
    public void aoExpirarItem(int indice, TipoItem tipo) {
        Celula celula = celulas[indice];
        celula.anel.setVisibility(View.INVISIBLE);
        ImageView imagem = celula.imagem;
        imagem.animate().cancel();
        imagem.animate().scaleX(0f).scaleY(0f).alpha(0f).setDuration(170)
                .setInterpolator(new AccelerateInterpolator())
                .withEndAction(() -> imagem.setVisibility(View.INVISIBLE))
                .start();
        if (tipo.isEstrela()) {
            // estrela perdida: mostra um "x" discreto e o combo volta a x1
            flutuarTexto(celula, getString(R.string.jogo_perdeu), corApagada);
        }
    }

    @Override
    public void aoSubirNivel(int novoNivel) {
        mostrarBanner(getString(R.string.jogo_subiu_nivel, novoNivel), corVerde);
        pulsar(txtNivel, 1.3f);
        sons.tocar(Sons.Efeito.NIVEL);
    }

    @Override
    public void aoTerminar(ResultadoPartida resultado) {
        estado = Estado.FINALIZADO;
        Choreographer.getInstance().removeFrameCallback(this);
        atualizarPlacar();
        for (Celula celula : celulas) {
            celula.anel.setVisibility(View.INVISIBLE);
            if (celula.imagem.getVisibility() == View.VISIBLE) {
                ImageView imagem = celula.imagem;
                imagem.animate().scaleX(0f).scaleY(0f).alpha(0f).setDuration(300)
                        .setInterpolator(new AccelerateInterpolator())
                        .withEndAction(() -> imagem.setVisibility(View.INVISIBLE)).start();
            }
        }

        // 1) Recorde local (SharedPreferences) — funciona mesmo sem servidor.
        String dataIso = Formatadores.dataIsoAgora();
        boolean novoRecorde = prefs.atualizarRecordeSeMaior(resultado.getPontos(), dataIso);

        // 2) Registro no WebService (POST), em segundo plano.
        String apelido = prefs.getApelido().isEmpty() ? getString(R.string.inicio_jogador) : prefs.getApelido();
        Partida partida = Partida.criar(apelido, resultado, novoRecorde, dataIso);
        enviarPartida(partida);

        // 3) AlertDialog com o resultado, depois que as animações finais terminam.
        sons.tocar(novoRecorde ? Sons.Efeito.RECORDE : Sons.Efeito.FIM);
        handler.postDelayed(() -> {
            if (!isFinishing() && !isDestroyed()) {
                mostrarDialogoFim(resultado, novoRecorde);
            }
        }, ATRASO_DIALOGO_FIM_MS);
    }

    // ================================================================== fim de partida

    private void enviarPartida(Partida partida) {
        estadoEnvio = EstadoEnvio.ENVIANDO;
        mensagemEnvio = null;
        final MotorJogo motorDaPartida = motor;
        new PartidaService(this).registrarPartida(partida, new PartidaService.Callback<Partida>() {
            @Override
            public void aoSucesso(Partida registrada) {
                if (motor == motorDaPartida && !isDestroyed()) {
                    estadoEnvio = EstadoEnvio.ENVIADO;
                    mostrarEstadoEnvio();
                }
            }

            @Override
            public void aoFalhar(ErroServico erro) {
                if (erro.isTemporario()) {
                    // Sem conexão: guarda para reenviar depois (mesmo que a tela já tenha sido fechada).
                    prefs.adicionarPendente(partida);
                }
                if (motor == motorDaPartida && !isDestroyed()) {
                    estadoEnvio = erro.isTemporario() ? EstadoEnvio.PENDENTE : EstadoEnvio.RECUSADO;
                    mensagemEnvio = erro.getMessage();
                    mostrarEstadoEnvio();
                }
            }
        });
    }

    /** AlertDialog obrigatório do fim da partida: pontuação final + jogar novamente / tela inicial. */
    private void mostrarDialogoFim(ResultadoPartida resultado, boolean novoRecorde) {
        View conteudo = getLayoutInflater().inflate(R.layout.dialog_fim_partida, null, false);

        ImageView icone = conteudo.findViewById(R.id.imgFimIcone);
        TextView titulo = conteudo.findViewById(R.id.txtFimTitulo);
        TextView motivo = conteudo.findViewById(R.id.txtFimMotivo);
        TextView pontos = conteudo.findViewById(R.id.txtFimPontos);
        TextView recorde = conteudo.findViewById(R.id.txtFimRecorde);
        LinearLayout estatisticas = conteudo.findViewById(R.id.painelEstatisticas);
        progressoEnvio = conteudo.findViewById(R.id.progressoEnvio);
        imgEnvio = conteudo.findViewById(R.id.imgEnvio);
        txtEnvio = conteudo.findViewById(R.id.txtEnvio);

        if (novoRecorde) {
            icone.setImageResource(R.drawable.ic_trofeu);
            icone.setImageTintList(ColorStateList.valueOf(corOuro));
            titulo.setText(R.string.fim_titulo_recorde);
            titulo.setTextColor(corOuro);
            ObjectAnimator brilho = ObjectAnimator.ofFloat(icone, View.ROTATION, -12f, 12f);
            brilho.setDuration(600);
            brilho.setRepeatMode(ValueAnimator.REVERSE);
            brilho.setRepeatCount(ValueAnimator.INFINITE);
            brilho.start();
        } else {
            icone.setImageResource(R.drawable.ic_item_estrela);
            titulo.setText(R.string.fim_titulo);
        }
        motivo.setText(resultado.getMotivo() == MotivoFim.TEMPO_ESGOTADO
                ? R.string.fim_motivo_tempo : R.string.fim_motivo_vidas);
        recorde.setText(getString(R.string.fim_recorde_atual, prefs.getRecorde()));

        // Pontuação "subindo" de 0 até o valor final
        ValueAnimator contador = ValueAnimator.ofInt(0, resultado.getPontos());
        contador.setDuration(Math.min(1200, 300 + resultado.getPontos() * 2L));
        contador.setInterpolator(new DecelerateInterpolator());
        contador.addUpdateListener(a -> pontos.setText(String.valueOf((int) a.getAnimatedValue())));
        contador.start();

        adicionarEstatistica(estatisticas, R.string.fim_acertos, String.valueOf(resultado.getAcertos()));
        adicionarEstatistica(estatisticas, R.string.fim_erros, String.valueOf(resultado.getErros()));
        adicionarEstatistica(estatisticas, R.string.fim_perdidas, String.valueOf(resultado.getEstrelasPerdidas()));
        adicionarEstatistica(estatisticas, R.string.fim_combo, String.valueOf(resultado.getMaiorCombo()));
        adicionarEstatistica(estatisticas, R.string.fim_nivel, String.valueOf(resultado.getNivelAlcancado()));
        adicionarEstatistica(estatisticas, R.string.fim_duracao, Formatadores.duracao(resultado.getDuracaoSegundos()));
        if (resultado.getTempoMedioReacaoMs() > 0) {
            adicionarEstatistica(estatisticas, R.string.fim_reacao,
                    getString(R.string.fim_reacao_valor, (int) resultado.getTempoMedioReacaoMs()));
        }
        mostrarEstadoEnvio();

        dialogoAberto = new MaterialAlertDialogBuilder(this)
                .setView(conteudo)
                .setCancelable(false)
                .setPositiveButton(R.string.fim_jogar_novamente, (dialogo, botao) -> iniciarPartida())
                .setNegativeButton(R.string.fim_tela_inicial, (dialogo, botao) -> finish())
                .show();
    }

    private void adicionarEstatistica(LinearLayout painel, int rotulo, String valor) {
        View linha = getLayoutInflater().inflate(R.layout.item_estatistica, painel, false);
        ((TextView) linha.findViewById(R.id.txtRotulo)).setText(rotulo);
        ((TextView) linha.findViewById(R.id.txtValor)).setText(valor);
        painel.addView(linha);
    }

    /** Atualiza a linha "Registrando a partida…" do diálogo conforme a resposta do POST. */
    private void mostrarEstadoEnvio() {
        if (txtEnvio == null) {
            return; // o diálogo ainda não foi aberto; ele chamará este método ao abrir
        }
        progressoEnvio.setVisibility(estadoEnvio == EstadoEnvio.ENVIANDO ? View.VISIBLE : View.GONE);
        imgEnvio.setVisibility(estadoEnvio == EstadoEnvio.ENVIANDO ? View.GONE : View.VISIBLE);
        switch (estadoEnvio) {
            case ENVIANDO:
                txtEnvio.setText(R.string.fim_enviando);
                txtEnvio.setTextColor(ContextCompat.getColor(this, R.color.texto_secundario));
                break;
            case ENVIADO:
                mostrarIconeEnvio(R.drawable.ic_check, corVerde);
                txtEnvio.setText(R.string.fim_enviado);
                txtEnvio.setTextColor(corVerde);
                break;
            case PENDENTE:
                mostrarIconeEnvio(R.drawable.ic_nuvem_off, corDourada);
                txtEnvio.setText(R.string.fim_pendente);
                txtEnvio.setTextColor(corDourada);
                break;
            case RECUSADO:
                mostrarIconeEnvio(R.drawable.ic_aviso, corVermelho);
                txtEnvio.setText(getString(R.string.fim_recusado, mensagemEnvio));
                txtEnvio.setTextColor(corVermelho);
                break;
        }
    }

    private void mostrarIconeEnvio(@DrawableRes int desenho, @ColorInt int cor) {
        imgEnvio.setImageResource(desenho);
        imgEnvio.setImageTintList(ColorStateList.valueOf(cor));
        imgEnvio.setScaleX(0f);
        imgEnvio.setScaleY(0f);
        imgEnvio.animate().scaleX(1f).scaleY(1f).setDuration(250)
                .setInterpolator(new OvershootInterpolator()).start();
    }

    // ================================================================== placar

    private void atualizarPlacar() {
        int pontos = motor.getPontos();
        if (pontos != pontosExibidos) {
            txtPontos.setText(String.valueOf(pontos));
            if (pontosExibidos >= 0 && pontos > pontosExibidos) {
                pulsar(txtPontos, 1.18f);
            }
            pontosExibidos = pontos;
        }

        long restanteMs = motor.getTempoRestanteMs();
        long segundos = Formatadores.segundosArredondadosParaCima(restanteMs);
        if (segundos != segundosExibidos) {
            txtTempo.setText(Formatadores.cronometro(restanteMs));
            boolean alerta = segundos <= SEGUNDOS_ALERTA;
            if (alerta != tempoEmAlerta) {
                tempoEmAlerta = alerta;
                barraTempo.setIndicatorColor(alerta ? corVermelho : corAmarelo);
                txtTempo.setTextColor(alerta ? corVermelho : corBranco);
                imgCronometro.setImageTintList(ColorStateList.valueOf(alerta ? corVermelho : corBranco));
            }
            boolean contandoParaBaixo = segundosExibidos > 0 && segundos < segundosExibidos;
            if (estado == Estado.JOGANDO && contandoParaBaixo && segundos > 0 && segundos <= SEGUNDOS_TIQUE) {
                sons.tocar(Sons.Efeito.TIQUE);
                pulsar(txtTempo, 1.3f);
            }
            segundosExibidos = segundos;
        }
        barraTempo.setProgress((int) Math.min(1000, restanteMs * 1000 / MotorJogo.DURACAO_INICIAL_MS));

        int multiplicador = motor.getMultiplicador();
        if (multiplicador != multiplicadorExibido) {
            txtMultiplicador.setText(getString(R.string.jogo_multiplicador, multiplicador));
            txtMultiplicador.setTextColor(multiplicador > 1 ? corAmarelo : corBranco);
            if (multiplicadorExibido > 0 && multiplicador > multiplicadorExibido) {
                pulsar(txtMultiplicador, 1.4f);
                mostrarBanner(getString(R.string.jogo_combo, multiplicador), corAmarelo);
            } else if (multiplicadorExibido > 1 && multiplicador == 1) {
                pulsar(txtMultiplicador, 0.7f); // combo perdido
            }
            multiplicadorExibido = multiplicador;
        }

        int nivel = motor.getNivel();
        if (nivel != nivelExibido) {
            txtNivel.setText(getString(R.string.jogo_nivel, nivel));
            nivelExibido = nivel;
        }

        int vidas = motor.getVidas();
        if (vidas != vidasExibidas) {
            for (int i = 0; i < imgVidas.length; i++) {
                imgVidas[i].setImageResource(i < vidas ? R.drawable.ic_coracao : R.drawable.ic_coracao_vazio);
            }
            vidasExibidas = vidas;
        }
    }

    /** Esvazia os anéis e faz o item "piscar" quando está quase sumindo. */
    private void atualizarAneis() {
        for (int i = 0; i < celulas.length; i++) {
            float fracao = motor.getFracaoVidaRestante(i);
            if (fracao < 0f) {
                continue;
            }
            Celula celula = celulas[i];
            celula.anel.setFracao(fracao);
            if (fracao < 0.3f) {
                double piscada = Math.abs(Math.sin(fracao * 40));
                celula.imagem.setAlpha((float) (0.45 + 0.55 * piscada));
            }
        }
    }

    // ================================================================== efeitos visuais

    private void limparCelula(Celula celula) {
        celula.imagem.animate().cancel();
        celula.flutuante.animate().cancel();
        celula.brilho.animate().cancel();
        celula.imagem.setVisibility(View.INVISIBLE);
        celula.imagem.setAlpha(1f);
        celula.imagem.setScaleX(1f);
        celula.imagem.setScaleY(1f);
        celula.imagem.setRotation(0f);
        celula.anel.setVisibility(View.INVISIBLE);
        celula.flutuante.setVisibility(View.INVISIBLE);
        celula.brilho.setAlpha(0f);
    }

    private void capturarItem(Celula celula) {
        celula.anel.setVisibility(View.INVISIBLE);
        ImageView imagem = celula.imagem;
        imagem.animate().cancel();
        imagem.setAlpha(1f);
        imagem.animate().scaleX(1.5f).scaleY(1.5f).alpha(0f).setDuration(190)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> imagem.setVisibility(View.INVISIBLE))
                .start();
    }

    private void piscarCelula(Celula celula, @ColorInt int cor) {
        celula.brilho.animate().cancel();
        celula.brilho.setBackgroundTintList(ColorStateList.valueOf(cor));
        celula.brilho.setAlpha(0.45f);
        celula.brilho.animate().alpha(0f).setDuration(320)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    private void flutuarTexto(Celula celula, CharSequence texto, @ColorInt int cor) {
        TextView flutuante = celula.flutuante;
        flutuante.animate().cancel();
        flutuante.setText(texto);
        flutuante.setTextColor(cor);
        flutuante.setAlpha(1f);
        flutuante.setTranslationY(0f);
        flutuante.setScaleX(0.6f);
        flutuante.setScaleY(0.6f);
        flutuante.setVisibility(View.VISIBLE);
        flutuante.animate()
                .translationY(-celula.raiz.getHeight() * 0.45f)
                .scaleX(1.1f).scaleY(1.1f).alpha(0f)
                .setDuration(700).setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> flutuante.setVisibility(View.INVISIBLE))
                .start();
    }

    private void tremerGrade() {
        ObjectAnimator tremor = ObjectAnimator.ofFloat(grade, View.TRANSLATION_X, 0f, 22f, -20f, 15f, -11f, 6f, -3f, 0f);
        tremor.setDuration(380);
        tremor.start();
    }

    private void mostrarContagem(String texto, @ColorInt int cor) {
        txtContagem.animate().cancel();
        txtContagem.setText(texto);
        txtContagem.setTextColor(cor);
        txtContagem.setAlpha(0f);
        txtContagem.setScaleX(1.8f);
        txtContagem.setScaleY(1.8f);
        txtContagem.setVisibility(View.VISIBLE);
        txtContagem.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setStartDelay(0).setDuration(260)
                .setInterpolator(new OvershootInterpolator())
                .start();
    }

    private final Runnable esconderBanner = () -> txtBanner.animate()
            .alpha(0f).translationY(-txtBanner.getHeight())
            .setDuration(300).setInterpolator(new AccelerateInterpolator())
            .withEndAction(() -> txtBanner.setVisibility(View.INVISIBLE))
            .start();

    private void mostrarBanner(String texto, @ColorInt int cor) {
        handler.removeCallbacks(esconderBanner);
        txtBanner.animate().cancel();
        txtBanner.setText(texto);
        txtBanner.setTextColor(cor);
        txtBanner.setAlpha(0f);
        txtBanner.setScaleX(0.4f);
        txtBanner.setScaleY(0.4f);
        txtBanner.setTranslationY(0f);
        txtBanner.setVisibility(View.VISIBLE);
        txtBanner.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(280).setInterpolator(new OvershootInterpolator())
                .start();
        handler.postDelayed(esconderBanner, 900);
    }

    private static void pulsar(View view, float escala) {
        view.animate().cancel();
        view.setScaleX(escala);
        view.setScaleY(escala);
        view.animate().scaleX(1f).scaleY(1f).setDuration(240)
                .setInterpolator(new DecelerateInterpolator())
                .start();
    }

    @DrawableRes
    private static int desenhoDe(TipoItem tipo) {
        switch (tipo) {
            case ESTRELA_DOURADA:
                return R.drawable.ic_item_estrela_dourada;
            case RELOGIO:
                return R.drawable.ic_item_relogio;
            case METEORO:
                return R.drawable.ic_item_meteoro;
            case ESTRELA:
            default:
                return R.drawable.ic_item_estrela;
        }
    }

    @ColorInt
    private int corDe(TipoItem tipo) {
        switch (tipo) {
            case ESTRELA_DOURADA:
                return corDourada;
            case RELOGIO:
                return corCiano;
            case METEORO:
                return corVermelho;
            case ESTRELA:
            default:
                return corAmarelo;
        }
    }
}
