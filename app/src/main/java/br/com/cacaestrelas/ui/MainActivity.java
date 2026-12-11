package br.com.cacaestrelas.ui;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.RoundedBitmapDrawable;
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

import br.com.cacaestrelas.BuildConfig;
import br.com.cacaestrelas.R;
import br.com.cacaestrelas.dados.Preferencias;
import br.com.cacaestrelas.jogo.Dificuldade;
import br.com.cacaestrelas.rede.ErroServico;
import br.com.cacaestrelas.rede.PartidaService;
import br.com.cacaestrelas.rede.SincronizadorPendentes;
import br.com.cacaestrelas.util.Formatadores;
import br.com.cacaestrelas.util.Janela;

/**
 * Tela inicial: nome e identidade visual do jogo, recorde salvo no aparelho, apelido e foto
 * do jogador, escolha da dificuldade e botões para jogar e para o Histórico de Jogadas.
 * Também mostra se o WebService está acessível e envia partidas que ficaram pendentes.
 */
public class MainActivity extends AppCompatActivity {

    private static final String ARQUIVO_AVATAR = "avatar.png";
    private static final int TAMANHO_MAXIMO_APELIDO = 20;

    private Preferencias prefs;

    private ImageView imgLogo;
    private ImageView imgAvatar;
    private ImageButton btnSom;
    private TextView txtRecorde;
    private TextView txtRecordeData;
    private TextView txtApelido;
    private TextView txtStatusServidor;
    private TextView txtUrlServidor;
    private TextView txtPendentes;
    private View pontoStatus;
    private MaterialButtonToggleGroup grupoDificuldade;
    private ObjectAnimator animacaoLogo;

    /** Contador para descartar respostas atrasadas de verificações antigas do servidor. */
    private int verificacaoAtual;

    /** Câmera (recurso extra): tira uma foto em miniatura para o perfil do jogador. */
    private final ActivityResultLauncher<Void> tirarFoto =
            registerForActivityResult(new ActivityResultContracts.TakePicturePreview(), this::aoReceberFoto);

    // ================================================================== ciclo de vida

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Janela.ativarTelaCheia(this);
        setContentView(R.layout.activity_main);
        Janela.respeitarBarras(findViewById(R.id.rolagem));

        prefs = new Preferencias(this);
        ligarViews();
        configurarDificuldade();

        if (savedInstanceState == null) {
            animarEntrada();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        iniciarAnimacaoLogo();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Ao voltar de uma partida, o recorde pode ter mudado: relê das SharedPreferences.
        mostrarRecorde();
        mostrarJogador();
        mostrarBotaoSom();
        verificarServidor();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (animacaoLogo != null) {
            animacaoLogo.cancel();
        }
    }

    // ================================================================== montagem

    private void ligarViews() {
        imgLogo = findViewById(R.id.imgLogo);
        imgAvatar = findViewById(R.id.imgAvatar);
        btnSom = findViewById(R.id.btnSom);
        txtRecorde = findViewById(R.id.txtRecorde);
        txtRecordeData = findViewById(R.id.txtRecordeData);
        txtApelido = findViewById(R.id.txtApelido);
        txtStatusServidor = findViewById(R.id.txtStatusServidor);
        txtUrlServidor = findViewById(R.id.txtUrlServidor);
        txtPendentes = findViewById(R.id.txtPendentes);
        pontoStatus = findViewById(R.id.pontoStatus);
        grupoDificuldade = findViewById(R.id.grupoDificuldade);

        findViewById(R.id.btnJogar).setOnClickListener(v -> jogar());
        findViewById(R.id.btnHistorico).setOnClickListener(v ->
                startActivity(new Intent(this, HistoricoActivity.class)));
        findViewById(R.id.btnComoJogar).setOnClickListener(v -> mostrarComoJogar());
        findViewById(R.id.cartaoJogador).setOnClickListener(v -> pedirApelido(null));
        findViewById(R.id.btnServidor).setOnClickListener(v -> configurarServidor());
        findViewById(R.id.painelStatus).setOnClickListener(v -> configurarServidor());
        imgAvatar.setOnClickListener(v -> abrirCamera());
        btnSom.setOnClickListener(v -> alternarSom());
    }

