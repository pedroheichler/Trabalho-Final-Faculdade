package br.com.cacaestrelas.util;

import android.content.Context;

import br.com.cacaestrelas.R;
import br.com.cacaestrelas.jogo.Dificuldade;

/** Textos exibidos ao jogador que dependem dos recursos (strings.xml). */
public final class Textos {

    private Textos() {
    }

    public static String nomeDificuldade(Context context, Dificuldade dificuldade) {
        switch (dificuldade) {
            case FACIL:
                return context.getString(R.string.dificuldade_facil);
            case DIFICIL:
                return context.getString(R.string.dificuldade_dificil);
            case NORMAL:
            default:
                return context.getString(R.string.dificuldade_normal);
        }
    }

    /** Aceita o nome vindo do servidor ("FACIL", "NORMAL", "DIFICIL"). */
    public static String nomeDificuldade(Context context, String nome) {
        return nomeDificuldade(context, Dificuldade.deNome(nome));
    }
}
