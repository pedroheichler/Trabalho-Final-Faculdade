package br.com.cacaestrelas.util;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/**
 * Conversões de data e tempo usadas no app.
 *
 * <p>As datas trafegam no JSON em ISO-8601 com fuso horário
 * (ex.: {@code 2026-12-11T14:30:00-03:00}) e são exibidas como {@code 11/12/2026 14:30}.</p>
 */
public final class Formatadores {

    private static final DateTimeFormatter FORMATO_EXIBICAO =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.forLanguageTag("pt-BR"));

    private Formatadores() {
    }

    /** Data e hora atuais em ISO-8601, com o fuso do aparelho e sem frações de segundo. */
    public static String dataIsoAgora() {
        return OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS)
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    /** Converte uma data ISO-8601 para exibição, no fuso do aparelho. */
    public static String dataParaExibicao(String iso) {
        return dataParaExibicao(iso, ZoneId.systemDefault());
    }

    /** Converte uma data ISO-8601 para exibição no fuso informado; devolve o texto original se for inválida. */
    public static String dataParaExibicao(String iso, ZoneId fuso) {
        if (iso == null || iso.trim().isEmpty()) {
            return "—";
        }
        try {
            return OffsetDateTime.parse(iso.trim())
                    .atZoneSameInstant(fuso)
                    .format(FORMATO_EXIBICAO);
        } catch (DateTimeParseException e) {
            return iso;
        }
    }

    /** Duração legível: "45 s", "1 min" ou "1 min 05 s". */
    public static String duracao(int segundos) {
        if (segundos < 0) {
            segundos = 0;
        }
        if (segundos < 60) {
            return segundos + " s";
        }
        int minutos = segundos / 60;
        int resto = segundos % 60;
        if (resto == 0) {
            return minutos + " min";
        }
        return String.format(Locale.US, "%d min %02d s", minutos, resto);
    }

    /** Tempo do cronômetro do jogo, arredondado para cima: 44.200 ms vira "0:45". */
    public static String cronometro(long milissegundos) {
        long segundos = segundosArredondadosParaCima(milissegundos);
        return String.format(Locale.US, "%d:%02d", segundos / 60, segundos % 60);
    }

    /** Segundos inteiros que restam, arredondando para cima (só mostra 0 quando o tempo acabou mesmo). */
    public static long segundosArredondadosParaCima(long milissegundos) {
        if (milissegundos <= 0) {
            return 0;
        }
        return (milissegundos + 999) / 1000;
    }
}