    private void configurarDificuldade() {
        int[] botoes = {R.id.btnFacil, R.id.btnNormal, R.id.btnDificil};
        grupoDificuldade.check(botoes[prefs.getDificuldade().ordinal()]);
        grupoDificuldade.addOnButtonCheckedListener((grupo, id, marcado) -> {
            if (!marcado) {
                return;
            }
            if (id == R.id.btnFacil) {
                prefs.setDificuldade(Dificuldade.FACIL);
            } else if (id == R.id.btnDificil) {
                prefs.setDificuldade(Dificuldade.DIFICIL);
            } else {
                prefs.setDificuldade(Dificuldade.NORMAL);
            }
        });
    }

    // ================================================================== recorde e jogador

    private void mostrarRecorde() {
        int recorde = prefs.getRecorde();
        txtRecorde.setText(String.valueOf(recorde));
        String data = prefs.getDataRecorde();
        if (recorde > 0 && data != null) {
            txtRecordeData.setText(getString(R.string.inicio_recorde_data, Formatadores.dataParaExibicao(data)));
        } else {
            txtRecordeData.setText(R.string.inicio_recorde_vazio);
        }
    }

    private void mostrarJogador() {
        String apelido = prefs.getApelido();
        if (apelido.isEmpty()) {
            txtApelido.setText(R.string.inicio_sem_apelido);
            txtApelido.setTextColor(ContextCompat.getColor(this, R.color.texto_secundario));
        } else {
            txtApelido.setText(apelido);
            txtApelido.setTextColor(ContextCompat.getColor(this, R.color.texto_principal));
        }
        mostrarAvatar();
    }

    private void jogar() {
        if (prefs.getApelido().isEmpty()) {
            // O apelido identifica o jogador no WebService: é pedido antes da primeira partida.
            pedirApelido(this::abrirJogo);
        } else {
            abrirJogo();
        }
    }

    private void abrirJogo() {
        Intent intent = new Intent(this, JogoActivity.class);
        intent.putExtra(JogoActivity.EXTRA_DIFICULDADE, prefs.getDificuldade().name());
        startActivity(intent);
    }

