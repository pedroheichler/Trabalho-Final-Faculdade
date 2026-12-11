package br.com.cacaestrelas.util;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/** Vibração curta usada como feedback quando o jogador toca num meteoro. */
public final class Vibracao {

    private Vibracao() {
    }

    public static void vibrar(Context context, long milissegundos) {
        Vibrator vibrador;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibratorManager gerenciador = context.getSystemService(VibratorManager.class);
            vibrador = gerenciador == null ? null : gerenciador.getDefaultVibrator();
        } else {
            vibrador = context.getSystemService(Vibrator.class);
        }
        if (vibrador != null && vibrador.hasVibrator()) {
            vibrador.vibrate(VibrationEffect.createOneShot(milissegundos, VibrationEffect.DEFAULT_AMPLITUDE));
        }
    }
}
