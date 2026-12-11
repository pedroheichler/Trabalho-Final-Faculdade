package br.com.cacaestrelas.util;

import android.graphics.Color;
import android.view.View;

import androidx.activity.ComponentActivity;
import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Faz o céu de fundo ocupar a tela inteira (inclusive atrás das barras do sistema)
 * sem que o conteúdo fique escondido sob a barra de status ou de navegação.
 */
public final class Janela {

    private Janela() {
    }

    /** Chamar no onCreate, antes do setContentView. */
    public static void ativarTelaCheia(ComponentActivity activity) {
        // Ícones claros nas barras do sistema, pois o fundo do jogo é sempre escuro.
        EdgeToEdge.enable(activity,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT));
    }

    /** Chamar depois do setContentView: soma o espaço das barras ao padding da view raiz. */
    public static void respeitarBarras(View raiz) {
        final int esquerda = raiz.getPaddingLeft();
        final int topo = raiz.getPaddingTop();
        final int direita = raiz.getPaddingRight();
        final int base = raiz.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(raiz, (view, insets) -> {
            Insets barras = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(esquerda + barras.left, topo + barras.top,
                    direita + barras.right, base + barras.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }
}