    /** AlertDialog com campo de texto para escolher o apelido (validado antes de fechar). */
    private void pedirApelido(@Nullable Runnable depoisDeSalvar) {
        View conteudo = getLayoutInflater().inflate(R.layout.dialog_campo_texto, null, false);
        TextInputLayout layout = conteudo.findViewById(R.id.campoLayout);
        TextInputEditText campo = conteudo.findViewById(R.id.campoTexto);
        layout.setHint(getString(R.string.apelido_dica));
        layout.setCounterEnabled(true);
        layout.setCounterMaxLength(TAMANHO_MAXIMO_APELIDO);
        campo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        campo.setFilters(new InputFilter[]{new InputFilter.LengthFilter(TAMANHO_MAXIMO_APELIDO)});
        campo.setText(prefs.getApelido());
        campo.setSelection(campo.length());

        AlertDialog dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.apelido_titulo)
                .setMessage(R.string.apelido_mensagem)
                .setView(conteudo)
                .setPositiveButton(R.string.apelido_salvar, null)
                .setNegativeButton(R.string.cancelar, null)
                .create();
        dialogo.setOnShowListener(d -> dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String apelido = campo.getText() == null ? "" : campo.getText().toString().trim();
            if (apelido.length() < 2 || apelido.length() > TAMANHO_MAXIMO_APELIDO) {
                layout.setError(getString(R.string.apelido_invalido));
                return;
            }
            prefs.setApelido(apelido);
            mostrarJogador();
            dialogo.dismiss();
            if (depoisDeSalvar != null) {
                depoisDeSalvar.run();
            }
        }));
        mostrarTeclado(dialogo);
        dialogo.show();
        campo.requestFocus();
    }

    // ================================================================== câmera (extra)

    private void abrirCamera() {
        try {
            tirarFoto.launch(null);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.camera_indisponivel, Toast.LENGTH_SHORT).show();
        }
    }

    private void aoReceberFoto(@Nullable Bitmap foto) {
        if (foto == null) {
            return; // o jogador cancelou
        }
        try (FileOutputStream saida = new FileOutputStream(new File(getFilesDir(), ARQUIVO_AVATAR))) {
            foto.compress(Bitmap.CompressFormat.PNG, 100, saida);
            mostrarAvatar();
            Toast.makeText(this, R.string.camera_foto_salva, Toast.LENGTH_SHORT).show();
        } catch (IOException e) {
            Toast.makeText(this, R.string.camera_erro_salvar, Toast.LENGTH_SHORT).show();
        }
    }

    private void mostrarAvatar() {
        File arquivo = new File(getFilesDir(), ARQUIVO_AVATAR);
        Bitmap foto = arquivo.exists() ? BitmapFactory.decodeFile(arquivo.getAbsolutePath()) : null;
        if (foto != null) {
            // recorta o centro da foto num quadrado e desenha como círculo
            int lado = Math.min(foto.getWidth(), foto.getHeight());
            Bitmap quadrado = Bitmap.createBitmap(foto, (foto.getWidth() - lado) / 2, (foto.getHeight() - lado) / 2, lado, lado);
            RoundedBitmapDrawable redonda = RoundedBitmapDrawableFactory.create(getResources(), quadrado);
            redonda.setCircular(true);
            redonda.setAntiAlias(true);
            imgAvatar.setImageDrawable(redonda);
            imgAvatar.setImageTintList(null);
            imgAvatar.setPadding(0, 0, 0, 0);
        } else {
            int espaco = Math.round(12 * getResources().getDisplayMetrics().density);
            imgAvatar.setImageResource(R.drawable.ic_pessoa);
            imgAvatar.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.texto_secundario)));
            imgAvatar.setPadding(espaco, espaco, espaco, espaco);
        }
    }

    // ================================================================== som

    private void alternarSom() {
        boolean ativo = !prefs.isSomAtivo();
        prefs.setSomAtivo(ativo);
        mostrarBotaoSom();
        Toast.makeText(this, ativo ? R.string.som_ligado : R.string.som_desligado, Toast.LENGTH_SHORT).show();
    }

    private void mostrarBotaoSom() {
        btnSom.setImageResource(prefs.isSomAtivo() ? R.drawable.ic_som_ligado : R.drawable.ic_som_desligado);
    }

    // ================================================================== WebService

    /** GET /api/status para mostrar se o servidor está no ar e, se estiver, envia as partidas pendentes. */
    private void verificarServidor() {
        final int verificacao = ++verificacaoAtual;
        txtUrlServidor.setText(prefs.getUrlServidor());
        txtStatusServidor.setText(R.string.inicio_servidor_verificando);
        pontoStatus.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.texto_apagado)));
        mostrarPendentes(prefs.contarPendentes());

        new PartidaService(this).consultarStatus(new PartidaService.Callback<Integer>() {
            @Override
            public void aoSucesso(Integer totalPartidas) {
                if (verificacao != verificacaoAtual || isDestroyed()) {
                    return;
                }
                mostrarStatus(true);
                SincronizadorPendentes.sincronizar(MainActivity.this, (enviadas, restantes) -> {
                    if (isDestroyed()) {
                        return;
                    }
                    if (enviadas > 0) {
                        Toast.makeText(MainActivity.this, getResources().getQuantityString(
                                R.plurals.inicio_pendentes_enviadas, enviadas, enviadas), Toast.LENGTH_LONG).show();
                    }
                    mostrarPendentes(restantes);
                });
            }

            @Override
            public void aoFalhar(ErroServico erro) {
                if (verificacao == verificacaoAtual && !isDestroyed()) {
                    mostrarStatus(false);
                }
            }
        });
    }

    private void mostrarStatus(boolean online) {
        int cor = ContextCompat.getColor(this, online ? R.color.verde : R.color.vermelho);
        pontoStatus.setBackgroundTintList(ColorStateList.valueOf(cor));
        txtStatusServidor.setText(online ? R.string.inicio_servidor_online : R.string.inicio_servidor_offline);
    }

    private void mostrarPendentes(int quantidade) {
        if (quantidade > 0) {
            txtPendentes.setText(getResources().getQuantityString(R.plurals.inicio_pendentes, quantidade, quantidade));
            txtPendentes.setVisibility(View.VISIBLE);
        } else {
            txtPendentes.setVisibility(View.GONE);
        }
    }

    /** AlertDialog para trocar o endereço do WebService, com botão para testar antes de salvar. */
    private void configurarServidor() {
        View conteudo = getLayoutInflater().inflate(R.layout.dialog_campo_texto, null, false);
        TextInputLayout layout = conteudo.findViewById(R.id.campoLayout);
        TextInputEditText campo = conteudo.findViewById(R.id.campoTexto);
        TextView resultado = conteudo.findViewById(R.id.txtResultadoCampo);
        layout.setHint(getString(R.string.servidor_dica));
        layout.setHelperText(getString(R.string.servidor_padrao, BuildConfig.URL_SERVIDOR_PADRAO));
        campo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        campo.setText(prefs.getUrlServidor());
        campo.setSelection(campo.length());

        AlertDialog dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.servidor_titulo)
                .setMessage(R.string.servidor_mensagem)
                .setView(conteudo)
                .setPositiveButton(R.string.apelido_salvar, null)
                .setNeutralButton(R.string.servidor_testar, null)
                .setNegativeButton(R.string.cancelar, null)
                .create();

        dialogo.setOnShowListener(d -> {
            dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String url = textoDe(campo);
                if (!Preferencias.isUrlValida(url)) {
                    layout.setError(getString(R.string.servidor_invalido));
                    return;
                }
                prefs.setUrlServidor(url);
                dialogo.dismiss();
                verificarServidor();
            });
            // O botão "Testar" não fecha o diálogo: faz um GET /api/status no endereço digitado.
            dialogo.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                String url = textoDe(campo);
                if (!Preferencias.isUrlValida(url)) {
                    layout.setError(getString(R.string.servidor_invalido));
                    return;
                }
                layout.setError(null);
                resultado.setVisibility(View.VISIBLE);
                resultado.setTextColor(ContextCompat.getColor(this, R.color.texto_secundario));
                resultado.setText(R.string.servidor_testando);
                new PartidaService(this, url).consultarStatus(new PartidaService.Callback<Integer>() {
                    @Override
                    public void aoSucesso(Integer total) {
                        resultado.setTextColor(ContextCompat.getColor(MainActivity.this, R.color.verde));
                        resultado.setText(getString(R.string.servidor_ok, total));
                    }

                    @Override
                    public void aoFalhar(ErroServico erro) {
                        resultado.setTextColor(ContextCompat.getColor(MainActivity.this, R.color.vermelho));
                        resultado.setText(getString(R.string.servidor_falha, erro.getMessage()));
                    }
                });
            });
        });
        dialogo.show();
    }

    private void mostrarComoJogar() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.como_jogar_titulo)
                .setView(R.layout.dialog_como_jogar)
                .setPositiveButton(R.string.entendi, null)
                .show();
    }

    // ================================================================== animações

    private void iniciarAnimacaoLogo() {
        if (animacaoLogo != null) {
            animacaoLogo.cancel();
        }
        animacaoLogo = ObjectAnimator.ofPropertyValuesHolder(imgLogo,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.08f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.08f),
                PropertyValuesHolder.ofFloat(View.ROTATION, -6f, 6f));
        animacaoLogo.setDuration(1400);
        animacaoLogo.setRepeatCount(ValueAnimator.INFINITE);
        animacaoLogo.setRepeatMode(ValueAnimator.REVERSE);
        animacaoLogo.setInterpolator(new LinearInterpolator());
        animacaoLogo.start();
    }

    /** Os elementos da tela entram um após o outro, deslizando de baixo. */
    private void animarEntrada() {
        int[] ids = {R.id.imgLogo, R.id.txtTitulo, R.id.txtSubtitulo, R.id.cartaoRecorde, R.id.cartaoJogador,
                R.id.grupoDificuldade, R.id.btnJogar, R.id.btnHistorico, R.id.btnComoJogar};
        float deslocamento = 40 * getResources().getDisplayMetrics().density;
        for (int i = 0; i < ids.length; i++) {
            View view = findViewById(ids[i]);
            view.setAlpha(0f);
            view.setTranslationY(deslocamento);
            view.animate().alpha(1f).translationY(0f)
                    .setStartDelay(60L * i).setDuration(420)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    // ================================================================== utilidades

    private static String textoDe(TextInputEditText campo) {
        return campo.getText() == null ? "" : campo.getText().toString().trim();
    }

    private static void mostrarTeclado(AlertDialog dialogo) {
        if (dialogo.getWindow() != null) {
            dialogo.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
    }
}
