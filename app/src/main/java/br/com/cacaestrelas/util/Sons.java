package br.com.cacaestrelas.util;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;

import java.util.EnumMap;
import java.util.Map;

import br.com.cacaestrelas.R;

/**
 * Efeitos sonoros curtos tocados com {@link SoundPool} (baixa latência, ideal para jogos).
 * Os arquivos ficam em res/raw e foram sintetizados especialmente para o jogo.
 */
public final class Sons {

    public enum Efeito {
        ACERTO(R.raw.acerto),
        DOURADA(R.raw.dourada),
        RELOGIO(R.raw.relogio),
        ERRO(R.raw.erro),
        NIVEL(R.raw.nivel),
        TIQUE(R.raw.tique),
        CONTAGEM(R.raw.contagem),
        LARGADA(R.raw.largada),
        FIM(R.raw.fim),
        RECORDE(R.raw.recorde);

        final int recurso;

        Efeito(int recurso) {
            this.recurso = recurso;
        }
    }

    private final SoundPool pool;
    private final Map<Efeito, Integer> ids = new EnumMap<>(Efeito.class);
    private boolean ativo;

    public Sons(Context context, boolean ativo) {
        this.ativo = ativo;
        AudioAttributes atributos = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        pool = new SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(atributos)
                .build();
        for (Efeito efeito : Efeito.values()) {
            ids.put(efeito, pool.load(context, efeito.recurso, 1));
        }
    }

    public void tocar(Efeito efeito) {
        if (!ativo) {
            return;
        }
        Integer id = ids.get(efeito);
        if (id != null) {
            pool.play(id, 1f, 1f, 1, 0, 1f);
        }
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public void liberar() {
        pool.release();
    }
}
