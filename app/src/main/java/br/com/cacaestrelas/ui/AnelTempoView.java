package br.com.cacaestrelas.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Anel circular que se esvazia, mostrando quanto tempo falta para o item da casa sumir.
 */
public class AnelTempoView extends View {

    private final Paint pincelTrilha = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pincelArco = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF area = new RectF();
    private float fracao = 1f;

    public AnelTempoView(Context context) {
        this(context, null);
    }

    public AnelTempoView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        float espessura = 3.5f * getResources().getDisplayMetrics().density;
        pincelTrilha.setStyle(Paint.Style.STROKE);
        pincelTrilha.setStrokeWidth(espessura);
        pincelTrilha.setColor(0x22FFFFFF);
        pincelArco.setStyle(Paint.Style.STROKE);
        pincelArco.setStrokeWidth(espessura);
        pincelArco.setStrokeCap(Paint.Cap.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** @param fracao 1 = anel cheio, 0 = vazio. */
    public void setFracao(float fracao) {
        float limitada = Math.max(0f, Math.min(1f, fracao));
        if (Math.abs(limitada - this.fracao) > 0.002f) {
            this.fracao = limitada;
            invalidate();
        }
    }

    public void setCor(int cor) {
        pincelArco.setColor(cor);
        invalidate();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float metade = pincelArco.getStrokeWidth() / 2f;
        float lado = Math.min(getWidth(), getHeight()) - pincelArco.getStrokeWidth();
        float esquerda = (getWidth() - lado) / 2f;
        float topo = (getHeight() - lado) / 2f;
        area.set(esquerda, topo, esquerda + lado, topo + lado);
        if (lado <= metade) {
            return;
        }
        canvas.drawOval(area, pincelTrilha);
        canvas.drawArc(area, -90f, 360f * fracao, false, pincelArco);
    }
}
