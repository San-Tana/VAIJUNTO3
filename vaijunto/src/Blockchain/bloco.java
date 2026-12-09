package vaijunto.src.Blockchain;

import java.time.Instant;

public class bloco {

    private final int indice;
    private final Instant timestamp;
    private final String dados;
    private final String hashAnterior;
    private final String hash;

    public bloco(
            int indice,
            Instant timestamp,
            String dados,
            String hashAnterior) {

        this.indice = indice;
        this.timestamp = timestamp;
        this.dados = dados;
        this.hashAnterior = hashAnterior;

        this.hash = calcularHash();
    }

    private String calcularHash() {

        // Representação determinística dos campos.
        StringBuilder conteudo = new StringBuilder();

        adicionarCampo(conteudo, String.valueOf(indice));
        adicionarCampo(conteudo, timestamp.toString());
        adicionarCampo(conteudo, dados);
        adicionarCampo(conteudo, hashAnterior);

        return hashUtil.calcularHash(conteudo.toString());
    }

    private void adicionarCampo(StringBuilder destino, String valor) {

        // O tamanho evita ambiguidades na concatenação dos campos.
        destino.append(valor.length())
               .append(':')
               .append(valor);
    }

    public int getIndice() {
        return indice;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public String getDados() {
        return dados;
    }

    public String getHashAnterior() {
        return hashAnterior;
    }

    public String getHash() {
        return hash;
    }
}