package br.com.cacaestrelas.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.TextViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;

import br.com.cacaestrelas.R;
import br.com.cacaestrelas.dados.Destaques;
import br.com.cacaestrelas.dados.Partida;
import br.com.cacaestrelas.util.Formatadores;
import br.com.cacaestrelas.util.Textos;

/**
 * Adapter do RecyclerView do Histórico de Jogadas.
 *
 * <p>Cada linha mostra jogador, data, pontuação e detalhes da partida. As três maiores pontuações
 * da lista exibida recebem destaque de ouro, prata e bronze (borda, fundo e selo coloridos).</p>
 */
public class PartidaAdapter extends RecyclerView.Adapter<PartidaAdapter.ViewHolder> {

    private final List<Partida> partidas = new ArrayList<>();
    private int[] medalhas = new int[0];
    private boolean modoRanking;
    private String apelidoLocal = "";

    /**
     * @param novas       partidas recebidas do WebService
     * @param modoRanking {@code true} na aba Top 10 (a bolinha mostra a posição no ranking)
     */
    @SuppressLint("NotifyDataSetChanged") // a lista inteira é trocada a cada consulta ou troca de aba
    public void atualizar(List<Partida> novas, boolean modoRanking, String apelidoLocal) {
        partidas.clear();
        partidas.addAll(novas);
        this.medalhas = Destaques.calcularMedalhas(partidas);
        this.modoRanking = modoRanking;
        this.apelidoLocal = apelidoLocal == null ? "" : apelidoLocal.trim();
        notifyDataSetChanged(); // a lista inteira muda ao trocar de aba ou recarregar
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_partida, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.mostrar(partidas.get(position), position, medalhas[position], modoRanking, apelidoLocal);
    }

    @Override
    public int getItemCount() {
        return partidas.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {

        private final MaterialCardView cartao;
        private final TextView txtPosicao;
        private final TextView txtJogador;
        private final TextView txtVoce;
        private final TextView txtData;
        private final TextView txtDetalhes;
        private final TextView txtNovoRecorde;
        private final TextView txtPontuacao;
        private final TextView txtMedalha;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            cartao = itemView.findViewById(R.id.cartao);
            txtPosicao = itemView.findViewById(R.id.txtPosicao);
            txtJogador = itemView.findViewById(R.id.txtJogador);
            txtVoce = itemView.findViewById(R.id.txtVoce);
            txtData = itemView.findViewById(R.id.txtData);
            txtDetalhes = itemView.findViewById(R.id.txtDetalhes);
            txtNovoRecorde = itemView.findViewById(R.id.txtNovoRecorde);
            txtPontuacao = itemView.findViewById(R.id.txtPontuacao);
            txtMedalha = itemView.findViewById(R.id.txtMedalha);
        }

        void mostrar(Partida partida, int posicao, int medalha, boolean modoRanking, String apelidoLocal) {
            Context ctx = itemView.getContext();

            txtJogador.setText(partida.getJogador());
            txtVoce.setVisibility(!apelidoLocal.isEmpty() && apelidoLocal.equalsIgnoreCase(partida.getJogador())
                    ? View.VISIBLE : View.GONE);
            txtData.setText(Formatadores.dataParaExibicao(partida.getData()));
            int acertos = partida.getAcertos();
            String textoAcertos = acertos == 0
                    ? ctx.getString(R.string.historico_nenhum_acerto)
                    : ctx.getResources().getQuantityString(R.plurals.historico_acertos, acertos, acertos);
            txtDetalhes.setText(ctx.getString(R.string.historico_detalhes,
                    Textos.nomeDificuldade(ctx, partida.getDificuldade()),
                    Formatadores.duracao(partida.getDuracaoSegundos()),
                    textoAcertos));
            txtNovoRecorde.setVisibility(partida.isNovoRecorde() ? View.VISIBLE : View.GONE);
            txtPontuacao.setText(String.valueOf(partida.getPontuacao()));

            if (medalha != Destaques.SEM_MEDALHA) {
                aplicarMedalha(ctx, medalha);
            } else {
                aplicarNormal(ctx, posicao, modoRanking);
            }
        }

        /** Destaque visual das três maiores pontuações. */
        private void aplicarMedalha(Context ctx, int medalha) {
            int cor;
            int fundo;
            int texto;
            switch (medalha) {
                case Destaques.OURO:
                    cor = ContextCompat.getColor(ctx, R.color.ouro);
                    fundo = ContextCompat.getColor(ctx, R.color.ouro_fundo);
                    texto = R.string.historico_medalha_ouro;
                    break;
                case Destaques.PRATA:
                    cor = ContextCompat.getColor(ctx, R.color.prata);
                    fundo = ContextCompat.getColor(ctx, R.color.prata_fundo);
                    texto = R.string.historico_medalha_prata;
                    break;
                default:
                    cor = ContextCompat.getColor(ctx, R.color.bronze);
                    fundo = ContextCompat.getColor(ctx, R.color.bronze_fundo);
                    texto = R.string.historico_medalha_bronze;
                    break;
            }
            float densidade = ctx.getResources().getDisplayMetrics().density;
            cartao.setStrokeColor(cor);
            cartao.setStrokeWidth(Math.round(2 * densidade));
            cartao.setCardBackgroundColor(fundo);

            txtPosicao.setText(ctx.getString(R.string.historico_posicao, medalha));
            txtPosicao.setBackgroundTintList(ColorStateList.valueOf(cor));
            txtPosicao.setTextColor(ContextCompat.getColor(ctx, R.color.texto_sobre_amarelo));

            txtPontuacao.setTextColor(cor);
            txtMedalha.setVisibility(View.VISIBLE);
            txtMedalha.setText(texto);
            txtMedalha.setTextColor(cor);
            TextViewCompat.setCompoundDrawableTintList(txtMedalha, ColorStateList.valueOf(cor));
        }

        private void aplicarNormal(Context ctx, int posicao, boolean modoRanking) {
            float densidade = ctx.getResources().getDisplayMetrics().density;
            cartao.setStrokeColor(0x26FFFFFF);
            cartao.setStrokeWidth(Math.round(densidade));
            cartao.setCardBackgroundColor(0x14FFFFFF);

            // No Top 10 a bolinha mostra a posição no ranking. Nas recentes, só as medalhas levam número
            // (1º, 2º e 3º maiores da lista); as demais mostram uma estrela neutra.
            txtPosicao.setText(modoRanking
                    ? ctx.getString(R.string.historico_posicao, posicao + 1)
                    : ctx.getString(R.string.historico_sem_medalha));
            txtPosicao.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.superficie_mais_alta)));
            txtPosicao.setTextColor(ContextCompat.getColor(ctx,
                    modoRanking ? R.color.texto_principal : R.color.texto_apagado));

            txtPontuacao.setTextColor(ContextCompat.getColor(ctx, R.color.texto_principal));
            txtMedalha.setVisibility(View.GONE);
        }
    }
}
