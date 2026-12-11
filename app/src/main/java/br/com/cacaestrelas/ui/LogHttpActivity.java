package br.com.cacaestrelas.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import br.com.cacaestrelas.R;
import br.com.cacaestrelas.rede.MonitorHttp;
import br.com.cacaestrelas.rede.RegistroHttp;
import br.com.cacaestrelas.util.Janela;
import br.com.cacaestrelas.util.JsonBonito;

/**
 * Mostra as chamadas HTTP feitas ao WebService: método, URL, código de resposta, tempo
 * e o JSON enviado e recebido. Facilita demonstrar a integração sem precisar do Logcat.
 */
public class LogHttpActivity extends AppCompatActivity {

    private final RegistroAdapter adapter = new RegistroAdapter();
    private TextView txtVazio;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Janela.ativarTelaCheia(this);
        setContentView(R.layout.activity_log_http);
        Janela.respeitarBarras(findViewById(R.id.raiz));

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.menu_log_http);
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.menu_limpar) {
                MonitorHttp.limpar();
                atualizar();
                return true;
            }
            return false;
        });

        RecyclerView lista = findViewById(R.id.lista);
        lista.setLayoutManager(new LinearLayoutManager(this));
        lista.setAdapter(adapter);
        txtVazio = findViewById(R.id.txtVazio);
    }

    @Override
    protected void onResume() {
        super.onResume();
        atualizar();
    }

    private void atualizar() {
        List<RegistroHttp> registros = MonitorHttp.listar();
        adapter.mostrar(registros);
        txtVazio.setVisibility(registros.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // ================================================================== adapter

    private static class RegistroAdapter extends RecyclerView.Adapter<RegistroAdapter.ViewHolder> {

        private final List<RegistroHttp> registros = new ArrayList<>();

        @SuppressLint("NotifyDataSetChanged") // a lista inteira é recarregada do monitor
        void mostrar(List<RegistroHttp> novos) {
            registros.clear();
            registros.addAll(novos);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_registro_http, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            holder.mostrar(registros.get(position));
        }

        @Override
        public int getItemCount() {
            return registros.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            private final SimpleDateFormat formatoHora = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
            private final TextView txtMetodo;
            private final TextView txtStatus;
            private final TextView txtHora;
            private final TextView txtUrl;
            private final TextView txtRotuloEnviado;
            private final TextView txtCorpoEnviado;
            private final TextView txtCorpoRecebido;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                txtMetodo = itemView.findViewById(R.id.txtMetodo);
                txtStatus = itemView.findViewById(R.id.txtStatus);
                txtHora = itemView.findViewById(R.id.txtHora);
                txtUrl = itemView.findViewById(R.id.txtUrl);
                txtRotuloEnviado = itemView.findViewById(R.id.txtRotuloEnviado);
                txtCorpoEnviado = itemView.findViewById(R.id.txtCorpoEnviado);
                txtCorpoRecebido = itemView.findViewById(R.id.txtCorpoRecebido);
            }

            void mostrar(RegistroHttp registro) {
                Context ctx = itemView.getContext();
                boolean post = "POST".equals(registro.getMetodo());
                txtMetodo.setText(registro.getMetodo());
                txtMetodo.setBackgroundTintList(ColorStateList.valueOf(
                        ContextCompat.getColor(ctx, post ? R.color.http_post : R.color.http_get)));

                if (registro.getCodigoResposta() > 0) {
                    txtStatus.setText(String.valueOf(registro.getCodigoResposta()));
                } else {
                    txtStatus.setText(R.string.http_sem_resposta);
                }
                txtStatus.setTextColor(ContextCompat.getColor(ctx, registro.isSucesso() ? R.color.verde : R.color.vermelho));
                txtHora.setText(ctx.getString(R.string.http_detalhe_tempo,
                        formatoHora.format(new Date(registro.getMomento())), (int) registro.getDuracaoMs()));
                txtUrl.setText(registro.getUrl());

                boolean temCorpo = registro.getCorpoEnviado() != null;
                txtRotuloEnviado.setVisibility(temCorpo ? View.VISIBLE : View.GONE);
                txtCorpoEnviado.setVisibility(temCorpo ? View.VISIBLE : View.GONE);
                if (temCorpo) {
                    txtCorpoEnviado.setText(JsonBonito.formatar(registro.getCorpoEnviado()));
                }
                txtCorpoRecebido.setText(registro.getErro() != null
                        ? registro.getErro()
                        : JsonBonito.formatar(registro.getCorpoRecebido()));
            }
        }
    }
}
