// SPDX-License-Identifier: MIT
pragma solidity ^0.8.20;

contract EventoTeste {

    // Estrutura que representa um evento registrado.
    struct Evento {
        uint256 id;
        address autor;
        uint256 horario;
        string descricao;
    }

    // Próximo identificador disponível.
    uint256 private proximoId = 1;

    // Armazena os eventos usando seus identificadores.
    mapping(uint256 => Evento) private eventos;

    // Evento da EVM para registrar notificações nos logs da blockchain.
    event EventoRegistrado(
        uint256 indexed id,
        address indexed autor,
        uint256 horario,
        string descricao
    );

    // Registra um novo evento na blockchain.
    function registrarEvento(
        string calldata descricao
    ) external returns (uint256) {

        require(
            bytes(descricao).length > 0,
            "A descricao nao pode ser vazia"
        );

        uint256 id = proximoId;

        eventos[id] = Evento({
            id: id,
            autor: msg.sender,
            horario: block.timestamp,
            descricao: descricao
        });

        proximoId++;

        emit EventoRegistrado(
            id,
            msg.sender,
            block.timestamp,
            descricao
        );

        return id;
    }

    // Consulta um evento pelo identificador.
    function consultarEvento(
        uint256 id
    ) external view returns (
        uint256,
        address,
        uint256,
        string memory
    ) {

        require(
            id > 0 && id < proximoId,
            "Evento inexistente"
        );

        Evento storage evento = eventos[id];

        return (
            evento.id,
            evento.autor,
            evento.horario,
            evento.descricao
        );
    }

    // Retorna a quantidade de eventos registrados.
    function totalEventos() external view returns (uint256) {
        return proximoId - 1;
    }
}
