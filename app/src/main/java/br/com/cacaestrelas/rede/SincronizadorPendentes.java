package br.com.cacaestrelas.rede;

import android.content.Context;

import androidx.annotation.Nullable;

import java.util.concurrent.atomic.AtomicBoolean;

import br.com.cacaestrelas.dados.Partida;
import br.com.cacaestrelas.dados.Preferencias;

/**
 * Envia ao WebService as partidas que terminaram sem conexão.
 *
 * <p>Quando o POST do fim de partida falha, a partida vai para uma fila nas SharedPreferences.
 * Esta classe tenta reenviá-las (ao abrir a tela inicial e o histórico). Como cada partida tem
 * um id único gerado no celular, o servidor ignora reenvios repetidos e nada é duplicado.</p>
 */
public final class SincronizadorPendentes {

    public interface Ouvinte {
        void aoConcluir(int enviadas, int restantes);
    }

    private static final AtomicBoolean EM_ANDAMENTO = new AtomicBoolean(false);

    private SincronizadorPendentes() {
    }

    public static void sincronizar(Context context, @Nullable Ouvinte ouvinte) {
        Context app = context.getApplicationContext();
        Preferencias prefs = new Preferencias(app);

        if (prefs.contarPendentes() == 0 || !EM_ANDAMENTO.compareAndSet(false, true)) {
            if (ouvinte != null) {
                ouvinte.aoConcluir(0, prefs.contarPendentes());
            }
            return;
        }

        PartidaService service = new PartidaService(app);
        PartidaService.emSegundoPlano(() -> {
            int enviadas = 0;
            for (Partida partida : prefs.getPendentes()) {
                try {
                    service.registrarPartidaAgora(partida);
                    prefs.removerPendente(partida.getId());
                    enviadas++;
                } catch (ErroServico erro) {
                    if (erro.isTemporario()) {
                        break; // servidor fora do ar: tenta de novo numa próxima vez
                    }
                    // O servidor recusou o dado (erro 4xx): reenviar não adiantaria, então descarta.
                    prefs.removerPendente(partida.getId());
                }
            }
            return enviadas;
        }, new PartidaService.Callback<Integer>() {
            @Override
            public void aoSucesso(Integer enviadas) {
                EM_ANDAMENTO.set(false);
                if (ouvinte != null) {
                    ouvinte.aoConcluir(enviadas, prefs.contarPendentes());
                }
            }

            @Override
            public void aoFalhar(ErroServico erro) {
                EM_ANDAMENTO.set(false);
                if (ouvinte != null) {
                    ouvinte.aoConcluir(0, prefs.contarPendentes());
                }
            }
        });
    }
}
