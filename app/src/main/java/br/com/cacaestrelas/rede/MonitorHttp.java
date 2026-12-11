package br.com.cacaestrelas.rede;

import java.util.ArrayList;
import java.util.List;

/**
 * Guarda em memória as últimas chamadas HTTP, para a tela "Chamadas HTTP" mostrar
 * exatamente o que o app enviou e recebeu do WebService.
 */
public final class MonitorHttp {

    private static final int MAXIMO = 40;
    private static final List<RegistroHttp> REGISTROS = new ArrayList<>();

    private MonitorHttp() {
    }

    public static synchronized void registrar(RegistroHttp registro) {
        REGISTROS.add(0, registro);
        while (REGISTROS.size() > MAXIMO) {
            REGISTROS.remove(REGISTROS.size() - 1);
        }
    }

    /** Cópia da lista, da chamada mais recente para a mais antiga. */
    public static synchronized List<RegistroHttp> listar() {
        return new ArrayList<>(REGISTROS);
    }

    public static synchronized void limpar() {
        REGISTROS.clear();
    }
}
