package br.com.cacaestrelas.util;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Formata JSON com recuo, para exibição no Logcat e na tela "Chamadas HTTP". */
public final class JsonBonito {

    private JsonBonito() {
    }

    /** Deixa o JSON legível (com recuo); se não for JSON, devolve o texto como veio. */
    public static String formatar(String texto) {
        if (texto == null) {
            return "";
        }
        String t = texto.trim();
        try {
            if (t.startsWith("{")) {
                return new JSONObject(t).toString(2);
            }
            if (t.startsWith("[")) {
                return new JSONArray(t).toString(2);
            }
        } catch (JSONException ignorada) {
            // não é JSON válido: mostra o texto cru
        }
        return texto;
    }
}
