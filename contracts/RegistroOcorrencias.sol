// SPDX-License-Identifier: MIT
pragma solidity ^0.8.20;

// Interface das funções públicas que já existem no contrato principal.
interface IContratoVAIJUNTO {
    function identidadePorEndereco(address usuario)
        external view returns (bytes32);

    function consultarEnderecoPorIdGlobal(string calldata idGlobal)
        external view returns (address);

    function verificarParticipanteCorrida(
        string calldata idGlobal,
        address participante
    ) external view returns (bool);
}

contract RegistroOcorrencias {

    enum Tipo {
        DENUNCIA,
        AUSENCIA_ALEGADA
    }

    struct Registro {
        Tipo tipo;
        string idCorrida;
        address autor;
        address usuarioRelacionado;
        string descricao;
        uint256 horario;
    }

    IContratoVAIJUNTO private immutable contratoPrincipal;

    uint256 public totalRegistros;

    mapping(uint256 => Registro) public registros;

    event RegistroPublicado(
        uint256 indexed id,
        uint8 tipo,
        string idCorrida,
        address indexed autor,
        address indexed usuarioRelacionado,
        string descricao,
        uint256 horario
    );

    constructor(address enderecoContratoPrincipal) {
        require(
            enderecoContratoPrincipal != address(0),
            "Contrato principal invalido."
        );

        contratoPrincipal = IContratoVAIJUNTO(enderecoContratoPrincipal);
    }

    function registrar(
        uint8 tipo,
        string calldata idCorrida,
        string calldata idUsuarioRelacionado,
        string calldata descricao
    ) external returns (uint256) {

        require(tipo <= uint8(Tipo.AUSENCIA_ALEGADA), "Tipo invalido.");
        require(bytes(idCorrida).length > 0, "Corrida invalida.");
        require(
            bytes(idUsuarioRelacionado).length > 0,
            "Usuario relacionado invalido."
        );
        require(
            bytes(descricao).length > 0 && bytes(descricao).length <= 500,
            "Descricao invalida."
        );

        // O autor precisa possuir uma identidade registrada.
        require(
            contratoPrincipal.identidadePorEndereco(msg.sender) != bytes32(0),
            "Autor sem identidade."
        );

        // Localiza a carteira do usuario mencionado.
        address relacionado =
            contratoPrincipal.consultarEnderecoPorIdGlobal(
                idUsuarioRelacionado
            );

        require(relacionado != address(0), "Usuario nao encontrado.");
        require(relacionado != msg.sender, "Usuario relacionado invalido.");

        // Autor e usuario mencionado precisam participar da corrida.
        require(
            contratoPrincipal.verificarParticipanteCorrida(
                idCorrida,
                msg.sender
            ),
            "Autor nao participa da corrida."
        );

        require(
            contratoPrincipal.verificarParticipanteCorrida(
                idCorrida,
                relacionado
            ),
            "Usuario nao participa da corrida."
        );

        uint256 id = ++totalRegistros;

        registros[id] = Registro({
            tipo: Tipo(tipo),
            idCorrida: idCorrida,
            autor: msg.sender,
            usuarioRelacionado: relacionado,
            descricao: descricao,
            horario: block.timestamp
        });

        emit RegistroPublicado(
            id,
            tipo,
            idCorrida,
            msg.sender,
            relacionado,
            descricao,
            block.timestamp
        );

        return id;
    }
}