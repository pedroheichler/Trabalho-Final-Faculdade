package br.com.cacaestrelas.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Random;

/**
 * Fundo animado: estrelinhas que piscam e descem devagar, desenhadas com Canvas.
 * A animação só roda enquanto a view está visível na tela.
 */
public class CampoEstrelasView extends View {

    private static final int QUANTIDADE = 70;
    /** ~25 quadros por segundo bastam para um fundo e economizam bateria. */
    private static final long INTERVALO_QUADRO_MS = 40;

    private final Paint pincel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] x = new float[QUANTIDADE];
    private final float[] y = new float[QUANTIDADE];
    private final float[] raio = new float[QUANTIDADE];
    private final float[] fase = new float[QUANTIDADE];
    private final float[] velocidadeBrilho = new float[QUANTIDADE];
    private final float[] velocidadeQueda = new float[QUANTIDADE];
    private final float densidade;
    private boolean animando;
    private long ultimoQuadro;

    public CampoEstrelasView(Context context) {
        this(context, null);
    }

    public CampoEstrelasView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        densidade = getResources().getDisplayMetrics().density;
        pincel.setColor(0xFFFFFFFF);
        Random aleatorio = new Random(2026);
        for (int i = 0; i < QUANTIDADE; i++) {
            x[i] = aleatorio.nextFloat();
            y[i] = aleatorio.nextFloat();
            raio[i] = 0.6f + aleatorio.nextFloat() * 1.4f;
            fase[i] = aleatorio.nextFloat() * 6.28f;
            velocidadeBrilho[i] = 0.0008f + aleatorio.nextFloat() * 0.0025f;
            velocidadeQueda[i] = 0.000004f + aleatorio.nextFloat() * 0.000012f;
        }
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        long agora = SystemClock.uptimeMillis();
        long passo = ultimoQuadro == 0 ? 0 : Math.min(100, agora - ultimoQuadro);
        ultimoQuadro = agora;
        int largura = getWidth();
        int altura = getHeight();
        for (int i = 0; i < QUANTIDADE; i++) {
            y[i] += velocidadeQueda[i] * passo;
            if (y[i] > 1f) {
                y[i] -= 1f;
            }
            float brilho = 0.5f + 0.5f * (float) Math.sin(agora * velocidadeBrilho[i] + fase[i]);
            pincel.setAlpha((int) (60 + 195 * brilho));
            canvas.drawCircle(x[i] * largura, y[i] * altura, raio[i] * densidade, pincel);
        }
        if (animando) {
            postInvalidateDelayed(INTERVALO_QUADRO_MS);
        }
    }

    @Override
    public void onVisibilityAggregated(boolean visivel) {
        super.onVisibilityAggregated(visivel);
        animando = visivel;
        if (visivel) {
            ultimoQuadro = 0;
            invalidate();
        }
    }
}
