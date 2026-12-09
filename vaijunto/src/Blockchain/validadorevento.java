package vaijunto.src.Blockchain;

import java.util.UUID;

public class validadorevento {

    public record Resultado(
        boolean valido,
        String motivo
    ) {}

    public static Resultado validar(evento evento) {

        if (evento == null) {
            return new Resultado(false, "Evento inexistente.");
        }

        // Verifica o identificador único.
        try {
            UUID.fromString(evento.idEvento());

        } catch (IllegalArgumentException e) {
            return new Resultado(false, "ID do evento inválido.");
        }

        // Verifica o tipo.
        if (evento.tipo() == null) {
            return new Resultado(false, "Tipo de evento inexistente.");
        }

        // Verifica a empresa responsável.
        if (evento.empresa() == null
                || evento.empresa().isBlank()) {

            return new Resultado(false, "Empresa inválida.");
        }

        // Verifica a entidade relacionada.
        if (evento.entidadeId() == null
                || evento.entidadeId().isBlank()) {

            return new Resultado(false, "ID da entidade inválido.");
        }

        // O ID global precisa pertencer à empresa informada.
        if (!evento.entidadeId().startsWith(
                evento.empresa() + ":")) {

            return new Resultado(
                false,
                "A entidade não pertence à empresa informada."
            );
        }

        // Verifica a data.
        if (evento.ocorridoEm() == null) {
            return new Resultado(false, "Data do evento inválida.");
        }

        // Verifica os dados.
        if (evento.dados() == null || evento.dados().isBlank()) {
            return new Resultado(false, "Dados do evento vazios.");
        }

        return new Resultado(true, "Evento válido.");
    }
}
